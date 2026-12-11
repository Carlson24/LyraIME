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
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.soundeffect.SoundEffectManager
import com.osfans.trime.data.theme.ColorManager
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
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Music2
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
fun ThemeSettingsScreen(onBack: () -> Unit) {
    val prefs = ThemeManager.prefs
    val selectedTheme by prefs.selectedTheme.rememberPreferenceValue()
    var themes by remember { mutableStateOf<List<ThemeItem>>(emptyList()) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showKeyboardPicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }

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
            add(ThemePrefs.KEYBOARD_LAYOUT)
            add(ThemePrefs.NORMAL_MODE_COLOR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                add(ThemePrefs.NAVBAR_BACKGROUND)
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
                ArrowPreference(
                    title = stringResource(R.string.keyboard_layout),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = { showKeyboardPicker = true },
                    holdDownState = showKeyboardPicker,
                )
                ArrowPreference(
                    title = stringResource(R.string.normal_mode_color),
                    summary = colorName,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ThemeCategories) },
                    onClick = { showColorPicker = true },
                    holdDownState = showColorPicker,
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
                themes.getOrNull(index)?.let { ThemeManager.selectTheme(it.configId) }
            },
        )
    }

    if (showKeyboardPicker) {
        val ids = remember(themes, showKeyboardPicker) { visibleKeyboardIds() }
        val names = ids.map { ThemeManager.getKeyboard(it)?.name ?: it }
        SingleChoiceDialog(
            title = stringResource(R.string.keyboard_layout),
            items = names,
            selectedIndex = -1,
            onDismiss = { showKeyboardPicker = false },
            onSelect = { },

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
}

private fun visibleKeyboardIds(): List<String> {
    val visibleIds = linkedSetOf<String>()
    for (id in ThemeManager.keyboardNames) {
        val keyboard = ThemeManager.getKeyboard(id) ?: continue
        if (keyboard.dynamicMode) {
            if (keyboard.dynamicOriginal.isNotEmpty()) {
                visibleIds.add(keyboard.dynamicOriginal)
            }
        } else {
            visibleIds.add(id)
        }
    }
    return visibleIds.toList()
}
