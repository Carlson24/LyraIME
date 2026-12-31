/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.util.appContext
import com.carlson.lyraime.util.ignoreErrors
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import timber.log.Timber
import java.io.File
import kotlin.concurrent.thread

/** Loads `<themes>/layouts/<id>/liquid_keyboards.lua` independently from the keyboard layout package. */
object LiquidKeyboardLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 1
    private const val CACHE_VERSION_KEY = "_cache_version"

    private fun userFile(id: String): File? = DataManager.layoutsDir.resolve("$id/liquid_keyboards.lua").takeIf { it.isFile }

    private fun hasAssetFile(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/liquid_keyboards.lua").close()
        true
    }.getOrDefault(false)

    fun hasLiquidKeyboards(id: String): Boolean = userFile(id) != null || hasAssetFile(id)

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("liquid_keyboards_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/liquid_keyboards_$id.json")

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

    private fun readCachedArray(file: File): JsonArray? = runCatching {
        val root = themeJsonFormat.parseToJsonElement(file.readText()).jsonObject
        val version = (root[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != CACHE_VERSION) return@runCatching null
        val items = root["items"] as? JsonArray ?: return@runCatching null
        items
    }.getOrNull()

    private fun writeCachedArray(file: File, items: JsonArray) {
        val root = JsonObject(mapOf("items" to items, CACHE_VERSION_KEY to JsonPrimitive(CACHE_VERSION)))
        val content = themeJsonFormat.encodeToString(JsonElement.serializer(), root)
        thread(name = "liquid-keyboards-cache-write", priority = Thread.MIN_PRIORITY) {
            ignoreErrors {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }
        }
    }

    private fun loadRawArray(id: String, useCache: Boolean): JsonArray {
        val userFile = userFile(id)
        val cache = cacheFile(id)
        if (useCache && userFile != null) {
            val latest = sourceStamp(id)
            if (cache.exists() && cache.lastModified() >= latest) {
                readCachedArray(cache)?.let { return it }
            }
        }

        val own: JsonArray = try {
            val jsonStr = if (userFile != null) {
                LuaThemeBridge.nativeLoadLiquidKeyboards(userFile.absolutePath)
            } else {
                val assetPath = "$ASSET_DIR/$id/liquid_keyboards.lua"
                val source = appContext.assets.open(assetPath).use { it.readBytes() }
                LuaThemeBridge.nativeLoadLiquidKeyboardsFromBytes(source, "@$assetPath")
            }
            val element = themeJsonFormat.parseToJsonElement(jsonStr)
            element as? JsonArray
                ?: throw IllegalArgumentException("Liquid keyboards '$id' root must be a JSON array")
        } catch (e: Exception) {
            if (useCache && userFile != null && cache.exists()) {
                Timber.w(e, "Failed to execute liquid keyboards '$id', using stale cache")
                readCachedArray(cache)?.let { return it }
            }
            throw e
        }

        if (useCache && userFile != null) {
            writeCachedArray(cache, own)
        }
        return own
    }

    fun loadLiquidKeyboards(
        id: String,
        useCache: Boolean = true,
    ): List<LiquidKeyboard.Keyboard> {
        if (!hasLiquidKeyboards(id)) return emptyList()
        val decoded = themeJsonFormat.decodeFromJsonElement<List<LiquidKeyboard.Keyboard>>(
            loadRawArray(id, useCache),
        )
        val seen = mutableSetOf<String>()
        decoded.forEachIndexed { index, entry ->
            if (entry.id.isBlank()) {
                throw IllegalArgumentException("liquid_keyboards[$index].id: id must not be blank")
            }
            if (!seen.add(entry.id)) {
                throw IllegalArgumentException("liquid_keyboards[$index].id: duplicate id '${entry.id}'")
            }
        }
        return decoded
    }
}
