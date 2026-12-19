/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.stats

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsRankTest :
    StringSpec({
        "ranks begin at the first tier and switch at exact thresholds" {
            InputStatsRank.forChars(0) shouldBe "🌱·初学乍练"
            InputStatsRank.forChars(9_999) shouldBe "🌱·初学乍练"
            InputStatsRank.forChars(10_000) shouldBe "🌟·渐入佳境"
            InputStatsRank.forChars(50_000) shouldBe "🚀·运指如飞"
            InputStatsRank.forChars(100_000) shouldBe "💨·行云流水"
            InputStatsRank.forChars(500_000) shouldBe "✨·出神入化"
            InputStatsRank.forChars(1_000_000) shouldBe "⌨️·登峰造极"
            InputStatsRank.forChars(5_000_000) shouldBe "⌨️·天人合一"
            InputStatsRank.forChars(99_000_000) shouldBe "⌨️·天人合一"
        }
    })
