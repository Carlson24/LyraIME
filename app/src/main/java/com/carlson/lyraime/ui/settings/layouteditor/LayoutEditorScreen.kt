/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.AppPrefs.Keyboard.LayoutEditorLongPressAction
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.LayoutEditorStore
import com.carlson.lyraime.data.theme.ThemeItem
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.ActionValueSerializer
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.KeyActions
import com.carlson.lyraime.data.theme.model.KeyOffsets
import com.carlson.lyraime.data.theme.model.LayoutPackage
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.data.theme.themeJsonFormat
import com.carlson.lyraime.ime.keyboard.PreviewLongPressBehavior
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.SettingsRowDivider
import com.carlson.lyraime.ui.compose.components.SettingsValueRow
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.settings.ConfirmDialog
import com.carlson.lyraime.ui.settings.SingleChoiceDialog
import com.carlson.lyraime.ui.settings.TextInputDialog
import com.carlson.lyraime.ui.settings.themeeditor.EditorChoiceRow
import com.carlson.lyraime.ui.settings.themeeditor.EditorColorRow
import com.carlson.lyraime.ui.settings.themeeditor.EditorFloatRow
import com.carlson.lyraime.ui.settings.themeeditor.EditorIntRow
import com.carlson.lyraime.ui.settings.themeeditor.EditorTextRow
import com.carlson.lyraime.ui.settings.themeeditor.PreviewFrame
import com.carlson.lyraime.ui.settings.themeeditor.PreviewTopBarMode
import com.carlson.lyraime.ui.settings.themeeditor.ThemeFullscreenPreview
import com.carlson.lyraime.ui.settings.themeeditor.ThemeKeyboardPreview
import com.carlson.lyraime.ui.settings.themeeditor.resolvePreviewSwatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val layoutFallbackScheme =
    ColorScheme(
        id = "default",
        name = "Default",
        appearance = "light",
        colors = mapOf(
            "text_color" to "#000000",
            "back_color" to "#FFFFFF",
        ),
    )

private enum class LayoutEditorTab(
    @StringRes val titleRes: Int,
) {
    PACKAGE(R.string.layout_editor_tab_package),
    KEYBOARD(R.string.layout_editor_tab_keyboard),
    ROWS(R.string.layout_editor_tab_rows),
}

private enum class KeyEditorTab(
    @StringRes val titleRes: Int,
) {
    BASIC(R.string.layout_editor_key_tab_basic),
    LABELS(R.string.layout_editor_key_tab_labels),
    ACTIONS(R.string.layout_editor_key_tab_actions),
    COLORS(R.string.layout_editor_key_tab_colors),
    OVERRIDES(R.string.layout_editor_key_tab_overrides),
}

@Stable
private class LayoutEditorState(
    val sourceId: String,
    initialPackage: LayoutPackage,
    initialTargetId: String?,
) {
    var pkg by mutableStateOf(initialPackage)
    var savedPkg by mutableStateOf(initialPackage)
    var targetId by mutableStateOf(initialTargetId)
    var revision by mutableIntStateOf(0)

    val dirty: Boolean get() = pkg != savedPkg

    fun edit(transform: (LayoutPackage) -> LayoutPackage) {
        val next = transform(pkg)
        if (next != pkg) {
            pkg = next
            revision++
        }
    }

    fun resetEdits() {
        pkg = savedPkg
        revision++
    }

    fun markSaved(saved: LayoutPackage, id: String) {
        pkg = saved
        savedPkg = saved
        targetId = id
        revision++
    }
}

private enum class LayoutActionSlot(
    @StringRes val labelRes: Int,
) {
    CLICK(R.string.layout_editor_action_click),
    LONG_CLICK(R.string.layout_editor_action_long_click),
    DOUBLE_CLICK(R.string.layout_editor_action_double_click),
    COMBO(R.string.layout_editor_action_combo),
    EXTRA(R.string.layout_editor_action_extra),
    SWIPE_UP(R.string.layout_editor_action_swipe_up),
    SWIPE_DOWN(R.string.layout_editor_action_swipe_down),
    SWIPE_LEFT(R.string.layout_editor_action_swipe_left),
    SWIPE_RIGHT(R.string.layout_editor_action_swipe_right),
    COMPOSING(R.string.layout_editor_action_composing),
    HAS_MENU(R.string.layout_editor_action_has_menu),
    PAGING(R.string.layout_editor_action_paging),
    ASCII(R.string.layout_editor_action_ascii),
    ;

    fun get(actions: KeyActions): ActionValue? = when (this) {
        CLICK -> actions.click
        LONG_CLICK -> actions.longClick
        DOUBLE_CLICK -> actions.doubleClick
        COMBO -> actions.combo
        EXTRA -> actions.extra
        SWIPE_UP -> actions.swipe.up
        SWIPE_DOWN -> actions.swipe.down
        SWIPE_LEFT -> actions.swipe.left
        SWIPE_RIGHT -> actions.swipe.right
        COMPOSING -> actions.state.composing
        HAS_MENU -> actions.state.hasMenu
        PAGING -> actions.state.paging
        ASCII -> actions.state.ascii
    }

    fun set(actions: KeyActions, value: ActionValue?): KeyActions = when (this) {
        CLICK -> actions.copy(click = value)
        LONG_CLICK -> actions.copy(longClick = value)
        DOUBLE_CLICK -> actions.copy(doubleClick = value)
        COMBO -> actions.copy(combo = value)
        EXTRA -> actions.copy(extra = value)
        SWIPE_UP -> actions.copy(swipe = actions.swipe.copy(up = value))
        SWIPE_DOWN -> actions.copy(swipe = actions.swipe.copy(down = value))
        SWIPE_LEFT -> actions.copy(swipe = actions.swipe.copy(left = value))
        SWIPE_RIGHT -> actions.copy(swipe = actions.swipe.copy(right = value))
        COMPOSING -> actions.copy(state = actions.state.copy(composing = value))
        HAS_MENU -> actions.copy(state = actions.state.copy(hasMenu = value))
        PAGING -> actions.copy(state = actions.state.copy(paging = value))
        ASCII -> actions.copy(state = actions.state.copy(ascii = value))
    }
}

private fun actionValueSummary(context: Context, action: ActionValue?): String {
    if (action == null) return context.getString(R.string.theme_editor_unset)
    return when (action) {
        is ActionValue.Direct -> action.token.ifBlank { context.getString(R.string.layout_editor_action_clear) }

        is ActionValue.Spec -> {
            val spec = action.spec
            buildList {
                if (spec.send.isNotBlank()) add("send=${spec.send}")
                if (spec.command.isNotBlank()) add("command=${spec.command}")
                if (spec.option.isNotBlank()) add("option=${spec.option}")
                if (spec.select.isNotBlank()) add("select=${spec.select}")
                if (spec.toggle.isNotBlank()) add("toggle=${spec.toggle}")
                if (spec.commit.isNotBlank()) add("commit=${spec.commit}")
                if (spec.text.isNotBlank()) add("text=${spec.text}")
                if (spec.popupLabel.isNotBlank()) add("popup=${spec.popupLabel}")
                if (spec.states.isNotEmpty()) add("states=${spec.states.joinToString("/")}")
            }.joinToString(" ").ifBlank { context.getString(R.string.layout_editor_action_spec_fallback) }
        }
    }
}

private fun actionToLine(action: ActionValue): String = when (action) {
    is ActionValue.Direct -> action.token
    is ActionValue.Spec -> themeJsonFormat.encodeToString(ActionValueSerializer, action)
}

private fun lineToAction(line: String): ActionValue? {
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.startsWith("{") || trimmed.startsWith("\"")) {
        runCatching { themeJsonFormat.decodeFromString(ActionValueSerializer, trimmed) }
            .onSuccess { return it }
    }
    return ActionValue.Direct(trimmed)
}

private fun keySummary(
    key: TextKeyboard.TextKey,
    enterLabel: String,
    schemaName: String,
): String {
    if (key.spacer) return "spacer"
    val label = labelText(resolveLabelPlaceholders(key.label, enterLabel, schemaName))
        .takeIf { it.isNotBlank() }
    if (label != null) return label
    return when (val click = key.actions.click) {
        is ActionValue.Direct -> click.token
        is ActionValue.Spec -> click.spec.send.ifBlank { click.spec.command.ifBlank { "Spec" } }
        null -> ""
    }
}

