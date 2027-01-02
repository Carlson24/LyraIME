/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.themeeditor

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.DEFAULT_THEME_ID
import com.carlson.lyraime.data.theme.KeyStyleResolver
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeBuiltinKeyStyles
import com.carlson.lyraime.data.theme.ThemeEditorStore
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.data.theme.model.KeyStyle
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.SettingsRowDivider
import com.carlson.lyraime.ui.compose.components.SettingsValueRow
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.settings.ConfirmDialog
import com.carlson.lyraime.ui.settings.SingleChoiceDialog
import com.carlson.lyraime.ui.settings.TextInputDialog
import com.carlson.lyraime.ui.settings.layouteditor.LayoutPopupDivider
import com.carlson.lyraime.ui.settings.layouteditor.LayoutPopupMenuItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

private val fallbackScheme = ColorScheme(
    id = "default",
    name = "Default",
    appearance = "light",
    colors = mapOf(
        "text_color" to "#000000",
        "back_color" to "#FFFFFF",
    ),
)

private val fontRows =
    listOf(
        Triple(R.string.theme_editor_font_key, { s: GeneralStyle.FontStyle -> s.key }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(key = v) }),
        Triple(R.string.theme_editor_font_key_long, { s: GeneralStyle.FontStyle -> s.keyLong }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(keyLong = v) }),
        Triple(R.string.theme_editor_font_label, { s: GeneralStyle.FontStyle -> s.label }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(label = v) }),
        Triple(R.string.theme_editor_font_symbol, { s: GeneralStyle.FontStyle -> s.symbol }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(symbol = v) }),
        Triple(R.string.theme_editor_font_hint, { s: GeneralStyle.FontStyle -> s.hint }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(hint = v) }),
        Triple(R.string.theme_editor_font_candidate, { s: GeneralStyle.FontStyle -> s.candidate }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(candidate = v) }),
        Triple(R.string.theme_editor_font_candidate_label, { s: GeneralStyle.FontStyle -> s.candidateLabel }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(candidateLabel = v) }),
        Triple(R.string.theme_editor_font_comment, { s: GeneralStyle.FontStyle -> s.comment }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(comment = v) }),
        Triple(R.string.theme_editor_font_popup, { s: GeneralStyle.FontStyle -> s.popup }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(popup = v) }),
        Triple(R.string.theme_editor_font_clipboard_category, { s: GeneralStyle.FontStyle -> s.clipboardCategory }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(clipboardCategory = v) }),
        Triple(R.string.theme_editor_font_clipboard, { s: GeneralStyle.FontStyle -> s.clipboard }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(clipboard = v) }),
        Triple(R.string.theme_editor_font_sidebar, { s: GeneralStyle.FontStyle -> s.sidebar }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(sidebar = v) }),
        Triple(R.string.theme_editor_font_liquid_tabs, { s: GeneralStyle.FontStyle -> s.liquidTabs }, { s: GeneralStyle.FontStyle, v: Float -> s.copy(liquidTabs = v) }),
    )

private enum class ThemeEditorTab(
    @StringRes val titleRes: Int,
) {
    BASIC(R.string.theme_editor_tab_basic),
    COLORS(R.string.theme_editor_tab_colors),
    STYLE(R.string.theme_editor_tab_style),
    KEY_STYLES(R.string.theme_editor_tab_key_styles),
    OTHER(R.string.theme_editor_tab_other),
}

@Stable
private class ThemeEditorState(
    val sourceId: String,
    initialTheme: Theme,
    initialTargetId: String?,
) {
    var theme by mutableStateOf(initialTheme)
    var savedTheme by mutableStateOf(initialTheme)
    var targetId by mutableStateOf(initialTargetId)
    var revision by mutableIntStateOf(0)

    val dirty: Boolean get() = theme != savedTheme

    fun edit(transform: (Theme) -> Theme) {
        val next = transform(theme)
        if (next != theme) {
            theme = next
            revision++
        }
    }

    fun resetEdits() {
        theme = savedTheme
        revision++
    }

    fun markSaved(saved: Theme, id: String) {
        theme = saved
        savedTheme = saved
        targetId = id
        revision++
    }
}

private fun initialKeyStyle(styleName: String): KeyStyle {
    if (styleName == "default") return KeyStyle()
    val parent = ThemeBuiltinKeyStyles.parents[styleName] ?: return KeyStyle(extends = "default")
    return KeyStyle(
        extends = parent,
        back = "${styleName}_key_back_color",
        text = "${styleName}_key_text_color",
        symbol = "${styleName}_key_symbol_color",
        border = "${styleName}_key_border_color",
        pressedBack = "${styleName}_hilited_key_back_color",
        pressedText = "${styleName}_hilited_key_text_color",
        pressedSymbol = "${styleName}_hilited_key_symbol_color",
        offBack = "${styleName}_off_key_back_color",
        offText = "${styleName}_off_key_text_color",
        offSymbol = "${styleName}_off_key_symbol_color",
        onBack = "${styleName}_on_key_back_color",
        onText = "${styleName}_on_key_text_color",
        onSymbol = "${styleName}_on_key_symbol_color",
    )
}

