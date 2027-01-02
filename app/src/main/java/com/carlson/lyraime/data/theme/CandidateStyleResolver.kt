/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.model.GeneralStyle

/** Candidate bar geometry/display values owned by App preferences. */
data class ResolvedCandidateStyle(
    val border: Int,
    val borderRound: Float,
    val padding: Int,
    val spacing: Float,
    val textVerticalBias: Float,
    val viewHeight: Int,
    val itemCornerRadius: Float,
    val showLabel: Boolean,
    val commentHeight: Int,
    val commentPosition: GeneralStyle.CommentPosition,
    val commentVerticalBias: Float,
)

object CandidateStyleResolver {
    fun resolve(
        candidates: AppPrefs.Candidates = AppPrefs.defaultInstance().candidates,
    ): ResolvedCandidateStyle {
        val showLabel =
            candidates.candidateShowLabel.getValue() == AppPrefs.Candidates.CandidateShowLabel.SHOW
        val commentPosition =
            when (candidates.candidateCommentPosition.getValue()) {
                AppPrefs.Candidates.CandidateCommentPosition.RIGHT -> GeneralStyle.CommentPosition.RIGHT
                AppPrefs.Candidates.CandidateCommentPosition.TOP -> GeneralStyle.CommentPosition.TOP
                AppPrefs.Candidates.CandidateCommentPosition.OVERLAY -> GeneralStyle.CommentPosition.OVERLAY
            }
        return ResolvedCandidateStyle(
            border = candidates.candidateBarBorder.getValue(),
            borderRound = candidates.candidateBarBorderRound.getValue(),
            padding = candidates.candidateBarPadding.getValue(),
            spacing = candidates.candidateBarSpacing.getValue(),
            textVerticalBias = candidates.candidateBarTextVerticalBias.getValue(),
            viewHeight = candidates.candidateBarHeight.getValue(),
            itemCornerRadius = candidates.candidateItemCornerRadius.getValue(),
            showLabel = showLabel,
            commentHeight = candidates.candidateCommentHeight.getValue(),
            commentPosition = commentPosition,
            commentVerticalBias = candidates.candidateCommentVerticalBias.getValue(),
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun resolve(theme: Theme): ResolvedCandidateStyle = resolve()
}
