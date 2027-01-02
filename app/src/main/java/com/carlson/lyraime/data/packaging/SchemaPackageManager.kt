/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.packaging

import com.carlson.lyraime.R
import com.carlson.lyraime.core.SchemaItem
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.plum.PlumInstaller
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.LuaThemeBridge
import com.carlson.lyraime.util.FeatureSupport
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import timber.log.Timber
import java.io.File

/** Built-in schema package whose schema files live in the shared data directory. */
const val BUILTIN_PACKAGE_ID = "pinyin_simp"

/** Schema id of the built-in package. */
const val BUILTIN_SCHEMA_ID = "pinyin_simp"

data class SchemaPackage(
    val id: String,
    val name: String,
    val schemas: List<SchemaItem>,
    val path: File,
)

object SchemaPackageManager {
    private val prefs by lazy { AppPrefs.defaultInstance() }

    private val excludedDirs = setOf("themes", "textmate", "voice", "build", ".cache", "lib")

    val activePackageId: String
        get() = resolvePackageId(prefs.profile.activePackageId.getValue())

    fun resolvePackageId(id: String): String = id.ifEmpty { BUILTIN_PACKAGE_ID }

    fun setActivePackageId(id: String) {
        prefs.profile.activePackageId.setValue(id)
    }

    fun ensureActivePackage() {
        if (prefs.profile.activePackageId.getValue().isEmpty()) {
            setActivePackageId(BUILTIN_PACKAGE_ID)
        }
    }

    fun getPackageDisplayName(packageId: String): String {
        val id = resolvePackageId(packageId)
        if (id == BUILTIN_PACKAGE_ID) return appContext.getString(R.string.builtin_package)
        return PackageStateManager.getCustomName(id) ?: id
    }

    fun getSchemaDisplayName(schemaId: String, fallback: String = ""): String = if (schemaId == BUILTIN_SCHEMA_ID) {
        appContext.getString(R.string.builtin_package)
    } else {
        fallback.ifBlank { schemaId }
    }

    private fun isPackageDir(dir: File): Boolean {
        if (!dir.isDirectory) return false
        if (dir.name in excludedDirs) return false
        if (dir.name.startsWith(".")) return false
        val hasSchema = dir.listFiles()?.any { it.isFile && it.name.endsWith(".schema.yaml") } ?: false
        if (!hasSchema) {
            Timber.d("discoverPackages: ${dir.absolutePath} skipped, no .schema.yaml files")
        }
        return hasSchema
    }

    private fun buildPackage(dir: File): SchemaPackage {
        val id = dir.name
        val schemas = discoverSchemasInDir(dir)
        val name = getPackageDisplayName(id)
        return SchemaPackage(id = id, name = name, schemas = schemas, path = dir)
    }

    private fun buildBuiltinPackage(dir: File): SchemaPackage {
        val schemas = discoverSchemasInDir(dir).map {
            it.copy(name = getSchemaDisplayName(it.id, it.name))
        }
        return SchemaPackage(
            id = BUILTIN_PACKAGE_ID,
            name = getPackageDisplayName(BUILTIN_PACKAGE_ID),
            schemas = schemas,
            path = dir,
        )
    }

    fun discoverPackages(): List<SchemaPackage> {
        val result = mutableListOf<SchemaPackage>()

        val sharedDir = DataManager.sharedDataDir
        Timber.d("discoverPackages: scanning sharedDir=$sharedDir, exists=${sharedDir.exists()}")
        if (isPackageDir(sharedDir)) {
            result += buildBuiltinPackage(sharedDir)
        }

        val userDir = DataManager.userDataBaseDir
        Timber.d("discoverPackages: scanning userDir=$userDir, exists=${userDir.exists()}")
        if (userDir.exists() && userDir.isDirectory) {
            val userChildren = userDir.listFiles()?.filter { it.isDirectory }
            Timber.d("discoverPackages: userDir children: ${userChildren?.map { it.name }}")
            userChildren?.forEach { dir ->
                if (dir.name == BUILTIN_PACKAGE_ID) return@forEach
                if (isPackageDir(dir)) {
                    Timber.d("discoverPackages: found package in userDir: ${dir.name}")
                    result += buildPackage(dir)
                }
            }
        }

        val sorted = result.sortedWith(compareBy({ it.id != BUILTIN_PACKAGE_ID }, { it.name }))
        Timber.d("discoverPackages: result size=${sorted.size}, packages=${sorted.map { it.id }}")
        sorted.forEach { pkg ->
            Timber.d("discoverPackages: pkg id=${pkg.id} name=${pkg.name} schemas=${pkg.schemas.map { it.id }}")
        }
        return sorted
    }

