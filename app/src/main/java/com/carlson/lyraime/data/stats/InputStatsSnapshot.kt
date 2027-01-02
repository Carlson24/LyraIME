/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

data class InputStatsTotals(
    val entries: Long = 0,
    val chars: Long = 0,
) {
    operator fun plus(other: InputStatsTotals) = InputStatsTotals(
        entries = entries + other.entries,
        chars = chars + other.chars,
    )
}

data class InputStatsSnapshot(
    val keyboard: InputStatsTotals = InputStatsTotals(),
    val keyboardToday: InputStatsTotals = InputStatsTotals(),
    val buckets: Map<Int, InputStatsTotals> = emptyMap(),
    val voiceBuiltin: InputStatsTotals = InputStatsTotals(),
    val voiceBuiltinToday: InputStatsTotals = InputStatsTotals(),
    val voiceBuiltinDurationMs: Long = 0,
    val voiceBuiltinDurationMsToday: Long = 0,
    val voiceAidl: InputStatsTotals = InputStatsTotals(),
    val voiceAidlToday: InputStatsTotals = InputStatsTotals(),
    val voiceAidlDurationMs: Long = 0,
    val voiceAidlDurationMsToday: Long = 0,
    val schemas: List<InputStatsSchemaEntity> = emptyList(),
    val activeSchemaId: String = "",
    val activeSchemaName: String = "",
    val activeDays: Int = 0,
    val keyboardActiveMs: Long = 0,
    val keyboardTimedChars: Long = 0,
    val keyboardKeystrokes: Long = 0,
    val keyboardKeystrokesToday: Long = 0,
    val keyboardKeyPresses: Long = 0,
    val keyboardKeyPressesToday: Long = 0,
    val keyboardBackspaceToday: Long = 0,
    val keyboardKeyActiveMs: Long = 0,
    val keyboardCodingKeys: Long = 0,
    val keyboardCodingChars: Long = 0,
    val keyboardPeakCharsPerMinute: Long = 0,
    val keyUsage: Map<String, Long> = emptyMap(),
) {
    val keyboardSpeedCharsPerMinute: Double?
        get() = if (keyboardActiveMs > 0L && keyboardTimedChars > 0L) {
            keyboardTimedChars * 60_000.0 / keyboardActiveMs
        } else {
            null
        }

    val fastestSpeedCharsPerMinute: Double?
        get() = keyboardPeakCharsPerMinute.takeIf { it > 0L }?.toDouble()

    val keystrokesPerSecond: Double?
        get() = if (keyboardKeyActiveMs > 0L && keyboardKeyPresses > 0L) {
            keyboardKeyPresses * 1_000.0 / keyboardKeyActiveMs
        } else {
            null
        }

    val codeLength: Double?
        get() = if (keyboardCodingChars > 0L && keyboardCodingKeys > 0L) {
            keyboardCodingKeys.toDouble() / keyboardCodingChars
        } else {
            null
        }

    val misTouchRateToday: Double?
        get() = if (keyboardKeyPressesToday > 0L) {
            keyboardBackspaceToday * 100.0 / keyboardKeyPressesToday
        } else {
            null
        }

    val voice: InputStatsTotals
        get() = voiceBuiltin + voiceAidl

    val voiceToday: InputStatsTotals
        get() = voiceBuiltinToday + voiceAidlToday

    val voiceDurationMs: Long
        get() = voiceBuiltinDurationMs + voiceAidlDurationMs

    val voiceDurationMsToday: Long
        get() = voiceBuiltinDurationMsToday + voiceAidlDurationMsToday

    companion object {
        fun build(
            daily: List<InputStatsDailyEntity>,
            schemas: List<InputStatsSchemaEntity>,
            today: String,
            keys: List<InputStatsKeyEntity> = emptyList(),
            activeDays: Collection<String>? = null,
        ): InputStatsSnapshot {
            var keyboard = InputStatsTotals()
            var keyboardToday = InputStatsTotals()
            var voiceBuiltin = InputStatsTotals()
            var voiceBuiltinToday = InputStatsTotals()
            var voiceBuiltinDurationMs = 0L
            var voiceBuiltinDurationMsToday = 0L
            var voiceAidl = InputStatsTotals()
            var voiceAidlToday = InputStatsTotals()
            var voiceAidlDurationMs = 0L
            var voiceAidlDurationMsToday = 0L
            var keyboardActiveMs = 0L
            var keyboardTimedChars = 0L
            var keyboardKeystrokes = 0L
            var keyboardKeystrokesToday = 0L
            var keyboardKeyPresses = 0L
            var keyboardKeyPressesToday = 0L
            var keyboardBackspaceToday = 0L
            var keyboardKeyActiveMs = 0L
            var keyboardCodingKeys = 0L
            var keyboardCodingChars = 0L
            var keyboardPeakCharsPerMinute = 0L
            val buckets = mutableMapOf<Int, InputStatsTotals>()
            val activeDaySet = mutableSetOf<String>()
            activeDays?.forEach { day ->
                if (day.isNotBlank() && day != InputStats.ARCHIVE_DAY) {
                    activeDaySet += day
                }
            }
            val keyUsage = mutableMapOf<String, Long>()

            daily.forEach { row ->
                val totals = InputStatsTotals(row.entryCount, row.charCount)
                if (activeDays == null && row.day != InputStats.ARCHIVE_DAY) {
                    activeDaySet += row.day
                }
                when (row.origin) {
                    InputStats.ORIGIN_RIME -> {
                        keyboard += totals
                        keyboardActiveMs += row.activeMs
                        keyboardTimedChars += row.timedChars
                        keyboardKeystrokes += row.keystrokeCount
                        keyboardKeyPresses += row.keyPressCount
                        keyboardKeyActiveMs += row.keyActiveMs
                        keyboardCodingKeys += row.codingKeyCount
                        keyboardCodingChars += row.codingCharCount
                        keyboardPeakCharsPerMinute = maxOf(keyboardPeakCharsPerMinute, row.peakSpeedCharsPerMinute)
                        if (row.day == today) {
                            keyboardToday += totals
                            keyboardKeystrokesToday += row.keystrokeCount
                            keyboardKeyPressesToday += row.keyPressCount
                        }
                        if (row.bucket in 1..InputStatsClassifier.MAX_BUCKET && row.entryCount > 0L) {
                            buckets[row.bucket] = (buckets[row.bucket] ?: InputStatsTotals()) + totals
                        }
                    }

                    InputStats.ORIGIN_VOICE_BUILTIN -> {
                        voiceBuiltin += totals
                        voiceBuiltinDurationMs += row.durationMs
                        if (row.day == today) {
                            voiceBuiltinToday += totals
                            voiceBuiltinDurationMsToday += row.durationMs
                        }
                    }

                    InputStats.ORIGIN_VOICE_AIDL -> {
                        voiceAidl += totals
                        voiceAidlDurationMs += row.durationMs
                        if (row.day == today) {
                            voiceAidlToday += totals
                            voiceAidlDurationMsToday += row.durationMs
                        }
                    }
                }
            }
            keys.forEach { row ->
                keyUsage[row.keyId] = (keyUsage[row.keyId] ?: 0L) + row.count
                if (row.day == today && row.keyId == InputStatsKeys.BACKSPACE) {
                    keyboardBackspaceToday += row.count
                }
            }

            return InputStatsSnapshot(
                keyboard = keyboard,
                keyboardToday = keyboardToday,
                buckets = buckets,
                voiceBuiltin = voiceBuiltin,
                voiceBuiltinToday = voiceBuiltinToday,
                voiceBuiltinDurationMs = voiceBuiltinDurationMs,
                voiceBuiltinDurationMsToday = voiceBuiltinDurationMsToday,
                voiceAidl = voiceAidl,
                voiceAidlToday = voiceAidlToday,
                voiceAidlDurationMs = voiceAidlDurationMs,
                voiceAidlDurationMsToday = voiceAidlDurationMsToday,
                schemas = schemas,
                activeDays = activeDaySet.size,
                keyboardActiveMs = keyboardActiveMs,
                keyboardTimedChars = keyboardTimedChars,
                keyboardKeystrokes = keyboardKeystrokes,
                keyboardKeystrokesToday = keyboardKeystrokesToday,
                keyboardKeyPresses = keyboardKeyPresses,
                keyboardKeyPressesToday = keyboardKeyPressesToday,
                keyboardBackspaceToday = keyboardBackspaceToday,
                keyboardKeyActiveMs = keyboardKeyActiveMs,
                keyboardCodingKeys = keyboardCodingKeys,
                keyboardCodingChars = keyboardCodingChars,
                keyboardPeakCharsPerMinute = keyboardPeakCharsPerMinute,
                keyUsage = keyUsage,
            )
        }
    }
}
