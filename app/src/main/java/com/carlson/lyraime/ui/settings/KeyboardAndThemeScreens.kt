/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.carlson.lyraime.R
import com.carlson.lyraime.data.grammar.GrammarModel
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.LayoutPackageItem
import com.carlson.lyraime.data.theme.LayoutPackageLoader
import com.carlson.lyraime.data.theme.ThemeCheckResult
import com.carlson.lyraime.data.theme.ThemeChecker
import com.carlson.lyraime.data.theme.ThemeFontList
import com.carlson.lyraime.data.theme.ThemeItem
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.ThemePrefs
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AiWriting
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.ErrorCorrection
import top.yukonga.miuix.kmp.icon.symbol.HapticIntensity
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.ThemeCategories
import top.yukonga.miuix.kmp.icon.symbol.Underline
import top.yukonga.miuix.kmp.preference.ArrowPreference

private val keyboardBehaviorKeys = setOf(
    AppPrefs.Keyboard.LANDSCAPE_MODE,
    AppPrefs.Keyboard.AUTO_FLOAT_LANDSCAPE,
    AppPrefs.Keyboard.SPLIT_SPACE_PERCENT,
    AppPrefs.Keyboard.HIDE_INPUT_BAR,
    AppPrefs.Keyboard.AUTO_CAPS,
    AppPrefs.Keyboard.RESET_ASCII_ON_FOCUS,
    AppPrefs.Keyboard.ENTER_LABEL_MODE,
    AppPrefs.Keyboard.LOCK_ON_APP_SWITCH,
    AppPrefs.Keyboard.RESET_ASCII_ON_SWITCH,
    AppPrefs.Keyboard.SPEAK_ON_KEYPRESS,
    AppPrefs.Keyboard.SPEAK_ON_COMMIT,
    AppPrefs.Keyboard.POPUP_ON_KEY_PRESS,
    AppPrefs.Keyboard.EXPAND_KEYPRESS_AREA,
    AppPrefs.Keyboard.SWIPE_TRAVEL,
    AppPrefs.Keyboard.SWIPE_VELOCITY,
    AppPrefs.Keyboard.LONG_PRESS_TIMEOUT,
    AppPrefs.Keyboard.REPEAT_INTERVAL,
    AppPrefs.Keyboard.DOUBLE_TAP_TIMEOUT,
    AppPrefs.Keyboard.SLIDE_STEP_SIZE,
)

private val keyboardSizeKeys = setOf(
    AppPrefs.Keyboard.KEYBOARD_HEIGHT_PORTRAIT,
    AppPrefs.Keyboard.KEYBOARD_HEIGHT_LANDSCAPE,
    AppPrefs.Keyboard.KEYBOARD_SIDE_PADDING,
    AppPrefs.Keyboard.KEYBOARD_SIDE_PADDING_LANDSCAPE,
    AppPrefs.Keyboard.KEYBOARD_BOTTOM_PADDING,
)

private val liquidKeys = setOf(
    AppPrefs.Keyboard.LIQUID_COLUMNS,
    AppPrefs.Keyboard.LIQUID_ROWS,
    AppPrefs.Keyboard.LIQUID_BOTTOM_PADDING,
)

private val candidateBehaviorKeys = setOf(
    AppPrefs.Candidates.MODE,
    AppPrefs.Candidates.LAYOUT,
    AppPrefs.Candidates.POSITION,
    AppPrefs.Candidates.DISABLE_WINDOW_ON_LANDSCAPE,
    AppPrefs.Candidates.REVERSE_VERTICAL,
    AppPrefs.Candidates.HORIZONTAL_CANDIDATE_MODE,
    AppPrefs.Candidates.MAX_SPAN_COUNT,
)

