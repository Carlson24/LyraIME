/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File

/** Loads `<themes>/layouts/<id>/liquid_keyboards.jsonnet` independently from the keyboard layout package. */
object LiquidKeyboardLoader {
    private const val ASSET_DIR = "themes/layouts"
    private const val CACHE_VERSION = 2

    private fun userFile(id: String): File? = DataManager.layoutsDir.resolve("$id/liquid_keyboards.jsonnet").takeIf { it.isFile }

    private fun hasAssetFile(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/liquid_keyboards.jsonnet").close()
        true
    }.getOrDefault(false)

    fun hasLiquidKeyboards(id: String): Boolean = userFile(id) != null || hasAssetFile(id)

    private fun cacheFile(id: String): File = DataManager.themeBuildDir.resolve("liquid_keyboards_$id.json")

    private fun legacyCacheFile(id: String): File = DataManager.layoutsDir.resolve("build/liquid_keyboards_$id.json")

    fun invalidateCache(id: String) {
        ThemeArtifactLoader.invalidateCache(cacheFile(id), listOf(legacyCacheFile(id)))
    }

    private fun loadRawArray(id: String, useCache: Boolean): JsonArray {
        if (!hasLiquidKeyboards(id)) {
            throw IllegalArgumentException("Liquid keyboards '$id' not found")
        }
        val config = ThemeArtifactConfig(
            id = id,
            label = "liquid keyboards",
            userEntry = userFile(id),
            assetEntryPath = "$ASSET_DIR/$id/liquid_keyboards.jsonnet",
            cacheFile = cacheFile(id),
            legacyCacheFiles = listOf(legacyCacheFile(id)),
            cacheVersion = CACHE_VERSION,
            sourceStamp = { LayoutPackageLoader.sourceStamp(id) },
            executeUser = { JsonnetThemeBridge.nativeEvalFile(it.absolutePath) },
            executeAsset = { bytes, name -> JsonnetThemeBridge.nativeEvalSource(bytes, name) },
        )
        return ThemeArtifactLoader.loadArray(config, useCache)
    }

    fun loadLiquidKeyboards(
        id: String,
        useCache: Boolean = true,
    ): List<LiquidKeyboard.Keyboard> {
        if (!hasLiquidKeyboards(id)) return emptyList()
        val raw = loadRawArray(id, useCache)
        ThemeSchemaValidator.validateLiquidKeyboards(raw)
        val decoded = themeJsonFormat.decodeFromJsonElement<List<LiquidKeyboard.Keyboard>>(raw)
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
