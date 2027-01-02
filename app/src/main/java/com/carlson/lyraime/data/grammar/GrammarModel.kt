/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.grammar

import androidx.annotation.StringRes
import com.carlson.lyraime.R
import com.carlson.lyraime.data.ResourceUrls

enum class GrammarRelease(
    val apiUrl: String,
) {
    WANXIANG(ResourceUrls.GRAMMAR_WANXIANG_RELEASE_API),
    OCTAGRAM(ResourceUrls.GRAMMAR_OCTAGRAM_RELEASE_API),
}

/**
 * Grammar models (Rime octagram `.gram` files) available for download.
 *
 * The file names are the asset names used by the corresponding GitHub release.
 */
enum class GrammarModel(
    val fileName: String,
    @StringRes val titleRes: Int,
    val release: GrammarRelease,
) {
    WANXIANG_HANS(
        "wanxiang-lts-zh-hans.gram",
        R.string.grammar_model_wanxiang_hans,
        GrammarRelease.WANXIANG,
    ),
    WANXIANG_HANT(
        "wanxiang-lts-zh-hant.gram",
        R.string.grammar_model_wanxiang_hant,
        GrammarRelease.WANXIANG,
    ),
    OCTAGRAM_HANS_BGC(
        "zh-hans-t-essay-bgc.gram",
        R.string.grammar_model_octagram_hans_bgc,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANS_BGW(
        "zh-hans-t-essay-bgw.gram",
        R.string.grammar_model_octagram_hans_bgw,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANS_BGC_COMPACT(
        "zh-hans-t-essay-bgc-compact.gram",
        R.string.grammar_model_octagram_hans_bgc_compact,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANS_BGW_COMPACT(
        "zh-hans-t-essay-bgw-compact.gram",
        R.string.grammar_model_octagram_hans_bgw_compact,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANT_BGC(
        "zh-hant-t-essay-bgc.gram",
        R.string.grammar_model_octagram_hant_bgc,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANT_BGW(
        "zh-hant-t-essay-bgw.gram",
        R.string.grammar_model_octagram_hant_bgw,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANT_BGC_COMPACT(
        "zh-hant-t-essay-bgc-compact.gram",
        R.string.grammar_model_octagram_hant_bgc_compact,
        GrammarRelease.OCTAGRAM,
    ),
    OCTAGRAM_HANT_BGW_COMPACT(
        "zh-hant-t-essay-bgw-compact.gram",
        R.string.grammar_model_octagram_hant_bgw_compact,
        GrammarRelease.OCTAGRAM,
    ),
}
