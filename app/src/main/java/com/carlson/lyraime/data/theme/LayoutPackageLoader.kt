/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.LayoutPackage
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import timber.log.Timber
import java.io.File

data class LayoutPackageItem(
    val id: String,
    val name: String,
)

data class LoadedLayoutPackage(
    val id: String,
    val name: String,
    val keyboards: Map<String, TextKeyboard>,
    /** 布局 id -> 非空 dynamic_original；用于过滤内部动态布局。 */
    val dynamicOriginals: Map<String, String> = emptyMap(),
)

data class LayoutPackageBundle(
    val layoutPackage: LoadedLayoutPackage,
    val keyList: KeyList = KeyList(),
    val liquidKeyboards: List<LiquidKeyboard.Keyboard> = emptyList(),
    val auxErrors: Map<String, Throwable> = emptyMap(),
)

internal fun latestSharedLibMtime(dirs: List<File>): Long = dirs
    .asSequence()
    .filter { it.isDirectory }
    .flatMap { it.walkTopDown().asSequence() }
    .filter { it.isFile }
    .maxOfOrNull { it.lastModified() } ?: 0L

object LayoutPackageLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 5
    private const val CACHE_VERSION_KEY = "_cache_version"

    private fun userPackageDir(id: String): File? = DataManager.layoutsDir.resolve(id).takeIf { it.isDirectory }

    fun userPackageFile(id: String): File? = DataManager.layoutsDir.resolve("$id/layouts.jsonnet").takeIf { it.isFile }

    private fun hasAssetPackage(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/layouts.jsonnet").close()
        true
    }.getOrDefault(false)

    fun hasLayoutPackage(id: String): Boolean = userPackageFile(id) != null || hasAssetPackage(id)

    /** Latest modification time of shared Jsonnet modules under `<themes>/lib` and `<themes>/layouts/lib`. */
    fun sharedLibMtime(): Long = latestSharedLibMtime(
        listOf(
            DataManager.themesDir.resolve("lib"),
            DataManager.layoutsDir.resolve("lib"),
        ),
    )

    fun sourceStamp(id: String): Long {
        userPackageDir(id)?.let { dir ->
            return maxOf(latestFileModifiedTime(dir), sharedLibMtime())
        }
        return if (hasAssetPackage(id)) -1L else 0L
    }

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("layout_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/$id.json")

    fun invalidateCache(id: String) {
        ThemeArtifactLoader.invalidateCache(cacheFile(id), listOf(legacyCacheFile(id)))
        KeyListLoader.invalidateCache(id)
        LiquidKeyboardLoader.invalidateCache(id)
    }

    private fun cachedName(id: String): String? {
        val file = cacheFile(id)
        if (!file.exists() || file.lastModified() < sourceStamp(id)) return null
        val root = ThemeArtifactLoader.readCachedMetadata(file) ?: return null
        val version = (root[CACHE_VERSION_KEY] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
        if (version != CACHE_VERSION) return null
        return (root["name"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }

    fun displayName(id: String): String {
        cachedName(id)?.let { return it }
        if (!hasLayoutPackage(id)) return id
        return runCatching { loadPackage(id, useCache = true).name }.getOrElse {
            Timber.w(it, "Failed to read layout package display name for '$id'")
            id
        }
    }

    fun listLayoutPackages(): List<LayoutPackageItem> {
        val ids = linkedSetOf<String>()
        DataManager.layoutsDir.listFiles()
            ?.filter { it.isDirectory && File(it, "layouts.jsonnet").isFile }
            ?.forEach { ids.add(it.name) }
        val assetIds = runCatching { appContext.assets.list(ASSET_DIR) }.getOrNull()
        assetIds?.filter { hasAssetPackage(it) }?.forEach { ids.add(it) }
        return ids
            .map { LayoutPackageItem(it, displayName(it)) }
            .sortedWith(compareBy({ it.id != DEFAULT_LAYOUT_PACKAGE_ID }, { it.name.lowercase() }))
    }

    /** 展开布局包中基于 `extends` 的键盘定义；`templates` 只参与解析，不进入最终布局列表。 */
    internal fun expandLayoutInheritance(raw: JsonObject): JsonObject {
        val templates = raw["templates"] as? JsonObject ?: JsonObject(emptyMap())
        val keyboards = raw["keyboards"] as? JsonObject
            ?: throw IllegalArgumentException("LayoutPackage.keyboards must be an object")
        val definitions = LinkedHashMap<String, JsonElement>()
        templates.forEach { (key, value) -> definitions[key] = value }
        keyboards.forEach { (key, value) -> definitions[key] = value }

        val resolved = mutableMapOf<String, JsonElement>()
        val resolving = mutableSetOf<String>()

        fun resolve(id: String): JsonElement {
            resolved[id]?.let { return it }
            if (!resolving.add(id)) {
                throw IllegalArgumentException("Layout keyboard inheritance cycle at '$id'")
            }
            try {
                val definition = definitions[id] as? JsonObject
                    ?: throw IllegalArgumentException("Layout keyboard '$id' not found")
                val extendsElement = definition["extends"]
                val parents = when (extendsElement) {
                    null, is JsonNull -> emptyList()

                    is JsonPrimitive -> {
                        if (!extendsElement.isString) {
                            throw IllegalArgumentException("$id.extends must be a string or array of strings")
                        }
                        val parent = extendsElement.content
                        if (parent.isBlank()) {
                            throw IllegalArgumentException("$id.extends must not be empty")
                        }
                        listOf(parent)
                    }

                    is JsonArray -> extendsElement.mapIndexed { index, item ->
                        val parent = (item as? JsonPrimitive)?.takeIf { it.isString }?.content
                            ?: throw IllegalArgumentException("$id.extends[$index] must be a string")
                        if (parent.isBlank()) {
                            throw IllegalArgumentException("$id.extends[$index] must not be empty")
                        }
                        parent
                    }

                    else -> throw IllegalArgumentException("$id.extends must be a string or array of strings")
                }
                var merged: JsonObject = JsonObject(emptyMap())
                for (parent in parents) {
                    val parentObject = resolve(parent) as? JsonObject
                        ?: throw IllegalArgumentException("Layout keyboard '$parent' must be an object")
                    merged = mergeLayoutJson(merged, parentObject) as JsonObject
                }
                val own = JsonObject(definition.filterKeys { it != "extends" && it != "__template" })
                val result = mergeLayoutJson(merged, own) as JsonObject
                resolved[id] = result
                return result
            } finally {
                resolving.remove(id)
            }
        }

        val expandedKeyboards = JsonObject(keyboards.mapValues { (id, _) -> resolve(id) })
        val rootFields = raw.filterKeys { it != "templates" && it != "keyboards" }
        return JsonObject(rootFields + ("keyboards" to expandedKeyboards))
    }

    private fun mergeLayoutJson(base: JsonElement, override: JsonElement): JsonElement = when {
        override is JsonNull -> base

        override is JsonObject && base is JsonObject -> {
            val result = LinkedHashMap<String, JsonElement>(base)
            for ((key, value) in override) {
                val existing = result[key]
                result[key] = if (existing != null) mergeLayoutJson(existing, value) else value
            }
            JsonObject(result)
        }

        override is JsonArray && base is JsonArray -> {
            val size = maxOf(base.size, override.size)
            val items = ArrayList<JsonElement>(size)
            for (index in 0 until size) {
                val baseItem = base.getOrNull(index)
                val overrideItem = override.getOrNull(index)
                when {
                    overrideItem == null || overrideItem is JsonNull -> items.add(baseItem ?: JsonNull)
                    baseItem == null || baseItem is JsonNull -> items.add(overrideItem)
                    else -> items.add(mergeLayoutJson(baseItem, overrideItem))
                }
            }
            while (items.isNotEmpty() && items.last() is JsonNull) items.removeAt(items.lastIndex)
            JsonArray(items)
        }

        else -> override
    }

    private fun loadRawJson(id: String, useCache: Boolean): JsonObject {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val config = ThemeArtifactConfig(
            id = id,
            label = "layout package",
            userEntry = userPackageFile(id),
            assetEntryPath = "$ASSET_DIR/$id/layouts.jsonnet",
            cacheFile = cacheFile(id),
            legacyCacheFiles = listOf(legacyCacheFile(id)),
            cacheVersion = CACHE_VERSION,
            sourceStamp = { sourceStamp(id) },
            executeUser = { JsonnetThemeBridge.nativeEvalFile(it.absolutePath) },
            executeAsset = { bytes, name -> JsonnetThemeBridge.nativeEvalSource(bytes, name) },
        )
        return ThemeArtifactLoader.loadObject(config, useCache)
    }

    /** Loads the expanded layout package as an editable model, preserving package metadata. */
    fun loadEditablePackage(id: String): LayoutPackage {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val expanded = expandLayoutInheritance(loadRawJson(id, useCache = false))
        ThemeSchemaValidator.validateLayoutPackage(expanded)
        return themeJsonFormat.decodeFromJsonElement<LayoutPackage>(expanded)
    }

    fun loadPackage(id: String, useCache: Boolean = true): LoadedLayoutPackage {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val expanded = expandLayoutInheritance(loadRawJson(id, useCache))
        ThemeSchemaValidator.validateLayoutPackage(expanded)
        val pkg = themeJsonFormat.decodeFromJsonElement<LayoutPackage>(expanded)
        val keyboards = pkg.keyboards.toSortedMap()
        val dynamicOriginals = keyboards.mapNotNull { (keyboardId, keyboard) ->
            val original = keyboard.dynamicOriginal.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            keyboardId to original
        }.toMap()
        return LoadedLayoutPackage(
            id = id,
            name = pkg.name.ifBlank { id },
            keyboards = keyboards,
            dynamicOriginals = dynamicOriginals,
        )
    }

    fun loadBundle(id: String, useCache: Boolean = true): LayoutPackageBundle {
        val pkg = loadPackage(id, useCache)
        val auxErrors = linkedMapOf<String, Throwable>()
        val keyList = if (KeyListLoader.hasKeyList(id)) {
            runCatching { KeyListLoader.loadKeyList(id, useCache) }
                .onFailure {
                    Timber.e(it, "Failed to load key list for layout package '$id'")
                    auxErrors["key_list"] = it
                }
                .getOrDefault(KeyList())
        } else {
            KeyList()
        }
        val liquidKeyboards = if (LiquidKeyboardLoader.hasLiquidKeyboards(id)) {
            runCatching { LiquidKeyboardLoader.loadLiquidKeyboards(id, useCache) }
                .onFailure {
                    Timber.e(it, "Failed to load liquid keyboards for layout package '$id'")
                    auxErrors["liquid_keyboards"] = it
                }
                .getOrDefault(emptyList())
        } else {
            emptyList()
        }
        return LayoutPackageBundle(
            layoutPackage = pkg,
            keyList = keyList,
            liquidKeyboards = liquidKeyboards,
            auxErrors = auxErrors,
        )
    }
}
