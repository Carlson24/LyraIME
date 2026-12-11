/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.stats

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