@Composable
fun LayoutEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<LayoutEditorState?>(null) }
    var selectedKeyboardId by remember { mutableStateOf("") }
    var selectedKeyPath by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var selectedAction by remember { mutableStateOf<LayoutActionSlot?>(null) }
    var previewExpanded by remember { mutableStateOf(true) }
    var selectedEditorTab by rememberSaveable { mutableIntStateOf(0) }
    val layoutTabStates = remember { List(LayoutEditorTab.entries.size) { LazyListState() } }
    var showFullscreen by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showSaveAs by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showKeyboardPicker by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showLongPressBehaviorDialog by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showTopBarPicker by remember { mutableStateOf(false) }
    var previewTopBarMode by remember { mutableStateOf(PreviewTopBarMode.TOOLBAR) }
    var themeItems by remember { mutableStateOf<List<ThemeItem>>(emptyList()) }
    var previewThemeVersion by remember { mutableIntStateOf(0) }
    var previewColorVersion by remember { mutableIntStateOf(0) }
    val editorPrefs = remember { AppPrefs.defaultInstance().keyboard }
    var longPressAction by remember {
        mutableStateOf(editorPrefs.layoutEditorLongPressAction.getValue())
    }
    var dragState by remember { mutableStateOf<KeyDragState?>(null) }
    var rowMenuFor by remember { mutableStateOf<Int?>(null) }
    var keyMenuFor by remember { mutableStateOf<EditorKeyPath?>(null) }
    var previewKeyMenu by remember { mutableStateOf<EditorKeyPath?>(null) }
    var pendingDeleteRow by remember { mutableStateOf<Int?>(null) }
    var overlayRootOffset by remember { mutableStateOf(Offset.Zero) }
    var viewportRootBounds by remember { mutableStateOf<Rect?>(null) }
    val rowBounds = remember { mutableStateMapOf<Int, Rect>() }
    val keyBounds = remember { mutableStateMapOf<EditorKeyPath, Rect>() }
    val rowsListState = layoutTabStates[LayoutEditorTab.ROWS.ordinal]
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val previewTheme = remember(previewThemeVersion) { ThemeManager.activeTheme }
    val previewScheme = remember(previewTheme, previewThemeVersion, previewColorVersion) {
        ColorManager.activeColorSchemeOrNull
            ?: previewTheme.colorSchemes.firstOrNull()
            ?: layoutFallbackScheme
    }
    val previewThemeId = remember(previewThemeVersion) { ThemeManager.activeAppearance.themeId }
    val schemaDisplayName = RimeDaemon.getFirstSessionOrNull()?.run {
        statusCached.schemaName.ifEmpty {
            schemaCached.schemaId.takeIf { it.isNotEmpty() && it != ".default" } ?: ""
        }
    }.orEmpty().ifBlank { context.getString(R.string.stats_unknown_schema) }
    val previewThemeName =
        themeItems.firstOrNull { it.configId == previewThemeId }?.name?.takeIf { it.isNotBlank() }
            ?: previewTheme.name.takeIf { it.isNotBlank() }
            ?: previewThemeId
    val previewColorName =
        previewTheme.colorSchemes.firstOrNull { it.id == previewScheme.id }?.name?.takeIf { it.isNotBlank() }
            ?: previewScheme.id

    LaunchedEffect(Unit) {
        themeItems = withContext(Dispatchers.IO) { ThemeManager.getAllThemes() }
    }

    LaunchedEffect(Unit) {
        val sourceId = ThemeManager.activeLayoutPackageId.ifBlank {
            AppPrefs.defaultInstance().keyboard.layoutPackage.getValue().ifBlank {
                AppPrefs.Keyboard.DEFAULT_LAYOUT_PACKAGE
            }
        }
        runCatching {
            withContext(Dispatchers.IO) { LayoutEditorStore.loadForEditing(sourceId) }
        }.onSuccess { pkg ->
            val managed = LayoutEditorStore.isEditorManaged(sourceId)
            state = LayoutEditorState(sourceId, pkg, if (managed) sourceId else null)
            selectedKeyboardId = if ("default" in pkg.keyboards) {
                "default"
            } else {
                pkg.keyboards.keys.sorted().firstOrNull().orEmpty()
            }
        }.onFailure { error ->
            loadError = error.message ?: error.javaClass.simpleName
        }
        loading = false
    }

    val currentState = state
    if (loading) {
        SettingsPage(title = stringResource(R.string.layout_editor), onBack = onBack) {
            Text(
                text = stringResource(R.string.layout_editor_loading),
                modifier = Modifier.padding(24.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    if (currentState == null) {
        SettingsPage(title = stringResource(R.string.layout_editor), onBack = onBack) {
            Column(Modifier.padding(24.dp)) {
                Text(
                    text = context.getString(R.string.layout_editor_load_failed, loadError.orEmpty()),
                    color = MiuixTheme.colorScheme.error,
                )
                Spacer(Modifier.padding(top = 12.dp))
                TextButton(text = context.getString(R.string.theme_editor_back), onClick = onBack)
            }
        }
        return
    }

    val pkg = currentState.pkg
    val keyboardIds = remember(pkg.keyboards.keys) {
        pkg.keyboards.keys.sortedWith(compareBy<String> { it != "default" }.thenBy { it })
    }
    val safeKeyboardId = selectedKeyboardId.takeIf { it in pkg.keyboards } ?: keyboardIds.firstOrNull().orEmpty()
    val keyboard = pkg.keyboards[safeKeyboardId]
    val selectedKey = selectedKeyPath?.let { (row, column) ->
        keyboard?.rows?.getOrNull(row)?.keys?.getOrNull(column)
    }
    val effectiveKeyPath = selectedKeyPath?.takeIf { selectedKey != null }
    val longPressOptions = remember { LayoutEditorLongPressAction.entries.toList() }

    fun longPressLabel(action: LayoutEditorLongPressAction): String = context.getString(
        when (action) {
            LayoutEditorLongPressAction.POPUP_MENU -> R.string.layout_editor_long_press_menu
            LayoutEditorLongPressAction.DRAG_SORT -> R.string.layout_editor_long_press_drag
            LayoutEditorLongPressAction.NONE -> R.string.layout_editor_long_press_none
        },
    )

    val previewLongPressBehavior = when (longPressAction) {
        LayoutEditorLongPressAction.POPUP_MENU -> PreviewLongPressBehavior.MENU
        LayoutEditorLongPressAction.DRAG_SORT -> PreviewLongPressBehavior.DRAG
        LayoutEditorLongPressAction.NONE -> PreviewLongPressBehavior.NONE
    }

    fun showError(error: Throwable) {
        Toast.makeText(context, error.message ?: error.javaClass.simpleName, Toast.LENGTH_LONG).show()
    }

    fun selectPreviewTheme(themeId: String) {
        runCatching { ThemeManager.selectTheme(themeId) }.onSuccess {
            previewThemeVersion++
        }.onFailure(::showError)
    }

    fun selectPreviewColorScheme(scheme: ColorScheme) {
        runCatching { ColorManager.setColorScheme(scheme) }.onSuccess {
            previewColorVersion++
        }.onFailure(::showError)
    }

    fun applyPackage(transform: (LayoutPackage) -> LayoutPackage) {
        runCatching { currentState.edit(transform) }.onFailure(::showError)
    }

    fun updateKeyboard(transform: (TextKeyboard) -> TextKeyboard) {
        val id = safeKeyboardId
        applyPackage { current ->
            val config = current.keyboards[id] ?: return@applyPackage current
            current.copy(keyboards = current.keyboards + (id to transform(config)))
        }
    }

    fun updateRow(
        rowIndex: Int,
        transform: (TextKeyboard, com.carlson.lyraime.data.theme.model.KeyboardRow) -> TextKeyboard,
    ) {
        updateKeyboard { kb ->
            if (rowIndex !in kb.rows.indices) return@updateKeyboard kb
            transform(kb, kb.rows[rowIndex])
        }
    }

    fun updateKey(
        rowIndex: Int,
        keyIndex: Int,
        transform: (TextKeyboard.TextKey) -> TextKeyboard.TextKey,
    ) {
        updateRow(rowIndex) { kb, row ->
            if (keyIndex !in row.keys.indices) return@updateRow kb
            val keys = row.keys.toMutableList()
            keys[keyIndex] = transform(keys[keyIndex])
            val rows = kb.rows.toMutableList()
            rows[rowIndex] = row.copy(keys = keys)
            kb.copy(rows = rows)
        }
    }

    fun updatePathKey(transform: (TextKeyboard.TextKey) -> TextKeyboard.TextKey) {
        val path = effectiveKeyPath ?: return
        updateKey(path.first, path.second, transform)
    }

    fun closeKeyMenus() {
        keyMenuFor = null
        previewKeyMenu = null
    }

    fun handlePreviewKeyClick(key: com.carlson.lyraime.ime.keyboard.Key) {
        selectedKeyPath = key.row to key.layoutColumn
        selectedAction = null
        showFullscreen = false
        closeKeyMenus()
    }

    fun handlePreviewKeyLongClick(key: com.carlson.lyraime.ime.keyboard.Key) {
        showFullscreen = false
        keyMenuFor = null
        previewKeyMenu = EditorKeyPath(key.row, key.layoutColumn)
    }

    fun moveKeyFromPreview(
        fromRow: Int,
        fromKey: Int,
        toRow: Int,
        insertIndex: Int,
    ) {
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        val result =
            currentKeyboard.moveKeyResult(
                fromRow = fromRow,
                fromKey = fromKey,
                toRow = toRow,
                insertIndex = insertIndex,
            ) ?: return
        updateKeyboard { result.keyboard }
        val selected = selectedKeyPath
        if (selected != null) {
            selectedKeyPath = result.row to result.key
        }
        selectedAction = null
        rowMenuFor = null
        closeKeyMenus()
    }

    fun insertKeyAtPath(
        path: EditorKeyPath,
        insertionIndex: Int,
    ) {
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        val row = currentKeyboard.rows.getOrNull(path.row) ?: return
        val index = insertionIndex.coerceIn(0, row.keys.size)
        updateKeyboard { it.insertKeyAt(path.row, index) }
        selectedKeyPath = path.row to index
        selectedAction = null
        closeKeyMenus()
    }

    fun duplicateKeyAtPath(path: EditorKeyPath) {
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        if (currentKeyboard.rows.getOrNull(path.row)?.keys?.getOrNull(path.key) == null) return
        updateKeyboard { it.duplicateKeyAt(path.row, path.key) }
        selectedKeyPath = path.row to (path.key + 1)
        selectedAction = null
        closeKeyMenus()
    }

    fun deleteKeyAtPath(path: EditorKeyPath) {
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        if (currentKeyboard.rows.getOrNull(path.row)?.keys?.getOrNull(path.key) == null) return
        updateKeyboard { it.deleteKeyAt(path.row, path.key) }
        val selected = selectedKeyPath
        if (selected != null && selected.first == path.row) {
            selectedKeyPath = when {
                selected.second == path.key -> null
                selected.second > path.key -> selected.first to (selected.second - 1)
                else -> selected
            }
            if (selectedKeyPath == null) selectedAction = null
        }
        closeKeyMenus()
    }

    fun editKeyAtPath(path: EditorKeyPath) {
        selectedKeyPath = path.row to path.key
        selectedAction = null
        closeKeyMenus()
    }

    fun insertRowAt(insertionIndex: Int) {
        updateKeyboard { it.insertRowAt(insertionIndex) }
        selectedKeyPath = null
        selectedAction = null
        rowMenuFor = null
    }

    fun duplicateRowAt(rowIndex: Int) {
        updateKeyboard { it.duplicateRowAt(rowIndex) }
        selectedKeyPath = null
        selectedAction = null
        rowMenuFor = null
    }

    fun moveRowAt(
        fromIndex: Int,
        toIndex: Int,
    ) {
        updateKeyboard { it.moveRow(fromIndex, toIndex) }
        selectedKeyPath = null
        selectedAction = null
        rowMenuFor = null
    }

    fun deleteRowAt(rowIndex: Int) {
        updateKeyboard { it.deleteRowAt(rowIndex) }
        val selected = selectedKeyPath
        selectedKeyPath = when {
            selected == null -> null
            selected.first == rowIndex -> null
            selected.first > rowIndex -> (selected.first - 1) to selected.second
            else -> selected
        }
        selectedAction = null
        rowMenuFor = null
        keyMenuFor = null
        previewKeyMenu = null
        dragState = null
    }

    fun startKeyDrag(
        source: EditorKeyPath,
        pointer: Offset,
    ) {
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        val key = currentKeyboard.rows.getOrNull(source.row)?.keys?.getOrNull(source.key) ?: return
        rowMenuFor = null
        closeKeyMenus()
        val target = computeKeyDropTarget(pointer, currentKeyboard.rows, rowBounds, keyBounds)
        val title = keySummary(
            key,
            previewTheme.generalStyle.enterLabel.default,
            schemaDisplayName,
        ).ifBlank {
            context.getString(R.string.layout_editor_key_column, source.key + 1)
        }
        dragState = KeyDragState(source, pointer, title, target)
    }

    fun updateKeyDrag(dragAmount: Offset) {
        val current = dragState ?: return
        val pointer = current.pointer + dragAmount
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        val target = computeKeyDropTarget(pointer, currentKeyboard.rows, rowBounds, keyBounds)
        if (target != current.target) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        dragState = current.copy(pointer = pointer, target = target)
    }

    fun finishKeyDrag() {
        val current = dragState ?: return
        dragState = null
        val target = current.target ?: return
        val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId] ?: return
        val result =
            currentKeyboard.moveKeyResult(
                fromRow = current.source.row,
                fromKey = current.source.key,
                toRow = target.row,
                insertIndex = target.index,
            ) ?: return
        updateKeyboard { result.keyboard }
        selectedKeyPath = null
        selectedAction = null
        rowMenuFor = null
        closeKeyMenus()
    }

    fun cancelKeyDrag() {
        dragState = null
    }

    LaunchedEffect(safeKeyboardId) {
        rowBounds.clear()
        keyBounds.clear()
    }

    LaunchedEffect(dragState != null) {
        if (dragState == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        val maxStep = with(density) { 12.dp.toPx() }
        while (dragState != null) {
            val current = dragState ?: break
            val viewport = viewportRootBounds
            if (viewport != null) {
                val y = current.pointer.y
                val delta = when {
                    y < viewport.top + edge -> {
                        val ratio = ((viewport.top + edge - y) / edge).coerceIn(0f, 1f)
                        -ratio * maxStep
                    }

                    y > viewport.bottom - edge -> {
                        val ratio = ((y - (viewport.bottom - edge)) / edge).coerceIn(0f, 1f)
                        ratio * maxStep
                    }

                    else -> 0f
                }
                if (delta != 0f) {
                    rowsListState.scrollBy(delta)
                    val currentKeyboard = currentState.pkg.keyboards[safeKeyboardId]
                    if (currentKeyboard != null) {
                        val target = computeKeyDropTarget(current.pointer, currentKeyboard.rows, rowBounds, keyBounds)
                        if (target != dragState?.target) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        dragState = dragState?.copy(target = target)
                    }
                }
            }
            withFrameNanos { }
        }
    }

    fun save(asNewId: String? = null) {
        if (saving) return
        val isNewTarget = asNewId != null || currentState.targetId == null
        val requestedId = when {
            asNewId != null -> asNewId
            currentState.targetId != null -> currentState.targetId!!
            else -> LayoutEditorStore.suggestCopyId(currentState.sourceId)
        }
        if (!LayoutEditorStore.isValidId(requestedId)) {
            Toast.makeText(
                context,
                context.getString(R.string.layout_editor_invalid_id, requestedId),
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        var pkgToSave = currentState.pkg
        if (asNewId == null && currentState.targetId == null) {
            val suffix = context.getString(R.string.theme_editor_copy_suffix)
            if (pkgToSave.name.isNotBlank() && !pkgToSave.name.endsWith(suffix)) {
                pkgToSave = pkgToSave.copy(name = pkgToSave.name + suffix)
            }
        }
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                LayoutEditorStore.saveLayoutPackage(
                    sourceId = currentState.sourceId,
                    targetId = requestedId,
                    pkg = pkgToSave,
                    overwrite = !isNewTarget,
                )
            }
            result.onSuccess {
                currentState.markSaved(pkgToSave, requestedId)
                val applyError = withContext(Dispatchers.IO) {
                    runCatching {
                        if (requestedId == ThemeManager.activeLayoutPackageId) {
                            ThemeManager.reloadLayoutPackage()
                        } else {
                            ThemeManager.selectLayoutPackage(requestedId)
                        }
                    }.exceptionOrNull()
                }
                if (applyError != null) {
                    Toast.makeText(
                        context,
                        context.getString(R.string.layout_editor_switch_failed, applyError.message.orEmpty()),
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    Toast.makeText(
                        context,
                        context.getString(R.string.layout_editor_saved_applied, requestedId),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }.onFailure { error ->
                Toast.makeText(
                    context,
                    context.getString(R.string.layout_editor_save_failed, error.message.orEmpty()),
                    Toast.LENGTH_LONG,
                ).show()
            }
            saving = false
        }
    }

    BackHandler(enabled = selectedAction != null) { selectedAction = null }
    BackHandler(enabled = selectedAction == null && effectiveKeyPath != null) { selectedKeyPath = null }
    BackHandler(enabled = selectedAction == null && effectiveKeyPath == null && currentState.dirty) {
        showDiscard = true
    }

    SettingsPage(
        title = when {
            selectedAction != null -> context.getString(
                R.string.layout_editor_action_title,
                context.getString(selectedAction!!.labelRes),
            )

            effectiveKeyPath != null -> context.getString(
                R.string.layout_editor_key_detail_title,
                effectiveKeyPath.first + 1,
                effectiveKeyPath.second + 1,
            )

            else -> stringResource(R.string.layout_editor)
        },
        onBack = {
            when {
                selectedAction != null -> selectedAction = null
                effectiveKeyPath != null -> selectedKeyPath = null
                currentState.dirty -> showDiscard = true
                else -> onBack()
            }
        },
        actions = {
            IconButton(onClick = { previewExpanded = !previewExpanded }) {
                Icon(
                    painter = rememberSymbolPainter(
                        if (previewExpanded) MiuixIcons.Symbol.ExpandLess else MiuixIcons.Symbol.ExpandMore1,
                    ),
                    contentDescription = context.getString(
                        if (previewExpanded) R.string.theme_editor_collapse else R.string.theme_editor_expand,
                    ),
                )
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                        contentDescription = context.getString(R.string.layout_editor_more_actions),
                    )
                }
                OverlayListPopup(
                    show = showMoreMenu,
                    alignment = PopupPositionProvider.Align.End,
                    enableWindowDim = false,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    ListPopupColumn {
                        LayoutPopupMenuItem(
                            text = context.getString(R.string.layout_editor_fullscreen_preview),
                            onClick = {
                                showMoreMenu = false
                                if (keyboard != null) showFullscreen = true
                            },
                            enabled = keyboard != null,
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.layout_editor_theme_switch_value,
                                previewThemeName,
                            ),
                            onClick = {
                                showMoreMenu = false
                                showThemePicker = true
                            },
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.layout_editor_color_switch_value,
                                previewColorName,
                            ),
                            onClick = {
                                showMoreMenu = false
                                showColorPicker = true
                            },
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.layout_editor_layout_switch_value,
                                keyboard?.name?.takeIf { it.isNotBlank() } ?: safeKeyboardId,
                            ),
                            onClick = {
                                showMoreMenu = false
                                showKeyboardPicker = true
                            },
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.editor_preview_top_bar_value,
                                context.getString(
                                    if (previewTopBarMode == PreviewTopBarMode.TOOLBAR) {
                                        R.string.editor_preview_top_bar_toolbar
                                    } else {
                                        R.string.editor_preview_top_bar_candidates
                                    },
                                ),
                            ),
                            onClick = {
                                showMoreMenu = false
                                showTopBarPicker = true
                            },
                        )
                        LayoutPopupDivider()
                        LayoutPopupMenuItem(
                            text = if (saving) {
                                context.getString(R.string.layout_editor_saving)
                            } else {
                                context.getString(R.string.layout_editor_save)
                            },
                            onClick = {
                                showMoreMenu = false
                                save()
                            },
                            enabled = !saving,
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(R.string.layout_editor_save_as),
                            onClick = {
                                showMoreMenu = false
                                if (selectedAction == null && effectiveKeyPath == null) {
                                    showSaveAs = true
                                }
                            },
                            enabled = selectedAction == null && effectiveKeyPath == null && !saving,
                        )
                        LayoutPopupDivider()
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.layout_editor_long_press_behavior_value,
                                longPressLabel(longPressAction),
                            ),
                            onClick = {
                                showMoreMenu = false
                                showLongPressBehaviorDialog = true
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overlayRootOffset = it.boundsInRoot().topLeft },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (previewExpanded) {
                        if (keyboard == null) {
                            Text(
                                text = context.getString(R.string.layout_editor_no_keyboards),
                                modifier = Modifier.padding(16.dp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        } else {
                            PreviewFrame(gestureExclusion = true) {
                                Box {
                                    ThemeKeyboardPreview(
                                        theme = previewTheme,
                                        scheme = previewScheme,
                                        themeId = previewThemeId,
                                        layout = keyboard,
                                        revision = currentState.revision,
                                        onKeyClick = ::handlePreviewKeyClick,
                                        onKeyLongClick = ::handlePreviewKeyLongClick,
                                        onKeyMove = ::moveKeyFromPreview,
                                        longPressBehavior = previewLongPressBehavior,
                                        topBarMode = previewTopBarMode,
                                    )
                                    val menuPath = previewKeyMenu
                                    OverlayListPopup(
                                        show = menuPath != null,
                                        alignment = PopupPositionProvider.Align.End,
                                        enableWindowDim = false,
                                        onDismissRequest = { previewKeyMenu = null },
                                    ) {
                                        if (menuPath != null) {
                                            KeyActionMenuContent(
                                                onEdit = { editKeyAtPath(menuPath) },
                                                onInsertBefore = { insertKeyAtPath(menuPath, menuPath.key) },
                                                onInsertAfter = { insertKeyAtPath(menuPath, menuPath.key + 1) },
                                                onDuplicate = { duplicateKeyAtPath(menuPath) },
                                                onDelete = { deleteKeyAtPath(menuPath) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                when {
                    selectedAction != null && effectiveKeyPath != null && selectedKey != null -> {
                        ActionEditorContent(
                            context = context,
                            action = selectedAction!!.get(selectedKey.actions),
                            onActionChange = { value ->
                                updatePathKey { key ->
                                    key.copy(actions = selectedAction!!.set(key.actions, value))
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    effectiveKeyPath != null && selectedKey != null && keyboard != null -> {
                        KeyEditorContent(
                            context = context,
                            theme = previewTheme,
                            scheme = previewScheme,
                            keyboard = keyboard,
                            rowIndex = effectiveKeyPath.first,
                            keyIndex = effectiveKeyPath.second,
                            key = selectedKey,
                            schemaName = schemaDisplayName,
                            onKeyChange = { transform -> updatePathKey(transform) },
                            onEditAction = { selectedAction = it },
                            onMove = { delta ->
                                val (r, k) = effectiveKeyPath
                                val target = k + delta
                                if (target in keyboard.rows[r].keys.indices) {
                                    updateRow(r) { kb, row ->
                                        val keys = row.keys.toMutableList()
                                        val item = keys.removeAt(k)
                                        keys.add(target, item)
                                        val rows = kb.rows.toMutableList()
                                        rows[r] = row.copy(keys = keys)
                                        kb.copy(rows = rows)
                                    }
                                    selectedKeyPath = r to target
                                }
                            },
                            onDuplicate = {
                                val (r, k) = effectiveKeyPath
                                updateRow(r) { kb, row ->
                                    val keys = row.keys.toMutableList()
                                    keys.add(k + 1, row.keys[k])
                                    val rows = kb.rows.toMutableList()
                                    rows[r] = row.copy(keys = keys)
                                    kb.copy(rows = rows)
                                }
                                selectedKeyPath = r to (k + 1)
                            },
                            onDelete = {
                                val (r, k) = effectiveKeyPath
                                updateRow(r) { kb, row ->
                                    val keys = row.keys.toMutableList()
                                    keys.removeAt(k)
                                    val rows = kb.rows.toMutableList()
                                    rows[r] = row.copy(keys = keys)
                                    kb.copy(rows = rows)
                                }
                                selectedKeyPath = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    keyboard == null -> {
                        Text(
                            text = context.getString(R.string.layout_editor_no_keyboards),
                            modifier = Modifier.padding(24.dp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            TabRow(
                                tabs = LayoutEditorTab.entries.map { context.getString(it.titleRes) },
                                selectedTabIndex = selectedEditorTab,
                                onTabSelected = { selectedEditorTab = it },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                minWidth = 100.dp,
                                maxWidth = 180.dp,
                                itemSpacing = 6.dp,
                            )
                            LazyColumn(
                                state = layoutTabStates[selectedEditorTab],
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .onGloballyPositioned { viewportRootBounds = it.boundsInRoot() },
                                contentPadding = PaddingValues(bottom = 16.dp),
                            ) {
                                if (selectedEditorTab == LayoutEditorTab.PACKAGE.ordinal) {
                                    settingsSection(
                                        title = null,
                                        key = "package",
                                    ) {
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_package_name),
                                            value = pkg.name,
                                        ) { value -> applyPackage { it.copy(name = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.theme_editor_version),
                                            value = pkg.version,
                                        ) { value -> applyPackage { it.copy(version = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.theme_editor_author),
                                            value = pkg.author,
                                        ) { value -> applyPackage { it.copy(author = value) } }
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_keyboard_selector),
                                            value = safeKeyboardId,
                                            options = keyboardIds,
                                            labels = keyboardIds.map { id -> pkg.keyboards[id]?.name?.takeIf { it.isNotBlank() } ?: id },
                                            onSelect = { index ->
                                                selectedKeyboardId = keyboardIds.getOrNull(index).orEmpty()
                                                selectedKeyPath = null
                                                selectedAction = null
                                            },
                                        )
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_keyboard_name),
                                            value = keyboard.name,
                                        ) { value -> updateKeyboard { it.copy(name = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_keyboard_author),
                                            value = keyboard.author,
                                        ) { value -> updateKeyboard { it.copy(author = value) } }
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_ascii_mode),
                                            value = keyboard.asciiMode.toString(),
                                            options = listOf("true", "false"),
                                            labels = listOf(
                                                context.getString(R.string.layout_editor_enabled),
                                                context.getString(R.string.layout_editor_disabled),
                                            ),
                                            onSelect = { index -> updateKeyboard { it.copy(asciiMode = index == 0) } },
                                        )
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_label_transform),
                                            value = keyboard.labelTransform.name,
                                            options = TextKeyboard.LabelTransform.entries.map { it.name },
                                            onSelect = { index ->
                                                val transform = TextKeyboard.LabelTransform.entries[index]
                                                updateKeyboard { it.copy(labelTransform = transform) }
                                            },
                                        )
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_key_xlit),
                                            value = keyboard.keyXlit,
                                        ) { value -> updateKeyboard { it.copy(keyXlit = value) } }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.theme_editor_horizontal_gap),
                                            value = keyboard.horizontalGap,
                                        ) { value -> updateKeyboard { it.copy(horizontalGap = value) } }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.theme_editor_vertical_gap),
                                            value = keyboard.verticalGap,
                                        ) { value -> updateKeyboard { it.copy(verticalGap = value) } }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.layout_editor_keyboard_padding_top),
                                            value = keyboard.keyboardPaddingTop,
                                        ) { value -> updateKeyboard { it.copy(keyboardPaddingTop = value) } }
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_navbar),
                                            value = keyboard.navbar.toString(),
                                            options = listOf("true", "false"),
                                            labels = listOf(
                                                context.getString(R.string.layout_editor_enabled),
                                                context.getString(R.string.layout_editor_disabled),
                                            ),
                                            onSelect = { index -> updateKeyboard { it.copy(navbar = index == 0) } },
                                        )
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_sidebar_mode),
                                            value = keyboard.sidebarMode.toString(),
                                            options = listOf("true", "false"),
                                            labels = listOf(
                                                context.getString(R.string.layout_editor_enabled),
                                                context.getString(R.string.layout_editor_disabled),
                                            ),
                                            onSelect = { index -> updateKeyboard { it.copy(sidebarMode = index == 0) } },
                                        )
                                        SettingsRowDivider()
                                        EditorChoiceRow(
                                            title = context.getString(R.string.layout_editor_sidebar_position),
                                            value = keyboard.sidebarPosition,
                                            options = listOf("left", "right"),
                                            labels = listOf(
                                                context.getString(R.string.layout_editor_sidebar_left),
                                                context.getString(R.string.layout_editor_sidebar_right),
                                            ),
                                            onSelect = { index ->
                                                updateKeyboard { it.copy(sidebarPosition = if (index == 0) "left" else "right") }
                                            },
                                        )
                                        SettingsRowDivider()
                                        EditorFloatRow(
                                            title = context.getString(R.string.layout_editor_sidebar_width),
                                            value = keyboard.sidebarWidth,
                                        ) { value -> updateKeyboard { it.copy(sidebarWidth = value) } }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.layout_editor_sidebar_span_rows),
                                            value = keyboard.sidebarSpanRows,
                                        ) { value -> updateKeyboard { it.copy(sidebarSpanRows = value) } }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.layout_editor_sidebar_show_items),
                                            value = keyboard.sidebarShowItems,
                                        ) { value -> updateKeyboard { it.copy(sidebarShowItems = value) } }
                                        SettingsRowDivider()
                                        EditorFloatRow(
                                            title = context.getString(R.string.layout_editor_sidebar_text_size),
                                            value = keyboard.sidebarTextSize,
                                        ) { value -> updateKeyboard { it.copy(sidebarTextSize = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_sidebar_symbols),
                                            value = keyboard.sidebarSymbols.joinToString(","),
                                        ) { value ->
                                            updateKeyboard {
                                                it.copy(
                                                    sidebarSymbols = value.split(',').map { item -> item.trim() }.filter { item -> item.isNotEmpty() },
                                                )
                                            }
                                        }
                                        SettingsRowDivider()
                                        EditorFloatRow(
                                            title = context.getString(R.string.layout_editor_sidebar_round_corner),
                                            value = keyboard.sidebarRoundCorner,
                                        ) { value -> updateKeyboard { it.copy(sidebarRoundCorner = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_ascii_keyboard),
                                            value = keyboard.asciiKeyboard,
                                        ) { value -> updateKeyboard { it.copy(asciiKeyboard = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_landscape_keyboard),
                                            value = keyboard.landscapeKeyboard,
                                        ) { value -> updateKeyboard { it.copy(landscapeKeyboard = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_sound_theme),
                                            value = keyboard.soundTheme,
                                        ) { value -> updateKeyboard { it.copy(soundTheme = value) } }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.layout_editor_dynamic_original),
                                            value = keyboard.dynamicOriginal,
                                        ) { value -> updateKeyboard { it.copy(dynamicOriginal = value) } }
                                    }
                                }
                                if (selectedEditorTab == LayoutEditorTab.KEYBOARD.ordinal) {
                                    settingsSection(
                                        title = null,
                                        key = "overrides",
                                    ) {
                                        EditorFloatRow(
                                            title = context.getString(R.string.theme_editor_round_corner),
                                            value = keyboard.roundCorner.all,
                                        ) { value ->
                                            updateKeyboard { it.copy(roundCorner = it.roundCorner.copy(all = value)) }
                                        }
                                        SettingsRowDivider()
                                        EditorFloatRow(
                                            title = context.getString(R.string.theme_editor_shadow_radius),
                                            value = keyboard.shadow.radius,
                                        ) { value ->
                                            updateKeyboard { it.copy(shadow = it.shadow.copy(radius = value)) }
                                        }
                                        SettingsRowDivider()
                                        EditorTextRow(
                                            title = context.getString(R.string.theme_editor_shadow_direction),
                                            value = keyboard.shadow.direction.orEmpty().joinToString(","),
                                        ) { value ->
                                            updateKeyboard {
                                                it.copy(
                                                    shadow = it.shadow.copy(
                                                        direction = value.split(',').map { item -> item.trim() }.filter { it.isNotEmpty() },
                                                    ),
                                                )
                                            }
                                        }
                                        SettingsRowDivider()
                                        EditorIntRow(
                                            title = context.getString(R.string.theme_editor_border_width),
                                            value = keyboard.border.width,
                                        ) { value -> updateKeyboard { it.copy(border = it.border.copy(width = value)) } }
                                        SettingsRowDivider()
                                        EditorColorRow(
                                            title = context.getString(R.string.theme_editor_border_color),
                                            value = keyboard.border.color,
                                            swatch = resolvePreviewSwatch(previewTheme, previewScheme, keyboard.border.color),
                                            onChange = { value -> updateKeyboard { it.copy(border = it.border.copy(color = value)) } },
                                        )
                                        SettingsRowDivider()
                                        KeyboardOffsetEditor(
                                            context = context,
                                            offsets = keyboard.offset,
                                            onChange = { transform -> updateKeyboard { it.copy(offset = transform(it.offset)) } },
                                        )
                                    }
                                }
                                if (selectedEditorTab == LayoutEditorTab.ROWS.ordinal) {
                                    settingsSection(
                                        title = null,
                                        key = "rows",
                                    ) {
                                        keyboard.rows.forEachIndexed { rowIndex, row ->
                                            if (rowIndex > 0) SettingsRowDivider()
                                            val targetForRow = dragState?.target?.takeIf { it.row == rowIndex }
                                            val activeDrag = dragState
                                            val targetNoOp = targetForRow != null && activeDrag != null &&
                                                targetForRow.isNoOp(activeDrag.source)
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .onGloballyPositioned { rowBounds[rowIndex] = it.boundsInRoot() }
                                                    .background(
                                                        if (targetForRow != null) {
                                                            MiuixTheme.colorScheme.primary.copy(alpha = 0.06f)
                                                        } else {
                                                            Color.Transparent
                                                        },
                                                    ),
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    SettingsValueRow(
                                                        title = context.getString(R.string.layout_editor_row_title, rowIndex + 1),
                                                        value = context.getString(R.string.layout_editor_row_summary, row.keys.size),
                                                        onClick = {
                                                            selectedKeyPath = null
                                                            closeKeyMenus()
                                                            rowMenuFor = null
                                                        },
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    Box {
                                                        IconButton(
                                                            onClick = {
                                                                rowMenuFor = if (rowMenuFor == rowIndex) null else rowIndex
                                                                keyMenuFor = null
                                                                previewKeyMenu = null
                                                            },
                                                        ) {
                                                            Icon(
                                                                painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                                                                contentDescription = context.getString(R.string.layout_editor_row_actions),
                                                            )
                                                        }
                                                        OverlayListPopup(
                                                            show = rowMenuFor == rowIndex,
                                                            alignment = PopupPositionProvider.Align.End,
                                                            enableWindowDim = false,
                                                            onDismissRequest = {
                                                                if (rowMenuFor == rowIndex) rowMenuFor = null
                                                            },
                                                        ) {
                                                            RowActionMenuContent(
                                                                canMoveUp = rowIndex > 0,
                                                                canMoveDown = rowIndex < keyboard.rows.lastIndex,
                                                                onInsertAbove = { insertRowAt(rowIndex) },
                                                                onInsertBelow = { insertRowAt(rowIndex + 1) },
                                                                onDuplicate = { duplicateRowAt(rowIndex) },
                                                                onMoveUp = {
                                                                    if (rowIndex > 0) moveRowAt(rowIndex, rowIndex - 1)
                                                                },
                                                                onMoveDown = {
                                                                    if (rowIndex < keyboard.rows.lastIndex) {
                                                                        moveRowAt(rowIndex, rowIndex + 1)
                                                                    }
                                                                },
                                                                onDelete = {
                                                                    rowMenuFor = null
                                                                    if (row.keys.isEmpty()) {
                                                                        deleteRowAt(rowIndex)
                                                                    } else {
                                                                        pendingDeleteRow = rowIndex
                                                                    }
                                                                },
                                                            )
                                                        }
                                                    }
                                                }
                                                EditorFloatRow(
                                                    title = context.getString(R.string.layout_editor_row_height),
                                                    value = row.height,
                                                ) { value ->
                                                    updateRow(rowIndex) { kb, current ->
                                                        val rows = kb.rows.toMutableList()
                                                        rows[rowIndex] = current.copy(height = value)
                                                        kb.copy(rows = rows)
                                                    }
                                                }
                                                EditorChoiceRow(
                                                    title = context.getString(R.string.layout_editor_row_split),
                                                    value = row.split.toString(),
                                                    options = listOf("true", "false"),
                                                    labels = listOf(
                                                        context.getString(R.string.layout_editor_enabled),
                                                        context.getString(R.string.layout_editor_disabled),
                                                    ),
                                                    onSelect = { index ->
                                                        updateRow(rowIndex) { kb, current ->
                                                            val rows = kb.rows.toMutableList()
                                                            rows[rowIndex] = current.copy(split = index == 0)
                                                            kb.copy(rows = rows)
                                                        }
                                                    },
                                                )
                                                row.keys.forEachIndexed { keyIndex, key ->
                                                    SettingsRowDivider()
                                                    val path = EditorKeyPath(rowIndex, keyIndex)
                                                    val isSource = activeDrag?.source == path
                                                    val showTopIndicator = targetForRow != null &&
                                                        !targetNoOp &&
                                                        targetForRow.index == keyIndex
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .onGloballyPositioned { keyBounds[path] = it.boundsInRoot() }
                                                            .graphicsLayer { alpha = if (isSource) 0.25f else 1f },
                                                    ) {
                                                        KeyListRow(
                                                            title = context.getString(
                                                                R.string.layout_editor_key_column,
                                                                keyIndex + 1,
                                                            ) + (
                                                                keySummary(
                                                                    key,
                                                                    previewTheme.generalStyle.enterLabel.default,
                                                                    schemaDisplayName,
                                                                ).takeIf { it.isNotBlank() }
                                                                    ?.let { " · $it" } ?: ""
                                                                ),
                                                            value = context.getString(
                                                                R.string.layout_editor_key_summary,
                                                                key.width.toString(),
                                                            ),
                                                            dragDescription = context.getString(R.string.layout_editor_key_drag_handle),
                                                            onClick = {
                                                                selectedKeyPath = rowIndex to keyIndex
                                                                selectedAction = null
                                                                rowMenuFor = null
                                                                closeKeyMenus()
                                                            },
                                                            onLongClick = {
                                                                keyMenuFor = path
                                                                previewKeyMenu = null
                                                                rowMenuFor = null
                                                            },
                                                            onDragStart = { pointer -> startKeyDrag(path, pointer) },
                                                            onDrag = { amount -> updateKeyDrag(amount) },
                                                            onDragEnd = { finishKeyDrag() },
                                                            onDragCancel = { cancelKeyDrag() },
                                                        )
                                                        if (showTopIndicator) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(2.dp)
                                                                    .align(Alignment.TopCenter)
                                                                    .background(MiuixTheme.colorScheme.primary),
                                                            )
                                                        }
                                                        OverlayListPopup(
                                                            show = keyMenuFor == path,
                                                            alignment = PopupPositionProvider.Align.End,
                                                            enableWindowDim = false,
                                                            onDismissRequest = {
                                                                if (keyMenuFor == path) keyMenuFor = null
                                                            },
                                                        ) {
                                                            KeyActionMenuContent(
                                                                onEdit = { editKeyAtPath(path) },
                                                                onInsertBefore = { insertKeyAtPath(path, keyIndex) },
                                                                onInsertAfter = { insertKeyAtPath(path, keyIndex + 1) },
                                                                onDuplicate = { duplicateKeyAtPath(path) },
                                                                onDelete = { deleteKeyAtPath(path) },
                                                            )
                                                        }
                                                    }
                                                }
                                                SettingsRowDivider()
                                                if (targetForRow != null && !targetNoOp && targetForRow.index == row.keys.size) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(2.dp)
                                                            .background(MiuixTheme.colorScheme.primary),
                                                    )
                                                }
                                                TextButton(
                                                    text = context.getString(R.string.layout_editor_add_key),
                                                    onClick = {
                                                        val index = row.keys.size
                                                        updateKeyboard { it.insertKeyAt(rowIndex, index) }
                                                        selectedKeyPath = rowIndex to index
                                                        selectedAction = null
                                                        rowMenuFor = null
                                                        closeKeyMenus()
                                                    },
                                                    modifier = Modifier.fillMaxWidth(),
                                                )
                                            }
                                        }
                                        SettingsRowDivider()
                                        TextButton(
                                            text = context.getString(R.string.layout_editor_add_row),
                                            onClick = { insertRowAt(keyboard.rows.size) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            dragState?.let { drag ->
                KeyDragGhost(
                    title = drag.title,
                    modifier = Modifier.offset {
                        val localX = drag.pointer.x - overlayRootOffset.x
                        val localY = drag.pointer.y - overlayRootOffset.y
                        IntOffset(
                            (localX - 90.dp.toPx()).roundToInt(),
                            (localY - 24.dp.toPx()).roundToInt(),
                        )
                    },
                )
            }
        }
    }

    if (showDiscard) {
        ConfirmDialog(
            title = context.getString(R.string.layout_editor_discard_title),
            message = context.getString(R.string.layout_editor_discard_message),
            confirmText = context.getString(R.string.layout_editor_discard_confirm),
            onConfirm = {
                currentState.resetEdits()
                onBack()
            },
            onDismiss = { showDiscard = false },
        )
    }

    val deleteRowIndex = pendingDeleteRow?.takeIf { it in (keyboard?.rows?.indices ?: IntRange.EMPTY) }
    if (deleteRowIndex != null && keyboard != null) {
        val rowKeyCount = keyboard.rows[deleteRowIndex].keys.size
        ConfirmDialog(
            title = context.getString(R.string.layout_editor_row_delete_title, deleteRowIndex + 1),
            message = context.getString(R.string.layout_editor_row_delete_message, rowKeyCount),
            confirmText = context.getString(R.string.layout_editor_row_delete),
            onConfirm = {
                deleteRowAt(deleteRowIndex)
                pendingDeleteRow = null
            },
            onDismiss = { pendingDeleteRow = null },
        )
    }

    if (showSaveAs) {
        TextInputDialog(
            title = context.getString(R.string.layout_editor_save_copy_title),
            initial = LayoutEditorStore.suggestCopyId(currentState.sourceId),
            onDismiss = { showSaveAs = false },
            onConfirm = { id ->
                showSaveAs = false
                save(asNewId = id.trim())
            },
        )
    }

    if (showThemePicker) {
        SingleChoiceDialog(
            title = context.getString(R.string.layout_editor_theme_switch),
            items = themeItems.map { it.name.ifBlank { it.configId } },
            selectedIndex = themeItems.indexOfFirst { it.configId == previewThemeId },
            onDismiss = { showThemePicker = false },
            onSelect = { index ->
                themeItems.getOrNull(index)?.let { selectPreviewTheme(it.configId) }
                showThemePicker = false
            },
        )
    }

    if (showColorPicker) {
        val schemes = previewTheme.colorSchemes
        SingleChoiceDialog(
            title = context.getString(R.string.layout_editor_color_switch),
            items = schemes.map { it.name.ifBlank { it.id } },
            selectedIndex = schemes.indexOfFirst { it.id == previewScheme.id },
            onDismiss = { showColorPicker = false },
            onSelect = { index ->
                schemes.getOrNull(index)?.let(::selectPreviewColorScheme)
                showColorPicker = false
            },
        )
    }

    if (showTopBarPicker) {
        SingleChoiceDialog(
            title = context.getString(R.string.editor_preview_top_bar),
            items = listOf(
                context.getString(R.string.editor_preview_top_bar_toolbar),
                context.getString(R.string.editor_preview_top_bar_candidates),
            ),
            selectedIndex = previewTopBarMode.ordinal,
            onDismiss = { showTopBarPicker = false },
            onSelect = { index ->
                previewTopBarMode = PreviewTopBarMode.entries.getOrElse(index) { PreviewTopBarMode.TOOLBAR }
                showTopBarPicker = false
            },
        )
    }

    if (showLongPressBehaviorDialog) {
        SingleChoiceDialog(
            title = context.getString(R.string.layout_editor_long_press_behavior),
            items = longPressOptions.map(::longPressLabel),
            selectedIndex = longPressOptions.indexOf(longPressAction),
            onDismiss = { showLongPressBehaviorDialog = false },
            onSelect = { index ->
                longPressOptions.getOrNull(index)?.let { action ->
                    longPressAction = action
                    editorPrefs.layoutEditorLongPressAction.setValue(action)
                }
            },
        )
    }

    if (showKeyboardPicker) {
        SingleChoiceDialog(
            title = context.getString(R.string.layout_editor_preview_keyboard_title),
            items = keyboardIds.map { id -> pkg.keyboards[id]?.name?.takeIf { it.isNotBlank() } ?: id },
            selectedIndex = keyboardIds.indexOf(safeKeyboardId),
            onDismiss = { showKeyboardPicker = false },
            onSelect = { index ->
                selectedKeyboardId = keyboardIds.getOrNull(index).orEmpty()
                selectedKeyPath = null
                selectedAction = null
                rowMenuFor = null
                keyMenuFor = null
                previewKeyMenu = null
                dragState = null
                showKeyboardPicker = false
            },
        )
    }

    if (showFullscreen) {
        ThemeFullscreenPreview(
            theme = previewTheme,
            scheme = previewScheme,
            themeId = previewThemeId,
            layout = keyboard,
            revision = currentState.revision,
            onKeyClick = ::handlePreviewKeyClick,
            onClose = { showFullscreen = false },
            onKeyLongClick = ::handlePreviewKeyLongClick,
            onKeyMove = ::moveKeyFromPreview,
            longPressBehavior = previewLongPressBehavior,
            topBarMode = previewTopBarMode,
        )
    }
}

@Composable
private fun KeyboardOffsetEditor(
    context: Context,
    offsets: KeyOffsets,
    onChange: ((KeyOffsets) -> KeyOffsets) -> Unit,
) {
    val points = listOf(
        R.string.theme_editor_offset_text to offsets.text,
        R.string.theme_editor_offset_symbol to offsets.symbol,
        R.string.theme_editor_offset_hint to offsets.hint,
        R.string.theme_editor_offset_press to offsets.press,
    )
    points.forEachIndexed { index, (labelRes, point) ->
        if (index > 0) SettingsRowDivider()
        val label = context.getString(labelRes)
        EditorFloatRow(context.getString(R.string.theme_editor_offset_x, label), point.x) { value ->
            onChange { current ->
                when (labelRes) {
                    R.string.theme_editor_offset_text -> current.copy(text = current.text.copy(x = value))
                    R.string.theme_editor_offset_symbol -> current.copy(symbol = current.symbol.copy(x = value))
                    R.string.theme_editor_offset_hint -> current.copy(hint = current.hint.copy(x = value))
                    else -> current.copy(press = current.press.copy(x = value))
                }
            }
        }
        SettingsRowDivider()
        EditorFloatRow(context.getString(R.string.theme_editor_offset_y, label), point.y) { value ->
            onChange { current ->
                when (labelRes) {
                    R.string.theme_editor_offset_text -> current.copy(text = current.text.copy(y = value))
                    R.string.theme_editor_offset_symbol -> current.copy(symbol = current.symbol.copy(y = value))
                    R.string.theme_editor_offset_hint -> current.copy(hint = current.hint.copy(y = value))
                    else -> current.copy(press = current.press.copy(y = value))
                }
            }
        }
    }
}

@Composable
private fun KeyEditorContent(
    context: Context,
    theme: com.carlson.lyraime.data.theme.Theme,
    scheme: ColorScheme,
    keyboard: TextKeyboard,
    rowIndex: Int,
    keyIndex: Int,
    key: TextKeyboard.TextKey,
    schemaName: String,
    onKeyChange: ((TextKeyboard.TextKey) -> TextKeyboard.TextKey) -> Unit,
    onEditAction: (LayoutActionSlot) -> Unit,
    onMove: (Int) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable(rowIndex, keyIndex) { mutableIntStateOf(0) }
    val tabStates = remember(rowIndex, keyIndex) { List(KeyEditorTab.entries.size) { LazyListState() } }
    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        TabRow(
            tabs = KeyEditorTab.entries.map { context.getString(it.titleRes) },
            selectedTabIndex = selectedTab,
            onTabSelected = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            minWidth = 100.dp,
            maxWidth = 180.dp,
            itemSpacing = 6.dp,
        )
        LazyColumn(
            state = tabStates[selectedTab],
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            if (selectedTab == KeyEditorTab.BASIC.ordinal) {
                item {
                    Text(
                        text = context.getString(R.string.layout_editor_key_from_preview),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                settingsSection(title = null, key = "key-basic") {
                    EditorFloatRow(
                        title = context.getString(R.string.layout_editor_key_width),
                        value = key.width,
                    ) { value -> onKeyChange { it.copy(width = value) } }
                    SettingsRowDivider()
                    EditorChoiceRow(
                        title = context.getString(R.string.layout_editor_key_spacer),
                        value = key.spacer.toString(),
                        options = listOf("true", "false"),
                        labels = listOf(
                            context.getString(R.string.layout_editor_enabled),
                            context.getString(R.string.layout_editor_disabled),
                        ),
                        onSelect = { index -> onKeyChange { it.copy(spacer = index == 0) } },
                    )
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_key_style),
                        value = key.style,
                    ) { value -> onKeyChange { it.copy(style = value) } }
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_key_dynamic),
                        value = key.dynamic,
                    ) { value -> onKeyChange { it.copy(dynamic = value) } }
                    SettingsRowDivider()
                    EditorChoiceRow(
                        title = context.getString(R.string.layout_editor_send_bindings),
                        value = key.sendBindings.toString(),
                        options = listOf("true", "false"),
                        labels = listOf(
                            context.getString(R.string.layout_editor_enabled),
                            context.getString(R.string.layout_editor_disabled),
                        ),
                        onSelect = { index -> onKeyChange { it.copy(sendBindings = index == 0) } },
                    )
                }
            }

            if (selectedTab == KeyEditorTab.LABELS.ordinal) {
                settingsSection(title = null, key = "key-labels") {
                    Text(
                        text = context.getString(R.string.layout_editor_label_multiline),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    val resolvedLabel = labelText(
                        resolveLabelPlaceholders(
                            key.label,
                            theme.generalStyle.enterLabel.default,
                            schemaName,
                        ),
                    )
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_label),
                        value = resolvedLabel,
                        multiline = true,
                    ) { value ->
                        onKeyChange { current ->
                            current.copy(
                                label = updateLabelFromDisplay(current.label, resolvedLabel, value),
                            )
                        }
                    }
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_ascii_label),
                        value = labelText(key.asciiLabel),
                        multiline = true,
                    ) { value -> onKeyChange { it.copy(asciiLabel = updateLabelSegments(it.asciiLabel, value)) } }
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_label_symbol),
                        value = labelText(key.labelSymbol),
                        multiline = true,
                    ) { value -> onKeyChange { it.copy(labelSymbol = updateLabelSegments(it.labelSymbol, value)) } }
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_hint),
                        value = labelText(key.hint),
                        multiline = true,
                    ) { value -> onKeyChange { it.copy(hint = updateLabelSegments(it.hint, value)) } }
                }
            }

            if (selectedTab == KeyEditorTab.ACTIONS.ordinal) {
                settingsSection(title = null, key = "key-actions") {
                    LayoutActionSlot.entries.forEachIndexed { index, slot ->
                        if (index > 0) SettingsRowDivider()
                        SettingsValueRow(
                            title = context.getString(slot.labelRes),
                            value = actionValueSummary(context, slot.get(key.actions)),
                            onClick = { onEditAction(slot) },
                        )
                    }
                    SettingsRowDivider()
                    EditorTextRow(
                        title = context.getString(R.string.layout_editor_popup_actions),
                        value = key.popup.joinToString("\n") { actionToLine(it) },
                        multiline = true,
                    ) { value ->
                        onKeyChange { current ->
                            current.copy(
                                popup = normalizeLineBreaks(value).split('\n').mapNotNull { lineToAction(it) },
                            )
                        }
                    }
                }
            }

            if (selectedTab == KeyEditorTab.COLORS.ordinal) {
                settingsSection(title = null, key = "key-colors") {
                    val colorFields = listOf(
                        Triple(R.string.layout_editor_key_text_color, key.keyTextColor, { k: TextKeyboard.TextKey, v: String -> k.copy(keyTextColor = v) }),
                        Triple(R.string.layout_editor_key_back_color, key.keyBackColor, { k: TextKeyboard.TextKey, v: String -> k.copy(keyBackColor = v) }),
                        Triple(R.string.layout_editor_key_symbol_color, key.keySymbolColor, { k: TextKeyboard.TextKey, v: String -> k.copy(keySymbolColor = v) }),
                        Triple(R.string.layout_editor_hilited_key_text_color, key.hlKeyTextColor, { k: TextKeyboard.TextKey, v: String -> k.copy(hlKeyTextColor = v) }),
                        Triple(R.string.layout_editor_hilited_key_back_color, key.hlKeyBackColor, { k: TextKeyboard.TextKey, v: String -> k.copy(hlKeyBackColor = v) }),
                        Triple(R.string.layout_editor_hilited_key_symbol_color, key.hlKeySymbolColor, { k: TextKeyboard.TextKey, v: String -> k.copy(hlKeySymbolColor = v) }),
                    )
                    colorFields.forEachIndexed { index, (titleRes, value, setter) ->
                        if (index > 0) SettingsRowDivider()
                        EditorColorRow(
                            title = context.getString(titleRes),
                            value = value,
                            swatch = resolvePreviewSwatch(theme, scheme, value),
                            onChange = { newValue -> onKeyChange { setter(it, newValue) } },
                        )
                    }
                }
            }

            if (selectedTab == KeyEditorTab.OVERRIDES.ordinal) {
                settingsSection(title = null, key = "key-overrides") {
                    EditorFloatRow(
                        title = context.getString(R.string.theme_editor_font_key),
                        value = key.fonts.key,
                    ) { value -> onKeyChange { it.copy(fonts = it.fonts.copy(key = value)) } }
                    SettingsRowDivider()
                    EditorFloatRow(
                        title = context.getString(R.string.theme_editor_font_symbol),
                        value = key.fonts.symbol,
                    ) { value -> onKeyChange { it.copy(fonts = it.fonts.copy(symbol = value)) } }
                    SettingsRowDivider()
                    EditorFloatRow(
                        title = context.getString(R.string.theme_editor_font_hint),
                        value = key.fonts.hint,
                    ) { value -> onKeyChange { it.copy(fonts = it.fonts.copy(hint = value)) } }
                    SettingsRowDivider()
                    EditorFloatRow(
                        title = context.getString(R.string.theme_editor_round_corner),
                        value = key.roundCorner.all,
                    ) { value -> onKeyChange { it.copy(roundCorner = it.roundCorner.copy(all = value)) } }
                    SettingsRowDivider()
                    EditorFloatRow(
                        title = context.getString(R.string.theme_editor_shadow_radius),
                        value = key.shadow.radius,
                    ) { value -> onKeyChange { it.copy(shadow = it.shadow.copy(radius = value)) } }
                    SettingsRowDivider()
                    EditorIntRow(
                        title = context.getString(R.string.theme_editor_border_width),
                        value = key.border.width,
                    ) { value -> onKeyChange { it.copy(border = it.border.copy(width = value)) } }
                    SettingsRowDivider()
                    EditorColorRow(
                        title = context.getString(R.string.theme_editor_border_color),
                        value = key.border.color,
                        swatch = resolvePreviewSwatch(theme, scheme, key.border.color),
                        onChange = { value -> onKeyChange { it.copy(border = it.border.copy(color = value)) } },
                    )
                    SettingsRowDivider()
                    KeyboardOffsetEditor(
                        context = context,
                        offsets = key.offset,
                        onChange = { transform -> onKeyChange { it.copy(offset = transform(it.offset)) } },
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            TextButton(
                text = context.getString(R.string.layout_editor_key_move_left),
                onClick = { onMove(-1) },
                enabled = keyIndex > 0,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = context.getString(R.string.layout_editor_key_move_right),
                onClick = { onMove(1) },
                enabled = keyIndex < (keyboard.rows.getOrNull(rowIndex)?.keys?.lastIndex ?: -1),
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = context.getString(R.string.layout_editor_key_duplicate),
                onClick = onDuplicate,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = context.getString(R.string.layout_editor_key_delete),
                onClick = onDelete,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ActionEditorContent(
    context: Context,
    action: ActionValue?,
    onActionChange: (ActionValue?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDirect = action !is ActionValue.Spec
    val specOrNull = (action as? ActionValue.Spec)?.spec
    fun updateSpec(
        spec: ActionSpec,
        transform: (ActionSpec) -> ActionSpec,
    ) {
        onActionChange(ActionValue.Spec(transform(spec)))
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Text(
                text = actionValueSummary(context, action),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        settingsSection(title = context.getString(R.string.layout_editor_action_type), key = "action-type") {
            EditorChoiceRow(
                title = context.getString(R.string.layout_editor_action_type),
                value = if (isDirect) "direct" else "spec",
                options = listOf("direct", "spec"),
                labels = listOf(
                    context.getString(R.string.layout_editor_action_direct),
                    context.getString(R.string.layout_editor_action_spec),
                ),
                onSelect = { index ->
                    if (index == 0) {
                        val existing = action
                        val token = when (existing) {
                            is ActionValue.Direct -> existing.token
                            is ActionValue.Spec -> existing.spec.send.ifBlank { existing.spec.commit.ifBlank { existing.spec.text } }
                            null -> ""
                        }
                        onActionChange(ActionValue.Direct(token))
                    } else {
                        val spec = (action as? ActionValue.Spec)?.spec ?: ActionSpec()
                        onActionChange(ActionValue.Spec(spec))
                    }
                },
            )
            SettingsRowDivider()
            TextButton(
                text = context.getString(R.string.layout_editor_action_clear),
                onClick = { onActionChange(null) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (specOrNull != null) {
            val spec = specOrNull
            settingsSection(title = context.getString(R.string.layout_editor_action_spec), key = "action-spec") {
                EditorTextRow(context.getString(R.string.layout_editor_action_send), spec.send) { value ->
                    updateSpec(spec) { it.copy(send = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_command), spec.command) { value ->
                    updateSpec(spec) { it.copy(command = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_option), spec.option) { value ->
                    updateSpec(spec) { it.copy(option = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_select), spec.select) { value ->
                    updateSpec(spec) { it.copy(select = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_toggle), spec.toggle) { value ->
                    updateSpec(spec) { it.copy(toggle = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_commit), spec.commit) { value ->
                    updateSpec(spec) { it.copy(commit = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_text), spec.text) { value ->
                    updateSpec(spec) { it.copy(text = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_popup_label), spec.popupLabel) { value ->
                    updateSpec(spec) { it.copy(popupLabel = value) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_preview), spec.preview.orEmpty()) { value ->
                    updateSpec(spec) { it.copy(preview = value.takeIf { v -> v.isNotEmpty() }) }
                }
                SettingsRowDivider()
                EditorTextRow(context.getString(R.string.layout_editor_action_shift_lock), spec.shiftLock) { value ->
                    updateSpec(spec) { it.copy(shiftLock = value) }
                }
                SettingsRowDivider()
                EditorTextRow(
                    context.getString(R.string.layout_editor_action_states),
                    spec.states.joinToString(","),
                ) { value ->
                    updateSpec(spec) {
                        it.copy(
                            states = value.split(',').map { item -> item.trim() }.filter { item -> item.isNotEmpty() },
                        )
                    }
                }
                SettingsRowDivider()
                BoolSpecRow(
                    context = context,
                    titleRes = R.string.layout_editor_action_sticky,
                    value = spec.sticky,
                ) { v -> updateSpec(spec) { it.copy(sticky = v) } }
                SettingsRowDivider()
                BoolSpecRow(
                    context = context,
                    titleRes = R.string.layout_editor_action_repeatable,
                    value = spec.repeatable,
                ) { v -> updateSpec(spec) { it.copy(repeatable = v) } }
                SettingsRowDivider()
                BoolSpecRow(
                    context = context,
                    titleRes = R.string.layout_editor_action_slide_cursor,
                    value = spec.slideCursor,
                ) { v -> updateSpec(spec) { it.copy(slideCursor = v) } }
                SettingsRowDivider()
                BoolSpecRow(
                    context = context,
                    titleRes = R.string.layout_editor_action_slide_delete,
                    value = spec.slideDelete,
                ) { v -> updateSpec(spec) { it.copy(slideDelete = v) } }
                SettingsRowDivider()
                BoolSpecRow(
                    context = context,
                    titleRes = R.string.layout_editor_action_functional,
                    value = spec.functional,
                ) { v -> updateSpec(spec) { it.copy(functional = v) } }
            }
        } else {
            val token = (action as? ActionValue.Direct)?.token.orEmpty()
            settingsSection(title = context.getString(R.string.layout_editor_action_direct), key = "action-direct") {
                EditorTextRow(context.getString(R.string.layout_editor_action_token), token) { value ->
                    onActionChange(ActionValue.Direct(value))
                }
            }
        }
    }
}

@Composable
private fun BoolSpecRow(
    context: Context,
    @StringRes titleRes: Int,
    value: Boolean,
    onChange: (Boolean) -> Unit,
) {
    EditorChoiceRow(
        title = context.getString(titleRes),
        value = value.toString(),
        options = listOf("true", "false"),
        labels = listOf(
            context.getString(R.string.layout_editor_enabled),
            context.getString(R.string.layout_editor_disabled),
        ),
        onSelect = { index -> onChange(index == 0) },
    )
}
