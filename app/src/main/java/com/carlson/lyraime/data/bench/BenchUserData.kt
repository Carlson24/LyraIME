/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.bench

import android.content.Context
import com.carlson.lyraime.util.FileUtils
import java.io.File

/**
 * An isolated copy of the user data directory used by the benchmark process.
 *
 * librime's LevelDB user dictionaries hold a LOCK file while the IME process
 * uses them, and deployment mutates the user directory. Running against a
 * snapshot keeps the IME and the real user data untouched.
 */
object BenchUserData {
    private const val MARKER_NAME = ".bench-snapshot-ready"
    private const val DIR_NAME = "bench"
    private const val MAX_SCHEMA_DIR_LENGTH = 64
    private val illegalSchemaChars = Regex("[^A-Za-z0-9._-]")

    private fun sanitizeSchemaId(schemaId: String): String {
        val cleaned = schemaId.trim()
            .replace(illegalSchemaChars, "_")
            .take(MAX_SCHEMA_DIR_LENGTH)
        return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "schema" else cleaned
    }

    fun snapshotDir(context: Context, schemaId: String): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(File(base, DIR_NAME), sanitizeSchemaId(schemaId))
    }

    fun hasSnapshot(context: Context, schemaId: String): Boolean = File(snapshotDir(context, schemaId), MARKER_NAME).isFile

    fun sync(context: Context, schemaId: String, sourceDir: File): Result<Unit> = runCatching {
        val dest = snapshotDir(context, schemaId)
        FileUtils.delete(dest)
        dest.mkdirs()
        if (sourceDir.isDirectory) {
            copyDirectory(sourceDir, dest)
        }
        File(dest, MARKER_NAME).writeText(sourceDir.absolutePath, Charsets.UTF_8)
    }

    fun clear(context: Context, schemaId: String) {
        FileUtils.delete(snapshotDir(context, schemaId))
    }

    fun clearDeploymentFiles(context: Context, schemaId: String): Result<Unit> = runCatching {
        val buildDir = File(snapshotDir(context, schemaId), "build")
        if (buildDir.exists()) {
            FileUtils.delete(buildDir).getOrThrow()
        }
    }

    private fun copyDirectory(source: File, dest: File) {
        source.listFiles()?.forEach { child ->
            val name = child.name
            if (name == "LOCK" || name.endsWith(".lock")) return@forEach
            val target = File(dest, name)
            if (child.isDirectory) {
                target.mkdirs()
                copyDirectory(child, target)
            } else {
                target.parentFile?.mkdirs()
                child.inputStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }
}
