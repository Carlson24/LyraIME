/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.soundeffect.SoundEffectManager
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun KeyFeedbackSettingsScreen(onBack: () -> Unit) {
    var showSoundEffectPicker by remember { mutableStateOf(false) }
    val activeSoundEffect = SoundEffectManager.activeSoundEffect?.name.orEmpty()
    val keyFeedbackPrefs = AppPrefs.defaultInstance().keyFeedback
    val soundOnKeyPress by keyFeedbackPrefs.soundOnKeyPress.rememberPreferenceValue()
    val useCustomSoundEffect by keyFeedbackPrefs.useCustomSoundEffect.rememberPreferenceValue()

    SettingsPage(title = stringResource(R.string.key_feedback), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "key-feedback-prefs") {
                PreferenceRows(
                    keyFeedbackPrefs,
                    rowOverrides = mapOf(
                        AppPrefs.KeyFeedback.CUSTOM_SOUND_EFFECT to {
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
