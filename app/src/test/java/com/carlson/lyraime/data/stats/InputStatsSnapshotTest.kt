/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsSnapshotTest :
    StringSpec({
        "calculates keyboard speed from active time and timed characters" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 2,
                            entryCount = 2,
                            charCount = 4,
                            activeMs = 5_000,
                            timedChars = 3,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 1,
                            entryCount = 1,
                            charCount = 2,
                            activeMs = 5_000,
                            timedChars = 2,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-01",
                )

            snapshot.keyboardActiveMs shouldBe 10_000
            snapshot.keyboardTimedChars shouldBe 5
            snapshot.keyboardSpeedCharsPerMinute shouldBe 30.0
        }

        "returns null speed without active typing time" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 1,
                            entryCount = 1,
                            charCount = 1,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-01",
                )

            snapshot.keyboardSpeedCharsPerMinute shouldBe null
        }

        "ignores voice rows when calculating keyboard speed" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            bucket = 2,
                            entryCount = 1,
                            charCount = 2,
                            activeMs = 5_000,
                            timedChars = 2,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-01",
                )

            snapshot.keyboardSpeedCharsPerMinute shouldBe null
        }
        "aggregates voice recognition durations by source" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            bucket = 2,
                            entryCount = 1,
                            charCount = 2,
                            durationMs = 1_500,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            bucket = 3,
                            entryCount = 1,
                            charCount = 3,
                            durationMs = 2_500,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_VOICE_AIDL,
                            dimension = InputStats.ORIGIN_VOICE_AIDL,
                            bucket = 1,
                            entryCount = 1,
                            charCount = 1,
                            durationMs = 4_000,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-01",
                )

            snapshot.voiceBuiltinDurationMs shouldBe 4_000
            snapshot.voiceAidlDurationMs shouldBe 4_000
            snapshot.voiceBuiltin.entries shouldBe 2
            snapshot.voiceAidl.entries shouldBe 1
        }

        "exposes keyboard efficiency, heatmap and today's voice metrics" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 2,
                            entryCount = 1,
                            charCount = 6,
                            activeMs = 2_000,
                            timedChars = 6,
                            keystrokeCount = 6,
                            keyPressCount = 8,
                            keyActiveMs = 2_000,
                            codingKeyCount = 3,
                            codingCharCount = 6,
                            peakSpeedCharsPerMinute = 180,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 1,
                            entryCount = 1,
                            charCount = 1,
                            keystrokeCount = 4,
                            keyPressCount = 4,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            bucket = 2,
                            entryCount = 1,
                            charCount = 2,
                            durationMs = 1_500,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-02",
                    keys =
                    listOf(
                        InputStatsKeyEntity("2026-11-01", "q", 2),
                        InputStatsKeyEntity("2026-11-02", "q", 1),
                        InputStatsKeyEntity("2026-11-02", "w", 1),
                        InputStatsKeyEntity("2026-11-01", "backspace", 3),
                        InputStatsKeyEntity("2026-11-02", "backspace", 1),
                    ),
                )

            snapshot.keyboardKeystrokes shouldBe 10
            snapshot.keyboardKeyPresses shouldBe 12
            snapshot.keyboardKeyActiveMs shouldBe 2_000
            snapshot.keyboardKeystrokesToday shouldBe 4
            snapshot.keyboardKeyPressesToday shouldBe 4
            snapshot.keyboardBackspaceToday shouldBe 1
            snapshot.misTouchRateToday shouldBe 25.0
            snapshot.activeDays shouldBe 2
            snapshot.codeLength shouldBe 0.5
            snapshot.fastestSpeedCharsPerMinute shouldBe 180.0
            snapshot.keyboardSpeedCharsPerMinute shouldBe 180.0
            snapshot.keystrokesPerSecond shouldBe 6.0
            snapshot.voiceToday.chars shouldBe 2
            snapshot.voiceDurationMsToday shouldBe 1_500
            snapshot.keyUsage["q"] shouldBe 3
            snapshot.keyUsage["w"] shouldBe 1
            snapshot.buckets.keys shouldBe setOf(1, 2)
        }

        "counts active days from recorded dates and ignores archive rows" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = InputStats.ARCHIVE_DAY,
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 2,
                            entryCount = 5,
                            charCount = 10,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-15",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 1,
                            entryCount = 1,
                            charCount = 1,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-15",
                    activeDays = listOf("2026-11-01", "2026-11-02", "2026-11-15"),
                )

            snapshot.activeDays shouldBe 3
            snapshot.keyboard.entries shouldBe 6
            snapshot.keyboard.chars shouldBe 11
            snapshot.keyboardToday.entries shouldBe 1
            snapshot.buckets[2]?.entries shouldBe 5
        }

        "calculates mis-touch rate from today's backspace and physical key presses" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-01",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 0,
                            entryCount = 0,
                            charCount = 0,
                            keyPressCount = 20,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 0,
                            entryCount = 0,
                            charCount = 0,
                            keyPressCount = 10,
                        ),
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_RIME,
                            dimension = "luna_pinyin",
                            bucket = 2,
                            entryCount = 1,
                            charCount = 2,
                            keyPressCount = 5,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-02",
                    keys =
                    listOf(
                        InputStatsKeyEntity("2026-11-01", "backspace", 8),
                        InputStatsKeyEntity("2026-11-02", "backspace", 3),
                    ),
                )

            snapshot.keyboardKeyPresses shouldBe 35
            snapshot.keyboardKeyPressesToday shouldBe 15
            snapshot.keyboardBackspaceToday shouldBe 3
            snapshot.misTouchRateToday shouldBe 20.0
        }

        "returns null mis-touch rate without today's physical key presses" {
            val snapshot =
                InputStatsSnapshot.build(
                    daily =
                    listOf(
                        InputStatsDailyEntity(
                            day = "2026-11-02",
                            origin = InputStats.ORIGIN_VOICE_BUILTIN,
                            dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                            bucket = 2,
                            entryCount = 1,
                            charCount = 2,
                            durationMs = 1_000,
                        ),
                    ),
                    schemas = emptyList(),
                    today = "2026-11-02",
                    keys = listOf(InputStatsKeyEntity("2026-11-02", "backspace", 1)),
                )

            snapshot.keyboardKeyPressesToday shouldBe 0
            snapshot.misTouchRateToday shouldBe null
        }
    })
