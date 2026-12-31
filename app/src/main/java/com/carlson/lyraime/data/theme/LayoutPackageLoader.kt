/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.LayoutPackage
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

data class LayoutPackageItem(
    val id: String,
    val name: String,
)

data class LoadedLayoutPackage(
    val id: String,
    val name: String,
    val keyboards: Map<String, String>,
    /** 布局 id -> 非空 dynamic_original；用于过滤内部动态布局。 */
    val dynamicOriginals: Map<String, String> = emptyMap(),
)

internal fun latestSharedLibMtime(dirs: List<File>): Long = dirs
    .asSequence()
    .filter { it.isDirectory }
    .flatMap { it.walkTopDown().asSequence() }
    .filter { it.isFile }
    .maxOfOrNull { it.lastModified() } ?: 0L

object LayoutPackageLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 4
    private const val CACHE_VERSION_KEY = "_cache_version"
    private val namePattern = Regex("""layout_package\s*\{[\s\S]*?name\s*=\s*"([^"]*)"""")

    private fun userPackageDir(id: String): File? = DataManager.layoutsDir.resolve(id).takeIf { it.isDirectory }

    fun userPackageFile(id: String): File? = DataManager.layoutsDir.resolve("$id/layouts.lua").takeIf { it.isFile }

    private fun hasAssetPackage(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/layouts.lua").close()
        true
    }.getOrDefault(false)

    fun hasLayoutPackage(id: String): Boolean = userPackageFile(id) != null || hasAssetPackage(id)

    /** Latest modification time of shared Lua modules under `<themes>/lib` and `<themes>/layouts/lib`. */
    fun sharedLibMtime(): Long = latestSharedLibMtime(
        listOf(
            DataManager.themesDir.resolve("lib"),
            DataManager.layoutsDir.resolve("lib"),
        ),
    )

    fun sourceStamp(id: String): Long {
        userPackageDir(id)?.let { dir ->
            val packageMtime = dir.walkTopDown()
                .filter { it.isFile }
                .maxOfOrNull { it.lastModified() } ?: 0L
            return maxOf(packageMtime, sharedLibMtime())
        }
        return if (hasAssetPackage(id)) -1L else 0L
    }

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("layout_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/$id.json")

    fun invalidateCache(id: String) {
        cacheFile(id).delete()
        legacyCacheFile(id).delete()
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
        thread(name = "layout-cache-write", priority = Thread.MIN_PRIORITY) {
            ignoreErrors {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }
        }
    }

    private fun readPackageText(id: String): String? {
        userPackageFile(id)?.let { return it.readText() }
        if (!hasAssetPackage(id)) return null
        return runCatching {
            appContext.assets.open("$ASSET_DIR/$id/layouts.lua").use { it.readBytes().decodeToString() }
        }.getOrNull()
    }

    fun displayName(id: String): String {
        val text = readPackageText(id) ?: return id
        return namePattern.find(text)?.groupValues?.getOrNull(1)?.ifBlank { id } ?: id
    }

    fun listLayoutPackages(): List<LayoutPackageItem> {
        val ids = linkedSetOf<String>()
        DataManager.layoutsDir.listFiles()
            ?.filter { it.isDirectory && File(it, "layouts.lua").isFile }
            ?.forEach { ids.add(it.name) }
        val assetIds = runCatching { appContext.assets.list(ASSET_DIR) }.getOrNull()
        assetIds?.filter { hasAssetPackage(it) }?.forEach { ids.add(it) }
        return ids
            .map { LayoutPackageItem(it, displayName(it)) }
            .sortedWith(compareBy({ it.id != DEFAULT_LAYOUT_PACKAGE_ID }, { it.name.lowercase() }))
    }

    private fun loadRawJson(id: String, useCache: Boolean): JsonObject {
        val userFile = userPackageFile(id)
        val cache = cacheFile(id)
        if (useCache && userFile != null) {
            val latest = sourceStamp(id)
            if (cache.exists() && cache.lastModified() >= latest) {
                readCachedJson(cache)?.let { return it }
            }
        }

        val own: JsonObject = try {
            val jsonStr = if (userFile != null) {
                LuaThemeBridge.nativeLoadLayoutPackage(userFile.absolutePath)
            } else {
                val assetPath = "$ASSET_DIR/$id/layouts.lua"
                val source = appContext.assets.open(assetPath).use { it.readBytes() }
                LuaThemeBridge.nativeLoadLayoutPackageFromBytes(source, "@$assetPath")
            }
            val element = themeJsonFormat.parseToJsonElement(jsonStr)
            element as? JsonObject
                ?: throw IllegalArgumentException("Layout package '$id' root must be a JSON object")
        } catch (e: Exception) {
            if (useCache && userFile != null && cache.exists()) {
                Timber.w(e, "Failed to execute layout package '$id', using stale cache")
                readCachedJson(cache)?.let { return it }
            }
            throw e
        }

        if (useCache && userFile != null) {
            writeCachedJson(cache, own)
        }
        return own
    }

    fun loadPackage(id: String, useCache: Boolean = true): LoadedLayoutPackage {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val resolved = ThemeActionResolver.resolve(loadRawJson(id, useCache))
        val pkg = themeJsonFormat.decodeFromJsonElement<LayoutPackage>(resolved)
        val keyboardsObj = resolved["keyboards"] as? JsonObject ?: JsonObject(emptyMap())
        val keyboards = keyboardsObj.toSortedMap().mapValues { (_, element) ->
            themeJsonFormat.encodeToString(JsonElement.serializer(), element)
        }
        val dynamicOriginals = keyboardsObj.mapNotNull { (keyboardId, element) ->
            val original = ((element as? JsonObject)?.get("dynamic_original") as? JsonPrimitive)
                ?.contentOrNull
                ?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            keyboardId to original
        }.toMap()
        return LoadedLayoutPackage(
            id = id,
            name = pkg.name.ifBlank { id },
            keyboards = keyboards,
            dynamicOriginals = dynamicOriginals,
        )
    }
}
