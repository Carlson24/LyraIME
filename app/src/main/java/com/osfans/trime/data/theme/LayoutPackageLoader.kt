/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.theme.model.LayoutPackage
import com.osfans.trime.util.appContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File

data class LayoutPackageItem(
    val id: String,
    val name: String,
)

data class LoadedLayoutPackage(
    val id: String,
    val name: String,
    val keyboards: Map<String, String>,
)

object LayoutPackageLoader {
    private const val ASSET_DIR = "layouts"
    private val namePattern = Regex("""layout_package\s*\{[\s\S]*?name\s*=\s*"([^"]*)"""")

    private fun userPackageDir(id: String): File? = DataManager.layoutsDir.resolve(id).takeIf { it.isDirectory }

    fun userPackageFile(id: String): File? = DataManager.layoutsDir.resolve("$id/layouts.lua").takeIf { it.isFile }

    private fun hasAssetPackage(id: String): Boolean = runCatching {
        appContext.assets.open("$ASSET_DIR/$id/layouts.lua").close()
        true
    }.getOrDefault(false)

    fun hasLayoutPackage(id: String): Boolean = userPackageFile(id) != null || hasAssetPackage(id)

    fun sourceStamp(id: String): Long {
        userPackageDir(id)?.let { dir ->
            if (dir.isDirectory) {
                return dir.walkTopDown()
                    .filter { it.isFile }
                    .maxOfOrNull { it.lastModified() } ?: 0L
            }
        }
        return if (hasAssetPackage(id)) -1L else 0L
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

    private fun loadRawJson(id: String): JsonObject {
        val userFile = userPackageFile(id)
        val jsonStr = if (userFile != null) {
            LuaThemeBridge.nativeLoadLayoutPackage(userFile.absolutePath)
        } else {
            val assetPath = "$ASSET_DIR/$id/layouts.lua"
            val source = appContext.assets.open(assetPath).use { it.readBytes() }
            LuaThemeBridge.nativeLoadLayoutPackageFromBytes(source, "@$assetPath")
        }
        val element = themeJsonFormat.parseToJsonElement(jsonStr)
        return element as? JsonObject
            ?: throw IllegalArgumentException("Layout package '$id' root must be a JSON object")
    }

    fun loadPackage(id: String): LoadedLayoutPackage {
        if (!hasLayoutPackage(id)) {
            throw IllegalArgumentException("Layout package '$id' not found")
        }
        val resolved = ThemeActionResolver.resolve(loadRawJson(id))
        val pkg = themeJsonFormat.decodeFromJsonElement<LayoutPackage>(resolved)
        val keyboardsObj = resolved["keyboards"] as? JsonObject ?: JsonObject(emptyMap())
        val keyboards = keyboardsObj.toSortedMap().mapValues { (_, element) ->
            themeJsonFormat.encodeToString(JsonElement.serializer(), element)
        }
        return LoadedLayoutPackage(
            id = id,
            name = pkg.name.ifBlank { id },
            keyboards = keyboards,
        )
    }
}
