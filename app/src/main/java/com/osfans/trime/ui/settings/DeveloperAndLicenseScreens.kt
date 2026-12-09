/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.osfans.trime.R
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.util.AppUtils
import com.osfans.trime.util.Logcat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun DeveloperSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var showClear by remember { mutableStateOf(false) }
    SettingsPage(title = stringResource(R.string.developer), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "developer-actions") {
                ArrowPreference(
                    title = stringResource(R.string.real_time_logs),
                    onClick = { AppUtils.launchLogActivity(context) },
                )
                ArrowPreference(
                    title = stringResource(R.string.real_time_logs_clear),
                    onClick = { showClear = true },
                )
            }
        }
    }
    if (showClear) {
        ConfirmDialog(
            title = stringResource(R.string.real_time_logs_clear),
            message = stringResource(R.string.real_time_logs_confirm),
            onConfirm = { Logcat.default.clearLog() },
            onDismiss = { showClear = false },
        )
    }
}

@Composable
fun LicenseSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var libraries by remember { mutableStateOf<List<Library>>(emptyList()) }
    var selectedLibrary by remember { mutableStateOf<Library?>(null) }

    LaunchedEffect(Unit) {
        libraries = withContext(Dispatchers.IO) {
            runCatching {
                val json = context.resources.openRawResource(R.raw.aboutlibraries)
                    .bufferedReader()
                    .use { it.readText() }
                Libs.Builder()
                    .withJson(json)
                    .build()
                    .libraries
                    .sortedBy {
                        if (it.tag == "native") it.uniqueId.uppercase() else it.uniqueId.lowercase()
                    }
            }.getOrDefault(emptyList())
        }
    }

    SettingsPage(title = stringResource(R.string.license), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "license-list") {
                libraries.forEach { library ->
                    ArrowPreference(
                        title = "${library.uniqueId}:${library.artifactVersion}",
                        summary = library.licenses.joinToString { it.spdxId ?: it.name },
                        onClick = { selectedLibrary = library },
                    )
                }
            }
        }
    }

    selectedLibrary?.let { library ->
        val licenses = library.licenses.toList()
        if (licenses.size <= 1) {
            val license = licenses.firstOrNull()
            ConfirmDialog(
                title = library.uniqueId,
                message = license?.spdxId ?: license?.name,
                confirmText = stringResource(android.R.string.ok),
                onConfirm = {
                    license?.url?.takeIf { it.isNotBlank() }?.let {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it)))
                    }
                    selectedLibrary = null
                },
                onDismiss = { selectedLibrary = null },
            )
        } else {
            SingleChoiceDialog(
                title = library.uniqueId,
                items = licenses.map { it.spdxId ?: it.name },
                selectedIndex = -1,
                onDismiss = { selectedLibrary = null },
                onSelect = { index ->
                    licenses.getOrNull(index)?.url?.takeIf { it.isNotBlank() }?.let {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it)))
                    }
                    selectedLibrary = null
                },
            )
        }
    }
}
