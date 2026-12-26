/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.CandidatesSelection
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.data.theme.ToolbarConfigResolver
import com.osfans.trime.data.theme.ToolbarSelection
import com.osfans.trime.data.theme.model.ActionValue
import com.osfans.trime.data.theme.model.KeyList
import com.osfans.trime.data.theme.model.KeyPreset
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.SettingsRowDivider
import com.osfans.trime.ui.compose.components.settingsSection
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class OrderedItem(
    val id: String,
    val name: String,
    val group: String = "",
    val icon: String = "",
)

private fun KeyPreset.toOrderedItem() = OrderedItem(
    id = id,
    name = name.ifBlank { id },
    group = group,
    icon = icon,
)

@Composable
fun ToolbarSettingsScreen(
    onBack: () -> Unit,
    onOpenTopToolbar: () -> Unit,
    onOpenCandidatesToolbar: () -> Unit,
    onOpenCandidatesPopup: () -> Unit,
) {
    SettingsPage(title = stringResource(R.string.toolbar_settings), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "toolbar-editors") {
                ArrowPreference(
                    title = stringResource(R.string.toolbar_top_editor),
                    summary = stringResource(R.string.toolbar_top_editor_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = onOpenTopToolbar,
                )
                ArrowPreference(
                    title = stringResource(R.string.toolbar_candidates_editor),
                    summary = stringResource(R.string.toolbar_candidates_editor_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ListView) },
                    onClick = onOpenCandidatesToolbar,
                )
                ArrowPreference(
                    title = stringResource(R.string.toolbar_popup_editor),
                    summary = stringResource(R.string.toolbar_popup_editor_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenCandidatesPopup,
                )
            }
        }
    }
}

@Composable
fun ToolbarTopEditorScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    var selection by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(
            ToolbarConfigResolver.parseToolbarSelection(prefs.selectedKeys.getValue())
                ?: deriveToolbarSelection(keyList),
        )
    }
    var showPrimaryPicker by remember { mutableStateOf(false) }
    val items = keyList.toolbar.map { it.toOrderedItem() }
    val primaryName = selection.primaryKey?.let { id -> items.firstOrNull { it.id == id }?.name ?: id }
        ?: stringResource(R.string.toolbar_primary_none)

    fun persist(next: ToolbarSelection) {
        selection = next
        prefs.selectedKeys.setValue(ToolbarConfigResolver.encodeToolbarSelection(next))
    }
    val pageTitle = stringResource(R.string.toolbar_top_editor)
    val primaryTitle = stringResource(R.string.toolbar_primary_button)
    val enabledTitle = stringResource(R.string.toolbar_enabled_title)
    val availableTitle = stringResource(R.string.toolbar_presets_title)
    val noPresets = stringResource(R.string.toolbar_no_presets)
    val selectedEmpty = stringResource(R.string.toolbar_selected_empty)
    val resetLabel = stringResource(R.string.toolbar_reset_follow_theme)

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "toolbar-top-primary") {
                ArrowPreference(
                    title = primaryTitle,
                    summary = primaryName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = { showPrimaryPicker = true },
                )
            }
            orderedSelectionSections(
                keyPrefix = "toolbar-top",
                enabledTitle = enabledTitle,
                availableTitle = availableTitle,
                availableEmpty = noPresets,
                selectedEmpty = selectedEmpty,
                items = items,
                selected = selection.buttons,
                onChange = { persist(selection.copy(buttons = it)) },
            )
            settingsSection(key = "toolbar-top-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.selectedKeys.setValue("")
                        selection = deriveToolbarSelection(keyList)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showPrimaryPicker) {
        val labels = listOf(stringResource(R.string.toolbar_primary_none)) + items.map { it.name }
        val selectedIndex = selection.primaryKey?.let { key ->
            items.indexOfFirst { it.id == key } + 1
        } ?: 0
        SingleChoiceDialog(
            title = stringResource(R.string.toolbar_primary_button),
            items = labels,
            selectedIndex = selectedIndex.coerceAtLeast(0),
            onDismiss = { showPrimaryPicker = false },
            onSelect = { index ->
                persist(selection.copy(primaryKey = if (index == 0) null else items.getOrNull(index - 1)?.id))
                showPrimaryPicker = false
            },
        )
    }
}