private val candidateWindowStyleKeys = setOf(
    AppPrefs.Candidates.WINDOW_PADDING_VERTICAL,
    AppPrefs.Candidates.WINDOW_PADDING_HORIZONTAL,
    AppPrefs.Candidates.WINDOW_ITEM_PADDING_VERTICAL,
    AppPrefs.Candidates.WINDOW_ITEM_PADDING_HORIZONTAL,
    AppPrefs.Candidates.WINDOW_MIN_WIDTH,
    AppPrefs.Candidates.WINDOW_CORNER_RADIUS,
    AppPrefs.Candidates.WINDOW_BORDER,
    AppPrefs.Candidates.WINDOW_SHADOW,
    AppPrefs.Candidates.WINDOW_ALPHA,
    AppPrefs.Candidates.WINDOW_LABEL_FONT_SIZE,
    AppPrefs.Candidates.WINDOW_TEXT_FONT_SIZE,
    AppPrefs.Candidates.WINDOW_COMMENT_FONT_SIZE,
)

private val candidateBarStyleKeys = setOf(
    AppPrefs.Candidates.CANDIDATE_BAR_BORDER,
    AppPrefs.Candidates.CANDIDATE_BAR_BORDER_ROUND,
    AppPrefs.Candidates.CANDIDATE_BAR_PADDING,
    AppPrefs.Candidates.CANDIDATE_BAR_SPACING,
    AppPrefs.Candidates.CANDIDATE_BAR_TEXT_VERTICAL_BIAS,
    AppPrefs.Candidates.CANDIDATE_BAR_HEIGHT,
    AppPrefs.Candidates.CANDIDATE_ITEM_CORNER_RADIUS,
    AppPrefs.Candidates.CANDIDATE_SHOW_LABEL,
    AppPrefs.Candidates.CANDIDATE_COMMENT_HEIGHT,
    AppPrefs.Candidates.CANDIDATE_COMMENT_POSITION,
    AppPrefs.Candidates.CANDIDATE_COMMENT_VERTICAL_BIAS,
)

@Composable
fun InputKeyboardScreen(
    onBack: () -> Unit,
    onOpenLayout: () -> Unit,
    onOpenBehavior: () -> Unit,
    onOpenSize: () -> Unit,
    onOpenLiquid: () -> Unit,
    onOpenKeyFeedback: () -> Unit,
) {
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    val layoutPackage by keyboardPrefs.layoutPackage.rememberPreferenceValue()
    var layoutPackages by remember { mutableStateOf<List<LayoutPackageItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        layoutPackages = withContext(Dispatchers.IO) { LayoutPackageLoader.listLayoutPackages() }
    }

    val effectiveLayoutPackage = layoutPackage.ifBlank { AppPrefs.Keyboard.DEFAULT_LAYOUT_PACKAGE }
    val selectedLayoutPackageName = layoutPackages.firstOrNull { it.id == effectiveLayoutPackage }?.name
        ?: effectiveLayoutPackage

    SettingsPage(title = stringResource(R.string.input_keyboard_layout), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "keyboard-layout-links") {
                ArrowPreference(
                    title = stringResource(R.string.keyboard_layout_page),
                    summary = selectedLayoutPackageName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = onOpenLayout,
                )
                ArrowPreference(
                    title = stringResource(R.string.keyboard_behavior_section),
                    summary = stringResource(R.string.keyboard_behavior_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = onOpenBehavior,
                )
                ArrowPreference(
                    title = stringResource(R.string.keyboard_size_section),
                    summary = stringResource(R.string.keyboard_size_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenSize,
                )
                ArrowPreference(
                    title = stringResource(R.string.liquid_override_page),
                    summary = stringResource(R.string.liquid_override_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenLiquid,
                )
            }
            settingsSection(key = "keyboard-actions") {
                ArrowPreference(
                    title = stringResource(R.string.key_feedback),
                    summary = stringResource(R.string.key_feedback_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.HapticIntensity) },
                    onClick = onOpenKeyFeedback,
                )
            }
        }
    }
}

