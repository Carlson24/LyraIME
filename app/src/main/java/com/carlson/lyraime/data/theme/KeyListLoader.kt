/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File

/** Loads `<themes>/layouts/<id>/key_list.lua` independently from the keyboard layout package. */
object KeyListLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 3

    private fun userFile(id: String): File? = DataManager.layoutsDir.resolve("$id/key_list.lua").takeIf { it.isFile }

    private fun hasAssetFile(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/key_list.lua").close()
        true
    }.getOrDefault(false)

    fun hasKeyList(id: String): Boolean = userFile(id) != null || hasAssetFile(id)

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("key_list_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/key_list_$id.json")

    fun invalidateCache(id: String) {
        LuaArtifactLoader.invalidateCache(cacheFile(id), listOf(legacyCacheFile(id)))
    }

    private fun loadRawJson(id: String, useCache: Boolean): JsonObject {
        if (!hasKeyList(id)) {
            throw IllegalArgumentException("Key list '$id' not found")
        }
        val config = LuaArtifactConfig(
            id = id,
            label = "key list",
            userEntry = userFile(id),
            assetEntryPath = "$ASSET_DIR/$id/key_list.lua",
            cacheFile = cacheFile(id),
            legacyCacheFiles = listOf(legacyCacheFile(id)),
            cacheVersion = CACHE_VERSION,
            sourceStamp = { LayoutPackageLoader.sourceStamp(id) },
            executeUser = { LuaThemeBridge.nativeLoadKeyList(it.absolutePath) },
            executeAsset = { bytes, name -> LuaThemeBridge.nativeLoadKeyListFromBytes(bytes, name) },
        )
        return LuaArtifactLoader.loadObject(config, useCache)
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
