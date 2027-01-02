/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.util.appContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File

/**
 * Loads raw theme JSON from user files or bundled assets, resolves `extends`
 * inheritance by deep-merging theme trees, and manages the compact on-disk
 * cache of the merged/deduped JSON.
 */
object ThemeLoader {
    private const val CACHE_VERSION = 9
    private const val CACHE_VERSION_KEY = "_cache_version"
    private const val METADATA_EXTENDS_KEY = "_theme_extends"

    internal fun userThemeFile(id: String): File? {
        val root = DataManager.themesDir.resolve("$id.jsonnet")
        if (root.exists()) return root
        val nested = DataManager.themesDir.resolve("$id/theme.jsonnet")
        return if (nested.exists()) nested else null
    }

    private fun assetExists(id: String): Boolean = runCatching {
        appContext.assets.open("$BUILTIN_THEMES_ASSET_DIR/$id.jsonnet").close()
        true
    }.getOrDefault(false)

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("theme_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.themeBuildDir.resolve("$id.json")

    private fun ownThemeStamp(id: String): Long {
        val entry = userThemeFile(id) ?: return 0L
        val themeDir = DataManager.themesDir.resolve(id)
        return if (themeDir.isDirectory && entry.startsWith(themeDir)) {
            latestFileModifiedTime(themeDir)
        } else {
            entry.lastModified()
        }
    }

    private fun cachedParentIds(id: String): List<String> {
        val cache = cacheFile(id)
        if (!cache.exists()) return emptyList()
        val root = ThemeArtifactLoader.readCachedMetadata(cache) ?: return emptyList()
        val version = (root[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != CACHE_VERSION) return emptyList()
        val extends = root[METADATA_EXTENDS_KEY] as? JsonArray ?: return emptyList()
        return extends.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.filter { it.isNotBlank() }
    }

    private fun dependencyStamp(
        id: String,
        visiting: MutableSet<String>,
    ): Long {
        if (!visiting.add(id)) return 0L
        try {
            val entry = userThemeFile(id) ?: return -1L
            var stamp = maxOf(ownThemeStamp(id), LayoutPackageLoader.sharedLibMtime())
            for (parentId in cachedParentIds(id)) {
                if (userThemeFile(parentId) != null) {
                    stamp = maxOf(stamp, dependencyStamp(parentId, visiting))
                }
            }
            return stamp
        } finally {
            visiting.remove(id)
        }
    }

    fun sourceStamp(id: String): Long {
        if (userThemeFile(id) == null) return -1L
        return dependencyStamp(id, mutableSetOf())
    }

    fun invalidateCache(id: String) {
        ThemeArtifactLoader.invalidateCache(cacheFile(id), listOf(legacyCacheFile(id)))
    }

    fun hasUserTheme(id: String): Boolean = userThemeFile(id) != null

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
        val userFile = userThemeFile(id)
        if (userFile == null && !assetExists(id)) {
            throw IllegalArgumentException("Theme '$id' not found")
        }

        stack.add(id)
        try {
            var parentIds: List<String> = emptyList()
            val config = ThemeArtifactConfig(
                id = id,
                label = "theme",
                userEntry = userFile,
                assetEntryPath = "$BUILTIN_THEMES_ASSET_DIR/$id.jsonnet",
                cacheFile = cacheFile(id),
                legacyCacheFiles = listOf(legacyCacheFile(id)),
                cacheVersion = CACHE_VERSION,
                sourceStamp = { sourceStamp(id) },
                executeUser = { JsonnetThemeBridge.nativeEvalFile(it.absolutePath) },
                executeAsset = { bytes, name -> JsonnetThemeBridge.nativeEvalSource(bytes, name) },
                checkCancelled = checkCancelled,
                postProcess = { element ->
                    val own = element as JsonObject
                    parentIds = parseParentIds(own)
                    resolveExtends(id, own, useCache, stack, checkCancelled)
                },
                cacheMetadata = {
                    mapOf(
                        METADATA_EXTENDS_KEY to JsonArray(parentIds.map { JsonPrimitive(it) }),
                    )
                },
            )
            return ThemeArtifactLoader.loadObject(config, useCache)
        } finally {
            stack.removeAt(stack.lastIndex)
        }
    }
}
