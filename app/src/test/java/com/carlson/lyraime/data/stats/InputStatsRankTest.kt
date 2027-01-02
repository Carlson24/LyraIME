/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import com.carlson.lyraime.data.stats.InputStatsRank.Tier
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsRankTest :
    StringSpec({
        "ranks begin at the first tier and switch at exact thresholds" {
            InputStatsRank.tierForChars(0) shouldBe Tier.NOVICE
            InputStatsRank.tierForChars(9_999) shouldBe Tier.NOVICE
            InputStatsRank.tierForChars(10_000) shouldBe Tier.RISING
            InputStatsRank.tierForChars(50_000) shouldBe Tier.SWIFT
            InputStatsRank.tierForChars(100_000) shouldBe Tier.FLOWING
            InputStatsRank.tierForChars(500_000) shouldBe Tier.MASTERFUL
            InputStatsRank.tierForChars(1_000_000) shouldBe Tier.PEAK
            InputStatsRank.tierForChars(5_000_000) shouldBe Tier.UNITY
            InputStatsRank.tierForChars(99_000_000) shouldBe Tier.UNITY
        }
    })
