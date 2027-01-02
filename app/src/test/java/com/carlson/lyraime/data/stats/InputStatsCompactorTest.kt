/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.time.LocalDate

class InputStatsCompactorTest :
    StringSpec({
        val today = LocalDate.of(2026, 11, 15)

        fun daily(
            day: String,
            bucket: Int = 2,
            origin: String = InputStats.ORIGIN_RIME,
            dimension: String = "luna_pinyin",
            entries: Long = 1,
            chars: Long = 2,
            activeMs: Long = 0,
            timedChars: Long = 0,
            durationMs: Long = 0,
            keystrokes: Long = 0,
            keyPresses: Long = 0,
            keyActiveMs: Long = 0,
            codingKeys: Long = 0,
            codingChars: Long = 0,
            peakSpeed: Long = 0,
        ) = InputStatsDailyEntity(
            day = day,
            origin = origin,
            dimension = dimension,
            bucket = bucket,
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

        "retains today and the previous seven days as daily detail" {
            val result =
                InputStatsCompactor.compact(
                    daily =
                    listOf(
                        daily("2026-11-07"),
                        daily("2026-11-08"),
                        daily("2026-11-14"),
                        daily("2026-11-15"),
                    ),
                    keys =
                    listOf(
                        InputStatsKeyEntity("2026-11-07", "q", 1),
                        InputStatsKeyEntity("2026-11-08", "q", 2),
                        InputStatsKeyEntity("2026-11-15", "q", 3),
                    ),
                    today = today,
                )

            result.daily.map { it.day } shouldBe
                listOf("2026-11-08", "2026-11-14", "2026-11-15", InputStats.ARCHIVE_DAY)
            result.daily.single { it.day == InputStats.ARCHIVE_DAY }.entryCount shouldBe 1
            result.keys.map { it.day to it.keyId } shouldBe
                listOf(
                    "2026-11-08" to "q",
                    "2026-11-15" to "q",
                    InputStats.ARCHIVE_DAY to "q",
                )
            result.keys.single { it.day == InputStats.ARCHIVE_DAY }.count shouldBe 1
        }

        "folds older daily rows by origin, schema and bucket" {
            val result =
                InputStatsCompactor.compact(
                    daily =
                    listOf(
                        daily(
                            day = "2026-11-01",
                            entries = 2,
                            chars = 4,
                            activeMs = 1_000,
                            timedChars = 3,
                            durationMs = 500,
                            keystrokes = 5,
                            keyPresses = 6,
                            keyActiveMs = 700,
                            codingKeys = 8,
                            codingChars = 4,
                            peakSpeed = 120,
                        ),
                        daily(
                            day = "2026-11-02",
                            entries = 3,
                            chars = 6,
                            activeMs = 2_000,
                            timedChars = 5,
                            durationMs = 700,
                            keystrokes = 7,
                            keyPresses = 8,
                            keyActiveMs = 900,
                            codingKeys = 9,
                            codingChars = 6,
                            peakSpeed = 180,
                        ),
                        daily(day = "2026-11-03", bucket = 3, entries = 1, chars = 3),
                        daily(
                            day = "2026-11-04",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            entries = 1,
                            chars = 2,
                            durationMs = 300,
                        ),
                    ),
                    keys = emptyList(),
                    today = today,
                )

            val archived = result.daily.filter { it.day == InputStats.ARCHIVE_DAY }
            archived.size shouldBe 3
            val archivedBucketTwo = archived.single { it.bucket == 2 && it.origin == InputStats.ORIGIN_RIME }
            archivedBucketTwo.entryCount shouldBe 5
            archivedBucketTwo.charCount shouldBe 10
            archivedBucketTwo.activeMs shouldBe 3_000
            archivedBucketTwo.timedChars shouldBe 8
            archivedBucketTwo.durationMs shouldBe 1_200
            archivedBucketTwo.keystrokeCount shouldBe 12
            archivedBucketTwo.keyPressCount shouldBe 14
            archivedBucketTwo.keyActiveMs shouldBe 1_600
            archivedBucketTwo.codingKeyCount shouldBe 17
            archivedBucketTwo.codingCharCount shouldBe 10
            archivedBucketTwo.peakSpeedCharsPerMinute shouldBe 180
            archived.single { it.bucket == 3 }.charCount shouldBe 3
            archived.single { it.origin == InputStats.ORIGIN_VOICE_BUILTIN }.durationMs shouldBe 300
        }

        "folds older key usage by key id and includes existing archive rows" {
            val result =
                InputStatsCompactor.compact(
                    daily =
                    listOf(
                        daily("2026-11-15"),
                        daily(InputStats.ARCHIVE_DAY),
                    ),
                    keys =
                    listOf(
                        InputStatsKeyEntity("2026-11-01", "q", 2),
                        InputStatsKeyEntity("2026-11-02", "q", 3),
                        InputStatsKeyEntity("2026-11-01", "w", 1),
                        InputStatsKeyEntity(InputStats.ARCHIVE_DAY, "q", 4),
                        InputStatsKeyEntity("2026-11-15", "q", 5),
                    ),
                    today = today,
                )

            result.keys.filter { it.day == InputStats.ARCHIVE_DAY } shouldBe
                listOf(
                    InputStatsKeyEntity(InputStats.ARCHIVE_DAY, "q", 9),
                    InputStatsKeyEntity(InputStats.ARCHIVE_DAY, "w", 1),
                )
            result.keys.single { it.day == "2026-11-15" }.count shouldBe 5
        }

        "is idempotent" {
            val daily =
                listOf(
                    daily("2026-11-01", entries = 2, peakSpeed = 120),
                    daily("2026-11-02", entries = 3, peakSpeed = 180),
                    daily("2026-11-15"),
                )
            val keys =
                listOf(
                    InputStatsKeyEntity("2026-11-01", "q", 2),
                    InputStatsKeyEntity("2026-11-02", "q", 3),
                    InputStatsKeyEntity("2026-11-15", "q", 1),
                )

            val once = InputStatsCompactor.compact(daily, keys, today)
            val twice = InputStatsCompactor.compact(once.daily, once.keys, today)

            twice shouldBe once
        }
    })
