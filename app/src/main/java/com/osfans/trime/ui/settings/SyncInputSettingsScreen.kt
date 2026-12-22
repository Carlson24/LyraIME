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
fun SyncInputSettingsScreen(onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.sync_input), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "sync-input-prefs") {
                PreferenceRows(AppPrefs.defaultInstance().syncInput)
            }
        }
    }
}
