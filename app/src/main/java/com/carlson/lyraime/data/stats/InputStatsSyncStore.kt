/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import com.carlson.lyraime.data.base.DataManager
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File

/**
 * Reads and writes standalone input statistics files inside the Rime sync directory.
 *
 * Layout: `sync/<installation id>/input_stats.json`.
 * Pulling is handled by [com.carlson.lyraime.data.backup.WebDavSync]; this store only
 * exposes the local file operations and ignores invalid snapshots.
 */
internal object InputStatsSyncStore {
    private const val MAX_FILE_SIZE = 8L * 1024 * 1024

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        prettyPrint = true
        prettyPrintIndent = "\t"
    }

    fun ownStatsFile(installationId: String): File = File(File(syncRootDir(), installationId), InputStatsSyncFile.FILE_NAME)

    fun writeStatsFile(
        file: File,
        installationId: String,
        data: InputStatsBackupData,
        exportedAt: Long = System.currentTimeMillis(),
    ): Result<Unit> = runCatching {
        val payload = InputStatsSyncFile(
            version = InputStatsSyncFile.CURRENT_VERSION,
            installationId = installationId,
            exportedAt = exportedAt,
            daily = data.daily,
            schemas = data.schemas,
            keys = data.keys,
            activeDays = data.activeDays,
        )
        val text = json.encodeToString(payload)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.delete()
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }
    }.onFailure {
        Timber.e(it, "Failed to write input statistics file: %s", file.absolutePath)
    }

    fun readStatsFile(file: File): Result<InputStatsSyncFile> = runCatching {
        require(file.isFile) { "Statistics file not found: ${file.absolutePath}" }
        require(file.length() <= MAX_FILE_SIZE) { "Statistics file too large: ${file.absolutePath}" }
        val parsed = json.decodeFromString<InputStatsSyncFile>(file.readText())
        require(parsed.version <= InputStatsSyncFile.CURRENT_VERSION) {
            "Unsupported statistics file version ${parsed.version}: ${file.absolutePath}"
        }
        parsed
    }

    /**
     * Loads the snapshots written by other devices. The local installation directory
     * is skipped because local data is authoritative in the database.
     */
    fun readExternalStats(ownInstallationId: String): List<InputStatsMerger.DeviceStats> {
        val root = syncRootDir()
        if (!root.isDirectory) return emptyList()
        return root.listFiles()
            ?.asSequence()
            ?.filter { it.isDirectory && it.name != ownInstallationId }
            ?.mapNotNull { readExternalDevice(it) }
            ?.toList()
            .orEmpty()
    }

    private fun readExternalDevice(dir: File): InputStatsMerger.DeviceStats? {
        val file = File(dir, InputStatsSyncFile.FILE_NAME)
        if (!file.isFile) return null
        val parsed = readStatsFile(file).getOrElse {
            Timber.w(it, "Skipping input statistics file: %s", file.absolutePath)
            return null
        }
        val activeDays =
            (parsed.activeDays + parsed.daily.map { it.day } + parsed.keys.map { it.day })
                .filter { it.isNotBlank() && it != InputStats.ARCHIVE_DAY }
                .distinct()
        return InputStatsMerger.DeviceStats(
            daily = parsed.daily.map { row ->
                InputStatsDailyEntity(
                    day = row.day,
                    origin = row.origin,
                    dimension = row.dimension,
                    bucket = row.bucket,
                    entryCount = row.entryCount,
                    charCount = row.charCount,
                    activeMs = row.activeMs,
                    timedChars = row.timedChars,
                    durationMs = row.durationMs,
                    keystrokeCount = row.keystrokeCount,
                    keyPressCount = row.keyPressCount,
                    keyActiveMs = row.keyActiveMs,
                    codingKeyCount = row.codingKeyCount,
                    codingCharCount = row.codingCharCount,
                    peakSpeedCharsPerMinute = row.peakSpeedCharsPerMinute,
                )
            },
            schemas = parsed.schemas.map { row ->
                InputStatsSchemaEntity(
                    schemaId = row.schemaId,
                    schemaName = row.schemaName,
                    entryCount = row.entryCount,
                    charCount = row.charCount,
                    lastUsedAt = row.lastUsedAt,
                )
            },
            keys = parsed.keys.map { row ->
                InputStatsKeyEntity(
                    day = row.day,
                    keyId = row.keyId,
                    count = row.count,
                )
            },
            activeDays = activeDays,
        )
    }

    private fun syncRootDir(): File = File(DataManager.userDataDir, "sync")
}
