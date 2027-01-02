/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.util.Const
import com.carlson.lyraime.util.formatDateTime
import com.carlson.lyraime.util.toast
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.ConvertFile
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.HtmlViewer
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.Privacy
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenLicense: () -> Unit,
) {
    val context = LocalContext.current
    SettingsPage(title = stringResource(R.string.about), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "about-versions") {
                ArrowPreference(
                    title = stringResource(R.string.current_version),
                    summary = Const.VERSION_NAME,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Info) },
                    onClick = {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("${BuildConfig.BUILD_GIT_REPO}/commit/${BuildConfig.BUILD_COMMIT_HASH}"),
                            ),
                        )
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.librime_version),
                    summary = BuildConfig.LIBRIME_VERSION,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Processor) },
                )
                ArrowPreference(
                    title = stringResource(R.string.opencc_version),
                    summary = BuildConfig.OPENCC_VERSION,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ConvertFile) },
                )
                ArrowPreference(
                    title = stringResource(R.string.sherpa_onnx_version),
                    summary = BuildConfig.SHERPA_ONNX_VERSION,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Mic) },
                )
                ArrowPreference(
                    title = stringResource(R.string.build_info),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Document) },
                    summary = context.getString(
                        R.string.build_info_format,
                        BuildConfig.BUILDER,
                        BuildConfig.BUILD_COMMIT_HASH,
                        formatDateTime(BuildConfig.BUILD_TIMESTAMP),
                    ),
                )
            }
            settingsSection(key = "about-links") {
                ArrowPreference(
                    title = stringResource(R.string.privacy_policy),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Privacy) },
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Const.PRIVACY_POLICY_URL)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.source_code),
                    summary = stringResource(R.string.git_repo),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.HtmlViewer) },
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.BUILD_GIT_REPO)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.qq_group_lyraime),
                    summary = stringResource(R.string.qq_group_lyraime_summary, Const.QQ_GROUP_LYRAIME_NUM),
                    startAction = {
                        Icon(
                            painter = painterResource(R.drawable.ic_qq),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 16.dp).size(24.dp),
                        )
                    },
                    onClick = {
                        try {
                            context.startActivity(
                                Intent().apply {
                                    data = Uri.parse(Const.QQ_GROUP_LYRAIME_URL)
                                },
                            )
                        } catch (_: ActivityNotFoundException) {
                            context.toast(R.string.qq_group_open_failed)
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.license),
                    summary = Const.LICENSE_SPDX_ID,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.AuthenticityCheck) },
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Const.LICENSE_URL)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.open_source_licenses),
                    summary = stringResource(R.string.licenses_of_third_party_libraries),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ListView) },
                    onClick = onOpenLicense,
                )
            }
        }
    }
}
