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
data class CandidatesTool(
    val navWidth: Int = 44,
    val popupTextSize: Float = 0f,
    val popupTextColor: String = "",
    val popupBackgroundColor: String = "",
    val background: String = "",
    val separatorColor: String = "",
    val buttons: List<ToolBar.Button> = emptyList(),
) : Parcelable

data class ResolvedCandidatesTool(
    val navWidth: Int = 44,
    val popupTextSize: Float = 0f,
    val popupTextColor: String = "",
    val popupBackgroundColor: String = "",
    val background: String = "",
    val separatorColor: String = "",
    val buttons: List<ToolBar.Button> = emptyList(),
    val popup: List<PopupAction> = emptyList(),
    val popupByType: Map<String, TypePopupConfig> = emptyMap(),
) {
    data class PopupAction(
        val action: ActionValue = ActionValue.Direct(""),
        val label: String = "",
    )

    data class TypePopupConfig(
        val popupWidth: Int = 0,
        val popup: List<PopupAction> = emptyList(),
    )
}
