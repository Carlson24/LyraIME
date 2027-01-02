/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

/**
 * Merges input statistics snapshots collected from multiple devices.
 *
 * Every device contributes a full snapshot, so merging is a pure aggregation over
 * the statistics primary keys. Re-merging the same set of snapshots always yields
 * the same result, which keeps background synchronization idempotent.
 */
object InputStatsMerger {
    data class DeviceStats(
        val daily: List<InputStatsDailyEntity>,
        val schemas: List<InputStatsSchemaEntity>,
        val keys: List<InputStatsKeyEntity> = emptyList(),
        val activeDays: List<String> = emptyList(),
    )

    data class MergedStats(
        val daily: List<InputStatsDailyEntity>,
        val schemas: List<InputStatsSchemaEntity>,
        val keys: List<InputStatsKeyEntity> = emptyList(),
        val activeDays: List<String> = emptyList(),
    )

    private data class DailyKey(
        val day: String,
        val origin: String,
        val dimension: String,
        val bucket: Int,
    )

    private data class KeyUsageKey(
        val day: String,
        val keyId: String,
    )

    private class DailyAccumulator {
        var entries = 0L
        var chars = 0L
        var activeMs = 0L
        var timedChars = 0L
        var durationMs = 0L
        var keystrokes = 0L
        var keyPresses = 0L
        var keyActiveMs = 0L
        var codingKeys = 0L
        var codingChars = 0L
        var peakSpeed = 0L

        fun toEntity(key: DailyKey) = InputStatsDailyEntity(
            day = key.day,
            origin = key.origin,
            dimension = key.dimension,
            bucket = key.bucket,
            entryCount = entries,
            charCount = chars,
            activeMs = activeMs,
            timedChars = timedChars,
            durationMs = durationMs,
            keystrokeCount = keystrokes,
            keyPressCount = keyPresses,
            keyActiveMs = keyActiveMs,
            codingKeyCount = codingKeys,
            codingCharCount = codingChars,
            peakSpeedCharsPerMinute = peakSpeed,
        )
    }

    private class SchemaAccumulator {
        var name = ""
        var entries = 0L
        var chars = 0L
        var lastUsedAt = Long.MIN_VALUE

        fun add(
            name: String,
            entries: Long,
            chars: Long,
            lastUsedAt: Long,
        ) {
            this.entries += entries
            this.chars += chars
            when {
                lastUsedAt > this.lastUsedAt -> {
                    this.lastUsedAt = lastUsedAt
                    this.name = name
                }

                lastUsedAt == this.lastUsedAt && this.name.isBlank() && name.isNotBlank() -> {
                    this.name = name
                }
            }
        }

        fun toEntity(schemaId: String) = InputStatsSchemaEntity(
            schemaId = schemaId,
            schemaName = name,
            entryCount = entries,
            charCount = chars,
            lastUsedAt = lastUsedAt,
        )
    }

    fun merge(devices: List<DeviceStats>): MergedStats {
        val daily = LinkedHashMap<DailyKey, DailyAccumulator>()
        val schemas = LinkedHashMap<String, SchemaAccumulator>()
        val keys = LinkedHashMap<KeyUsageKey, Long>()
        val activeDays = sortedSetOf<String>()

        devices.forEach { device ->
            device.activeDays.forEach { day ->
                if (day.isNotBlank() && day != InputStats.ARCHIVE_DAY) {
                    activeDays += day
                }
            }
            device.daily.forEach { row ->
                if (row.day.isNotBlank() && row.day != InputStats.ARCHIVE_DAY) {
                    activeDays += row.day
                }
                val key = DailyKey(row.day, row.origin, row.dimension, row.bucket)
                daily.getOrPut(key) { DailyAccumulator() }.apply {
                    entries += row.entryCount
                    chars += row.charCount
                    activeMs += row.activeMs
                    timedChars += row.timedChars
                    durationMs += row.durationMs
                    keystrokes += row.keystrokeCount
                    keyPresses += row.keyPressCount
                    keyActiveMs += row.keyActiveMs
                    codingKeys += row.codingKeyCount
                    codingChars += row.codingCharCount
                    peakSpeed = maxOf(peakSpeed, row.peakSpeedCharsPerMinute)
                }
            }
            device.schemas.forEach { row ->
                schemas.getOrPut(row.schemaId) { SchemaAccumulator() }.add(
                    name = row.schemaName,
                    entries = row.entryCount,
                    chars = row.charCount,
                    lastUsedAt = row.lastUsedAt,
                )
            }
            device.keys.forEach { row ->
                if (row.day.isNotBlank() && row.day != InputStats.ARCHIVE_DAY) {
                    activeDays += row.day
                }
                val key = KeyUsageKey(row.day, row.keyId)
                keys[key] = (keys[key] ?: 0L) + row.count
            }
        }

        return MergedStats(
            daily = daily.map { (key, accumulator) -> accumulator.toEntity(key) },
            schemas = schemas
                .map { (schemaId, accumulator) -> accumulator.toEntity(schemaId) }
                .sortedWith(
                    compareByDescending<InputStatsSchemaEntity> { it.charCount }
                        .thenByDescending { it.lastUsedAt },
                ),
            keys =
            keys.map { (key, count) ->
                InputStatsKeyEntity(day = key.day, keyId = key.keyId, count = count)
            },
            activeDays = activeDays.toList(),
        )
    }
}
