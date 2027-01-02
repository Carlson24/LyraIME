/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows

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
