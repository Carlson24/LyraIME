/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.bench

import com.carlson.lyraime.data.base.DataManager
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stores benchmark reports as JSON files under `logs/bench`.
 */
class BenchStore {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val illegalNameChars = Regex("[^A-Za-z0-9._-]")

    val reportsDir: File = File(DataManager.logsDir, DIR_NAME).also { it.mkdirs() }

    fun list(): List<BenchHistoryItem> {
        val files = reportsDir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?: return emptyList()
        return files
            .sortedByDescending { it.lastModified() }
            .take(MAX_RECORDS)
            .mapNotNull { parse(it) }
    }

    fun save(schema: String, rawJson: String): BenchHistoryItem? {
        val now = System.currentTimeMillis()
        val safeSchema = schema.replace(illegalNameChars, "_").take(48).ifBlank { "schema" }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date(now))
        val file = File(reportsDir, "bench-$safeSchema-$stamp.json")
        return try {
            file.writeText(rawJson, Charsets.UTF_8)
            prune()
            parse(file)
        } catch (_: Exception) {
            null
        }
    }

    fun delete(item: BenchHistoryItem) {
        try {
            if (item.file.exists()) item.file.delete()
        } catch (_: Exception) {
            // Best effort cleanup; the record list is refreshed afterwards.
        }
    }

    fun clear() {
        try {
            reportsDir.listFiles()?.forEach { if (it.isFile) it.delete() }
        } catch (_: Exception) {
            // Best effort cleanup; the record list is refreshed afterwards.
        }
    }

    private fun prune() {
        val files = reportsDir.listFiles { file -> file.isFile && file.name.endsWith(".json") }
            ?: return
        files.sortedByDescending { it.lastModified() }.drop(MAX_RECORDS).forEach {
            it.delete()
        }
    }

    private fun parse(file: File): BenchHistoryItem? = runCatching {
        val raw = file.readText(Charsets.UTF_8)
        val result = json.decodeFromString<BenchResult>(raw)
        BenchHistoryItem(file = file, createdAt = file.lastModified(), rawJson = raw, result = result)
    }.getOrNull()

    companion object {
        private const val DIR_NAME = "bench"
        private const val MAX_RECORDS = 50
    }
}
