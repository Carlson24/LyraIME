/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.ui.compose.components.HomePage
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.navigation.SettingsRoute
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Log1
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun HomeScreen(
    onNavigate: (SettingsRoute) -> Unit,
    onDeploy: () -> Unit,
    onTestInput: () -> Unit,
) {
    var showMore by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val configSection = stringResource(R.string.settings_section_config)
    val inputSection = stringResource(R.string.settings_section_input)
    val toolsSection = stringResource(R.string.settings_section_tools)
    HomePage(
        title = stringResource(R.string.trime_app_name),
        subtitle = stringResource(R.string.trime_app_slogan),
        actions = {
            IconButton(onClick = onDeploy) {
                Icon(
                    painter = painterResource(R.drawable.ic_baseline_refresh_reversed_24),
                    contentDescription = stringResource(R.string.deploy),
                )
            }
            IconButton(onClick = onTestInput) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Keyboard),
                    contentDescription = stringResource(R.string.test_input),
                )
            }
            IconButton(onClick = { showMore = true }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                    contentDescription = null,
                )
            }
        },
    ) { padding, scrollBehavior ->
        SettingsList(padding, scrollBehavior = scrollBehavior) {
            settingsSection(title = configSection) {
                HomeRow(
                    title = stringResource(R.string.packages_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Folder), null) },
                    onClick = { onNavigate(SettingsRoute.PackageList) },
                )
                HomeRow(
                    title = stringResource(R.string.user_dictionary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Book), null) },
                    onClick = { onNavigate(SettingsRoute.UserDict) },
                )
                HomeRow(
                    title = stringResource(R.string.profile_and_synchronization),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.AccountsSync), null) },
                    onClick = { onNavigate(SettingsRoute.Profile) },
                )
            }

            settingsSection(title = inputSection) {
                HomeRow(
                    title = stringResource(R.string.general),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Settings), null) },
                    onClick = { onNavigate(SettingsRoute.General) },
                )
                HomeRow(
                    title = stringResource(R.string.virtual_keyboard),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Keyboard), null) },
                    onClick = { onNavigate(SettingsRoute.Keyboard) },
                )
                HomeRow(
                    title = stringResource(R.string.voice_input),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Mic), null) },
                    onClick = { onNavigate(SettingsRoute.VoiceInput) },
                )
                HomeRow(
                    title = stringResource(R.string.input_statistics),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.DigitalStatistics), null) },
                    onClick = { onNavigate(SettingsRoute.InputStats) },
                )
                HomeRow(
                    title = stringResource(R.string.candidates_window),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.ListView), null) },
                    onClick = { onNavigate(SettingsRoute.Candidates) },
                )
                HomeRow(
                    title = stringResource(R.string.theme),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Theme), null) },
                    onClick = { onNavigate(SettingsRoute.Theme) },
                )
                HomeRow(
                    title = stringResource(R.string.clipboard),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Copy), null) },
                    onClick = { onNavigate(SettingsRoute.Clipboard) },
                )
                HomeRow(
                    title = stringResource(R.string.advanced),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Tune), null) },
                    onClick = { onNavigate(SettingsRoute.Advanced) },
                )
            }

            settingsSection(title = toolsSection) {
                HomeRow(
                    title = stringResource(R.string.text_editor_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.File), null) },
                    onClick = {
                        context.startActivity(android.content.Intent(context, com.osfans.trime.ui.texteditor.FileBrowserActivity::class.java))
                    },
                )
                HomeRow(
                    title = stringResource(R.string.git_title),
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_baseline_git_branch_24),
                            contentDescription = null,
                        )
                    },
                    onClick = { onNavigate(SettingsRoute.Git) },
                )
                HomeRow(
                    title = stringResource(R.string.custom_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Download), null) },
                    onClick = { onNavigate(SettingsRoute.CustomTasks) },
                )
            }
        }
    }

    if (showMore) {
        OverlayDialog(
            show = true,
            title = null,
            onDismissRequest = { showMore = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.developer),
                    startAction = {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Log1),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 16.dp).size(24.dp),
                        )
                    },
                    onClick = {
                        showMore = false
                        onNavigate(SettingsRoute.Developer)
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.about),
                    startAction = {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Info),
                            contentDescription = null,
                            modifier = Modifier.padding(end = 16.dp).size(24.dp),
                        )
                    },
                    onClick = {
                        showMore = false
                        onNavigate(SettingsRoute.About)
                    },
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { showMore = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeRow(
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    ArrowPreference(
        title = title,
        startAction = {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.padding(end = 16.dp),
            ) {
                icon()
            }
        },
        onClick = onClick,
    )
}
