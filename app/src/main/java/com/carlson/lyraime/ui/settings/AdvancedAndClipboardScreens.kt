/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.Manifest
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.TrimeApplication
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.preference.ArrowPreference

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

private val clipboardBasicKeys = setOf(
    AppPrefs.Clipboard.CLIPBOARD_LISTENING,
    AppPrefs.Clipboard.CLIPBOARD_LIMIT,
    AppPrefs.Clipboard.CLIPBOARD_SUGGESTION,
    AppPrefs.Clipboard.CLIPBOARD_SUGGESTION_TIMEOUT,
    AppPrefs.Clipboard.CLIPBOARD_RETURN_AFTER_PASTE,
    AppPrefs.Clipboard.CLIPBOARD_SCREENSHOT_WATCH,
)

private val clipboardRulesKeys = setOf(
    AppPrefs.Clipboard.CLIPBOARD_COMPARE_RULES,
    AppPrefs.Clipboard.CLIPBOARD_OUTPUT_RULES,
    AppPrefs.Clipboard.CLIPBOARD_EXTRACT_RULES,
    AppPrefs.Clipboard.CLIPBOARD_MASK_SENSITIVE,
    AppPrefs.Clipboard.CLIPBOARD_SENSITIVE_KEYWORDS,
)

private val clipboardSyncKeys = setOf(
    AppPrefs.Clipboard.SYNC_CLIPBOARD_ENABLED,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_SERVER_TYPE,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_SERVER_BASE,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_USERNAME,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_PASSWORD,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_WEBDAV_REMOTE_PATH,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_AUTO_PULL,
    AppPrefs.Clipboard.SYNC_CLIPBOARD_PULL_INTERVAL_SEC,
)

@Composable
fun ClipboardSettingsScreen(
    onBack: () -> Unit,
    onOpenBasic: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSync: () -> Unit,
) {
    SettingsPage(title = stringResource(R.string.clipboard), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "clipboard-links") {
                ArrowPreference(
                    title = stringResource(R.string.clipboard_basic_settings),
                    summary = stringResource(R.string.clipboard_basic_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Copy) },
                    onClick = onOpenBasic,
                )
                ArrowPreference(
                    title = stringResource(R.string.clipboard_rules_privacy),
                    summary = stringResource(R.string.clipboard_rules_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Filter) },
                    onClick = onOpenRules,
                )
                ArrowPreference(
                    title = stringResource(R.string.clipboard_sync_settings),
                    summary = stringResource(R.string.clipboard_sync_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.CloudFill) },
                    onClick = onOpenSync,
                )
            }
        }
    }
}

@Composable
fun ClipboardBasicSettingsScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().clipboard
    val context = LocalContext.current
    val screenshotWatch by prefs.clipboardScreenshotWatch.rememberPreferenceValue()
    val imageReadPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            (context.applicationContext as? TrimeApplication)?.startScreenshotWatcherIfEnabled()
        } else {
            prefs.clipboardScreenshotWatch.setValue(false)
            Toast.makeText(context, R.string.clipboard_screenshot_permission_denied, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(screenshotWatch) {
        if (!screenshotWatch) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(
            context,
            imageReadPermission,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(imageReadPermission)
        }
    }

    SettingsPage(title = stringResource(R.string.clipboard_basic_settings), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "clipboard-basic") {
                PreferenceRows(prefs, includedKeys = clipboardBasicKeys)
            }
        }
    }
}

@Composable
fun ClipboardRulesSettingsScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().clipboard
    SettingsPage(title = stringResource(R.string.clipboard_rules_privacy), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "clipboard-rules") {
                PreferenceRows(prefs, includedKeys = clipboardRulesKeys)
            }
        }
    }
}

@Composable
fun ClipboardSyncSettingsScreen(onBack: () -> Unit) {
    val prefs = AppPrefs.defaultInstance().clipboard
    SettingsPage(title = stringResource(R.string.clipboard_sync_settings), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "clipboard-sync") {
                PreferenceRows(prefs, includedKeys = clipboardSyncKeys)
            }
        }
    }
}