@Composable
fun ToolbarCandidatesEditorScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    var selection by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(
            ToolbarConfigResolver.parseCandidatesSelection(prefs.candidatesSelectedKeys.getValue())
                ?: deriveCandidatesSelection(keyList),
        )
    }
    val items = keyList.candidateBar.map { it.toOrderedItem() }

    fun persist(next: CandidatesSelection) {
        selection = next
        prefs.candidatesSelectedKeys.setValue(ToolbarConfigResolver.encodeCandidatesSelection(next))
    }
    val pageTitle = stringResource(R.string.toolbar_candidates_editor)
    val enabledTitle = stringResource(R.string.toolbar_enabled_title)
    val availableTitle = stringResource(R.string.toolbar_presets_title)
    val noPresets = stringResource(R.string.toolbar_no_presets)
    val selectedEmpty = stringResource(R.string.toolbar_selected_empty)
    val resetLabel = stringResource(R.string.toolbar_reset_follow_theme)

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            orderedSelectionSections(
                keyPrefix = "candidate-toolbar",
                enabledTitle = enabledTitle,
                availableTitle = availableTitle,
                availableEmpty = noPresets,
                selectedEmpty = selectedEmpty,
                items = items,
                selected = selection.buttons,
                onChange = { persist(selection.copy(buttons = it)) },
            )
            settingsSection(key = "candidate-toolbar-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.candidatesSelectedKeys.setValue("")
                        selection = deriveCandidatesSelection(keyList)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun ToolbarPopupEditorScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    val theme = ThemeManager.activeTheme
    var selection by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(
            ToolbarConfigResolver.parseCandidatesSelection(prefs.candidatesSelectedKeys.getValue())
                ?: deriveCandidatesSelection(keyList),
        )
    }
    val items = keyList.candidatePopup.map { it.toOrderedItem() }
    val popupTypes = remember(theme, selection.popupByType) {
        (theme.candidatesTool?.popupByType?.keys.orEmpty() + selection.popupByType.keys).distinct()
    }

    fun persist(next: CandidatesSelection) {
        selection = next
        prefs.candidatesSelectedKeys.setValue(ToolbarConfigResolver.encodeCandidatesSelection(next))
    }
    val pageTitle = stringResource(R.string.toolbar_popup_editor)
    val defaultPopupTitle = stringResource(R.string.toolbar_default_popup)
    val availableTitle = stringResource(R.string.toolbar_presets_title)
    val noPresets = stringResource(R.string.toolbar_no_presets)
    val selectedEmpty = stringResource(R.string.toolbar_selected_empty)
    val resetLabel = stringResource(R.string.toolbar_reset_follow_theme)
    val popupTitles = mutableMapOf<String, String>()
    for (type in popupTypes) {
        popupTitles[type] = popupTypeTitle(type)
    }

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            orderedSelectionSections(
                keyPrefix = "candidate-popup-default",
                enabledTitle = defaultPopupTitle,
                availableTitle = availableTitle,
                availableEmpty = noPresets,
                selectedEmpty = selectedEmpty,
                items = items,
                selected = selection.popup,
                onChange = { persist(selection.copy(popup = it)) },
            )
            popupTypes.forEach { type ->
                val typeTitle = popupTitles[type] ?: type
                orderedSelectionSections(
                    keyPrefix = "candidate-popup-$type",
                    enabledTitle = typeTitle,
                    availableTitle = availableTitle,
                    availableEmpty = noPresets,
                    selectedEmpty = selectedEmpty,
                    items = items,
                    selected = selection.popupByType[type].orEmpty(),
                    onChange = { ids ->
                        persist(selection.copy(popupByType = selection.popupByType + (type to ids)))
                    },
                )
            }
            settingsSection(key = "candidate-popup-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.candidatesSelectedKeys.setValue("")
                        selection = deriveCandidatesSelection(keyList)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun popupTypeTitle(type: String): String = when (type) {
    "pinned" -> stringResource(R.string.toolbar_popup_type_pinned)
    "user_phrase" -> stringResource(R.string.toolbar_popup_type_user_phrase)
    else -> stringResource(R.string.toolbar_popup_type_other, type)
}

@Composable
fun InputLiquidCategoriesScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().keyboard
    var categories by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(ThemeManager.activeLiquidKeyboards)
    }
    val items = categories.map { OrderedItem(id = it.id, name = it.name.ifBlank { it.id }) }
    var selected by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(parseLiquidCategoryOrder(prefs.liquidCategoryOrder.getValue(), items.map { it.id }))
    }
    fun persist(ids: List<String>) {
        selected = ids
        prefs.liquidCategoryOrder.setValue(encodeLiquidCategoryOrder(ids))
    }

    val pageTitle = stringResource(R.string.liquid_categories_title)
    val enabledTitle = stringResource(R.string.liquid_categories_enabled)
    val availableTitle = stringResource(R.string.liquid_categories_available)
    val noCategories = stringResource(R.string.liquid_categories_empty)
    val selectedEmpty = stringResource(R.string.liquid_categories_selected_empty)
    val resetLabel = stringResource(R.string.liquid_categories_reset)

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            orderedSelectionSections(
                keyPrefix = "liquid-categories",
                enabledTitle = enabledTitle,
                availableTitle = availableTitle,
                availableEmpty = noCategories,
                selectedEmpty = selectedEmpty,
                items = items,
                selected = selected,
                onChange = { persist(it) },
            )
            settingsSection(key = "liquid-categories-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.liquidCategoryOrder.setValue("")
                        selected = items.map { it.id }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun LazyListScope.orderedSelectionSections(
    keyPrefix: String,
    enabledTitle: String,
    availableTitle: String,
    availableEmpty: String,
    selectedEmpty: String,
    items: List<OrderedItem>,
    selected: List<String>,
    onChange: (List<String>) -> Unit,
) {
    val byId = items.associateBy { it.id }
    val available = items.filter { it.id !in selected }
    settingsSection(title = enabledTitle, key = "$keyPrefix-enabled") {
        if (selected.isEmpty()) {
            Text(
                text = selectedEmpty,
                modifier = Modifier.padding(16.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        selected.forEachIndexed { index, id ->
            if (index > 0) SettingsRowDivider()
            val item = byId[id] ?: OrderedItem(id = id, name = id)
            PresetRow(
                item = item,
                checked = true,
                onToggle = { onChange(selected.toMutableList().apply { removeAt(index) }) },
                onMoveUp = if (index > 0) {
                    {
                        onChange(
                            selected.toMutableList().apply {
                                val old = removeAt(index)
                                add(index - 1, old)
                            },
                        )
                    }
                } else {
                    null
                },
                onMoveDown = if (index < selected.lastIndex) {
                    {
                        onChange(
                            selected.toMutableList().apply {
                                val old = removeAt(index)
                                add(index + 1, old)
                            },
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
    settingsSection(title = availableTitle, key = "$keyPrefix-available") {
        if (available.isEmpty()) {
            Text(
                text = if (items.isEmpty()) availableEmpty else stringResource(R.string.selection_available_empty),
                modifier = Modifier.padding(16.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        var lastGroup: String? = null
        available.forEach { item ->
            val group = item.group.ifBlank { "" }
            if (group.isNotEmpty() && group != lastGroup) {
                lastGroup = group
                Text(
                    text = group,
                    modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 4.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            PresetRow(
                item = item,
                checked = false,
                onToggle = { onChange(selected + item.id) },
            )
        }
    }
}

@Composable
private fun PresetRow(
    item: OrderedItem,
    checked: Boolean,
    onToggle: () -> Unit,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = onToggle,
        )
        Text(
            text = item.name,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        if (onMoveUp != null || onMoveDown != null) {
            IconButton(onClick = { onMoveUp?.invoke() }, enabled = onMoveUp != null) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp).rotate(180f),
                )
            }
            IconButton(onClick = { onMoveDown?.invoke() }, enabled = onMoveDown != null) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun deriveToolbarSelection(keyList: KeyList): ToolbarSelection {
    val themeToolbar = ThemeManager.activeTheme.toolBar
    fun findId(action: ActionValue?): String? = action?.let { a -> keyList.toolbar.firstOrNull { it.action == a }?.id }
    return ToolbarSelection(
        primaryKey = findId(themeToolbar.primaryButton?.action),
        buttons = themeToolbar.buttons.mapNotNull { findId(it.action) },
    )
}

private fun deriveCandidatesSelection(keyList: KeyList): CandidatesSelection {
    val base = ThemeManager.activeTheme.candidatesTool
    fun findBarId(action: ActionValue?): String? = action?.let { a -> keyList.candidateBar.firstOrNull { it.action == a }?.id }
    fun findPopupId(action: ActionValue?, label: String): String? {
        if (action == null) return null
        val candidates = keyList.candidatePopup.filter { it.action == action }
        return candidates.firstOrNull { it.label == label || it.name == label }?.id
            ?: candidates.firstOrNull()?.id
    }
    val popupByType = base?.popupByType?.mapValues { (_, cfg) ->
        cfg.popup.mapNotNull { findPopupId(it.action, it.label) }
    }.orEmpty()
    return CandidatesSelection(
        buttons = base?.buttons?.mapNotNull { findBarId(it.action) }.orEmpty(),
        popup = base?.popup?.mapNotNull { findPopupId(it.action, it.label) }.orEmpty(),
        popupByType = popupByType,
    )
}

private fun parseLiquidCategoryOrder(raw: String, allIds: List<String>): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return allIds
    val ids = runCatching { kotlinx.serialization.json.Json.decodeFromString<List<String>>(trimmed) }.getOrNull()
    return ids?.filter { it in allIds } ?: allIds
}

private fun encodeLiquidCategoryOrder(ids: List<String>): String = kotlinx.serialization.json.Json.encodeToString(ListSerializer(String.serializer()), ids)
