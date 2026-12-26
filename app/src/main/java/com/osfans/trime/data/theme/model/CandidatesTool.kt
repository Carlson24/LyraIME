/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class CandidatesTool(
    val navWidth: Int = 44,
    val popupWidth: Int = 0,
    val popupTextSize: Float = 0f,
    val popupTextColor: String = "",
    val popupBackgroundColor: String = "",
    val background: String = "",
    val separatorColor: String = "",
    val buttons: List<ToolBar.Button> = emptyList(),
    val popup: List<PopupAction> = emptyList(),
) : Parcelable {
    @Parcelize
    @Serializable
    data class PopupAction(
        val action: ActionValue = ActionValue.Direct(""),
        val label: String = "",
    ) : Parcelable
}

data class ResolvedCandidatesTool(
    val navWidth: Int = 44,
    val popupWidth: Int = 0,
    val popupTextSize: Float = 0f,
    val popupTextColor: String = "",
    val popupBackgroundColor: String = "",
    val background: String = "",
    val separatorColor: String = "",
    val buttons: List<ToolBar.Button> = emptyList(),
    val popup: List<CandidatesTool.PopupAction> = emptyList(),
    val popupByType: Map<String, TypePopupConfig> = emptyMap(),
) {
    data class TypePopupConfig(
        val popupWidth: Int = 0,
        val popup: List<CandidatesTool.PopupAction> = emptyList(),
    )
}
