/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import androidx.annotation.StringRes
import com.carlson.lyraime.R

object InputStatsRank {
    enum class Tier(
        @StringRes val labelRes: Int,
    ) {
        NOVICE(R.string.stats_rank_novice),
        RISING(R.string.stats_rank_rising),
        SWIFT(R.string.stats_rank_swift),
        FLOWING(R.string.stats_rank_flowing),
        MASTERFUL(R.string.stats_rank_masterful),
        PEAK(R.string.stats_rank_peak),
        UNITY(R.string.stats_rank_unity),
    }

    private val tiers =
        listOf(
            5_000_000L to Tier.UNITY,
            1_000_000L to Tier.PEAK,
            500_000L to Tier.MASTERFUL,
            100_000L to Tier.FLOWING,
            50_000L to Tier.SWIFT,
            10_000L to Tier.RISING,
            0L to Tier.NOVICE,
        )

    fun tierForChars(chars: Long): Tier = tiers.first { (minimum, _) -> chars >= minimum }.second

    fun labelResFor(chars: Long): Int = tierForChars(chars).labelRes
}
