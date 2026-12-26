/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.CandidatesTool
import com.osfans.trime.data.theme.model.KeyList
import com.osfans.trime.data.theme.model.KeyPreset
import com.osfans.trime.data.theme.model.ToolBar
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import timber.log.Timber

@Serializable
data class ToolbarSelection(
    @SerialName("primary_key") val primaryKey: String? = null,
    val buttons: List<String> = emptyList(),
)

@Serializable
data class CandidatesSelection(
    val buttons: List<String> = emptyList(),
    val popup: List<String> = emptyList(),
    @SerialName("popup_by_type") val popupByType: Map<String, List<String>> = emptyMap(),
)

object ToolbarConfigResolver {
    fun parseToolbarSelection(raw: String): ToolbarSelection? = raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { themeJsonFormat.decodeFromString<ToolbarSelection>(it) }
            .onFailure { e -> Timber.w(e, "Invalid toolbar selection JSON, falling back to theme toolbar") }
            .getOrNull()
    }

    fun parseCandidatesSelection(raw: String): CandidatesSelection? = raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { themeJsonFormat.decodeFromString<CandidatesSelection>(it) }
            .onFailure { e -> Timber.w(e, "Invalid candidates selection JSON, falling back to theme candidates tool") }
            .getOrNull()
    }

    fun encodeToolbarSelection(selection: ToolbarSelection): String = themeJsonFormat.encodeToString(selection)

    fun encodeCandidatesSelection(selection: CandidatesSelection): String = themeJsonFormat.encodeToString(selection)

    fun resolveToolBar(
        theme: Theme,
        keyList: KeyList = ThemeManager.activeKeyList,
        prefs: AppPrefs.Toolbar = AppPrefs.defaultInstance().toolbar,
    ): ToolBar = resolveToolBar(theme, keyList, prefs.selectedKeys.getValue())

    internal fun resolveToolBar(
        theme: Theme,
        keyList: KeyList,
        rawSelection: String,
    ): ToolBar {
        val base = theme.toolBar
        val raw = rawSelection.trim()
        if (raw.isEmpty()) return base
        val selection = parseToolbarSelection(raw) ?: return base

        val presets = keyList.toolbar.associateBy { it.id }
        val defaultButtonTemplate = base.buttons.firstOrNull()
        val primaryTemplate = base.primaryButton ?: defaultButtonTemplate
        val primaryButton = selection.primaryKey?.let { id ->
            val preset = presets[id]
            if (preset == null) {
                Timber.w("Unknown toolbar preset key '$id', falling back to theme primary button")
                base.primaryButton
            } else {
                val template = base.primaryButton
                    ?: base.buttons.firstOrNull { it.action == preset.action }
                    ?: defaultButtonTemplate
                buildToolbarButton(preset, template)
            }
        }
        val buttons = selection.buttons.mapNotNull { id ->
            val preset = presets[id]
            if (preset == null) {
                Timber.w("Unknown toolbar preset key '$id', skipping")
                null
            } else {
                val template = base.buttons.firstOrNull { it.action == preset.action } ?: defaultButtonTemplate
                buildToolbarButton(preset, template)
            }
        }
        return base.copy(primaryButton = primaryButton, buttons = buttons)
    }

    fun resolveCandidatesTool(
        theme: Theme,
        keyList: KeyList = ThemeManager.activeKeyList,
        prefs: AppPrefs.Toolbar = AppPrefs.defaultInstance().toolbar,
    ): CandidatesTool? = resolveCandidatesTool(theme, keyList, prefs.candidatesSelectedKeys.getValue())

    internal fun resolveCandidatesTool(
        theme: Theme,
        keyList: KeyList,
        rawSelection: String,
    ): CandidatesTool? {
        val base = theme.candidatesTool
        val raw = rawSelection.trim()
        if (raw.isBlank()) return base
        val selection = parseCandidatesSelection(raw) ?: return base

        val buttonPresets = keyList.candidateBar.associateBy { it.id }
        val popupPresets = keyList.candidatePopup.associateBy { it.id }
        val defaultButtonTemplate = base?.buttons?.firstOrNull()
        val buttons = selection.buttons.mapNotNull { id ->
            val preset = buttonPresets[id]
            if (preset == null) {
                Timber.w("Unknown candidate toolbar preset key '$id', skipping")
                null
            } else {
                val template = base?.buttons?.firstOrNull { it.action == preset.action } ?: defaultButtonTemplate
                buildToolbarButton(preset, template)
            }
        }
        val popup = resolvePopup(selection.popup, popupPresets)
        val popupByType = selection.popupByType.mapValues { (type, ids) ->
            val old = base?.popupByType?.get(type)
            CandidatesTool.TypePopupConfig(
                popupWidth = old?.popupWidth ?: 0,
                popup = resolvePopup(ids, popupPresets),
            )
        }
        return if (base != null) {
            base.copy(buttons = buttons, popup = popup, popupByType = popupByType)
        } else {
            CandidatesTool(buttons = buttons, popup = popup, popupByType = popupByType)
        }
    }

    private fun resolvePopup(
        ids: List<String>,
        presets: Map<String, KeyPreset>,
    ): List<CandidatesTool.PopupAction> = ids.mapNotNull { id ->
        val preset = presets[id]
        if (preset == null) {
            Timber.w("Unknown candidate popup preset key '$id', skipping")
            null
        } else {
            CandidatesTool.PopupAction(
                action = preset.action,
                label = preset.label.ifBlank { preset.name },
            )
        }
    }

    private fun buildToolbarButton(
        preset: KeyPreset,
        template: ToolBar.Button?,
    ): ToolBar.Button {
        val base = template ?: ToolBar.Button()
        val foreground = base.foreground.copy(
            style = preset.icon.ifBlank { base.foreground.style },
            optionStyles = preset.optionIcons.ifNotEmptyOr(base.foreground.optionStyles),
        )
        return base.copy(
            action = preset.action,
            longPressAction = preset.longPressAction ?: base.longPressAction,
            foreground = foreground,
        )
    }

    private fun List<String>.ifNotEmptyOr(fallback: List<String>): List<String> = if (isNotEmpty()) this else fallback
}
