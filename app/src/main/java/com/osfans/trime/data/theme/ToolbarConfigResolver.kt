/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.CandidatesTool
import com.osfans.trime.data.theme.model.ToolBar
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import timber.log.Timber

@Serializable
data class ToolBarContent(
    val primaryButton: ToolBar.Button? = null,
    val buttons: List<ToolBar.Button> = emptyList(),
)

@Serializable
data class CandidatesToolContent(
    val buttons: List<ToolBar.Button> = emptyList(),
    val popup: List<CandidatesTool.PopupAction> = emptyList(),
    val popupByType: Map<String, CandidatesTool.TypePopupConfig> = emptyMap(),
)

object ToolbarConfigResolver {
    fun resolveToolBar(
        theme: Theme,
        prefs: AppPrefs.Toolbar = AppPrefs.defaultInstance().toolbar,
    ): ToolBar {
        val base = theme.toolBar
        val raw = prefs.toolbarConfig.getValue().trim()
        if (raw.isEmpty()) return base
        return runCatching {
            val content = themeJsonFormat.decodeFromString<ToolBarContent>(raw)
            base.copy(primaryButton = content.primaryButton, buttons = content.buttons)
        }.onFailure {
            Timber.w(it, "Invalid toolbar config JSON, falling back to theme toolbar")
        }.getOrDefault(base)
    }

    fun resolveCandidatesTool(
        theme: Theme,
        prefs: AppPrefs.Toolbar = AppPrefs.defaultInstance().toolbar,
    ): CandidatesTool? {
        val base = theme.candidatesTool
        val raw = prefs.candidatesToolConfig.getValue().trim()
        if (raw.isEmpty()) return base
        return runCatching {
            val content = themeJsonFormat.decodeFromString<CandidatesToolContent>(raw)
            base?.copy(
                buttons = content.buttons,
                popup = content.popup,
                popupByType = content.popupByType,
            ) ?: CandidatesTool(
                buttons = content.buttons,
                popup = content.popup,
                popupByType = content.popupByType,
            )
        }.onFailure {
            Timber.w(it, "Invalid candidates tool config JSON, falling back to theme candidates tool")
        }.getOrDefault(base)
    }
}
