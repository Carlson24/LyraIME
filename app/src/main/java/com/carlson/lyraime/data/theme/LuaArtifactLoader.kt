/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

internal enum class LuaArtifactRoot {
    OBJECT,
    ARRAY,
}

internal data class LuaArtifactConfig(
    val id: String,
    val label: String,
    val userEntry: File?,
    val assetEntryPath: String?,
    val cacheFile: File,
    val legacyCacheFiles: List<File>,
    val cacheVersion: Int,
    val sourceStamp: () -> Long,
    val executeUser: (File) -> String,
    val executeAsset: (ByteArray, String) -> String,
    val checkCancelled: (() -> Boolean)? = null,
    val postProcess: (JsonElement) -> JsonElement = { it },
    val cacheMetadata: () -> Map<String, JsonElement> = { emptyMap() },
)

/**
 * Shared loader/cache implementation for Lua-backed theme artifacts (themes,
 * layout packages, key lists and liquid keyboard catalogs).
 */
internal object LuaArtifactLoader {
    private const val CACHE_VERSION_KEY = "_cache_version"
    private const val CACHE_ITEMS_KEY = "items"

    private val cacheWriter =
        Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "lua-artifact-cache").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }

    private val cacheGenerations = ConcurrentHashMap<String, Long>()

    fun loadObject(
        config: LuaArtifactConfig,
        useCache: Boolean,
    ): JsonObject = load(config, LuaArtifactRoot.OBJECT, useCache) as JsonObject

    fun loadArray(
        config: LuaArtifactConfig,
        useCache: Boolean,
    ): JsonArray = load(config, LuaArtifactRoot.ARRAY, useCache) as JsonArray

    fun invalidateCache(
        cacheFile: File,
        legacyCacheFiles: List<File> = emptyList(),
    ) {
        cacheGenerations.merge(cacheFile.absolutePath, 1L) { old, _ -> old + 1L }
        cacheFile.delete()
        legacyCacheFiles.forEach { it.delete() }
    }

    internal fun readCachedMetadata(cacheFile: File): JsonObject? = runCatching {
        themeJsonFormat.parseToJsonElement(cacheFile.readText()).jsonObject
    }.getOrNull()

    private fun load(
        config: LuaArtifactConfig,
        root: LuaArtifactRoot,
        useCache: Boolean,
    ): JsonElement {
        config.checkCancelled?.invoke()?.let { throw CancellationException("${config.label} loading cancelled") }

        val userEntry = config.userEntry
        val cacheFile = config.cacheFile
        if (useCache && userEntry != null) {
            val latest = config.sourceStamp()
            if (cacheFile.exists() && cacheFile.lastModified() >= latest) {
                readCached(cacheFile, config, root)?.let { return it }
            }
        }

        val result = try {
            execute(config, root)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (useCache && userEntry != null && cacheFile.exists()) {
                readCached(cacheFile, config, root)?.let {
                    Timber.w(e, "Failed to execute ${config.label} '${config.id}', using stale cache")
                    return it
                }
            }
            throw e
        }

        if (useCache && userEntry != null) {
            writeCached(cacheFile, config, root, result)
        }
        return result
    }

    private fun execute(
        config: LuaArtifactConfig,
        root: LuaArtifactRoot,
    ): JsonElement {
        val jsonStr = if (config.userEntry != null) {
            config.executeUser(config.userEntry)
        } else {
            val assetPath = config.assetEntryPath
                ?: throw IllegalArgumentException("No source for ${config.label} '${config.id}'")
            val source = appContext.assets.open(assetPath).use { it.readBytes() }
            config.executeAsset(source, "@$assetPath")
        }
        val parsed = themeJsonFormat.parseToJsonElement(jsonStr)
        val checked = requireRoot(parsed, root, config)
        val processed = config.postProcess(checked)
        return requireRoot(processed, root, config)
    }

    private fun requireRoot(
        element: JsonElement,
        root: LuaArtifactRoot,
        config: LuaArtifactConfig,
    ): JsonElement = when (root) {
        LuaArtifactRoot.OBJECT ->
            element as? JsonObject
                ?: throw IllegalArgumentException("${config.label.replaceFirstChar(Char::uppercase)} '${config.id}' root must be a JSON object")

        LuaArtifactRoot.ARRAY ->
            element as? JsonArray
                ?: throw IllegalArgumentException("${config.label.replaceFirstChar(Char::uppercase)} '${config.id}' root must be a JSON array")
    }

    private fun readCached(
        file: File,
        config: LuaArtifactConfig,
        root: LuaArtifactRoot,
    ): JsonElement? = runCatching {
        val obj = themeJsonFormat.parseToJsonElement(file.readText()).jsonObject
        val version = (obj[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != config.cacheVersion) return@runCatching null
        when (root) {
            LuaArtifactRoot.OBJECT -> JsonObject(obj.filterKeys { !it.startsWith("_") })
            LuaArtifactRoot.ARRAY -> obj[CACHE_ITEMS_KEY] as? JsonArray ?: return@runCatching null
        }
    }.getOrNull()

    private fun writeCached(
        file: File,
        config: LuaArtifactConfig,
        root: LuaArtifactRoot,
        value: JsonElement,
    ) {
        val metadata = buildMap<String, JsonElement> {
            put(CACHE_VERSION_KEY, JsonPrimitive(config.cacheVersion))
            putAll(config.cacheMetadata())
        }
        val cacheJson = when (root) {
            LuaArtifactRoot.OBJECT -> JsonObject((value as JsonObject) + metadata)
            LuaArtifactRoot.ARRAY -> JsonObject(metadata + (CACHE_ITEMS_KEY to value))
        }
        val content = themeJsonFormat.encodeToString(JsonElement.serializer(), cacheJson)
        val generation = cacheGenerations[file.absolutePath] ?: 0L
        cacheWriter.execute {
            if ((cacheGenerations[file.absolutePath] ?: 0L) != generation) return@execute
            ignoreErrors {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, ".${file.name}.${System.nanoTime()}.tmp")
                tmp.writeText(content)
                if (!tmp.renameTo(file)) {
                    file.delete()
                    if (!tmp.renameTo(file)) {
                        tmp.delete()
                        file.writeText(content)
                    }
                }
            }
        }
    }
}

internal fun latestFileModifiedTime(file: File): Long = when {
    file.isDirectory -> file.walkTopDown().filter { it.isFile }.maxOfOrNull { it.lastModified() } ?: 0L
    file.exists() -> file.lastModified()
    else -> 0L
}