@Composable
fun ThemeEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var state by remember { mutableStateOf<ThemeEditorState?>(null) }
    var selectedSchemeIndex by remember { mutableIntStateOf(0) }
    var selectedStyleName by remember { mutableStateOf<String?>(null) }
    var selectedKeyInfo by remember { mutableStateOf<String?>(null) }
    var previewExpanded by remember { mutableStateOf(true) }
    var selectedThemeTab by rememberSaveable { mutableIntStateOf(0) }
    val themeTabStates = remember { List(ThemeEditorTab.entries.size) { LazyListState() } }
    var previewTopBarMode by remember { mutableStateOf(PreviewTopBarMode.TOOLBAR) }
    var showTopBarPicker by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDiscard by remember { mutableStateOf(false) }
    var showSaveAs by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showLayoutPicker by remember { mutableStateOf(false) }
    var showSchemePicker by remember { mutableStateOf(false) }
    var showAddPalette by remember { mutableStateOf(false) }
    var showAddToken by remember { mutableStateOf(false) }
    var selectedPaletteName by remember { mutableStateOf("") }

    val keyboardIds = remember { ThemeManager.keyboardNames }
    var previewKeyboardId by remember {
        mutableStateOf(keyboardIds.firstOrNull { it == "default" } ?: keyboardIds.firstOrNull().orEmpty())
    }
    val previewLayout =
        remember(previewKeyboardId, state?.revision) {
            ThemeManager.getKeyboard(previewKeyboardId)
                ?: ThemeManager.getKeyboard("default")
                ?: keyboardIds.firstNotNullOfOrNull { ThemeManager.getKeyboard(it) }
        }

    LaunchedEffect(Unit) {
        val sourceId = ThemeManager.activeAppearance.themeId.ifBlank { DEFAULT_THEME_ID }
        runCatching {
            withContext(Dispatchers.IO) { ThemeEditorStore.loadForEditing(sourceId) }
        }.onSuccess { theme ->
            val managed = ThemeEditorStore.isEditorManaged(sourceId)
            state = ThemeEditorState(sourceId, theme, if (managed) sourceId else null)
            val activeId = ColorManager.activeColorSchemeOrNull?.id
            selectedSchemeIndex = theme.colorSchemes.indexOfFirst { it.id == activeId }.takeIf { it >= 0 } ?: 0
        }.onFailure { error ->
            loadError = error.message ?: error.javaClass.simpleName
        }
        loading = false
    }

    val currentState = state
    if (loading) {
        SettingsPage(title = stringResource(R.string.theme_editor), onBack = onBack) {
            Text(
                text = context.getString(R.string.theme_editor_loading),
                modifier = Modifier.padding(24.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        return
    }
    if (currentState == null) {
        SettingsPage(title = stringResource(R.string.theme_editor), onBack = onBack) {
            Column(Modifier.padding(24.dp)) {
                Text(text = context.getString(R.string.theme_editor_load_failed, loadError.orEmpty()), color = MiuixTheme.colorScheme.error)
                Spacer(Modifier.padding(top = 12.dp))
                TextButton(text = context.getString(R.string.theme_editor_back), onClick = onBack)
            }
        }
        return
    }

    val theme = currentState.theme
    val schemes = theme.colorSchemes
    val safeSchemeIndex = selectedSchemeIndex.coerceIn(0, (schemes.size - 1).coerceAtLeast(0))
    val scheme = schemes.getOrNull(safeSchemeIndex) ?: fallbackScheme
    val previewThemeId = currentState.targetId ?: currentState.sourceId
    val paletteName =
        selectedPaletteName.takeIf { it in theme.palettes }
            ?: scheme.palette.takeIf { it in theme.palettes }
            ?: theme.palettes.keys.firstOrNull().orEmpty()
    val previewPaletteScheme = if (paletteName.isNotEmpty()) scheme.copy(palette = paletteName) else scheme
    val previewSchemeName = scheme.name.takeIf { it.isNotBlank() } ?: scheme.id
    val previewLayoutName =
        ThemeManager.getKeyboard(previewKeyboardId)?.name?.takeIf { it.isNotBlank() } ?: previewKeyboardId

    fun handleKeyClick(key: com.carlson.lyraime.ime.keyboard.Key) {
        val styleName =
            KeyStyleResolver.resolveEffectiveStyleName(
                key.configuredStyle,
                key.configuredClick,
                theme.keyStyles,
                ThemeBuiltinKeyStyles.parents,
            )
        selectedStyleName = styleName
        selectedKeyInfo = context.getString(R.string.theme_editor_key_info, key.row + 1, key.column + 1, styleName)
        showFullscreen = false
    }

    fun save(asNewId: String? = null) {
        if (saving) return
        val validationError = ThemeEditorStore.validate(currentState.theme)
        if (validationError != null) {
            Toast.makeText(context, context.getString(R.string.theme_editor_validation_failed, validationError), Toast.LENGTH_LONG).show()
            return
        }
        val isNewTarget = asNewId != null || currentState.targetId == null
        val requestedId =
            when {
                asNewId != null -> asNewId
                currentState.targetId != null -> currentState.targetId!!
                else -> ThemeEditorStore.suggestCopyId(currentState.sourceId)
            }
        if (!ThemeEditorStore.isValidId(requestedId)) {
            Toast.makeText(context, context.getString(R.string.theme_editor_invalid_id, requestedId), Toast.LENGTH_LONG).show()
            return
        }
        var themeToSave = currentState.theme
        if (asNewId == null && currentState.targetId == null) {
            val suffix = context.getString(R.string.theme_editor_copy_suffix)
            if (themeToSave.name.isNotBlank() && !themeToSave.name.endsWith(suffix)) {
                themeToSave = themeToSave.copy(name = themeToSave.name + suffix)
            }
        }
        saving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                ThemeEditorStore.saveTheme(requestedId, themeToSave, overwrite = !isNewTarget)
            }
            result.onSuccess {
                currentState.markSaved(themeToSave, requestedId)
                runCatching { ThemeManager.selectTheme(requestedId, forceReload = true) }
                    .onFailure { error ->
                        Toast.makeText(context, context.getString(R.string.theme_editor_switch_failed, error.message.orEmpty()), Toast.LENGTH_LONG).show()
                    }
                Toast.makeText(context, context.getString(R.string.theme_editor_saved_applied, requestedId), Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                Toast.makeText(context, context.getString(R.string.theme_editor_save_failed, error.message.orEmpty()), Toast.LENGTH_LONG).show()
            }
            saving = false
        }
    }

    fun updateScheme(transform: (ColorScheme) -> ColorScheme) {
        currentState.edit { t ->
            val list = t.colorSchemes.toMutableList()
            if (list.isEmpty()) return@edit t
            val idx = selectedSchemeIndex.coerceIn(list.indices)
            list[idx] = transform(list[idx])
            t.copy(colorSchemes = list)
        }
    }

    fun editStyle(
        styleName: String,
        transform: (KeyStyle) -> KeyStyle,
    ) {
        currentState.edit { t ->
            val existing = t.keyStyles[styleName] ?: initialKeyStyle(styleName)
            t.copy(keyStyles = t.keyStyles + (styleName to transform(existing)))
        }
    }

    val usedStyles =
        remember(previewLayout, theme.keyStyles, currentState.revision) {
            val styles = linkedSetOf<String>()
            previewLayout?.rows?.flatMap { it.keys }?.forEach { key ->
                if (!key.spacer) {
                    styles.add(
                        KeyStyleResolver.resolveEffectiveStyleName(
                            key.style,
                            key.actions.click,
                            theme.keyStyles,
                            ThemeBuiltinKeyStyles.parents,
                        ),
                    )
                }
            }
            styles
        }
    val visibleStyles =
        (theme.keyStyles.keys + usedStyles).distinct().sortedWith(
            compareBy<String> { it != "default" }.thenBy { it },
        )

    BackHandler(enabled = selectedStyleName != null) {
        selectedStyleName = null
        selectedKeyInfo = null
    }
    BackHandler(enabled = selectedStyleName == null && currentState.dirty) {
        showDiscard = true
    }

    SettingsPage(
        title = selectedStyleName?.let { context.getString(R.string.theme_editor_key_style_title, it) } ?: stringResource(R.string.theme_editor),
        onBack = {
            when {
                selectedStyleName != null -> {
                    selectedStyleName = null
                    selectedKeyInfo = null
                }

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
                        contentDescription = context.getString(R.string.theme_editor_more_actions),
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
                            text = context.getString(R.string.theme_editor_fullscreen_preview),
                            onClick = {
                                showMoreMenu = false
                                if (previewLayout != null) showFullscreen = true
                            },
                            enabled = previewLayout != null,
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.theme_editor_color_switch_value,
                                previewSchemeName,
                            ),
                            onClick = {
                                showMoreMenu = false
                                showSchemePicker = true
                            },
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(
                                R.string.theme_editor_layout_switch_value,
                                previewLayoutName,
                            ),
                            onClick = {
                                showMoreMenu = false
                                showLayoutPicker = true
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
                                context.getString(R.string.theme_editor_saving)
                            } else {
                                context.getString(R.string.theme_editor_save)
                            },
                            onClick = {
                                showMoreMenu = false
                                save()
                            },
                            enabled = !saving,
                        )
                        LayoutPopupMenuItem(
                            text = context.getString(R.string.theme_editor_save_as),
                            onClick = {
                                showMoreMenu = false
                                if (selectedStyleName == null) showSaveAs = true
                            },
                            enabled = selectedStyleName == null && !saving,
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
        ) {
            // WYSIWYG preview pinned at the top
            Column(modifier = Modifier.fillMaxWidth()) {
                if (previewExpanded) {
                    PreviewFrame {
                        ThemeKeyboardPreview(
                            theme = theme,
                            scheme = scheme,
                            themeId = previewThemeId,
                            layout = previewLayout,
                            revision = currentState.revision,
                            onKeyClick = ::handleKeyClick,
                            topBarMode = previewTopBarMode,
                        )
                    }
                }
            }

            if (selectedStyleName != null) {
                KeyStyleDetailContent(
                    theme = theme,
                    scheme = scheme,
                    styleName = selectedStyleName!!,
                    keyInfo = selectedKeyInfo,
                    explicit = theme.keyStyles.containsKey(selectedStyleName),
                    onEdit = { transform -> editStyle(selectedStyleName!!, transform) },
                    onRemove = {
                        currentState.edit { t -> t.copy(keyStyles = t.keyStyles - selectedStyleName!!) }
                    },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    TabRow(
                        tabs = ThemeEditorTab.entries.map { context.getString(it.titleRes) },
                        selectedTabIndex = selectedThemeTab,
                        onTabSelected = { selectedThemeTab = it },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        minWidth = 112.dp,
                        maxWidth = 180.dp,
                        itemSpacing = 6.dp,
                    )
                    LazyColumn(
                        state = themeTabStates[selectedThemeTab],
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        if (selectedThemeTab == ThemeEditorTab.BASIC.ordinal) {
                            settingsSection(title = null, key = "basic") {
                                EditorTextRow(context.getString(R.string.theme_editor_name), theme.name) { value -> currentState.edit { it.copy(name = value) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_version), theme.version) { value -> currentState.edit { it.copy(version = value) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_author), theme.author) { value -> currentState.edit { it.copy(author = value) } }
                                SettingsRowDivider()
                                val schemeIds = listOf("") + schemes.map { it.id }
                                val schemeLabels = listOf(context.getString(R.string.theme_editor_unset)) + schemes.map { it.name.ifBlank { it.id } }
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_default_light),
                                    value = theme.appearance.light,
                                    options = schemeIds,
                                    labels = schemeLabels,
                                    onSelect = { index ->
                                        currentState.edit { it.copy(appearance = it.appearance.copy(light = schemeIds[index])) }
                                    },
                                )
                                SettingsRowDivider()
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_default_dark),
                                    value = theme.appearance.dark,
                                    options = schemeIds,
                                    labels = schemeLabels,
                                    onSelect = { index ->
                                        currentState.edit { it.copy(appearance = it.appearance.copy(dark = schemeIds[index])) }
                                    },
                                )
                            }
                        }

                        if (selectedThemeTab == ThemeEditorTab.COLORS.ordinal) {
                            settingsSection(title = context.getString(R.string.theme_editor_section_schemes), key = "schemes") {
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_current_scheme),
                                    value = scheme.id,
                                    options = schemes.map { it.id },
                                    labels = schemes.map { it.name.ifBlank { it.id } },
                                    onSelect = { selectedSchemeIndex = it },
                                    emptyTextRes = R.string.theme_editor_new_scheme,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                ) {
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_new),
                                        onClick = {
                                            val newId = nextSchemeId(schemes)
                                            val newScheme = ColorScheme(
                                                id = newId,
                                                name = context.getString(R.string.theme_editor_new_scheme_name),
                                                appearance = "light",
                                                colors = mapOf(
                                                    "text_color" to "#000000",
                                                    "back_color" to "#FFFFFF",
                                                ),
                                            )
                                            currentState.edit { it.copy(colorSchemes = it.colorSchemes + newScheme) }
                                            selectedSchemeIndex = currentState.theme.colorSchemes.lastIndex
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_duplicate),
                                        onClick = {
                                            if (schemes.isEmpty()) return@TextButton
                                            val newId = nextSchemeId(schemes)
                                            val copy = scheme.copy(id = newId, name = scheme.name.ifBlank { scheme.id } + context.getString(R.string.theme_editor_copy_suffix))
                                            currentState.edit { it.copy(colorSchemes = it.colorSchemes + copy) }
                                            selectedSchemeIndex = currentState.theme.colorSchemes.lastIndex
                                        },
                                        enabled = schemes.isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_delete),
                                        onClick = {
                                            if (schemes.size <= 1) return@TextButton
                                            val removed = scheme.id
                                            val remaining = schemes.filterIndexed { index, _ -> index != safeSchemeIndex }
                                            var appearance = theme.appearance
                                            if (appearance.light == removed) appearance = appearance.copy(light = remaining.first().id)
                                            if (appearance.dark == removed) appearance = appearance.copy(dark = remaining.first().id)
                                            currentState.edit {
                                                it.copy(
                                                    colorSchemes = remaining,
                                                    appearance = appearance,
                                                )
                                            }
                                            selectedSchemeIndex = safeSchemeIndex.coerceAtMost(remaining.lastIndex)
                                        },
                                        enabled = schemes.size > 1,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_scheme_id), scheme.id) { value -> updateScheme { it.copy(id = value) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_display_name), scheme.name) { value -> updateScheme { it.copy(name = value) } }
                                SettingsRowDivider()
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_appearance_type),
                                    value = scheme.appearance,
                                    options = listOf("", "light", "dark"),
                                    labels = listOf(context.getString(R.string.theme_editor_unset), context.getString(R.string.theme_editor_light), context.getString(R.string.theme_editor_dark)),
                                    onSelect = { index ->
                                        updateScheme { it.copy(appearance = listOf("", "light", "dark")[index]) }
                                    },
                                )
                                SettingsRowDivider()
                                val pairOptions = listOf("") + schemes.map { it.id }
                                val pairLabels = listOf(context.getString(R.string.theme_editor_unset)) + schemes.map { it.name.ifBlank { it.id } }
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_pair_scheme),
                                    value = scheme.pair,
                                    options = pairOptions,
                                    labels = pairLabels,
                                    onSelect = { index -> updateScheme { it.copy(pair = pairOptions[index]) } },
                                )
                                SettingsRowDivider()
                                val paletteOptions = listOf("") + theme.palettes.keys.toList()
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_palette_ref),
                                    value = scheme.palette,
                                    options = paletteOptions,
                                    labels = paletteOptions.map { it.ifBlank { context.getString(R.string.theme_editor_none) } },
                                    onSelect = { index -> updateScheme { it.copy(palette = paletteOptions[index]) } },
                                )
                                SettingsRowDivider()
                                Text(
                                    text = context.getString(R.string.theme_editor_color_roles),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                ThemeEditorCatalog.colorRoles.forEachIndexed { index, role ->
                                    if (index > 0) SettingsRowDivider()
                                    val value = scheme.colors[role].orEmpty()
                                    EditorColorRow(
                                        title = role,
                                        value = value,
                                        swatch = resolvePreviewSwatch(theme, scheme, role),
                                        onChange = { newValue ->
                                            updateScheme { current ->
                                                current.copy(
                                                    colors = if (newValue.isBlank()) {
                                                        current.colors - role
                                                    } else {
                                                        current.colors + (role to newValue)
                                                    },
                                                )
                                            }
                                        },
                                    )
                                }
                            }

                            settingsSection(title = context.getString(R.string.theme_editor_section_palettes), key = "palettes") {
                                EditorChoiceRow(
                                    title = context.getString(R.string.theme_editor_current_palette),
                                    value = paletteName,
                                    options = theme.palettes.keys.toList(),
                                    onSelect = { index ->
                                        selectedPaletteName = theme.palettes.keys.toList()[index]
                                    },
                                    emptyTextRes = R.string.theme_editor_no_palette,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp),
                                ) {
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_new_palette),
                                        onClick = { showAddPalette = true },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_add_token),
                                        onClick = { showAddToken = true },
                                        enabled = paletteName.isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        text = context.getString(R.string.theme_editor_delete_palette),
                                        onClick = {
                                            if (paletteName.isEmpty()) return@TextButton
                                            currentState.edit { it.copy(palettes = it.palettes - paletteName) }
                                            selectedPaletteName = ""
                                        },
                                        enabled = paletteName.isNotEmpty(),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                val tokens = theme.palettes[paletteName].orEmpty()
                                if (tokens.isEmpty()) {
                                    Text(
                                        text = if (paletteName.isBlank()) context.getString(R.string.theme_editor_no_palettes) else context.getString(R.string.theme_editor_palette_no_tokens),
                                        modifier = Modifier.padding(16.dp),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                } else {
                                    SettingsRowDivider()
                                    tokens.keys.sorted().forEachIndexed { index, token ->
                                        if (index > 0) SettingsRowDivider()
                                        val value = tokens[token].orEmpty()
                                        EditorColorRow(
                                            title = token,
                                            value = value,
                                            swatch = resolvePreviewSwatch(theme, previewPaletteScheme, value),
                                            onChange = { newValue ->
                                                currentState.edit { t ->
                                                    val palette = t.palettes[paletteName].orEmpty().toMutableMap()
                                                    if (newValue.isBlank()) palette.remove(token) else palette[token] = newValue
                                                    t.copy(palettes = t.palettes + (paletteName to palette))
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedThemeTab == ThemeEditorTab.STYLE.ordinal) {
                            settingsSection(title = null, key = "style") {
                                Text(
                                    text = context.getString(R.string.theme_editor_fonts),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                fontRows.forEachIndexed { index, (labelRes, get, set) ->
                                    if (index > 0) SettingsRowDivider()
                                    EditorFloatRow(context.getString(labelRes), get(theme.generalStyle.fonts)) { value ->
                                        currentState.edit { t ->
                                            t.copy(generalStyle = t.generalStyle.copy(fonts = set(t.generalStyle.fonts, value)))
                                        }
                                    }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_horizontal_gap), theme.generalStyle.horizontalGap) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(horizontalGap = value)) }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_vertical_gap), theme.generalStyle.verticalGap) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(verticalGap = value)) }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_content_padding), theme.generalStyle.contentPadding) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(contentPadding = value)) }
                                }
                                SettingsRowDivider()
                                EditorFloatRow(context.getString(R.string.theme_editor_round_corner), theme.generalStyle.roundCorner.all) { value ->
                                    currentState.edit {
                                        it.copy(generalStyle = it.generalStyle.copy(roundCorner = it.generalStyle.roundCorner.copy(all = value)))
                                    }
                                }
                                SettingsRowDivider()
                                EditorFloatRow(context.getString(R.string.theme_editor_shadow_radius), theme.generalStyle.shadow.radius) { value ->
                                    currentState.edit {
                                        it.copy(generalStyle = it.generalStyle.copy(shadow = it.generalStyle.shadow.copy(radius = value)))
                                    }
                                }
                                SettingsRowDivider()
                                EditorTextRow(
                                    title = context.getString(R.string.theme_editor_shadow_direction),
                                    value = theme.generalStyle.shadow.direction.orEmpty().joinToString(","),
                                ) { value ->
                                    val directions = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                                    currentState.edit {
                                        it.copy(generalStyle = it.generalStyle.copy(shadow = it.generalStyle.shadow.copy(direction = directions)))
                                    }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_border_width), theme.generalStyle.border.width) { value ->
                                    currentState.edit {
                                        it.copy(generalStyle = it.generalStyle.copy(border = it.generalStyle.border.copy(width = value)))
                                    }
                                }
                                SettingsRowDivider()
                                EditorColorRow(
                                    title = context.getString(R.string.theme_editor_border_color),
                                    value = theme.generalStyle.border.color,
                                    swatch = resolvePreviewSwatch(theme, scheme, theme.generalStyle.border.color.ifBlank { "border_color" }),
                                    onChange = { value ->
                                        currentState.edit {
                                            it.copy(generalStyle = it.generalStyle.copy(border = it.generalStyle.border.copy(color = value)))
                                        }
                                    },
                                )
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_popup_bottom_margin), theme.generalStyle.popupBottomMargin) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(popupBottomMargin = value)) }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_popup_width), theme.generalStyle.popupWidth) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(popupWidth = value)) }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_popup_height), theme.generalStyle.popupHeight) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(popupHeight = value)) }
                                }
                                SettingsRowDivider()
                                EditorIntRow(context.getString(R.string.theme_editor_popup_key_height), theme.generalStyle.popupKeyHeight) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(popupKeyHeight = value)) }
                                }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_background_folder), theme.generalStyle.backgroundFolder.ifBlank { "backgrounds" }) { value ->
                                    currentState.edit { it.copy(generalStyle = it.generalStyle.copy(backgroundFolder = value)) }
                                }
                                SettingsRowDivider()
                                val offsets = theme.generalStyle.offset
                                listOf(
                                    R.string.theme_editor_offset_text to Triple(offsets.text, { t: Theme, p: com.carlson.lyraime.data.theme.model.OffsetPoint -> t.copy(generalStyle = t.generalStyle.copy(offset = t.generalStyle.offset.copy(text = p))) }, { t: Theme -> t.generalStyle.offset.text }),
                                    R.string.theme_editor_offset_symbol to Triple(offsets.symbol, { t: Theme, p: com.carlson.lyraime.data.theme.model.OffsetPoint -> t.copy(generalStyle = t.generalStyle.copy(offset = t.generalStyle.offset.copy(symbol = p))) }, { t: Theme -> t.generalStyle.offset.symbol }),
                                    R.string.theme_editor_offset_hint to Triple(offsets.hint, { t: Theme, p: com.carlson.lyraime.data.theme.model.OffsetPoint -> t.copy(generalStyle = t.generalStyle.copy(offset = t.generalStyle.offset.copy(hint = p))) }, { t: Theme -> t.generalStyle.offset.hint }),
                                    R.string.theme_editor_offset_press to Triple(offsets.press, { t: Theme, p: com.carlson.lyraime.data.theme.model.OffsetPoint -> t.copy(generalStyle = t.generalStyle.copy(offset = t.generalStyle.offset.copy(press = p))) }, { t: Theme -> t.generalStyle.offset.press }),
                                ).forEachIndexed { index, (labelRes, data) ->
                                    val (point, setPoint, getPoint) = data
                                    val label = context.getString(labelRes)
                                    if (index > 0) SettingsRowDivider()
                                    EditorFloatRow(context.getString(R.string.theme_editor_offset_x, label), point.x) { value ->
                                        currentState.edit { t -> setPoint(t, getPoint(t).copy(x = value)) }
                                    }
                                    SettingsRowDivider()
                                    EditorFloatRow(context.getString(R.string.theme_editor_offset_y, label), point.y) { value ->
                                        currentState.edit { t -> setPoint(t, getPoint(t).copy(y = value)) }
                                    }
                                }
                                SettingsRowDivider()
                                val enter = theme.generalStyle.enterLabel
                                fun editEnter(transform: (GeneralStyle.EnterLabel) -> GeneralStyle.EnterLabel) {
                                    currentState.edit { t ->
                                        t.copy(
                                            generalStyle = t.generalStyle.copy(
                                                customEnterLabel = transform(t.generalStyle.enterLabel),
                                            ),
                                        )
                                    }
                                }
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "default"), enter.default) { v -> editEnter { it.copy(default = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "go"), enter.go) { v -> editEnter { it.copy(go = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "done"), enter.done) { v -> editEnter { it.copy(done = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "next"), enter.next) { v -> editEnter { it.copy(next = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "pre"), enter.pre) { v -> editEnter { it.copy(pre = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "search"), enter.search) { v -> editEnter { it.copy(search = v) } }
                                SettingsRowDivider()
                                EditorTextRow(context.getString(R.string.theme_editor_enter_label, "send"), enter.send) { v -> editEnter { it.copy(send = v) } }
                            }
                        }
                        if (selectedThemeTab == ThemeEditorTab.KEY_STYLES.ordinal) {
                            settingsSection(title = null, key = "key-styles") {
                                Text(
                                    text = context.getString(R.string.theme_editor_key_styles_hint),
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                if (visibleStyles.isEmpty()) {
                                    Text(
                                        text = context.getString(R.string.theme_editor_no_key_styles),
                                        modifier = Modifier.padding(16.dp),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                } else {
                                    visibleStyles.forEachIndexed { index, styleName ->
                                        if (index > 0) SettingsRowDivider()
                                        SettingsValueRow(
                                            title = styleName,
                                            value = if (theme.keyStyles.containsKey(styleName)) context.getString(R.string.theme_editor_customized) else context.getString(R.string.theme_editor_inherited),
                                            onClick = {
                                                selectedStyleName = styleName
                                                selectedKeyInfo = null
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedThemeTab == ThemeEditorTab.OTHER.ordinal) {
                            settingsSection(title = null, key = "other") {
                                EditorTextRow(context.getString(R.string.theme_editor_toolbar_back_style), theme.toolBar.backStyle) { value ->
                                    currentState.edit { it.copy(toolBar = it.toolBar.copy(backStyle = value)) }
                                }
                                SettingsRowDivider()
                                val candidates = theme.candidatesTool ?: com.carlson.lyraime.data.theme.model.CandidatesTool()
                                EditorIntRow(context.getString(R.string.theme_editor_candidates_nav_width), candidates.navWidth) { value ->
                                    currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(navWidth = value)) }
                                }
                                SettingsRowDivider()
                                EditorFloatRow(context.getString(R.string.theme_editor_candidates_popup_text_size), candidates.popupTextSize) { value ->
                                    currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(popupTextSize = value)) }
                                }
                                SettingsRowDivider()
                                EditorColorRow(
                                    title = context.getString(R.string.theme_editor_candidates_popup_text_color),
                                    value = candidates.popupTextColor,
                                    swatch = resolvePreviewSwatch(theme, scheme, candidates.popupTextColor),
                                    onChange = { value ->
                                        currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(popupTextColor = value)) }
                                    },
                                )
                                SettingsRowDivider()
                                EditorColorRow(
                                    title = context.getString(R.string.theme_editor_candidates_popup_background),
                                    value = candidates.popupBackgroundColor,
                                    swatch = resolvePreviewSwatch(theme, scheme, candidates.popupBackgroundColor),
                                    onChange = { value ->
                                        currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(popupBackgroundColor = value)) }
                                    },
                                )
                                SettingsRowDivider()
                                EditorColorRow(
                                    title = context.getString(R.string.theme_editor_candidates_background),
                                    value = candidates.background,
                                    swatch = resolvePreviewSwatch(theme, scheme, candidates.background),
                                    onChange = { value ->
                                        currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(background = value)) }
                                    },
                                )
                                SettingsRowDivider()
                                EditorColorRow(
                                    title = context.getString(R.string.theme_editor_candidates_separator),
                                    value = candidates.separatorColor,
                                    swatch = resolvePreviewSwatch(theme, scheme, candidates.separatorColor),
                                    onChange = { value ->
                                        currentState.edit { it.copy(candidatesTool = (it.candidatesTool ?: candidates).copy(separatorColor = value)) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDiscard) {
        ConfirmDialog(
            title = context.getString(R.string.theme_editor_discard_title),
            message = context.getString(R.string.theme_editor_discard_message),
            confirmText = context.getString(R.string.theme_editor_discard_confirm),
            onConfirm = {
                currentState.resetEdits()
                onBack()
            },
            onDismiss = { showDiscard = false },
        )
    }

    if (showSaveAs) {
        TextInputDialog(
            title = context.getString(R.string.theme_editor_save_copy_title),
            initial = ThemeEditorStore.suggestCopyId(currentState.sourceId),
            onDismiss = { showSaveAs = false },
            onConfirm = { id ->
                showSaveAs = false
                save(asNewId = id.trim())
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

    if (showSchemePicker) {
        val options = schemes.map { it.id }
        SingleChoiceDialog(
            title = context.getString(R.string.theme_editor_preview_scheme_title),
            items = schemes.map { it.name.ifBlank { it.id } },
            selectedIndex = safeSchemeIndex,
            onDismiss = { showSchemePicker = false },
            onSelect = { index ->
                selectedSchemeIndex = index
                showSchemePicker = false
            },
        )
    }

    if (showLayoutPicker) {
        val ids = keyboardIds
        SingleChoiceDialog(
            title = context.getString(R.string.theme_editor_preview_layout_title),
            items = ids.map { id -> ThemeManager.getKeyboard(id)?.name?.takeIf { it.isNotBlank() } ?: id },
            selectedIndex = ids.indexOf(previewKeyboardId),
            onDismiss = { showLayoutPicker = false },
            onSelect = { index ->
                previewKeyboardId = ids.getOrNull(index).orEmpty()
                showLayoutPicker = false
            },
        )
    }

    if (showAddPalette) {
        TextInputDialog(
            title = context.getString(R.string.theme_editor_palette_name),
            initial = "palette_${theme.palettes.size + 1}",
            onDismiss = { showAddPalette = false },
            onConfirm = { name ->
                val normalized = name.trim()
                showAddPalette = false
                if (normalized.isNotEmpty()) {
                    currentState.edit { it.copy(palettes = it.palettes + (normalized to it.palettes[normalized].orEmpty())) }
                    selectedPaletteName = normalized
                }
            },
        )
    }

    if (showAddToken) {
        TextInputDialog(
            title = context.getString(R.string.theme_editor_token_name),
            initial = "",
            onDismiss = { showAddToken = false },
            onConfirm = { name ->
                val normalized = name.trim()
                showAddToken = false
                if (normalized.isNotEmpty() && paletteName.isNotEmpty()) {
                    currentState.edit { t ->
                        val palette = t.palettes[paletteName].orEmpty() + (normalized to "#FFFFFF")
                        t.copy(palettes = t.palettes + (paletteName to palette))
                    }
                }
            },
        )
    }

    if (showFullscreen) {
        ThemeFullscreenPreview(
            theme = theme,
            scheme = scheme,
            themeId = previewThemeId,
            layout = previewLayout,
            revision = currentState.revision,
            onKeyClick = ::handleKeyClick,
            onClose = { showFullscreen = false },
            topBarMode = previewTopBarMode,
        )
    }
}

private fun nextSchemeId(schemes: List<ColorScheme>): String {
    var index = schemes.size + 1
    while (schemes.any { it.id == "scheme$index" }) index++
    return "scheme$index"
}

@Composable
private fun KeyStyleDetailContent(
    theme: Theme,
    scheme: ColorScheme,
    styleName: String,
    keyInfo: String?,
    explicit: Boolean,
    onEdit: ((KeyStyle) -> KeyStyle) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val current = theme.keyStyles[styleName] ?: initialKeyStyle(styleName)
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (!keyInfo.isNullOrBlank()) {
            item {
                Text(
                    text = keyInfo,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        item {
            Text(
                text = if (explicit) context.getString(R.string.theme_editor_style_explicit) else context.getString(R.string.theme_editor_style_implicit),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        settingsSection(title = context.getString(R.string.theme_editor_style_fields), key = "key-style-fields") {
            ThemeEditorCatalog.keyStyleFields.forEachIndexed { index, field ->
                if (index > 0) SettingsRowDivider()
                val value = field.get(current)
                val label = context.getString(field.labelRes)
                if (field.key == "extends") {
                    EditorTextRow(label, value, emptyTextRes = R.string.theme_editor_no_inherit) { newValue ->
                        onEdit { field.set(it, newValue) }
                    }
                } else {
                    EditorColorRow(
                        title = label,
                        value = value,
                        swatch = resolvePreviewSwatch(theme, scheme, value),
                        onChange = { newValue -> onEdit { field.set(it, newValue) } },
                    )
                }
            }
        }
        if (explicit) {
            item {
                TextButton(
                    text = context.getString(R.string.theme_editor_remove_override),
                    onClick = onRemove,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        }
    }
}
