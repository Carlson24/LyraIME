/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class OffsetPoint(
    val x: Float = 0f,
    val y: Float = 0f,
) : Parcelable

@Parcelize
@Serializable
data class KeyOffsets(
    val text: OffsetPoint = OffsetPoint(),
    val symbol: OffsetPoint = OffsetPoint(),
    val hint: OffsetPoint = OffsetPoint(),
    val press: OffsetPoint = OffsetPoint(),
) : Parcelable

@Parcelize
@Serializable
data class RoundCorner(
    val all: Float = -1f,
    @SerialName("top_left") val topLeft: Float? = null,
    @SerialName("top_right") val topRight: Float? = null,
    @SerialName("bottom_left") val bottomLeft: Float? = null,
    @SerialName("bottom_right") val bottomRight: Float? = null,
) : Parcelable

@Parcelize
@Serializable
data class KeyShadow(
    val radius: Float = -1f,
    val direction: List<String>? = null,
) : Parcelable

@Parcelize
@Serializable
data class KeyFonts(
    val key: Float = 0f,
    val symbol: Float = 0f,
    val hint: Float = 0f,
) : Parcelable

@Parcelize
@Serializable
data class KeyBorder(
    val width: Int = -1,
    val color: String = "",
) : Parcelable
