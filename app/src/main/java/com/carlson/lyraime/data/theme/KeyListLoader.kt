/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.util.appContext
import com.carlson.lyraime.util.ignoreErrors
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import timber.log.Timber
import java.io.File
import kotlin.concurrent.thread

/** Loads `<themes>/layouts/<id>/key_list.lua` independently from the keyboard layout package. */
object KeyListLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 3
    private const val CACHE_VERSION_KEY = "_cache_version"

    private fun userFile(id: String): File? = DataManager.layoutsDir.resolve("$id/key_list.lua").takeIf { it.isFile }

    private fun hasAssetFile(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/key_list.lua").close()
        true
    }.getOrDefault(false)

    fun hasKeyList(id: String): Boolean = userFile(id) != null || hasAssetFile(id)

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("key_list_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/key_list_$id.json")

    fun invalidateCache(id: String) {
        cacheFile(id).delete()
        legacyCacheFile(id).delete()
    }

    private fun sourceStamp(id: String): Long {
        val pkgDir = DataManager.layoutsDir.resolve(id)
        val pkgMtime = if (pkgDir.isDirectory) {
            pkgDir.walkTopDown().filter { it.isFile }.maxOfOrNull { it.lastModified() } ?: 0L
        } else {
            0L
        }
        return maxOf(pkgMtime, LayoutPackageLoader.sharedLibMtime())
    }

    private fun readCachedJson(file: File): JsonObject? = runCatching {
        val root = themeJsonFormat.parseToJsonElement(file.readText()).jsonObject
        val version = (root[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != CACHE_VERSION) return@runCatching null
        JsonObject(root.filterKeys { it != CACHE_VERSION_KEY })
    }.getOrNull()

    private fun writeCachedJson(file: File, json: JsonObject) {
        val cacheJson = JsonObject(json + (CACHE_VERSION_KEY to JsonPrimitive(CACHE_VERSION)))
        val content = themeJsonFormat.encodeToString(JsonElement.serializer(), cacheJson)
        thread(name = "key-list-cache-write", priority = Thread.MIN_PRIORITY) {
            ignoreErrors {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }
        }
    }

    private fun loadRawJson(id: String, useCache: Boolean): JsonObject {
        val userFile = userFile(id)
        val cache = cacheFile(id)
        if (useCache && userFile != null) {
            val latest = sourceStamp(id)
            if (cache.exists() && cache.lastModified() >= latest) {
                readCachedJson(cache)?.let { return it }
            }
        }

        val own: JsonObject = try {
            val jsonStr = if (userFile != null) {
                LuaThemeBridge.nativeLoadKeyList(userFile.absolutePath)
            } else {
                val assetPath = "$ASSET_DIR/$id/key_list.lua"
                val source = appContext.assets.open(assetPath).use { it.readBytes() }
                LuaThemeBridge.nativeLoadKeyListFromBytes(source, "@$assetPath")
            }
            val element = themeJsonFormat.parseToJsonElement(jsonStr)
            element as? JsonObject
                ?: throw IllegalArgumentException("Key list '$id' root must be a JSON object")
        } catch (e: Exception) {
            if (useCache && userFile != null && cache.exists()) {
                Timber.w(e, "Failed to execute key list '$id', using stale cache")
                readCachedJson(cache)?.let { return it }
            }
            throw e
        }

        if (useCache && userFile != null) {
            writeCachedJson(cache, own)
        }
        return own
    }

    fun loadKeyList(id: String, useCache: Boolean = true): KeyList {
        if (!hasKeyList(id)) return KeyList()
        val resolved = runCatching { ThemeActionResolver.resolve(loadRawJson(id, useCache)) }
            .getOrThrow()
        val keyList = themeJsonFormat.decodeFromJsonElement<KeyList>(resolved)
        validateUniqueIds(keyList)
        return keyList
    }

    private fun validateUniqueIds(keyList: KeyList) {
        fun check(path: String, items: List<com.carlson.lyraime.data.theme.model.KeyPreset>) {
            val seen = mutableSetOf<String>()
            items.forEachIndexed { index, preset ->
                val itemPath = "$path[$index]"
                if (preset.id.isBlank()) {
                    throw IllegalArgumentException("$itemPath.id: preset id must not be blank")
                }
                if (!seen.add(preset.id)) {
                    throw IllegalArgumentException("$itemPath.id: duplicate preset id '${preset.id}'")
                }
            }
        }
        check("key_list.toolbar", keyList.toolbar)
        check("key_list.candidate_bar", keyList.candidateBar)
        check("key_list.candidate_popup", keyList.candidatePopup)
    }
}
