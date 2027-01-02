/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class KeyPreset(
    val id: String = "",
    val name: String = "",
    val group: String = "",
    val action: ActionValue = ActionValue.Direct(""),
    @SerialName("long_press_action") val longPressAction: ActionValue? = null,
    val icon: String = "",
    @SerialName("option_icons") val optionIcons: List<String> = emptyList(),
    val label: String = "",
    val default: Boolean = false,
)

@Serializable
data class KeyList(
    val toolbar: List<KeyPreset> = emptyList(),
    @SerialName("candidate_bar") val candidateBar: List<KeyPreset> = emptyList(),
    @SerialName("candidate_popup") val candidatePopup: List<KeyPreset> = emptyList(),
)
