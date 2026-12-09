/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.prefs.PreferenceRows

@Composable
fun GeneralSettingsScreen(onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.general), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "general") {
                PreferenceRows(AppPrefs.defaultInstance().general)
            }
        }
    }
}

@Composable
fun CandidatesSettingsScreen(onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.candidates_window), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidates") {
                PreferenceRows(AppPrefs.defaultInstance().candidates)
            }
        }
    }
}
