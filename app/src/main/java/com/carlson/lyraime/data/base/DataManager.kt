/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.base

import android.content.res.AssetManager
import android.os.Build
import com.carlson.lyraime.data.packaging.BUILTIN_PACKAGE_ID
import com.carlson.lyraime.data.packaging.BUILTIN_SCHEMA_ID
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.util.FileUtils
import com.carlson.lyraime.util.ResourceUtils
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

object DataManager {

    private const val DEFAULT_CUSTOM_FILE_NAME = "default.custom.yaml"

    private const val DATA_CHECKSUMS_NAME = "checksums.json"

    private const val SCHEMA_LIST_CUSTOM_PATCH = """
      patch:
        schema_list: []
    """

    private val lock = ReentrantLock()

    private val json by lazy { Json }

    private fun deserializeDataChecksums(raw: String): DataChecksums = json.decodeFromString<DataChecksums>(raw)

    private fun buildSchemaListPatch(schemaIds: List<String>): String = buildString {
        appendLine("patch:")
        appendLine("  schema_list:")
        schemaIds.forEach { appendLine("    - schema: $it") }
    }

    // If Android version supports direct boot, we put the hierarchy in device encrypted storage
    // instead of credential encrypted storage so that data can be accessed before user unlock
    private val dataDir: File =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Timber.d("Using device protected storage")
            appContext.createDeviceProtectedStorageContext().dataDir
        } else {
            File(appContext.applicationInfo.dataDir)
        }

    private fun AssetManager.dataChecksums(): DataChecksums = open(DATA_CHECKSUMS_NAME)
        .bufferedReader()
        .use { it.readText() }
        .let { deserializeDataChecksums(it) }

    private val prefs by lazy { AppPrefs.defaultInstance() }

    internal val externalFilesDir: File
        get() = appContext.getExternalFilesDir(null) ?: appContext.filesDir

    val defaultDataDir: File
        get() = File(externalFilesDir, "user")

    val themesDir = File(externalFilesDir, "themes").also { it.mkdirs() }

    /** Cache files for themes and layout packages under `<externalFilesDir>/themes/build`. */
    val themeBuildDir = File(themesDir, "build").also { it.mkdirs() }

    /** Keyboard layout packages and shared Jsonnet modules under `<externalFilesDir>/themes/layouts`. */
    val layoutsDir = File(themesDir, "layouts")

    init {
        migrateLegacyLayoutsDir()
        cleanupLegacyLayoutBuildDir()
        layoutsDir.mkdirs()
    }

    private fun cleanupLegacyLayoutBuildDir() {
        val legacy = File(layoutsDir, "build")
        if (!legacy.exists()) return
        runCatching {
            legacy.deleteRecursively()
            Timber.i("Removed legacy layout build directory %s", legacy.absolutePath)
        }.onFailure { Timber.w(it, "Failed to remove legacy layout build directory") }
    }

    private fun migrateLegacyLayoutsDir() {
        val legacy = File(externalFilesDir, "layouts")
        if (legacy.canonicalPath == layoutsDir.canonicalPath || !legacy.exists()) return
        runCatching {
            mergeDirectory(legacy, layoutsDir)
            legacy.deleteRecursively()
            Timber.i("Migrated legacy layouts directory into %s", layoutsDir.absolutePath)
        }.onFailure { Timber.w(it, "Failed to migrate legacy layouts directory") }
    }

    private fun mergeDirectory(source: File, target: File) {
        if (!source.isDirectory) return
        if (!target.exists()) {
            if (!source.renameTo(target)) {
                source.copyRecursively(target, overwrite = false)
                source.deleteRecursively()
            }
            return
        }
        target.mkdirs()
        source.listFiles()?.forEach { child ->
            val dest = File(target, child.name)
            when {
                !dest.exists() -> {
                    if (!child.renameTo(dest)) {
                        child.copyRecursively(dest, overwrite = false)
                        child.deleteRecursively()
                    }
                }

                child.isDirectory && dest.isDirectory -> mergeDirectory(child, dest)

                child.isFile && dest.isFile -> {
                    dest.delete()
                    if (!child.renameTo(dest)) {
                        child.copyTo(dest, overwrite = true)
                        child.delete()
                    }
                }
            }
        }
        source.delete()
    }

    /**
     * Shared custom font directory, fixed at `<externalFilesDir>/fonts`.
     *
     * Both the keyboard theme and the text editor resolve font files here.
     */
    val fontsDir = File(externalFilesDir, "fonts").also { it.mkdirs() }

    /**
     * Crash/deploy log directory, fixed at `<externalFilesDir>/logs`.
     */
    val logsDir = File(externalFilesDir, "logs").also { it.mkdirs() }

    /**
     * Rime shared data directory, fixed at `<externalFilesDir>/shared`.
     *
     * It must not follow [userDataBaseDir], otherwise librime's shared data
     * would move together with a custom user data directory.
     */
    val sharedDataDir: File
        get() = File(externalFilesDir, "shared").also { it.mkdirs() }

    val userDataBaseDir: File
        get() {
            val configured = File(prefs.profile.userDataDir.getValue())
            val resolved = if (configured.isUsableUserDataDir()) configured else defaultDataDir
            if (configured.path != resolved.path) {
                prefs.profile.userDataDir.setValue(resolved.path)
            }
            return resolved.also { it.mkdirs() }
        }

    private fun File.isUsableUserDataDir(): Boolean = runCatching {
        val path = canonicalPath
        val roots = listOf(externalFilesDir, appContext.filesDir).map { it.canonicalPath }
        val reserved = listOf(themesDir, layoutsDir, sharedDataDir, fontsDir, logsDir).map { it.canonicalPath }
        if (roots.any { path == it }) return false
        if (reserved.any { path == it || path.startsWith("$it${File.separator}") }) return false
        roots.any { path.startsWith("$it${File.separator}") }
    }.getOrDefault(false)

    val userDataDir: File
        get() {
            val pkgId = SchemaPackageManager.activePackageId
            if (pkgId.isEmpty()) return sharedDataDir
            return File(userDataBaseDir, pkgId).also { it.mkdirs() }
        }

    val prebuiltDataDir get() = File(sharedDataDir, "build")
    val stagingDir get() = File(userDataDir, "build")

    fun sync() = lock.withLock {
        Timber.d("DataManager.sync() called")
        SchemaPackageManager.ensureActivePackage()

        val oldChecksumsFile = File(dataDir, DATA_CHECKSUMS_NAME)
        val oldChecksums =
            oldChecksumsFile
                .runCatching { deserializeDataChecksums(bufferedReader().use { it.readText() }) }
                .getOrElse { DataChecksums("", emptyMap()) }

        val newChecksums = appContext.assets.dataChecksums()

        val diffs = DataDiff.diff(oldChecksums, newChecksums).sortedByDescending { it.ordinal }
        Timber.d("DataManager.sync: ${diffs.size} diffs to apply")
        diffs.forEach {
            Timber.d("DataManager.sync diff: $it")
            when (it) {
                is DataDiff.CreateFile,
                is DataDiff.UpdateFile,
                -> {
                    val destPath = externalFilesDir.resolve(it.path).absolutePath
                    ResourceUtils.copyFile(it.path, destPath)
                }

                is DataDiff.DeleteDir,
                is DataDiff.DeleteFile,
                -> FileUtils.delete(externalFilesDir.resolve(it.path)).getOrThrow()
            }
        }

        ResourceUtils.copyFile(DATA_CHECKSUMS_NAME, dataDir.resolve(DATA_CHECKSUMS_NAME).absolutePath)

        Timber.d("DataManager.sync: sharedDataDir=$sharedDataDir")
        sharedDataDir.listFiles()?.forEach { f ->
            Timber.d("DataManager.sync: sharedDataDir file: ${f.name} (dir=${f.isDirectory})")
        }

        SchemaPackageManager.discoverPackages().forEach { pkg ->
            val userPkgDir = File(userDataBaseDir, pkg.id)
            val custom = userPkgDir.resolve(DEFAULT_CUSTOM_FILE_NAME)
            if (pkg.id == BUILTIN_PACKAGE_ID) {
                if (!custom.exists()) {
                    userPkgDir.mkdirs()
                    val schemaIds = pkg.schemas.map { it.id }
                    val enabledIds = if (BUILTIN_SCHEMA_ID in schemaIds) {
                        listOf(BUILTIN_SCHEMA_ID)
                    } else {
                        schemaIds
                    }
                    custom.writeText(
                        if (enabledIds.isEmpty()) {
                            SCHEMA_LIST_CUSTOM_PATCH.trimIndent()
                        } else {
                            buildSchemaListPatch(enabledIds)
                        },
                    )
                }
            } else if (!custom.exists()) {
                userPkgDir.mkdirs()
                if (custom.createNewFile()) {
                    custom.writeText(SCHEMA_LIST_CUSTOM_PATCH.trimIndent())
                }
            }
        }

        Timber.d("Synced!")
    }
}