@Composable
fun InputKeyboardLayoutScreen(
    onBack: () -> Unit,
    onOpenLayoutEditor: () -> Unit = {},
) {
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    val layoutPackage by keyboardPrefs.layoutPackage.rememberPreferenceValue()
    var layoutPackages by remember { mutableStateOf<List<LayoutPackageItem>>(emptyList()) }
    var showLayoutPackagePicker by remember { mutableStateOf(false) }
    var showKeyboardOrderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        layoutPackages = withContext(Dispatchers.IO) { LayoutPackageLoader.listLayoutPackages() }
    }

    val effectiveLayoutPackage = layoutPackage.ifBlank { AppPrefs.Keyboard.DEFAULT_LAYOUT_PACKAGE }
    val selectedLayoutPackageName = layoutPackages.firstOrNull { it.id == effectiveLayoutPackage }?.name
        ?: effectiveLayoutPackage
    val layoutSectionTitle = stringResource(R.string.keyboard_layout_section)

    SettingsPage(title = stringResource(R.string.keyboard_layout_page), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(
                title = layoutSectionTitle,
                key = "keyboard-layout",
            ) {
                ArrowPreference(
                    title = stringResource(R.string.layout_package),
                    summary = selectedLayoutPackageName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = { showLayoutPackagePicker = true },
                    holdDownState = showLayoutPackagePicker,
                )
                ArrowPreference(
                    title = stringResource(R.string.keyboard_order),
                    summary = stringResource(R.string.keyboard_order_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = { showKeyboardOrderDialog = true },
                    holdDownState = showKeyboardOrderDialog,
                )
                ArrowPreference(
                    title = stringResource(R.string.layout_editor),
                    summary = stringResource(R.string.layout_editor_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Edit) },
                    onClick = onOpenLayoutEditor,
                )
                PreferenceRows(
                    keyboardPrefs,
                    includedKeys = setOf(AppPrefs.Keyboard.MANUAL_LAYOUT_MODE),
                )
            }
        }
    }

    if (showKeyboardOrderDialog) {
        KeyboardOrderDialog(onDismiss = { showKeyboardOrderDialog = false })
    }

    if (showLayoutPackagePicker) {
        val items = remember(layoutPackages) { layoutPackages.map { it.name } }
        val selectedIndex = layoutPackages.indexOfFirst {
            it.id == layoutPackage.ifBlank { AppPrefs.Keyboard.DEFAULT_LAYOUT_PACKAGE }
        }.coerceAtLeast(0)
        SingleChoiceDialog(
            title = stringResource(R.string.layout_package),
            items = items,
            selectedIndex = selectedIndex,
            onDismiss = { showLayoutPackagePicker = false },
            onSelect = { index ->
                layoutPackages.getOrNull(index)?.id?.let { ThemeManager.selectLayoutPackage(it) }
                showLayoutPackagePicker = false
            },
        )
    }
}

@Composable
fun InputKeyboardBehaviorScreen(onBack: () -> Unit) {
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    SettingsPage(title = stringResource(R.string.keyboard_behavior_section), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "keyboard-behavior") {
                PreferenceRows(keyboardPrefs, includedKeys = keyboardBehaviorKeys)
            }
        }
    }
}

