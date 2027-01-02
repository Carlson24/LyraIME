/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.link

import java.io.File

internal class QnnRuntimeStore(
    private val variant: String,
    private val rootDir: File,
    private val workDir: File,
    private val moveFile: (File, File) -> Boolean = { source, target -> moveQnnFile(source, target) },
) {
    data class Libs(
        val stub: File,
        val skel: File,
        val htp: File,
        val system: File,
        val prepare: File,
    ) {
        fun allFiles(): List<File> = listOf(stub, skel, htp, system, prepare)
    }

    companion object {
        private const val BACKUP_DIR_NAME = "backup"
        private val LEGACY_DIR_NAME = Regex("^(v\\d+|\\.tmp-v\\d+|\\.backup-v\\d+)$")
    }

    private val version = variant.removePrefix("v")
    private val expectedNames =
        listOf(
            "libQnnHtpV${version}Stub.so",
            "libQnnHtpV${version}Skel.so",
            "libQnnHtp.so",
            "libQnnSystem.so",
            "libQnnHtpPrepare.so",
        )

    fun libsInDir(dir: File): Libs? {
        val libs =
            Libs(
                stub = File(dir, expectedNames[0]),
                skel = File(dir, expectedNames[1]),
                htp = File(dir, expectedNames[2]),
                system = File(dir, expectedNames[3]),
                prepare = File(dir, expectedNames[4]),
            )
        return libs.takeIf { all -> all.allFiles().all { it.isFile } }
    }

    /**
     * Returns directly installed libraries, migrating a legacy `qnn/<variant>` installation when
     * no complete flat installation exists.
     */
    fun getInstalledLibs(): Libs? {
        val direct = libsInDir(rootDir)
        if (direct != null) {
            cleanupLegacyArtifacts()
            return direct
        }
        val legacyDir = File(rootDir, variant)
        if (libsInDir(legacyDir) == null) return null
        return try {
            installFrom(legacyDir)
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Replaces the flat QNN runtime with the files in [stagingDir]. Existing libraries are restored
     * if the installation fails partway through.
     */
    fun installFrom(stagingDir: File): Libs {
        val staged = libsInDir(stagingDir) ?: error("Staged QNN runtime for $variant is incomplete")
        requireQnnFilesReadOnly(staged.allFiles())
        if (!rootDir.exists() && !rootDir.mkdirs()) {
            error("Failed to create QNN runtime directory ${rootDir.absolutePath}")
        }
        check(rootDir.isDirectory) { "QNN runtime path is not a directory: ${rootDir.absolutePath}" }

        val backupDir = File(workDir, BACKUP_DIR_NAME)
        backupDir.deleteRecursively()
        if (!backupDir.mkdirs()) {
            error("Failed to create QNN backup directory ${backupDir.absolutePath}")
        }

        val backedUpTargets = mutableListOf<File>()
        val installedFiles = mutableListOf<Pair<File, File>>()
        try {
            for (name in expectedNames) {
                val target = File(rootDir, name)
                if (!target.exists()) continue
                val backup = File(backupDir, name)
                if (!moveFile(target, backup)) {
                    error("Failed to back up existing QNN runtime file $name")
                }
                backedUpTargets += target
            }

            for (source in staged.allFiles()) {
                val target = File(rootDir, source.name)
                if (!moveFile(source, target)) {
                    error("Failed to install QNN runtime file ${source.name}")
                }
                installedFiles += source to target
            }

            val installed = libsInDir(rootDir) ?: error("Installed QNN runtime for $variant is incomplete")
            requireQnnFilesReadOnly(installed.allFiles())
            cleanupLegacyArtifacts()
            backupDir.deleteRecursively()
            return installed
        } catch (e: Throwable) {
            for ((source, target) in installedFiles.asReversed()) {
                if (!target.exists()) continue
                if (source.exists() || !moveFile(target, source)) {
                    target.delete()
                }
            }
            for (target in backedUpTargets.asReversed()) {
                val backup = File(backupDir, target.name)
                if (backup.exists() && !target.exists() && !moveFile(backup, target)) {
                    // Keep the backup for manual recovery if restoring it also fails.
                }
            }
            if (backupDir.listFiles()?.isEmpty() == true) {
                backupDir.delete()
            }
            throw e
        }
    }

    private fun cleanupLegacyArtifacts() {
        val entries = rootDir.listFiles() ?: return
        val expected = expectedNames.toSet()
        for (entry in entries) {
            when {
                entry.isDirectory && LEGACY_DIR_NAME.matches(entry.name) -> {
                    entry.deleteRecursively()
                }

                entry.isFile && entry.name.startsWith("libQnn") && entry.name.endsWith(".so") && entry.name !in expected -> {
                    entry.delete()
                }
            }
        }
    }
}

/**
 * Android 17 rejects System.load() of writable files for apps targeting API 37+.
 * Runtime libraries are immutable once installed, so clear all write bits and
 * verify the check that the platform loader performs.
 */
internal fun requireQnnFilesReadOnly(files: Collection<File>) {
    for (file in files) {
        if (file.canWrite()) {
            file.setReadOnly()
        }
        check(!file.canWrite()) {
            "QNN runtime library is still writable: ${file.absolutePath}"
        }
    }
}

internal fun moveQnnFile(
    source: File,
    target: File,
): Boolean {
    if (!source.exists() || target.exists()) return false
    if (source.renameTo(target)) return true
    return try {
        source.copyTo(target, overwrite = false)
        if (!source.canWrite()) {
            target.setReadOnly()
        }
        source.delete()
        true
    } catch (_: Throwable) {
        target.delete()
        false
    }
}
