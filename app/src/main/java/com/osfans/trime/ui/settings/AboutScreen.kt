/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.osfans.trime.BuildConfig
import com.osfans.trime.R
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.util.Const
import com.osfans.trime.util.formatDateTime
import top.yukonga.miuix.kmp.preference.ArrowPreference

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
                )
                ArrowPreference(
                    title = stringResource(R.string.opencc_version),
                    summary = BuildConfig.OPENCC_VERSION,
                )
                ArrowPreference(
                    title = stringResource(R.string.sherpa_onnx_version),
                    summary = BuildConfig.SHERPA_ONNX_VERSION,
                )
                ArrowPreference(
                    title = stringResource(R.string.build_info),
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
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Const.PRIVACY_POLICY_URL)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.source_code),
                    summary = stringResource(R.string.git_repo),
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.BUILD_GIT_REPO)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.license),
                    summary = Const.LICENSE_SPDX_ID,
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Const.LICENSE_URL)))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.open_source_licenses),
                    summary = stringResource(R.string.licenses_of_third_party_libraries),
                    onClick = onOpenLicense,
                )
            }
        }
    }
}