@Composable
fun InputKeyboardSizeScreen(onBack: () -> Unit) {
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    val resetLabel = stringResource(R.string.restore_default_values)
    SettingsPage(title = stringResource(R.string.keyboard_size_section), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "keyboard-size") {
                PreferenceRows(keyboardPrefs, includedKeys = keyboardSizeKeys)
            }
            settingsSection(key = "keyboard-size-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        keyboardPrefs.keyboardHeightPortrait.setValue(
                            AppPrefs.Keyboard.KEYBOARD_HEIGHT_PORTRAIT_DEFAULT,
                        )
                        keyboardPrefs.keyboardHeightLandscape.setValue(
                            AppPrefs.Keyboard.KEYBOARD_HEIGHT_LANDSCAPE_DEFAULT,
                        )
                        keyboardPrefs.keyboardSidePadding.setValue(0)
                        keyboardPrefs.keyboardSidePaddingLandscape.setValue(0)
                        keyboardPrefs.keyboardBottomPadding.setValue(0)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun InputKeyboardLiquidScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
) {
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    val layoutName = ThemeManager.activeLayoutPackageId.ifBlank { AppPrefs.Keyboard.DEFAULT_LAYOUT_PACKAGE }
    val categoriesTitle = stringResource(R.string.liquid_categories_title)
    val categoriesSummary = stringResource(R.string.liquid_categories_summary, layoutName)
    val pageTitle = stringResource(R.string.liquid_override_page)
    val resetLabel = stringResource(R.string.restore_default_values)
    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(title = categoriesTitle, key = "liquid-categories-entry") {
                ArrowPreference(
                    title = categoriesTitle,
                    summary = categoriesSummary,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ListView) },
                    onClick = onOpenCategories,
                )
            }
            settingsSection(key = "liquid-override") {
                PreferenceRows(keyboardPrefs, includedKeys = liquidKeys)
            }
            settingsSection(key = "liquid-override-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        keyboardPrefs.liquidColumns.setValue(6)
                        keyboardPrefs.liquidRows.setValue(5)
                        keyboardPrefs.liquidBottomPadding.setValue(10)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun InputAppearanceScreen(
    onBack: () -> Unit,
    onOpenThemeFonts: () -> Unit,
    onOpenThemeEditor: () -> Unit = {},
) {
    val prefs = ThemeManager.prefs
    val selectedTheme by prefs.selectedTheme.rememberPreferenceValue()
    val themeFontList by prefs.themeFontList.rememberPreferenceValue()
    val scope = rememberCoroutineScope()
    var themes by remember { mutableStateOf<List<ThemeItem>>(emptyList()) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showCheckPicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var checkingTheme by remember { mutableStateOf<ThemeItem?>(null) }
    var checkingCancelling by remember { mutableStateOf(false) }
    var checkJob by remember { mutableStateOf<Job?>(null) }
    var checkResult by remember { mutableStateOf<ThemeCheckResult?>(null) }

    LaunchedEffect(Unit) {
        themes = withContext(Dispatchers.IO) { ThemeManager.getAllThemes() }
    }

    val selectedThemeName = themes.firstOrNull { it.configId == selectedTheme }?.name ?: selectedTheme
    val colorSchemes = ThemeManager.activeTheme.colorSchemes
    val activeColor = ColorManager.activeColorScheme
    val colorName = colorSchemes.firstOrNull { it.id == activeColor.id }?.name?.takeIf { it.isNotBlank() } ?: activeColor.id
    val appearanceSectionTitle = stringResource(R.string.appearance_section)
    val appearancePreferenceKeys = remember {
        buildSet {
            add(ThemePrefs.FOLLOW_SYSTEM_DAY_NIGHT)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                add(ThemePrefs.NAVBAR_BACKGROUND)
            }
        }
    }

    fun checkTheme(theme: ThemeItem, switchOnSuccess: Boolean) {
        if (checkingTheme != null) return
        checkingTheme = theme
        checkingCancelling = false
        checkJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    ThemeChecker.check(theme.configId) { !isActive }
                }
                if (switchOnSuccess && result.isSuccess) {
                    ThemeManager.selectTheme(theme.configId)
                } else {
                    checkResult = result
                }
            } finally {
                checkingTheme = null
                checkingCancelling = false
                checkJob = null
            }
        }
    }

    SettingsPage(title = stringResource(R.string.input_appearance), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "theme-actions") {
                ArrowPreference(
                    title = stringResource(R.string.selected_theme),
                    summary = selectedThemeName.ifEmpty { stringResource(R.string.disable) },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Theme) },
                    onClick = { showThemePicker = true },
                    holdDownState = showThemePicker,
                )
                ArrowPreference(
                    title = stringResource(R.string.normal_mode_color),
                    summary = colorName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ThemeCategories) },
                    onClick = { showColorPicker = true },
                    holdDownState = showColorPicker,
                )
                val enabledFontCount = ThemeFontList.enabledFiles(themeFontList).size
                ArrowPreference(
                    title = stringResource(R.string.theme_font_list),
                    summary = if (enabledFontCount > 0) {
                        stringResource(R.string.theme_font_list_enabled_count, enabledFontCount)
                    } else {
                        stringResource(R.string.theme_font_list_default)
                    },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Underline) },
                    onClick = onOpenThemeFonts,
                )
                ArrowPreference(
                    title = stringResource(R.string.theme_editor),
                    summary = stringResource(R.string.theme_editor_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Edit) },
                    onClick = onOpenThemeEditor,
                )
                ArrowPreference(
                    title = stringResource(R.string.theme_check),
                    summary = stringResource(R.string.theme_check_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ErrorCorrection) },
                    onClick = { showCheckPicker = true },
                    holdDownState = showCheckPicker,
                )
            }
            settingsSection(
                title = appearanceSectionTitle,
                key = "theme-appearance",
            ) {
                PreferenceRows(prefs, includedKeys = appearancePreferenceKeys)
            }
        }
    }

    if (showThemePicker) {
        SingleChoiceDialog(
            title = stringResource(R.string.selected_theme),
            items = themes.map { it.name },
            selectedIndex = themes.indexOfFirst { it.configId == selectedTheme },
            onDismiss = { showThemePicker = false },
            onSelect = { index ->
                themes.getOrNull(index)?.let { theme ->
                    if (ThemeChecker.isUserTheme(theme.configId)) {
                        checkTheme(theme, switchOnSuccess = true)
                    } else {
                        ThemeManager.selectTheme(theme.configId)
                    }
                }
            },
        )
    }

    if (showCheckPicker) {
        SingleChoiceDialog(
            title = stringResource(R.string.theme_check_pick_title),
            items = themes.map { it.name },
            selectedIndex = themes.indexOfFirst { it.configId == selectedTheme },
            onDismiss = { showCheckPicker = false },
            onSelect = { index ->
                themes.getOrNull(index)?.let { checkTheme(it, switchOnSuccess = false) }
            },
        )
    }

    if (showColorPicker) {
        SingleChoiceDialog(
            title = stringResource(R.string.normal_mode_color),
            items = colorSchemes.map { it.name.ifEmpty { it.id } },
            selectedIndex = colorSchemes.indexOfFirst { it.id == activeColor.id },
            onDismiss = { showColorPicker = false },
            onSelect = { index ->
                colorSchemes.getOrNull(index)?.let(ColorManager::setColorScheme)
            },
        )
    }

    checkingTheme?.let { theme ->
        ProgressDialog(
            title = stringResource(R.string.theme_check),
            message = stringResource(R.string.theme_check_loading, theme.name),
            progress = null,
            onCancel = {
                checkingCancelling = true
                checkJob?.cancel()
            },
        )
    }

    checkResult?.let { result ->
        ThemeCheckDialog(
            result = result,
            onDismiss = { checkResult = null },
        )
    }
}

