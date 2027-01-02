/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class KeyStyle(
    val extends: String = "",
    val back: String = "",
    val text: String = "",
    val symbol: String = "",
    val border: String = "",
    val pressedBack: String = "",
    val pressedText: String = "",
    val pressedSymbol: String = "",
    val offBack: String = "",
    val offText: String = "",
    val offSymbol: String = "",
    val onBack: String = "",
    val onText: String = "",
    val onSymbol: String = "",
) : Parcelable
