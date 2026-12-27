/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import android.content.SharedPreferences
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.CandidatePopupType
import com.carlson.lyraime.data.theme.CandidatesSelection
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.data.theme.ToolbarSelection
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.KeyPreset
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.SettingsRowDivider
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows
import kotlinx.coroutines.launch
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
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private data class OrderedItem(
    val id: String,
    val name: String,
    val group: String = "",
    val icon: String = "",
    val optionIcons: List<String> = emptyList(),
)

private fun KeyPreset.toOrderedItem(): OrderedItem {
    val actionLabel = (action as? ActionValue.Spec)?.spec?.label.orEmpty()
    val labelIcon = actionLabel.firstOrNull { it.text.startsWith("ic@") }?.text.orEmpty()
    return OrderedItem(
        id = id,
        name = name.ifBlank { id },
        group = group,
        icon = icon.ifBlank { labelIcon },
        optionIcons = optionIcons,
    )
}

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
                ?: ToolbarConfigResolver.defaultToolbarSelection(),
        )
    }
    var showPrimaryPicker by remember { mutableStateOf(false) }
    val items = keyList.toolbar.map { it.toOrderedItem() }
    val primaryItem = selection.primaryKey?.let { id -> items.firstOrNull { it.id == id } }
    val primaryName = primaryItem?.name ?: selection.primaryKey ?: stringResource(R.string.toolbar_primary_none)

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
                    startAction = {
                        if (primaryItem != null && (primaryItem.icon.isNotBlank() || primaryItem.optionIcons.isNotEmpty())) {
                            Box(
                                modifier = Modifier.padding(end = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                PresetIconPreview(
                                    icon = primaryItem.icon,
                                    optionIcons = primaryItem.optionIcons,
                                    showSwitchButton = false,
                                )
                            }
                        } else {
                            DialogRowIcon(MiuixIcons.Symbol.Keyboard)
                        }
                    },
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
                selected = selection.buttons.asReversed(),
                onChange = { persist(selection.copy(buttons = it.asReversed())) },
            )
            settingsSection(key = "toolbar-top-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.selectedKeys.setValue("")
                        selection = ToolbarConfigResolver.defaultToolbarSelection()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showPrimaryPicker) {
        val noneLabel = stringResource(R.string.toolbar_primary_none)
        val cancelLabel = stringResource(android.R.string.cancel)
        OverlayDialog(
            show = true,
            title = primaryTitle,
            onDismissRequest = { showPrimaryPicker = false },
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            ) {
                item {
                    RadioButtonPreference(
                        title = noneLabel,
                        selected = selection.primaryKey == null,
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                        onClick = {
                            persist(selection.copy(primaryKey = null))
                            showPrimaryPicker = false
                        },
                    )
                }
                items(items, key = { it.id }) { item ->
                    RadioButtonPreference(
                        title = item.name,
                        selected = selection.primaryKey == item.id,
                        startAction = {
                            Box(
                                modifier = Modifier.padding(end = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (item.icon.isNotBlank() || item.optionIcons.isNotEmpty()) {
                                    PresetIconPreview(
                                        icon = item.icon,
                                        optionIcons = item.optionIcons,
                                        showSwitchButton = false,
                                    )
                                } else {
                                    DialogRowIcon(MiuixIcons.Symbol.Keyboard)
                                }
                            }
                        },
                        onClick = {
                            persist(selection.copy(primaryKey = item.id))
                            showPrimaryPicker = false
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            TextButton(
                text = cancelLabel,
                onClick = { showPrimaryPicker = false },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ToolbarCandidatesEditorScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    var selection by remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(
            ToolbarConfigResolver.parseCandidatesSelection(prefs.candidatesSelectedKeys.getValue())
                ?: ToolbarConfigResolver.deriveCandidatesSelection(keyList),
        )
    }
    val items = keyList.candidateBar.map { it.toOrderedItem() }

    fun persist(next: CandidatesSelection) {
        selection = next
        prefs.candidatesSelectedKeys.setValue(ToolbarConfigResolver.encodeCandidatesSelection(next))
    }
    val pageTitle = stringResource(R.string.toolbar_candidates_editor)
    val enabledTitle = stringResource(R.string.candidate_toolbar_enabled_title)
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
                        selection = ToolbarConfigResolver.deriveCandidatesSelection(keyList)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun loadCandidatesSelection(
    prefs: AppPrefs.Toolbar,
    keyList: KeyList,
): CandidatesSelection = ToolbarConfigResolver.parseCandidatesSelection(prefs.candidatesSelectedKeys.getValue())
    ?: ToolbarConfigResolver.deriveCandidatesSelection(keyList)

@Composable
private fun rememberCandidatesSelectionState(
    prefs: AppPrefs.Toolbar,
    keyList: KeyList,
): MutableState<CandidatesSelection> {
    val state = remember(ThemeManager.activeLayoutPackageId) {
        mutableStateOf(loadCandidatesSelection(prefs, keyList))
    }
    val delegate = prefs.candidatesSelectedKeys
    DisposableEffect(delegate.sharedPreferences, delegate.key, keyList) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPreferences, key ->
            if (key == null || key == delegate.key) {
                val raw = sharedPreferences.getString(delegate.key, "").orEmpty()
                state.value = ToolbarConfigResolver.parseCandidatesSelection(raw)
                    ?: ToolbarConfigResolver.deriveCandidatesSelection(keyList)
            }
        }
        delegate.sharedPreferences.registerOnSharedPreferenceChangeListener(listener)
        onDispose { delegate.sharedPreferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

@Composable
fun ToolbarPopupEditorScreen(
    onBack: () -> Unit,
    onOpenType: (String) -> Unit,
) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    val selectionState = rememberCandidatesSelectionState(prefs, keyList)
    var selection by selectionState
    val items = keyList.candidatePopup.map { it.toOrderedItem() }
    var showAddType by remember { mutableStateOf(false) }

    fun persist(next: CandidatesSelection) {
        selectionState.value = next
        prefs.candidatesSelectedKeys.setValue(ToolbarConfigResolver.encodeCandidatesSelection(next))
    }
    val pageTitle = stringResource(R.string.toolbar_popup_editor)
    val defaultPopupTitle = stringResource(R.string.toolbar_default_popup)
    val typesTitle = stringResource(R.string.toolbar_popup_types_title)
    val typesEmpty = stringResource(R.string.toolbar_popup_types_empty)
    val addTypeLabel = stringResource(R.string.toolbar_popup_add_type)
    val widthFollowDefault = stringResource(R.string.toolbar_popup_type_width_follow_default)
    val availableTitle = stringResource(R.string.toolbar_presets_title)
    val noPresets = stringResource(R.string.toolbar_no_presets)
    val selectedEmpty = stringResource(R.string.toolbar_selected_empty)
    val resetLabel = stringResource(R.string.toolbar_reset_follow_theme)
    val typeSummaries = mutableListOf<String>()
    for (entry in selection.popupTypes) {
        val widthText = if (entry.popupWidth > 0) {
            stringResource(R.string.toolbar_popup_type_width_value, entry.popupWidth)
        } else {
            widthFollowDefault
        }
        typeSummaries += stringResource(R.string.toolbar_popup_type_summary, entry.popup.size, widthText)
    }

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-popup-default-width") {
                PreferenceRows(
                    prefs,
                    includedKeys = setOf(AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH),
                )
            }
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
            settingsSection(title = typesTitle, key = "candidate-popup-types") {
                if (selection.popupTypes.isEmpty()) {
                    Text(
                        text = typesEmpty,
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    selection.popupTypes.forEachIndexed { index, entry ->
                        ArrowPreference(
                            title = entry.type,
                            summary = typeSummaries.getOrElse(index) { "" },
                            onClick = { onOpenType(entry.type) },
                        )
                    }
                }
                TextButton(
                    text = addTypeLabel,
                    onClick = { showAddType = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            settingsSection(key = "candidate-popup-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        prefs.candidatesSelectedKeys.setValue("")
                        prefs.candidatePopupWidth.setValue(ToolbarConfigResolver.DEFAULT_CANDIDATE_POPUP_WIDTH)
                        selectionState.value = ToolbarConfigResolver.deriveCandidatesSelection(keyList)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showAddType) {
        TextInputDialog(
            title = addTypeLabel,
            initial = "",
            onDismiss = { showAddType = false },
            onConfirm = { raw ->
                val type = raw.trim()
                if (type.isNotEmpty() && selection.popupTypes.none { it.type == type }) {
                    persist(
                        selection.copy(
                            popupTypes = selection.popupTypes + CandidatePopupType(type = type),
                        ),
                    )
                    showAddType = false
                    onOpenType(type)
                } else {
                    showAddType = false
                }
            },
        )
    }
}

@Composable
fun ToolbarPopupTypeScreen(
    type: String,
    onBack: () -> Unit,
) {
    val prefs = AppPrefs.defaultInstance().toolbar
    val keyList = ThemeManager.activeKeyList
    val selectionState = rememberCandidatesSelectionState(prefs, keyList)
    var selection by selectionState
    val entry = selection.popupTypes.firstOrNull { it.type == type }
    val items = keyList.candidatePopup.map { it.toOrderedItem() }
    val pageTitle = stringResource(R.string.toolbar_popup_type_page_title, type)
    var showDeleteDialog by remember { mutableStateOf(false) }

    fun persist(next: CandidatesSelection) {
        selectionState.value = next
        prefs.candidatesSelectedKeys.setValue(ToolbarConfigResolver.encodeCandidatesSelection(next))
    }

    if (entry == null) {
        val missingText = stringResource(R.string.toolbar_popup_type_missing)
        SettingsPage(title = pageTitle, onBack = onBack) { padding ->
            SettingsList(padding) {
                settingsSection(key = "candidate-popup-type-missing") {
                    Text(
                        text = missingText,
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        return
    }

    val widthTitle = stringResource(R.string.toolbar_popup_type_width)
    val widthFollowDefault = stringResource(R.string.toolbar_popup_type_width_follow_default)
    val defaultPopupWidth = prefs.candidatePopupWidth.getValue()
    val initialWidth = entry.popupWidth.takeIf { it > 0 } ?: defaultPopupWidth
    var sliderWidth by remember(entry.type, entry.popupWidth, defaultPopupWidth) {
        mutableFloatStateOf(initialWidth.toFloat())
    }
    val displayWidth = sliderWidth.roundToInt().coerceIn(
        AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MIN,
        AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MAX,
    )
    val widthValueText = if (entry.popupWidth <= 0 && sliderWidth == defaultPopupWidth.toFloat()) {
        stringResource(R.string.toolbar_popup_type_width_follow_default_value, defaultPopupWidth)
    } else {
        stringResource(R.string.toolbar_popup_type_width_value, displayWidth)
    }
    val deleteLabel = stringResource(R.string.toolbar_popup_type_delete)
    val deleteConfirmMessage = stringResource(R.string.toolbar_popup_type_delete_confirm, entry.type)
    val menuTitle = stringResource(R.string.toolbar_popup_type_menu_title, entry.type)
    val availableTitle = stringResource(R.string.toolbar_presets_title)
    val noPresets = stringResource(R.string.toolbar_no_presets)
    val selectedEmpty = stringResource(R.string.toolbar_selected_empty)

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-popup-type-settings") {
                SliderPreference(
                    title = widthTitle,
                    valueText = widthValueText,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    value = sliderWidth,
                    onValueChange = { sliderWidth = it },
                    onValueChangeFinished = {
                        val rounded = sliderWidth.roundToInt().coerceIn(
                            AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MIN,
                            AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MAX,
                        )
                        sliderWidth = rounded.toFloat()
                        val updated = selection.popupTypes.map {
                            if (it.type == entry.type) it.copy(popupWidth = rounded) else it
                        }
                        persist(selection.copy(popupTypes = updated))
                    },
                    valueRange = AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MIN.toFloat()..AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MAX.toFloat(),
                    steps = AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MAX -
                        AppPrefs.Toolbar.CANDIDATE_POPUP_WIDTH_MIN - 1,
                )
                if (entry.popupWidth > 0) {
                    TextButton(
                        text = widthFollowDefault,
                        onClick = {
                            sliderWidth = defaultPopupWidth.toFloat()
                            val updated = selection.popupTypes.map {
                                if (it.type == entry.type) it.copy(popupWidth = 0) else it
                            }
                            persist(selection.copy(popupTypes = updated))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            orderedSelectionSections(
                keyPrefix = "candidate-popup-type-${entry.type}",
                enabledTitle = menuTitle,
                availableTitle = availableTitle,
                availableEmpty = noPresets,
                selectedEmpty = selectedEmpty,
                items = items,
                selected = entry.popup,
                onChange = { ids ->
                    val updated = selection.popupTypes.map {
                        if (it.type == entry.type) it.copy(popup = ids) else it
                    }
                    persist(selection.copy(popupTypes = updated))
                },
            )
            settingsSection(key = "candidate-popup-type-delete") {
                TextButton(
                    text = deleteLabel,
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showDeleteDialog) {
        ConfirmDialog(
            title = deleteLabel,
            message = deleteConfirmMessage,
            confirmText = deleteLabel,
            onConfirm = {
                persist(selection.copy(popupTypes = selection.popupTypes.filterNot { it.type == entry.type }))
                onBack()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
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
        } else {
            ReorderablePresetRows(
                selected = selected,
                byId = byId,
                onChange = onChange,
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
                modifier = Modifier.heightIn(min = 55.dp),
            )
        }
    }
}

@Composable
private fun ReorderablePresetRows(
    selected: List<String>,
    byId: Map<String, OrderedItem>,
    onChange: (List<String>) -> Unit,
) {
    val order = remember { mutableStateListOf(*selected.toTypedArray()) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val latestOnChange = rememberUpdatedState(onChange)
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fallbackHeight = with(density) { 52.dp.toPx() }

    LaunchedEffect(selected, draggingId) {
        if (draggingId == null && order != selected) {
            order.clear()
            order.addAll(selected)
        }
    }

    fun move(from: Int, to: Int) {
        if (from !in order.indices || to !in order.indices) return
        val item = order.removeAt(from)
        order.add(to, item)
        latestOnChange.value(order.toList())
    }

    fun settleDrag() {
        val remaining = dragOffset
        if (remaining == 0f) {
            draggingId = null
            return
        }
        scope.launch {
            animate(
                initialValue = remaining,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ ->
                dragOffset = value
            }
            draggingId = null
            dragOffset = 0f
        }
    }

    LookaheadScope {
        Column {
            order.forEachIndexed { index, id ->
                if (index > 0) SettingsRowDivider()
                key(id) {
                    val item = byId[id] ?: OrderedItem(id = id, name = id)
                    val isDragging = draggingId == id
                    PresetRow(
                        item = item,
                        checked = true,
                        onToggle = {
                            order.remove(id)
                            latestOnChange.value(order.toList())
                        },
                        onMoveUp = if (index > 0) {
                            { move(index, index - 1) }
                        } else {
                            null
                        },
                        onMoveDown = if (index < order.lastIndex) {
                            { move(index, index + 1) }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .then(
                                if (isDragging) {
                                    Modifier
                                } else {
                                    Modifier.animateBounds(lookaheadScope = this@LookaheadScope)
                                },
                            )
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffset else 0f
                                alpha = if (isDragging) 0.92f else 1f
                            }
                            .onGloballyPositioned { coords ->
                                heights[id] = coords.size.height
                            }
                            .pointerInput(id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingId = id
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingId != id) return@detectDragGesturesAfterLongPress
                                        val currentIndex = order.indexOf(id)
                                        if (currentIndex < 0) return@detectDragGesturesAfterLongPress
                                        var offset = dragOffset + dragAmount.y
                                        if (offset > 0f && currentIndex < order.lastIndex) {
                                            val nextId = order[currentIndex + 1]
                                            val height = (heights[nextId] ?: fallbackHeight.toInt()).toFloat()
                                            if (offset >= height * 0.45f) {
                                                order.removeAt(currentIndex)
                                                order.add(currentIndex + 1, id)
                                                latestOnChange.value(order.toList())
                                                offset -= height
                                            }
                                        } else if (offset < 0f && currentIndex > 0) {
                                            val prevId = order[currentIndex - 1]
                                            val height = (heights[prevId] ?: fallbackHeight.toInt()).toFloat()
                                            if (offset <= -height * 0.45f) {
                                                order.removeAt(currentIndex)
                                                order.add(currentIndex - 1, id)
                                                latestOnChange.value(order.toList())
                                                offset += height
                                            }
                                        }
                                        dragOffset = offset
                                    },
                                    onDragEnd = { settleDrag() },
                                    onDragCancel = {
                                        dragOffset = 0f
                                        draggingId = null
                                    },
                                )
                            },
                    )
                }
            }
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            onClick = null,
        )
        val iconState = rememberPresetIconState(item.icon, item.optionIcons)
        if (iconState.selectedToken != null) {
            Box(
                modifier = Modifier.padding(start = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                PresetIconTokenPreview(token = iconState.selectedToken.orEmpty())
            }
        }
        Text(
            text = item.name,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        PresetIconSwitchButton(state = iconState)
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

private fun parseLiquidCategoryOrder(raw: String, allIds: List<String>): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return allIds
    val ids = runCatching { kotlinx.serialization.json.Json.decodeFromString<List<String>>(trimmed) }.getOrNull()
    return ids?.filter { it in allIds } ?: allIds
}

private fun encodeLiquidCategoryOrder(ids: List<String>): String = kotlinx.serialization.json.Json.encodeToString(ListSerializer(String.serializer()), ids)
