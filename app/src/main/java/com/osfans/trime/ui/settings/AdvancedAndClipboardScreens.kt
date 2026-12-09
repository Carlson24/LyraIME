/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.content.ComponentName
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.osfans.trime.BuildConfig
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.prefs.PreferenceRows
import com.osfans.trime.ui.compose.prefs.rememberPreferenceValue

@Composable
fun AdvancedSettingsScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().advanced
    val context = LocalContext.current
    val uiMode by prefs.uiMode.rememberPreferenceValue()
    val showAppIcon by prefs.showAppIcon.rememberPreferenceValue()

    LaunchedEffect(uiMode) {
        val mode = when (uiMode) {
            AppPrefs.Advanced.UiMode.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppPrefs.Advanced.UiMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            AppPrefs.Advanced.UiMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    val firstIconEffect = remember { booleanArrayOf(true) }
    LaunchedEffect(showAppIcon) {
        if (firstIconEffect[0]) {
            firstIconEffect[0] = false
            return@LaunchedEffect
        }
        val state = if (showAppIcon) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, "${BuildConfig.APPLICATION_ID}.MainLauncherAlias"),
            state,
            PackageManager.DONT_KILL_APP,
        )
    }

    SettingsPage(title = stringResource(R.string.advanced), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "advanced") {
                PreferenceRows(prefs)
            }
        }
    }
}

@Composable
fun ClipboardSettingsScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().clipboard
    val context = LocalContext.current
    val screenshotWatch by prefs.clipboardScreenshotWatch.rememberPreferenceValue()

    LaunchedEffect(screenshotWatch) {
        if (!screenshotWatch) return@LaunchedEffect
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_MEDIA_IMAGES,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            prefs.clipboardScreenshotWatch.setValue(false)
            Toast.makeText(context, R.string.clipboard_screenshot_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    SettingsPage(title = stringResource(R.string.clipboard), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "clipboard") {
                PreferenceRows(prefs)
            }
        }
    }
}
