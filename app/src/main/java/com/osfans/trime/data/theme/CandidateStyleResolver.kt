/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.GeneralStyle

/** Resolved candidate bar geometry/display values after applying app overrides. */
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
        style: GeneralStyle,
        candidates: AppPrefs.Candidates = AppPrefs.defaultInstance().candidates,
    ): ResolvedCandidateStyle {
        val border = candidates.candidateBarBorder.getValue().takeIf { it >= 0 } ?: style.candidateBorder
        val borderRound =
            candidates.candidateBarBorderRound.getValue().takeIf { it >= 0f } ?: style.candidateBorderRound
        val padding = candidates.candidateBarPadding.getValue().takeIf { it >= 0 } ?: style.candidatePadding
        val spacing = candidates.candidateBarSpacing.getValue().takeIf { it >= 0f } ?: style.candidateSpacing
        val textVerticalBias =
            candidates.candidateBarTextVerticalBias.getValue().takeIf { it >= 0f }
                ?: style.candidateTextVerticalBias
        val viewHeight = candidates.candidateBarHeight.getValue().takeIf { it >= 0 } ?: style.candidateViewHeight
        val itemCornerRadius =
            candidates.candidateItemCornerRadius.getValue().takeIf { it >= 0f }
                ?: style.candidateCornerRadius
        val showLabel =
            when (candidates.candidateShowLabel.getValue()) {
                AppPrefs.Candidates.CandidateShowLabel.FOLLOW_THEME -> style.candidateLabel
                AppPrefs.Candidates.CandidateShowLabel.SHOW -> true
                AppPrefs.Candidates.CandidateShowLabel.HIDE -> false
            }
        val commentHeight =
            candidates.candidateCommentHeight.getValue().takeIf { it >= 0 } ?: style.commentHeight
        val commentPosition =
            when (candidates.candidateCommentPosition.getValue()) {
                AppPrefs.Candidates.CandidateCommentPosition.FOLLOW_THEME -> style.commentPosition
                AppPrefs.Candidates.CandidateCommentPosition.RIGHT -> GeneralStyle.CommentPosition.RIGHT
                AppPrefs.Candidates.CandidateCommentPosition.TOP -> GeneralStyle.CommentPosition.TOP
                AppPrefs.Candidates.CandidateCommentPosition.OVERLAY -> GeneralStyle.CommentPosition.OVERLAY
            }
        val commentVerticalBias =
            candidates.candidateCommentVerticalBias.getValue().takeIf { it >= 0f }
                ?: style.commentVerticalBias
        return ResolvedCandidateStyle(
            border = border,
            borderRound = borderRound,
            padding = padding,
            spacing = spacing,
            textVerticalBias = textVerticalBias,
            viewHeight = viewHeight,
            itemCornerRadius = itemCornerRadius,
            showLabel = showLabel,
            commentHeight = commentHeight,
            commentPosition = commentPosition,
            commentVerticalBias = commentVerticalBias,
        )
    }

    fun resolve(theme: Theme): ResolvedCandidateStyle = resolve(theme.generalStyle)
}
