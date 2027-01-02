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
data class ColorScheme(
    val id: String = "",
    val name: String = "",
    val appearance: String = "",
    val pair: String = "",
    val palette: String = "",
    val colors: Map<String, String> = emptyMap(),
) : Parcelable
