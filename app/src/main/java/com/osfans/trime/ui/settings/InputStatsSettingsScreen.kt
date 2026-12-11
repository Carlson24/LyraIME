/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.osfans.trime.R
import com.osfans.trime.data.stats.InputStatsRepository
import com.osfans.trime.data.stats.InputStatsSnapshot
import com.osfans.trime.data.stats.InputStatsTotals
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsInfoRow
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.util.formatDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun InputStatsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    var pendingExport by remember { mutableStateOf<File?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val snapshot by produceState(InputStatsSnapshot(), Unit) {
        InputStatsRepository.flushAsync()
        InputStatsRepository.refreshExternalStats()
        InputStatsRepository.observeSnapshot().collect { value = it }
    }

    fun formatNumber(value: Long) = numberFormat.format(value)
    fun formatPercent(part: Long, total: Long): String {
        if (total <= 0L) return "0.00"
        return String.format(Locale.getDefault(), "%.2f", part * 100.0 / total)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val file = pendingExport
        pendingExport = null
        if (uri == null || file == null || !file.isFile) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        file.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            file.delete()
            Toast.makeText(
                context,
                if (success) R.string.stats_export_success else R.string.stats_export_failure,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun startExport() {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                File(context.cacheDir, "input_stats_export.json").apply { delete() }
            }
            val result = withContext(Dispatchers.IO) { InputStatsRepository.exportToFile(file) }
            if (result.isFailure) {
                file.delete()
                Toast.makeText(context, R.string.stats_export_failure, Toast.LENGTH_SHORT).show()
                return@launch
            }
            pendingExport = file
            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            exportLauncher.launch("input_stats_$timestamp.json")
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.cacheDir, "input_stats_import.json").also { target ->
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Cannot open input stream")
                    }
                }.getOrNull()
            }
            if (file == null || !file.isFile || file.length() == 0L) {
                file?.delete()
                Toast.makeText(context, R.string.stats_import_invalid, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val result = withContext(Dispatchers.IO) { InputStatsRepository.importFromFile(file) }
            file.delete()
            Toast.makeText(
                context,
                if (result.isSuccess) R.string.stats_import_success else R.string.stats_import_failure,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val keyboardCategory = stringResource(R.string.stats_keyboard_category)
    val lengthCategory = stringResource(R.string.stats_length_category)
    val voiceCategory = stringResource(R.string.stats_voice_category)
    val schemaCategory = stringResource(R.string.stats_schema_category)
    val dataCategory = stringResource(R.string.stats_data_category)

    SettingsPage(title = stringResource(R.string.input_statistics), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(title = keyboardCategory) {
                SettingsInfoRow(
                    title = stringResource(R.string.stats_input_total),
                    summary = stringResource(
                        R.string.stats_input_total_summary,
                        formatNumber(snapshot.keyboard.chars),
                        formatNumber(snapshot.keyboard.entries),
                    ),
                )
                SettingsInfoRow(
                    title = stringResource(R.string.stats_today_input),
                    summary = stringResource(
                        R.string.stats_input_total_summary,
                        formatNumber(snapshot.keyboardToday.chars),
                        formatNumber(snapshot.keyboardToday.entries),
                    ),
                )
                SettingsInfoRow(
                    title = stringResource(R.string.stats_speed),
                    summary = snapshot.keyboardSpeedCharsPerMinute?.let {
                        stringResource(R.string.stats_speed_value, String.format(Locale.getDefault(), "%.1f", it))
                    } ?: stringResource(R.string.stats_empty_value),
                )
                SettingsInfoRow(
                    title = stringResource(R.string.stats_active_days),
                    summary = stringResource(R.string.stats_days_value, formatNumber(snapshot.activeDays.toLong())),
                )
            }
            settingsSection(title = lengthCategory) {
                val labels = listOf(
                    1 to R.string.stats_bucket_single,
                    2 to R.string.stats_bucket_two,
                    3 to R.string.stats_bucket_three,
                    4 to R.string.stats_bucket_four,
                    5 to R.string.stats_bucket_more,
                )
                labels.forEach { (bucket, title) ->
                    val totals = snapshot.buckets[bucket] ?: InputStatsTotals()
                    SettingsInfoRow(
                        title = stringResource(title),
                        summary = stringResource(
                            R.string.stats_bucket_summary,
                            formatNumber(totals.chars),
                            formatNumber(totals.entries),
                            formatPercent(totals.chars, snapshot.keyboard.chars),
                        ),
                    )
                }
            }
            settingsSection(title = voiceCategory) {
                SettingsInfoRow(
                    title = stringResource(R.string.stats_voice_builtin),
                    summary = stringResource(
                        R.string.stats_voice_summary,
                        formatNumber(snapshot.voiceBuiltin.entries),
                        formatNumber(snapshot.voiceBuiltin.chars),
                        formatVoiceDuration(snapshot.voiceBuiltinDurationMs),
                    ),
                )
                SettingsInfoRow(
                    title = stringResource(R.string.stats_voice_aidl),
                    summary = stringResource(
                        R.string.stats_voice_summary,
                        formatNumber(snapshot.voiceAidl.entries),
                        formatNumber(snapshot.voiceAidl.chars),
                        formatVoiceDuration(snapshot.voiceAidlDurationMs),
                    ),
                )
            }
            settingsSection(title = schemaCategory) {
                if (snapshot.schemas.isEmpty()) {
                    SettingsInfoRow(title = stringResource(R.string.stats_no_schema_data))
                } else {
                    snapshot.schemas.forEach { schema ->
                        SettingsInfoRow(
                            title = schema.schemaName.ifBlank { schema.schemaId },
                            summary = stringResource(
                                R.string.stats_schema_summary,
                                formatNumber(schema.entryCount),
                                formatNumber(schema.charCount),
                                formatDateTime(schema.lastUsedAt),
                            ),
                        )
                    }
                }
            }
            settingsSection(title = dataCategory) {
                ArrowPreference(
                    title = stringResource(R.string.stats_export),
                    summary = stringResource(R.string.stats_export_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Save) },
                    onClick = { startExport() },
                )
                ArrowPreference(
                    title = stringResource(R.string.stats_import),
                    summary = stringResource(R.string.stats_import_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Import) },
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
                ArrowPreference(
                    title = stringResource(R.string.stats_clear),
                    summary = stringResource(R.string.stats_clear_summary),
                    startAction = {
                        DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error)
                    },
                    onClick = { showClearConfirm = true },
                )
            }
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.stats_clear),
            message = stringResource(R.string.stats_clear_confirm),
            onConfirm = {
                InputStatsRepository.clear()
                Toast.makeText(context, R.string.stats_cleared, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun formatVoiceDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0L)
    return stringResource(
        R.string.stats_voice_duration,
        totalSeconds / 3600,
        (totalSeconds % 3600) / 60,
        totalSeconds % 60,
    )
}
