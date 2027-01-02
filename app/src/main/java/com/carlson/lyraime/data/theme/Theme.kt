/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.os.Parcelable
import com.carlson.lyraime.data.theme.model.CandidatesTool
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.data.theme.model.KeyStyle
import com.carlson.lyraime.data.theme.model.ToolBar
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Parcelize
@Serializable
data class Appearance(
    val light: String = "",
    val dark: String = "",
) : Parcelable

/** 主题和样式配置  */
@Parcelize
@Serializable
data class Theme(
    val name: String = "",
    val version: String = "",
    val author: String = "",
    @SerialName("style")
    val generalStyle: GeneralStyle = GeneralStyle(),
    @SerialName("preset_color_schemes")
    val colorSchemes: List<ColorScheme> = emptyList(),
    val palettes: Map<String, Map<String, String>> = emptyMap(),
    val appearance: Appearance = Appearance(),
    val keyStyles: Map<String, KeyStyle> = emptyMap(),
    val toolBar: ToolBar = ToolBar(),
    val candidatesTool: CandidatesTool? = null,
) : Parcelable {
    companion object {
        val json: Json = themeJsonFormat
    }
}
