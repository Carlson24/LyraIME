/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsMergerTest :
    StringSpec({
        fun daily(
            day: String,
            bucket: Int,
            entries: Long,
            chars: Long,
            activeMs: Long = 0,
            timedChars: Long = 0,
            durationMs: Long = 0,
            origin: String = InputStats.ORIGIN_RIME,
            dimension: String = "luna_pinyin",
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
        )

        fun schema(
            schemaId: String,
            schemaName: String,
            entries: Long,
            chars: Long,
            lastUsedAt: Long,
        ) = InputStatsSchemaEntity(
            schemaId = schemaId,
            schemaName = schemaName,
            entryCount = entries,
            charCount = chars,
            lastUsedAt = lastUsedAt,
        )

        "sums daily counters from multiple devices" {
            val merged =
                InputStatsMerger.merge(
                    listOf(
                        InputStatsMerger.DeviceStats(
                            daily = listOf(daily("2026-11-01", 1, 2, 2, 1_000, 2)),
                            schemas = emptyList(),
                        ),
                        InputStatsMerger.DeviceStats(
                            daily =
                            listOf(
                                daily("2026-11-01", 1, 3, 3, 2_000, 3),
                                daily("2026-11-02", 2, 1, 2),
                            ),
                            schemas = emptyList(),
                        ),
                    ),
                )

            merged.daily.size shouldBe 2
            val firstDay = merged.daily.single { it.day == "2026-11-01" }
            firstDay.entryCount shouldBe 5
            firstDay.charCount shouldBe 5
            firstDay.activeMs shouldBe 3_000
            firstDay.timedChars shouldBe 5
        }

        "aggregates schema usage and keeps the latest name" {
            val merged =
                InputStatsMerger.merge(
                    listOf(
                        InputStatsMerger.DeviceStats(
                            daily = emptyList(),
                            schemas = listOf(schema("luna_pinyin", "Luna", 2, 4, 100)),
                        ),
                        InputStatsMerger.DeviceStats(
                            daily = emptyList(),
                            schemas =
                            listOf(
                                schema("luna_pinyin", "Luna Pinyin", 3, 6, 300),
                                schema("double_pinyin", "Double Pinyin", 1, 1, 50),
                            ),
                        ),
                    ),
                )

            merged.schemas.map { it.schemaId } shouldBe listOf("luna_pinyin", "double_pinyin")
            val luna = merged.schemas.first { it.schemaId == "luna_pinyin" }
            luna.schemaName shouldBe "Luna Pinyin"
            luna.entryCount shouldBe 5
            luna.charCount shouldBe 10
            luna.lastUsedAt shouldBe 300
        }

        "sums recognition durations for voice rows" {
            val merged =
                InputStatsMerger.merge(
                    listOf(
                        InputStatsMerger.DeviceStats(
                            daily =
                            listOf(
                                daily(
                                    day = "2026-11-01",
                                    bucket = 2,
                                    entries = 1,
                                    chars = 2,
                                    durationMs = 1_500,
                                    origin = InputStats.ORIGIN_VOICE_BUILTIN,
                                    dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                                ),
                            ),
                            schemas = emptyList(),
                        ),
                        InputStatsMerger.DeviceStats(
                            daily =
                            listOf(
                                daily(
                                    day = "2026-11-01",
                                    bucket = 2,
                                    entries = 1,
                                    chars = 2,
                                    durationMs = 2_500,
                                    origin = InputStats.ORIGIN_VOICE_BUILTIN,
                                    dimension = InputStats.ORIGIN_VOICE_BUILTIN,
                                ),
                            ),
                            schemas = emptyList(),
                        ),
                    ),
                )

            merged.daily.single().durationMs shouldBe 4_000
        }

        "sums key usage and keeps the highest peak speed" {
            val first =
                InputStatsDailyEntity(
                    day = "2026-11-01",
                    origin = InputStats.ORIGIN_RIME,
                    dimension = "luna_pinyin",
                    bucket = 2,
                    entryCount = 1,
                    charCount = 2,
                    keystrokeCount = 4,
                    keyPressCount = 5,
                    keyActiveMs = 1_000,
                    codingKeyCount = 3,
                    peakSpeedCharsPerMinute = 120,
                )
            val second =
                first.copy(
                    keystrokeCount = 6,
                    keyPressCount = 8,
                    keyActiveMs = 2_000,
                    codingKeyCount = 5,
                    peakSpeedCharsPerMinute = 180,
                )
            val merged =
                InputStatsMerger.merge(
                    listOf(
                        InputStatsMerger.DeviceStats(
                            daily = listOf(first),
                            schemas = emptyList(),
                            keys = listOf(InputStatsKeyEntity("2026-11-01", "q", 2)),
                        ),
                        InputStatsMerger.DeviceStats(
                            daily = listOf(second),
                            schemas = emptyList(),
                            keys =
                            listOf(
                                InputStatsKeyEntity("2026-11-01", "q", 1),
                                InputStatsKeyEntity("2026-11-01", "w", 1),
                            ),
                        ),
                    ),
                )

            val row = merged.daily.single()
            row.keystrokeCount shouldBe 10
            row.keyPressCount shouldBe 13
            row.keyActiveMs shouldBe 3_000
            row.codingKeyCount shouldBe 8
            row.peakSpeedCharsPerMinute shouldBe 180
            merged.keys.toSet() shouldBe
                setOf(
                    InputStatsKeyEntity("2026-11-01", "q", 3),
                    InputStatsKeyEntity("2026-11-01", "w", 1),
                )
        }

        "merges archive rows and unions active dates across devices" {
            val archive =
                InputStatsDailyEntity(
                    day = InputStats.ARCHIVE_DAY,
                    origin = InputStats.ORIGIN_RIME,
                    dimension = "luna_pinyin",
                    bucket = 2,
                    entryCount = 3,
                    charCount = 6,
                )
            val merged =
                InputStatsMerger.merge(
                    listOf(
                        InputStatsMerger.DeviceStats(
                            daily = listOf(archive),
                            schemas = emptyList(),
                            keys = listOf(InputStatsKeyEntity(InputStats.ARCHIVE_DAY, "q", 2)),
                            activeDays = listOf("2026-10-01", "2026-10-02"),
                        ),
                        InputStatsMerger.DeviceStats(
                            daily = listOf(archive.copy(entryCount = 2, charCount = 4)),
                            schemas = emptyList(),
                            keys = listOf(InputStatsKeyEntity(InputStats.ARCHIVE_DAY, "q", 3)),
                            activeDays = listOf("2026-10-02", "2026-10-03"),
                        ),
                    ),
                )

            merged.daily.single().entryCount shouldBe 5
            merged.daily.single().charCount shouldBe 10
            merged.keys.single().count shouldBe 5
            merged.activeDays shouldBe listOf("2026-10-01", "2026-10-02", "2026-10-03")
        }

        "is pure and does not accumulate state between merges" {
            val devices =
                listOf(
                    InputStatsMerger.DeviceStats(
                        daily = listOf(daily("2026-11-01", 1, 2, 2)),
                        schemas = listOf(schema("luna_pinyin", "Luna", 2, 2, 100)),
                    ),
                )

            InputStatsMerger.merge(devices) shouldBe InputStatsMerger.merge(devices)
        }
    })
