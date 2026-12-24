/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class GeneralStyle(
    val fonts: FontStyle = FontStyle(),
    val autoCaps: Boolean = false,
    val candidateBorder: Int = 0,
    val candidateBorderRound: Float = 0f,
    val candidatePadding: Int = 0,
    val candidateSpacing: Float = 0f,
    val candidateTextVerticalBias: Float = 1f,
    val candidateViewHeight: Int = 28,
    val candidateCornerRadius: Float = 5f,
    val commentHeight: Int = 12,
    val commentPosition: CommentPosition = CommentPosition.RIGHT,
    val candidateLabel: Boolean = false,
    val commentVerticalBias: Float = 0f,
    val horizontalGap: Int = 0,
    val offset: KeyOffsets = KeyOffsets(),
    val roundCorner: RoundCorner = RoundCorner(all = 0f),
    val shadow: KeyShadow = KeyShadow(radius = 0f, direction = emptyList()),
    val border: KeyBorder = KeyBorder(width = 0),
    val keyboardHeight: Int = 0,
    val keyboardHeightLand: Int = 0,
    val popupBottomMargin: Int = 0,
    val popupWidth: Int = 0,
    val popupHeight: Int = 0,
    val popupKeyHeight: Int = 0,
    val resetAsciiModeOnFocusChange: Boolean = false,
    val contentPadding: Int = 0,
    val verticalGap: Int = 0,
    val backgroundFolder: String = "backgrounds",
    val enterLabelMode: Int = 0,
    @SerialName("enter_labels")
    val customEnterLabel: EnterLabel? = null,
    val sidebarRoundCorner: Float = -1f,
) : Parcelable {
    init {
        require(
            roundCorner.topLeft == null &&
                roundCorner.topRight == null &&
                roundCorner.bottomLeft == null &&
                roundCorner.bottomRight == null,
        ) { "style.round_corner only allows 'all'" }
    }

    val enterLabel: EnterLabel
        get() = customEnterLabel ?: EnterLabel()

    val hasConfiguredEnterLabels: Boolean
        get() = customEnterLabel != null

    val cornerRadius: Float
        get() = roundCorner.all

    val keyBorderWidth: Int
        get() = border.width

    val keyShadowRadius: Float
        get() = shadow.radius

    val keyShadowDirection: List<String>
        get() = shadow.direction.orEmpty()

    @Serializable
    enum class CommentPosition {
        RIGHT,
        TOP,
        OVERLAY,
    }

    @Parcelize
    @Serializable
    data class FontStyle(
        val candidate: Float = 15f,
        val candidateLabel: Float = 14f,
        val comment: Float = 10f,
        val key: Float = 15f,
        val keyLong: Float = 15f,
        val label: Float = 0f,
        val symbol: Float = 0f,
        val hint: Float = 0f,
        val popup: Float = 0f,
        val clipboardCategory: Float = 13f,
        val clipboard: Float = 14f,
        val sidebar: Float = -1f,
        val liquidTabs: Float = -1f,
    ) : Parcelable

    @Parcelize
    @Serializable
    data class EnterLabel(
        val go: String = "go",
        val done: String = "done",
        val next: String = "next",
        val pre: String = "pre",
        val search: String = "search",
        val send: String = "send",
        val default: String = "default",
    ) : Parcelable
}
