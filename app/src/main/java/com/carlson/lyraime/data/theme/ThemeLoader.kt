/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.util.appContext
import com.carlson.lyraime.util.ignoreErrors
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import timber.log.Timber
import java.io.File
import kotlin.concurrent.thread

/**
 * Loads raw theme JSON from user files or bundled assets, resolves `extends`
 * inheritance by deep-merging theme trees, and manages the compact on-disk
 * cache of the merged/deduped JSON.
 */
object ThemeLoader {
    private const val CACHE_VERSION = 7
    private const val CACHE_VERSION_KEY = "_cache_version"

    private fun userThemeFile(id: String): File? {
        val root = DataManager.themesDir.resolve("$id.lua")
        if (root.exists()) return root
        val nested = DataManager.themesDir.resolve("$id/theme.lua")
        return if (nested.exists()) nested else null
    }

    private fun assetExists(id: String): Boolean = runCatching {
        appContext.assets.open("$BUILTIN_THEMES_ASSET_DIR/$id.lua").close()
        true
    }.getOrDefault(false)

    private fun latestUserMtime(): Long {
        val dir = DataManager.themesDir
        val buildDir = DataManager.themeBuildDir
        val layoutsDir = DataManager.layoutsDir
        val themeMtime = dir.walkTopDown()
            .filter { it.isFile && !it.startsWith(buildDir) && !it.startsWith(layoutsDir) }
            .maxOfOrNull { it.lastModified() } ?: 0L
        return maxOf(themeMtime, LayoutPackageLoader.sharedLibMtime())
    }

    fun sourceStamp(id: String): Long = if (userThemeFile(id) != null) latestUserMtime() else -1L

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("theme_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.themeBuildDir.resolve("$id.json")

    fun invalidateCache(id: String) {
        cacheFile(id).delete()
        legacyCacheFile(id).delete()
    }

    fun hasUserTheme(id: String): Boolean = userThemeFile(id) != null

    private fun readCachedJson(file: File): JsonObject? = runCatching {
        val root = themeJsonFormat.parseToJsonElement(file.readText()).jsonObject
        val version = (root[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != CACHE_VERSION) return@runCatching null
        JsonObject(root.filterKeys { it != CACHE_VERSION_KEY })
    }.getOrNull()

    private fun writeCachedJson(file: File, json: JsonObject) {
        val cacheJson = JsonObject(json + (CACHE_VERSION_KEY to JsonPrimitive(CACHE_VERSION)))
        val content = themeJsonFormat.encodeToString(JsonElement.serializer(), cacheJson)
        thread(name = "theme-cache-write", priority = Thread.MIN_PRIORITY) {
            ignoreErrors {
                file.parentFile?.mkdirs()
                file.writeText(content)
            }
        }
    }

    private fun executeTheme(id: String, userFile: File?): JsonObject {
        val jsonStr = if (userFile != null) {
            LuaThemeBridge.nativeLoadTheme(userFile.absolutePath)
        } else {
            val assetPath = "$BUILTIN_THEMES_ASSET_DIR/$id.lua"
            val source = appContext.assets.open(assetPath).use { it.readBytes() }
            LuaThemeBridge.nativeLoadThemeFromBytes(source, "@$assetPath")
        }
        val element = themeJsonFormat.parseToJsonElement(jsonStr)
        return element as? JsonObject
            ?: throw IllegalArgumentException("Theme '$id' root must be a JSON object")
    }

    internal fun parseParentIds(raw: JsonObject): List<String> {
        val extendsElement = raw["extends"] ?: return emptyList()
        return when (extendsElement) {
            is JsonPrimitive -> {
                if (!extendsElement.isString) {
                    throw IllegalArgumentException("extends must be a string or array of strings")
                }
                val id = extendsElement.contentOrNull.orEmpty()
                if (id.isBlank()) {
                    throw IllegalArgumentException("extends must not be empty")
                }
                listOf(id)
            }

            is JsonArray -> extendsElement.mapIndexed { index, item ->
                val id = (item as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
                    ?: throw IllegalArgumentException("extends[$index] must be a string")
                if (id.isBlank()) {
                    throw IllegalArgumentException("extends[$index] must not be empty")
                }
                id
            }

            else -> throw IllegalArgumentException("extends must be a string or array of strings")
        }
    }

    internal fun mergeJson(base: JsonElement, override: JsonElement): JsonElement {
        if (base is JsonObject && override is JsonObject) {
            val result = LinkedHashMap<String, JsonElement>(base)
            for ((key, value) in override) {
                val existing = result[key]
                result[key] = if (existing != null) {
                    when {
                        existing is JsonObject && value is JsonObject -> mergeJson(existing, value)
                        else -> value
                    }
                } else {
                    value
                }
            }
            return JsonObject(result)
        }
        return override
    }

    private fun resolveExtends(
        id: String,
        raw: JsonObject,
        useCache: Boolean,
        stack: MutableList<String>,
        checkCancelled: (() -> Boolean)?,
    ): JsonObject {
        val parentIds = parseParentIds(raw)
        val child = JsonObject(raw.filterKeys { it != "extends" })
        if (parentIds.isEmpty()) return child

        var merged: JsonObject = JsonObject(emptyMap())
        for (parentId in parentIds) {
            if (checkCancelled?.invoke() == true) throw CancellationException("Theme loading cancelled")
            if (userThemeFile(parentId) == null && !assetExists(parentId)) {
                throw IllegalArgumentException("Theme '$id' extends unknown theme '$parentId'")
            }
            val parent = loadRawThemeJson(parentId, useCache, stack, checkCancelled)
            merged = mergeJson(merged, parent) as JsonObject
        }
        return mergeJson(merged, child) as JsonObject
    }

    fun loadRawThemeJson(
        id: String,
        useCache: Boolean = true,
        stack: MutableList<String> = mutableListOf(),
        checkCancelled: (() -> Boolean)? = null,
    ): JsonObject {
        if (checkCancelled?.invoke() == true) throw CancellationException("Theme loading cancelled")
        if (id in stack) {
            throw IllegalArgumentException(
                "Theme inheritance cycle: " + (stack + id).joinToString(" -> "),
            )
        }
        if (userThemeFile(id) == null && !assetExists(id)) {
            throw IllegalArgumentException("Theme '$id' not found")
        }

        stack.add(id)
        try {
            val userFile = userThemeFile(id)
            val cache = cacheFile(id)
            if (useCache && userFile != null) {
                val latest = latestUserMtime()
                if (cache.exists() && cache.lastModified() >= latest) {
                    readCachedJson(cache)?.let { return it }
                }
            }

            val own: JsonObject = try {
                executeTheme(id, userFile)
            } catch (e: Exception) {
                if (useCache && userFile != null && cache.exists()) {
                    Timber.w(e, "Failed to execute theme '$id', using stale cache")
                    readCachedJson(cache)?.let { return it }
                }
                throw e
            }

            val resolved = resolveExtends(id, own, useCache, stack, checkCancelled)
            if (useCache && userFile != null) {
                writeCachedJson(cache, resolved)
            }
            return resolved
        } finally {
            stack.removeAt(stack.lastIndex)
        }
    }
}
