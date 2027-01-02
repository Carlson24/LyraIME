/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import java.io.File
import java.security.MessageDigest
import java.util.Locale

internal data class PlumSyncResult(
    val installed: Int,
    val updated: Int,
    val skipped: Int,
    val conflicts: List<String>,
    val files: Map<String, String>,
)

/**
 * Copies the data files of one upstream checkout into a package directory.
 *
 * Files identical to the ones provided by the shared data directory are skipped,
 * and files that were modified after the previous installation are reported as
 * conflicts unless [overwriteConflicts] is set.
 */
internal object PlumFileSync {
    fun sync(
        sourceDir: File,
        targetDir: File,
        sharedDir: File?,
        previousFiles: Map<String, String>,
        overwriteConflicts: Boolean,
        onFile: (String) -> Unit = {},
    ): PlumSyncResult {
        val files = linkedMapOf<String, String>()
        val conflicts = mutableListOf<String>()
        var installed = 0
        var updated = 0
        var skipped = 0

        PlumFileRules.listDataFiles(sourceDir).forEach { relative ->
            onFile(relative)
            val sourceFile = File(sourceDir, relative)
            val sourceHash = runCatching { sha256(sourceFile) }.getOrNull() ?: return@forEach
            val targetFile = File(targetDir, relative)
            val previousHash = previousFiles[relative]
            val targetHash = if (targetFile.isFile) runCatching { sha256(targetFile) }.getOrNull() else null

            if (targetHash != null) {
                if (targetHash == sourceHash) {
                    files[relative] = sourceHash
                    skipped++
                    return@forEach
                }
                val userModified = previousHash?.let { targetHash != it } ?: true
                if (userModified && !overwriteConflicts) {
                    conflicts += relative
                    previousHash?.let { files.putIfAbsent(relative, it) }
                    return@forEach
                }
            } else {
                val shared = sharedDir?.let { File(it, relative) }
                if (shared != null && shared.isFile && runCatching { sha256(shared) }.getOrNull() == sourceHash) {
                    skipped++
                    return@forEach
                }
                installed++
            }
            if (targetHash != null) updated++

            copyFile(sourceFile, targetFile)
            files[relative] = sourceHash
        }

        return PlumSyncResult(
            installed = installed,
            updated = updated,
            skipped = skipped,
            conflicts = conflicts,
            files = files,
        )
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { String.format(Locale.ROOT, "%02x", it) }
    }

    private fun copyFile(
        source: File,
        target: File,
    ) {
        target.parentFile?.mkdirs()
        source.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
    }
}
