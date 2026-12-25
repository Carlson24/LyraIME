/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import android.os.Parcelable
import com.osfans.trime.data.theme.model.CandidatesTool
import com.osfans.trime.data.theme.model.ColorScheme
import com.osfans.trime.data.theme.model.GeneralStyle
import com.osfans.trime.data.theme.model.KeyStyle
import com.osfans.trime.data.theme.model.LiquidKeyboard
import com.osfans.trime.data.theme.model.TextKeyboard
import com.osfans.trime.data.theme.model.ToolBar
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
    val liquidKeyboard: LiquidKeyboard = LiquidKeyboard(),
    val presetKeyboards: Map<String, TextKeyboard> = emptyMap(),
    val keyboardOrder: List<String> = emptyList(),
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
