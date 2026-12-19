/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.stats

object InputStatsRank {
    private val tiers =
        listOf(
            5_000_000L to "⌨️·天人合一",
            1_000_000L to "⌨️·登峰造极",
            500_000L to "✨·出神入化",
            100_000L to "💨·行云流水",
            50_000L to "🚀·运指如飞",
            10_000L to "🌟·渐入佳境",
            0L to "🌱·初学乍练",
        )

    fun forChars(chars: Long): String = tiers.first { (minimum, _) -> chars >= minimum }.second
}
