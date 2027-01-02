/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

import android.content.Context
import com.carlson.lyraime.data.base.DataManager
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Stores run reports under `logs/dicts` and keeps the matching record list in preferences.
 *
 * Removing a record never deletes its report file; files older than [RETENTION_DAYS] days are
 * deleted automatically together with their records.
 */
class DictReportStore(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val illegalNameChars = Regex("[\\\\/:*?\"<>|]")

    val reportsDir: File = File(DataManager.logsDir, DIR_NAME).also { it.mkdirs() }

    fun list(): List<DictReportRecord> = decodeRecords().sortedByDescending { it.createdAt }

    fun add(record: DictReportRecord): List<DictReportRecord> {
        val records = list().filterNot { it.id == record.id } + record
        saveRecords(records)
        return records.sortedByDescending { it.createdAt }
    }

    /**
     * Removes only the record; the report file is left on disk for [pruneExpired].
     */
    fun remove(id: String): List<DictReportRecord> {
        val records = list().filterNot { it.id == id }
        saveRecords(records)
        return records
    }

    fun pruneExpired(now: Long = System.currentTimeMillis()): List<DictReportRecord> {
        val cutoff = now - TimeUnit.DAYS.toMillis(RETENTION_DAYS)
        val kept = list().filter { record ->
            val file = fileOf(record)
            val alive = file.isFile && file.lastModified() >= cutoff
            if (!alive && file.exists()) file.delete()
            alive
        }
        reportsDir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) file.delete()
        }
        saveRecords(kept)
        return kept.sortedByDescending { it.createdAt }
    }

    fun saveReport(
        baseName: String,
        text: String,
        createdAt: Long,
    ): String? {
        val name = nextReportFileName(baseName, createdAt)
        return try {
            File(reportsDir, name).writeText(text, Charsets.UTF_8)
            name
        } catch (_: Exception) {
            null
        }
    }

    fun read(record: DictReportRecord): String? = try {
        fileOf(record).takeIf { it.isFile }?.readText(Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    fun fileOf(record: DictReportRecord): File = File(reportsDir, record.reportFile)

    fun exportSuggestedName(record: DictReportRecord): String {
        val base = record.fileName.substringBeforeLast('.', record.fileName)
        return "$base-report.txt"
    }

    private fun nextReportFileName(
        baseName: String,
        createdAt: Long,
    ): String {
        val base = baseName
            .substringBeforeLast('.', baseName)
            .replace(illegalNameChars, "_")
            .trim()
            .ifBlank { FALLBACK_NAME }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(createdAt))
        var candidate = "$base-$stamp.txt"
        var index = 1
        while (File(reportsDir, candidate).exists()) {
            candidate = "$base-$stamp-$index.txt"
            index++
        }
        return candidate
    }

    private fun decodeRecords(): List<DictReportRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<DictReportRecord>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveRecords(records: List<DictReportRecord>) {
        prefs.edit()
            .putString(KEY_RECORDS, json.encodeToString(records))
            .apply()
    }

    companion object {
        const val RETENTION_DAYS = 3L

        private const val PREF_NAME = "dict_tool_reports"
        private const val KEY_RECORDS = "records_json"
        private const val DIR_NAME = "dicts"
        private const val FALLBACK_NAME = "dict"
    }
}
