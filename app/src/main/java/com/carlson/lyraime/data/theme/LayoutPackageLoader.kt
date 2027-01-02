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
    private const val CACHE_VERSION = 4
    private const val CACHE_VERSION_KEY = "_cache_version"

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
            return maxOf(latestFileModifiedTime(dir), sharedLibMtime())
        }
        return if (hasAssetPackage(id)) -1L else 0L
    }

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("layout_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/$id.json")

    fun invalidateCache(id: String) {
        LuaArtifactLoader.invalidateCache(cacheFile(id), listOf(legacyCacheFile(id)))
        KeyListLoader.invalidateCache(id)
        LiquidKeyboardLoader.invalidateCache(id)
    }

    private fun cachedName(id: String): String? {
        val file = cacheFile(id)
        if (!file.exists() || file.lastModified() < sourceStamp(id)) return null
        val root = LuaArtifactLoader.readCachedMetadata(file) ?: return null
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
            ?.filter { it.isDirectory && File(it, "layouts.lua").isFile }
            ?.forEach { ids.add(it.name) }
        val assetIds = runCatching { appContext.assets.list(ASSET_DIR) }.getOrNull()
        assetIds?.filter { hasAssetPackage(it) }?.forEach { ids.add(it) }
        return ids
            .map { LayoutPackageItem(it, displayName(it)) }
            .sortedWith(compareBy({ it.id != DEFAULT_LAYOUT_PACKAGE_ID }, { it.name.lowercase() }))
    }

    private fun loadRawJson(id: String, useCache: Boolean): JsonObject {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val config = LuaArtifactConfig(
            id = id,
            label = "layout package",
            userEntry = userPackageFile(id),
            assetEntryPath = "$ASSET_DIR/$id/layouts.lua",
            cacheFile = cacheFile(id),
            legacyCacheFiles = listOf(legacyCacheFile(id)),
            cacheVersion = CACHE_VERSION,
            sourceStamp = { sourceStamp(id) },
            executeUser = { LuaThemeBridge.nativeLoadLayoutPackage(it.absolutePath) },
            executeAsset = { bytes, name -> LuaThemeBridge.nativeLoadLayoutPackageFromBytes(bytes, name) },
        )
        return LuaArtifactLoader.loadObject(config, useCache)
    }

    fun loadPackage(id: String, useCache: Boolean = true): LoadedLayoutPackage {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val resolved = ThemeActionResolver.resolve(loadRawJson(id, useCache))
        val pkg = themeJsonFormat.decodeFromJsonElement<LayoutPackage>(resolved)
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
