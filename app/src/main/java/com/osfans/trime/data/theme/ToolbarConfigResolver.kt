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
import com.osfans.trime.data.theme.model.ResolvedCandidatesTool
import com.osfans.trime.data.theme.model.ToolBar
import com.osfans.trime.data.theme.model.isBlank
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

private val selectionJson = Json {
    ignoreUnknownKeys = true
}

@Serializable
data class ToolbarSelection(
    @SerialName("primary_key") val primaryKey: String? = null,
    val buttons: List<String> = emptyList(),
)

@Serializable
data class CandidatePopupType(
    val type: String = "",
    val popup: List<String> = emptyList(),
    @SerialName("popup_width") val popupWidth: Int = 0,
)

@Serializable
data class CandidatesSelection(
    val buttons: List<String> = emptyList(),
    val popup: List<String> = emptyList(),
    @SerialName("popup_types") val popupTypes: List<CandidatePopupType> = emptyList(),
)

object ToolbarConfigResolver {
    fun parseToolbarSelection(raw: String): ToolbarSelection? = raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { selectionJson.decodeFromString<ToolbarSelection>(it) }
            .onFailure { e -> Timber.w(e, "Invalid toolbar selection JSON, falling back to default toolbar") }
            .getOrNull()
    }

    fun parseCandidatesSelection(raw: String): CandidatesSelection? = raw.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { selectionJson.decodeFromString<CandidatesSelection>(it) }
            .onFailure { e -> Timber.w(e, "Invalid candidates selection JSON, falling back to default candidates toolbar") }
            .getOrNull()
    }

    fun encodeToolbarSelection(selection: ToolbarSelection): String = selectionJson.encodeToString(selection)

    fun encodeCandidatesSelection(selection: CandidatesSelection): String = selectionJson.encodeToString(selection)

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
        return CandidatesSelection(
            buttons = keyList.candidateBar.filter { it.default }.map { it.id },
            popup = base?.popup?.mapNotNull { findPopupId(it.action, it.label) }.orEmpty(),
            popupTypes = emptyList(),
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
    ): ResolvedCandidatesTool? = resolveCandidatesTool(theme, keyList, prefs.candidatesSelectedKeys.getValue())

    internal fun resolveCandidatesTool(
        theme: Theme,
        keyList: KeyList,
        rawSelection: String,
    ): ResolvedCandidatesTool? {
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
        val popupByType = linkedMapOf<String, ResolvedCandidatesTool.TypePopupConfig>()
        selection.popupTypes.forEach { entry ->
            val type = entry.type.trim()
            if (type.isEmpty()) {
                Timber.w("Blank candidate popup type, skipping")
                return@forEach
            }
            if (type in popupByType) {
                Timber.w("Duplicate candidate popup type '$type', skipping")
                return@forEach
            }
            popupByType[type] = ResolvedCandidatesTool.TypePopupConfig(
                popupWidth = entry.popupWidth.takeIf { it > 0 } ?: 0,
                popup = resolvePopup(entry.popup, popupPresets),
            )
        }
        if (base == null && buttons.isEmpty() && popup.isEmpty() && popupByType.isEmpty()) return null
        return ResolvedCandidatesTool(
            navWidth = base?.navWidth ?: 44,
            popupWidth = base?.popupWidth ?: 0,
            popupTextSize = base?.popupTextSize ?: 0f,
            popupTextColor = base?.popupTextColor.orEmpty(),
            popupBackgroundColor = base?.popupBackgroundColor.orEmpty(),
            background = base?.background.orEmpty(),
            separatorColor = base?.separatorColor.orEmpty(),
            buttons = buttons,
            popup = popup,
            popupByType = popupByType,
        )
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
