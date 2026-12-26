/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.ActionValue
import com.osfans.trime.data.theme.model.CandidatesTool
import com.osfans.trime.data.theme.model.KeyList
import com.osfans.trime.data.theme.model.KeyPreset
import com.osfans.trime.data.theme.model.ToolBar
import com.osfans.trime.data.theme.model.isBlank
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
            .onFailure { e -> Timber.w(e, "Invalid toolbar selection JSON, falling back to default toolbar") }
            .getOrNull()
    }

    fun parseCandidatesSelection(raw: String): CandidatesSelection? = raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { themeJsonFormat.decodeFromString<CandidatesSelection>(it) }
            .onFailure { e -> Timber.w(e, "Invalid candidates selection JSON, falling back to default candidates toolbar") }
            .getOrNull()
    }

    fun encodeToolbarSelection(selection: ToolbarSelection): String = themeJsonFormat.encodeToString(selection)

    fun encodeCandidatesSelection(selection: CandidatesSelection): String = themeJsonFormat.encodeToString(selection)

    fun defaultToolbarSelection(): ToolbarSelection = ToolbarSelection()

    fun deriveCandidatesSelection(
        theme: Theme,
        keyList: KeyList,
    ): CandidatesSelection {
        val base = theme.candidatesTool
        fun findPopupId(
            action: ActionValue?,
            label: String,
        ): String? {
            if (action == null) return null
            val candidates = keyList.candidatePopup.filter { it.action == action }
            return candidates.firstOrNull { it.label == label || it.name == label }?.id
                ?: candidates.firstOrNull()?.id
        }
        val popupByType = base?.popupByType?.mapValues { (_, cfg) ->
            cfg.popup.mapNotNull { findPopupId(it.action, it.label) }
        }.orEmpty()
        return CandidatesSelection(
            buttons = keyList.candidateBar.filter { it.default }.map { it.id },
            popup = base?.popup?.mapNotNull { findPopupId(it.action, it.label) }.orEmpty(),
            popupByType = popupByType,
        )
    }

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
        val selection = parseToolbarSelection(rawSelection) ?: defaultToolbarSelection()
        val presets = keyList.toolbar.associateBy { it.id }
        val defaultButtonTemplate = base.buttons.firstOrNull() ?: ToolBar.Button()
        val primaryTemplate = base.primaryButton ?: defaultButtonTemplate
        val primaryButton = selection.primaryKey?.let { id ->
            val preset = presets[id]
            if (preset == null) {
                Timber.w("Unknown toolbar preset key '$id', ignoring primary button")
                null
            } else {
                buildToolbarButton(preset, findTemplate(base.buttons, preset.action) ?: primaryTemplate)
            }
        }
        val buttons = selection.buttons.mapNotNull { id ->
            val preset = presets[id]
            if (preset == null) {
                Timber.w("Unknown toolbar preset key '$id', skipping")
                null
            } else {
                buildToolbarButton(preset, findTemplate(base.buttons, preset.action) ?: defaultButtonTemplate)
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
        val selection = parseCandidatesSelection(rawSelection)
            ?: deriveCandidatesSelection(theme, keyList)
        val buttonPresets = keyList.candidateBar.associateBy { it.id }
        val popupPresets = keyList.candidatePopup.associateBy { it.id }
        val defaultButtonTemplate = base?.buttons?.firstOrNull() ?: ToolBar.Button()
        val buttons = selection.buttons.mapNotNull { id ->
            val preset = buttonPresets[id]
            if (preset == null) {
                Timber.w("Unknown candidate toolbar preset key '$id', skipping")
                null
            } else {
                buildToolbarButton(
                    preset,
                    findTemplate(base?.buttons.orEmpty(), preset.action) ?: defaultButtonTemplate,
                )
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
        if (base == null && buttons.isEmpty() && popup.isEmpty() && popupByType.isEmpty()) return null
        return if (base != null) {
            base.copy(buttons = buttons, popup = popup, popupByType = popupByType)
        } else {
            CandidatesTool(buttons = buttons, popup = popup, popupByType = popupByType)
        }
    }

    private fun findTemplate(
        templates: List<ToolBar.Button>,
        action: ActionValue,
    ): ToolBar.Button? = if (action.isBlank) {
        null
    } else {
        templates.firstOrNull { it.action == action }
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