    private fun discoverSchemasInDir(dir: File): List<SchemaItem> = dir.listFiles()
        ?.filter { it.isFile && it.name.endsWith(".schema.yaml") }
        ?.map { file ->
            val id = file.nameWithoutExtension.removeSuffix(".schema")
            val name = runCatching {
                val json = LuaThemeBridge.nativeParseYaml(file.absolutePath, "schema.name")
                com.carlson.lyraime.data.theme.Theme.json.decodeFromString<String>(json)
            }.getOrDefault(id)
            SchemaItem(id = id, name = name)
        }
        ?.sortedBy { it.name }
        ?: emptyList()

    fun getActivePackage(): SchemaPackage? = discoverPackages().find { it.id == activePackageId }

    /**
     * Chooses the schema to activate for a package: keep [preferredSchemaId] when it is still
     * available and enabled, otherwise fall back to the first enabled schema in package order.
     */
    fun resolveSchemaId(
        packageSchemaIds: Collection<String>,
        enabledIds: Collection<String>,
        preferredSchemaId: String? = null,
    ): String? {
        val packageSchemas = packageSchemaIds.toSet()
        val candidates = enabledIds.filter { it in packageSchemas }
        if (!preferredSchemaId.isNullOrEmpty() && preferredSchemaId in candidates) return preferredSchemaId
        return candidates.firstOrNull()
    }

    fun getEnabledSchemaIds(packageId: String): Set<String> {
        val customFile = File(DataManager.userDataBaseDir, "$packageId/default.custom.yaml")
        if (!customFile.exists()) {
            Timber.d("getEnabledSchemaIds: $customFile not found")
            return emptySet()
        }
        return try {
            val json = LuaThemeBridge.nativeParseYaml(customFile.absolutePath, "patch.schema_list")
            val arr = com.carlson.lyraime.data.theme.Theme.json.parseToJsonElement(json).jsonArray
            arr.mapNotNull { it.jsonObject["schema"]?.jsonPrimitive?.content }.toSet()
        } catch (e: Exception) {
            Timber.w(e, "getEnabledSchemaIds: failed to parse $customFile")
            emptySet()
        }
    }

    fun getAllEnabledSchemaIds(): Map<String, Set<String>> = discoverPackages().associate { pkg ->
        pkg.id to getEnabledSchemaIds(pkg.id)
    }

    fun getAllSchemas(): List<Pair<SchemaItem, SchemaPackage>> {
        val result = discoverPackages().flatMap { pkg ->
            pkg.schemas.map { it to pkg }
        }.sortedBy { (schema, _) -> schema.name.ifEmpty { schema.id } }
        Timber.d("getAllSchemas: size=${result.size}")
        result.forEach { (schema, pkg) ->
            Timber.d("getAllSchemas: schema=${schema.id} name=${schema.name} pkg=${pkg.id}")
        }
        return result
    }

    fun findPackageForSchema(schemaId: String): String? {
        Timber.d("findPackageForSchema: looking for schemaId=$schemaId")
        return discoverPackages().find { pkg ->
            pkg.schemas.any { it.id == schemaId }
        }?.also {
            Timber.d("findPackageForSchema: found in pkg=${it.id}")
        }?.id
    }

    fun deletePackage(packageId: String): Boolean {
        if (packageId.isEmpty() || packageId == BUILTIN_PACKAGE_ID) {
            Timber.w("Cannot delete built-in package")
            return false
        }
        if (packageId == activePackageId) {
            Timber.w("Cannot delete active package")
            return false
        }
        var deleted = false
        File(DataManager.userDataBaseDir, packageId).let {
            if (it.exists()) deleted = it.deleteRecursively() || deleted
        }
        PackageStateManager.removeState(packageId)
        if (FeatureSupport.gitAndPlum) {
            PlumInstaller.forget(appContext, packageId)
        }
        return deleted
    }

    fun installPackage(source: File): Boolean {
        if (!source.isDirectory) return false
        val id = source.name
        if (id == BUILTIN_PACKAGE_ID) {
            Timber.w("Cannot install package with reserved id '$id'")
            return false
        }
        val dest = File(DataManager.userDataBaseDir, id)
        if (dest.exists()) {
            Timber.w("Package '$id' already installed")
            return false
        }
        return source.copyRecursively(dest, overwrite = false)
    }
}
