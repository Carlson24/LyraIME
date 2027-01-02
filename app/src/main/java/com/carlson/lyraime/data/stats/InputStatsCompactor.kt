/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import java.time.LocalDate

/**
 * Keeps per-day detail for today and the previous seven days, and folds older
 * daily rows into fixed archive rows so the database and sync files stay small.
 */
object InputStatsCompactor {
    const val RETAINED_PREVIOUS_DAYS = 7

    data class Result(
        val daily: List<InputStatsDailyEntity>,
        val keys: List<InputStatsKeyEntity>,
    )

    private data class DailyKey(
        val origin: String,
        val dimension: String,
        val bucket: Int,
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

        fun add(row: InputStatsDailyEntity) {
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

        fun toEntity(key: DailyKey) = InputStatsDailyEntity(
            day = InputStats.ARCHIVE_DAY,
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

    fun cutoffDay(today: LocalDate): String = today.minusDays(RETAINED_PREVIOUS_DAYS.toLong()).toString()

    fun compact(
        daily: List<InputStatsDailyEntity>,
        keys: List<InputStatsKeyEntity>,
        today: LocalDate,
    ): Result {
        val cutoff = cutoffDay(today)
        val retainedDaily = mutableListOf<InputStatsDailyEntity>()
        val archivedDaily = LinkedHashMap<DailyKey, DailyAccumulator>()
        daily.forEach { row ->
            if (row.day != InputStats.ARCHIVE_DAY && row.day >= cutoff) {
                retainedDaily += row
            } else {
                val key = DailyKey(row.origin, row.dimension, row.bucket)
                archivedDaily.getOrPut(key) { DailyAccumulator() }.add(row)
            }
        }
        val archiveEntities = archivedDaily.map { (key, accumulator) -> accumulator.toEntity(key) }
        val compactedDaily =
            (retainedDaily + archiveEntities).sortedWith(
                compareBy<InputStatsDailyEntity> { it.day }
                    .thenBy { it.origin }
                    .thenBy { it.dimension }
                    .thenBy { it.bucket },
            )

        val retainedKeys = mutableListOf<InputStatsKeyEntity>()
        val archivedKeys = mutableMapOf<String, Long>()
        keys.forEach { row ->
            if (row.day != InputStats.ARCHIVE_DAY && row.day >= cutoff) {
                retainedKeys += row
            } else {
                archivedKeys[row.keyId] = (archivedKeys[row.keyId] ?: 0L) + row.count
            }
        }
        val archiveKeyEntities =
            archivedKeys.map { (keyId, count) ->
                InputStatsKeyEntity(day = InputStats.ARCHIVE_DAY, keyId = keyId, count = count)
            }
        val compactedKeys =
            (retainedKeys + archiveKeyEntities).sortedWith(
                compareBy<InputStatsKeyEntity> { it.day }.thenBy { it.keyId },
            )

        return Result(daily = compactedDaily, keys = compactedKeys)
    }
}
