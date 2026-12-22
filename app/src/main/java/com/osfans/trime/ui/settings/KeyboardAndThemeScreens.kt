/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.soundeffect.SoundEffectManager
import com.osfans.trime.data.theme.ColorManager
import com.osfans.trime.data.theme.ThemeCheckResult
import com.osfans.trime.data.theme.ThemeChecker
import com.osfans.trime.data.theme.ThemeFontList
import com.osfans.trime.data.theme.ThemeItem
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.data.theme.ThemePrefs
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.prefs.PreferenceRows
import com.osfans.trime.ui.compose.prefs.rememberPreferenceValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ErrorCorrection
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.ThemeCategories
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun KeyboardSettingsScreen(onBack: () -> Unit) {
    var showSoundEffectPicker by remember { mutableStateOf(false) }
    val activeSoundEffect = SoundEffectManager.activeSoundEffect?.name.orEmpty()
    val keyboardPrefs = AppPrefs.defaultInstance().keyboard
    val soundOnKeyPress by keyboardPrefs.soundOnKeyPress.rememberPreferenceValue()
    val useCustomSoundEffect by keyboardPrefs.useCustomSoundEffect.rememberPreferenceValue()

    SettingsPage(title = stringResource(R.string.virtual_keyboard), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "keyboard-prefs") {
                PreferenceRows(
                    keyboardPrefs,
                    rowOverrides = mapOf(
                        AppPrefs.Keyboard.CUSTOM_SOUND_EFFECT to {
                            ArrowPreference(
                                title = stringResource(R.string.custom_sound_effect_name),
                                summary = activeSoundEffect.ifEmpty { stringResource(R.string.disable) },
                                startAction = { DialogRowIcon(MiuixIcons.Symbol.Music2) },
                                onClick = { showSoundEffectPicker = true },
                                holdDownState = showSoundEffectPicker,
                                enabled = soundOnKeyPress && useCustomSoundEffect,
                            )
                        },
                    ),
                )
            }
        }
    }

    if (showSoundEffectPicker) {
        val effects = SoundEffectManager.getAllSoundEffects().map { it.name }
        SingleChoiceDialog(
            title = stringResource(R.string.custom_sound_effect_name),
            items = effects,
            selectedIndex = effects.indexOf(activeSoundEffect),
            onDismiss = { showSoundEffectPicker = false },
            onSelect = { index ->
                effects.getOrNull(index)?.let(SoundEffectManager::switchEffect)
            },
        )
    }
}

@Composable
fun ThemeSettingsScreen(
    onBack: () -> Unit,
    onOpenThemeFonts: () -> Unit,
    onOpenPreedit: () -> Unit,
    onOpenSyncInput: () -> Unit,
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
    val colorName = colorSchemes.firstOrNull { it.id == activeColor.id }?.colors?.get("name") ?: activeColor.id
    val excludedPreferenceKeys = remember {
        buildSet {
            add(ThemePrefs.SELECTED_THEME)
            add(ThemePrefs.NORMAL_MODE_COLOR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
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

    SettingsPage(title = stringResource(R.string.theme), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "theme-actions") {
                ArrowPreference(
                    title = stringResource(R.string.selected_theme),
                    summary = selectedThemeName.ifEmpty { stringResource(R.string.disable) },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Theme) },
                    onClick = { showThemePicker = true },
                    holdDownState = showThemePicker,
                )
                val enabledFontCount = ThemeFontList.enabledFiles(themeFontList).size
                ArrowPreference(
                    title = stringResource(R.string.theme_font_list),
                    summary = if (enabledFontCount > 0) {
                        stringResource(R.string.theme_font_list_enabled_count, enabledFontCount)
                    } else {
                        stringResource(R.string.theme_font_list_default)
                    },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenThemeFonts,
                )
                ArrowPreference(
                    title = stringResource(R.string.theme_check),
                    summary = stringResource(R.string.theme_check_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ErrorCorrection) },
                    onClick = { showCheckPicker = true },
                    holdDownState = showCheckPicker,
                )
                ArrowPreference(
                    title = stringResource(R.string.normal_mode_color),
                    summary = colorName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ThemeCategories) },
                    onClick = { showColorPicker = true },
                    holdDownState = showColorPicker,
                )
                ArrowPreference(
                    title = stringResource(R.string.preedit_area),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenPreedit,
                )
                ArrowPreference(
                    title = stringResource(R.string.sync_input),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    onClick = onOpenSyncInput,
                )
            }
            settingsSection(key = "theme-prefs") {
                PreferenceRows(prefs, excludedKeys = excludedPreferenceKeys)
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
            items = colorSchemes.map { it.colors["name"] ?: it.id },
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
            cancelling = checkingCancelling,
        )
    }

    checkResult?.let { result ->
        ThemeCheckDialog(
            result = result,
            onDismiss = { checkResult = null },
        )
    }
}