@Composable
fun InputCandidatesScreen(
    onBack: () -> Unit,
    onOpenBehavior: () -> Unit,
    onOpenWindowStyle: () -> Unit,
    onOpenBarStyle: () -> Unit,
    onOpenToolbar: () -> Unit,
    onOpenPreedit: () -> Unit,
    onOpenSyncInput: () -> Unit,
) {
    SettingsPage(title = stringResource(R.string.input_candidates_preedit), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-links") {
                ArrowPreference(
                    title = stringResource(R.string.candidate_window_behavior),
                    summary = stringResource(R.string.candidate_behavior_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ListView) },
                    onClick = onOpenBehavior,
                )
                ArrowPreference(
                    title = stringResource(R.string.candidate_window_style),
                    summary = stringResource(R.string.candidate_window_style_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenWindowStyle,
                )
                ArrowPreference(
                    title = stringResource(R.string.candidate_bar_style),
                    summary = stringResource(R.string.candidate_bar_style_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = onOpenBarStyle,
                )
                ArrowPreference(
                    title = stringResource(R.string.toolbar_settings),
                    summary = stringResource(R.string.toolbar_settings_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = onOpenToolbar,
                )
                ArrowPreference(
                    title = stringResource(R.string.preedit_area),
                    summary = stringResource(R.string.preedit_area_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenPreedit,
                )
                ArrowPreference(
                    title = stringResource(R.string.sync_input),
                    summary = stringResource(R.string.sync_input_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenSyncInput,
                )
            }
        }
    }
}

@Composable
fun InputCandidatesBehaviorScreen(onBack: () -> Unit) {
    val candidates = AppPrefs.defaultInstance().candidates
    SettingsPage(title = stringResource(R.string.candidate_window_behavior), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-behavior") {
                PreferenceRows(candidates, includedKeys = candidateBehaviorKeys)
            }
        }
    }
}

@Composable
fun InputCandidatesWindowStyleScreen(onBack: () -> Unit) {
    val candidates = AppPrefs.defaultInstance().candidates
    SettingsPage(title = stringResource(R.string.candidate_window_style), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-window-style") {
                PreferenceRows(candidates, includedKeys = candidateWindowStyleKeys)
            }
        }
    }
}

@Composable
fun InputCandidatesBarStyleScreen(onBack: () -> Unit) {
    val candidates = AppPrefs.defaultInstance().candidates
    val resetLabel = stringResource(R.string.restore_default_values)
    SettingsPage(title = stringResource(R.string.candidate_bar_style), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidate-bar-style") {
                PreferenceRows(candidates, includedKeys = candidateBarStyleKeys)
            }
            settingsSection(key = "candidate-bar-style-reset") {
                TextButton(
                    text = resetLabel,
                    onClick = {
                        candidates.candidateBarBorder.setValue(0)
                        candidates.candidateBarBorderRound.setValue(0f)
                        candidates.candidateBarPadding.setValue(0)
                        candidates.candidateBarSpacing.setValue(0f)
                        candidates.candidateBarTextVerticalBias.setValue(1f)
                        candidates.candidateBarHeight.setValue(28)
                        candidates.candidateItemCornerRadius.setValue(5f)
                        candidates.candidateShowLabel.setValue(AppPrefs.Candidates.CandidateShowLabel.HIDE)
                        candidates.candidateCommentHeight.setValue(12)
                        candidates.candidateCommentPosition.setValue(
                            AppPrefs.Candidates.CandidateCommentPosition.RIGHT,
                        )
                        candidates.candidateCommentVerticalBias.setValue(0f)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun InputVoiceGrammarScreen(
    onBack: () -> Unit,
    onOpenVoiceInput: () -> Unit,
    onOpenGrammarModel: () -> Unit,
) {
    val prefs = AppPrefs.defaultInstance()
    val selectedGrammarModel by prefs.grammar.selectedModel.rememberPreferenceValue()
    val grammarName = GrammarModel.entries
        .firstOrNull { it.name == selectedGrammarModel }
        ?.let { stringResource(it.titleRes) }

    SettingsPage(title = stringResource(R.string.input_voice_grammar), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "voice-grammar") {
                ArrowPreference(
                    title = stringResource(R.string.voice_input),
                    summary = currentVoiceInputSummary(),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Mic) },
                    onClick = onOpenVoiceInput,
                )
                ArrowPreference(
                    title = stringResource(R.string.grammar_model_title),
                    summary = grammarName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.AiWriting) },
                    onClick = onOpenGrammarModel,
                )
            }
        }
    }
}
