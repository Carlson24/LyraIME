/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.bench

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.carlson.lyraime.R
import com.carlson.lyraime.data.bench.BenchHistoryItem
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private sealed interface BenchAction {
    data object CancelRun : BenchAction

    data class Delete(val item: BenchHistoryItem) : BenchAction

    data object ClearHistory : BenchAction
}

@Composable
fun BenchScreen(
    viewModel: BenchViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    val busy = state.busy
    val controlsEnabled = !busy && !state.snapshotBusy
    val activity = remember(context) { context.findActivity() }
    var pendingAction by remember { mutableStateOf<BenchAction?>(null) }
    var exportItem by remember { mutableStateOf<BenchHistoryItem?>(null) }

    val corpusPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull()
        viewModel.loadCorpus(uri, name)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val item = exportItem
        exportItem = null
        if (uri == null || item == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(item.rawJson.toByteArray(Charsets.UTF_8))
                    } ?: error("output stream unavailable")
                }.isSuccess
            }
            Toast.makeText(
                context,
                if (ok) R.string.bench_export_success else R.string.bench_export_failure,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    DisposableEffect(busy, activity) {
        if (busy) {
            activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    BackHandler(enabled = busy) {
        pendingAction = BenchAction.CancelRun
    }

    val schemaSectionTitle = stringResource(R.string.bench_section_schema)
    val optionsSectionTitle = stringResource(R.string.bench_section_options)
    val runSectionTitle = stringResource(R.string.bench_section_run)
    val resultSectionTitle = stringResource(R.string.bench_section_result)
    val historySectionTitle = stringResource(R.string.bench_history)

    SettingsPage(
        title = stringResource(R.string.bench_title),
        onBack = {
            if (busy) {
                pendingAction = BenchAction.CancelRun
            } else {
                onBack()
            }
        },
        actions = {
            if (state.history.isNotEmpty() && !busy) {
                IconButton(onClick = { pendingAction = BenchAction.ClearHistory }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = stringResource(R.string.bench_clear_history),
                    )
                }
            }
        },
    ) { padding ->
        SettingsList(padding) {
            settingsSection(title = schemaSectionTitle, key = "schema") {
                when {
                    state.schemasLoading -> {
                        SectionHint(stringResource(R.string.bench_schema_loading))
                    }

                    state.schemas.isEmpty() -> {
                        SectionHint(stringResource(R.string.bench_schema_empty))
                    }

                    else -> {
                        val selectedIndex = state.schemas
                            .indexOfFirst { it.id == state.selectedSchema }
                            .coerceAtLeast(0)
                        OverlaySpinnerPreference(
                            title = stringResource(R.string.bench_select_schema),
                            items = state.schemas.map { schema ->
                                DropdownItem(
                                    text = if (schema.name == schema.id) {
                                        schema.id
                                    } else {
                                        "${schema.name} (${schema.id})"
                                    },
                                )
                            },
                            selectedIndex = selectedIndex,
                            enabled = controlsEnabled,
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Translate) },
                            onSelectedIndexChange = { index ->
                                state.schemas.getOrNull(index)?.let { viewModel.selectSchema(it.id) }
                            },
                        )
                    }
                }
            }

            settingsSection(title = optionsSectionTitle, key = "options") {
                OverlaySpinnerPreference(
                    title = stringResource(R.string.bench_warmup),
                    items = BenchViewModel.WARMUP_VALUES.map { DropdownItem(text = it.toString()) },
                    selectedIndex = state.warmupIndex,
                    enabled = controlsEnabled,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    onSelectedIndexChange = viewModel::selectWarmupIndex,
                )
                OverlaySpinnerPreference(
                    title = stringResource(R.string.bench_repeat),
                    items = BenchViewModel.REPEAT_VALUES.map { DropdownItem(text = it.toString()) },
                    selectedIndex = state.repeatIndex,
                    enabled = controlsEnabled,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Save) },
                    onSelectedIndexChange = viewModel::selectRepeatIndex,
                )
                SwitchPreference(
                    title = stringResource(R.string.bench_with_context),
                    summary = stringResource(R.string.bench_with_context_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Report) },
                    checked = state.withContext,
                    onCheckedChange = viewModel::setWithContext,
                    enabled = controlsEnabled,
                )
                SwitchPreference(
                    title = stringResource(R.string.bench_maintenance),
                    summary = stringResource(R.string.bench_maintenance_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    checked = state.maintenance,
                    onCheckedChange = viewModel::setMaintenance,
                    enabled = controlsEnabled,
                )
                SwitchPreference(
                    title = stringResource(R.string.bench_snapshot),
                    summary = stringResource(R.string.bench_snapshot_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Save) },
                    checked = state.useSnapshot,
                    onCheckedChange = viewModel::setUseSnapshot,
                    enabled = controlsEnabled,
                )
                ArrowPreference(
                    title = stringResource(R.string.bench_corpus),
                    summary = state.corpusName ?: stringResource(R.string.bench_corpus_default),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.File) },
                    enabled = controlsEnabled,
                    onClick = { corpusPicker.launch(arrayOf("text/plain", "*/*")) },
                )
                if (state.corpusName != null) {
                    ArrowPreference(
                        title = stringResource(R.string.bench_corpus_clear),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete) },
                        enabled = controlsEnabled,
                        onClick = viewModel::clearCorpus,
                    )
                }
                val corpusError = state.corpusError
                if (corpusError != null) {
                    Text(
                        text = corpusError,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.bench_sync_userdata),
                    summary = stringResource(R.string.bench_sync_userdata_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    enabled = controlsEnabled && state.selectedSchema.isNotBlank(),
                    onClick = {
                        viewModel.syncSnapshot(state.selectedSchema) { ok ->
                            Toast.makeText(
                                context,
                                if (ok) R.string.bench_sync_userdata_done else R.string.bench_sync_userdata_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.bench_clear_deployment),
                    summary = stringResource(R.string.bench_clear_deployment_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete) },
                    enabled = controlsEnabled && state.selectedSchema.isNotBlank(),
                    onClick = {
                        viewModel.clearDeploymentFiles(state.selectedSchema) { ok ->
                            Toast.makeText(
                                context,
                                if (ok) R.string.bench_clear_deployment_done else R.string.bench_clear_deployment_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
                if (state.snapshotBusy) {
                    Text(
                        text = stringResource(R.string.bench_snapshot_working),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.bench_snapshot_clear),
                    summary = stringResource(R.string.bench_snapshot_clear_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete) },
                    enabled = controlsEnabled && state.selectedSchema.isNotBlank(),
                    onClick = {
                        viewModel.clearSnapshot(state.selectedSchema) { ok ->
                            Toast.makeText(
                                context,
                                if (ok) R.string.bench_snapshot_cleared else R.string.bench_snapshot_clear_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }

            settingsSection(title = runSectionTitle, key = "run") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    when (val run = state.run) {
                        is BenchRunState.Preparing -> {
                            Text(stringResource(R.string.bench_preparing))
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = null, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                text = stringResource(R.string.bench_cancel),
                                onClick = viewModel::cancelRun,
                            )
                        }

                        is BenchRunState.Running -> {
                            Text(runningStageText(run))
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = null, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                text = stringResource(
                                    if (run.cancelling) R.string.bench_cancelling else R.string.bench_cancel,
                                ),
                                onClick = viewModel::cancelRun,
                                enabled = !run.cancelling,
                            )
                        }

                        is BenchRunState.Cancelled -> {
                            Text(
                                text = stringResource(R.string.bench_cancelled),
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        is BenchRunState.Failed -> {
                            Text(
                                text = run.message,
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.error,
                            )
                        }

                        is BenchRunState.Finished -> {
                            Text(
                                text = stringResource(R.string.bench_finished),
                                fontSize = 13.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }

                        BenchRunState.Idle -> Unit
                    }
                    if (!busy) {
                        Spacer(Modifier.height(4.dp))
                        TextButton(
                            text = stringResource(R.string.bench_start),
                            onClick = viewModel::startRun,
                            enabled = controlsEnabled && state.selectedSchema.isNotBlank() && !state.schemasLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            val viewing = state.viewing
            if (viewing != null) {
                settingsSection(title = resultSectionTitle, key = "result") {
                    BenchResultCard(
                        item = viewing,
                        onExport = {
                            exportItem = viewing
                            exportLauncher.launch(viewing.file.name)
                        },
                        onDelete = { pendingAction = BenchAction.Delete(viewing) },
                    )
                }
            }

            settingsSection(title = historySectionTitle, key = "history") {
                if (state.history.isEmpty()) {
                    SectionHint(stringResource(R.string.bench_history_empty))
                } else {
                    state.history.forEach { item ->
                        ArrowPreference(
                            title = item.result.schema.ifBlank { item.file.name },
                            summary = stringResource(
                                R.string.bench_history_summary,
                                formatDate(item.createdAt),
                                formatUs(item.result.latency.p50),
                                formatUs(item.result.latency.p95),
                            ),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Report) },
                            enabled = controlsEnabled,
                            onClick = { viewModel.viewHistory(item) },
                        )
                    }
                }
            }
        }
    }

    pendingAction?.let { action ->
        when (action) {
            BenchAction.CancelRun -> ConfirmDialog(
                title = stringResource(R.string.bench_cancel_title),
                message = stringResource(R.string.bench_cancel_message),
                confirmText = stringResource(R.string.bench_cancel_confirm),
                dismissText = stringResource(R.string.bench_cancel_keep),
                onConfirm = {
                    pendingAction = null
                    viewModel.cancelRun()
                },
                onDismiss = { pendingAction = null },
            )

            is BenchAction.Delete -> ConfirmDialog(
                title = stringResource(R.string.bench_delete_title),
                message = stringResource(R.string.bench_delete_message),
                confirmText = stringResource(R.string.bench_delete_confirm),
                dismissText = stringResource(R.string.bench_cancel_keep),
                onConfirm = {
                    pendingAction = null
                    viewModel.deleteHistory(action.item)
                },
                onDismiss = { pendingAction = null },
            )

            BenchAction.ClearHistory -> ConfirmDialog(
                title = stringResource(R.string.bench_clear_history_title),
                message = stringResource(R.string.bench_clear_history_message),
                confirmText = stringResource(R.string.bench_delete_confirm),
                dismissText = stringResource(R.string.bench_cancel_keep),
                onConfirm = {
                    pendingAction = null
                    viewModel.clearHistory()
                },
                onDismiss = { pendingAction = null },
            )
        }
    }
}

@Composable
private fun SectionHint(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        fontSize = 13.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun runningStageText(run: BenchRunState.Running): String = when (run.stage) {
    1 -> stringResource(R.string.bench_stage_maintenance)
    2 -> stringResource(R.string.bench_stage_select)
    3 -> stringResource(R.string.bench_stage_warmup, run.current + 1, run.total)
    4 -> stringResource(R.string.bench_stage_measuring, run.current + 1, run.total)
    else -> stringResource(R.string.bench_stage_working)
}

@Composable
private fun BenchResultCard(
    item: BenchHistoryItem,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val result = item.result
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = result.schema.ifBlank { item.file.name },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(
                    R.string.bench_result_meta,
                    formatDate(item.createdAt),
                    result.warmup,
                    result.repeat,
                    yesNo(result.withContext),
                    yesNo(result.maintenance),
                ),
                modifier = Modifier.padding(top = 2.dp),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (result.cancelled) {
                Text(
                    text = stringResource(R.string.bench_result_cancelled),
                    modifier = Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.bench_result_overview),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            MetricRow(
                stringResource(R.string.bench_metric_sequences),
                "${result.sequences} (${result.keysPerRun}/run)",
            )
            MetricRow(stringResource(R.string.bench_metric_keys), result.keys.toString())
            MetricRow(stringResource(R.string.bench_metric_unhandled), result.unhandledKeys.toString())
            MetricRow(stringResource(R.string.bench_metric_maintenance), formatMs(result.maintenanceMs))
            MetricRow(stringResource(R.string.bench_metric_select_schema), formatMs(result.selectSchemaMs))
            MetricRow(stringResource(R.string.bench_metric_cold_key), formatUs(result.coldFirstKeyUs))
            MetricRow(
                stringResource(R.string.bench_metric_measured),
                String.format(Locale.US, "%.3f s", result.measuredS),
            )
            MetricRow(
                stringResource(R.string.bench_metric_candidates),
                String.format(Locale.US, "%.1f / %d", result.candidatesAvg, result.candidatesMax),
            )
            MetricRow(stringResource(R.string.bench_metric_baseline_rss), formatMb(result.baselineRssMb))
            MetricRow(stringResource(R.string.bench_metric_peak_rss), formatMb(result.peakRssMb))

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.bench_result_latency),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
            MetricRow(stringResource(R.string.bench_metric_mean), formatUs(result.latency.mean))
            MetricRow("p50", formatUs(result.latency.p50))
            MetricRow("p90", formatUs(result.latency.p90))
            MetricRow("p95", formatUs(result.latency.p95))
            MetricRow("p99", formatUs(result.latency.p99))
            MetricRow(stringResource(R.string.bench_metric_max), formatUs(result.latency.max))

            if (result.buckets.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.bench_result_buckets),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                result.buckets.forEach { bucket ->
                    Text(
                        text = stringResource(
                            R.string.bench_bucket_format,
                            bucket.label,
                            bucket.count,
                            formatUs(bucket.mean),
                            formatUs(bucket.p50),
                            formatUs(bucket.p95),
                        ),
                        modifier = Modifier.padding(vertical = 2.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }

            if (result.componentTiming.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.bench_result_component_timing),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                )
                result.componentTiming.sortedByDescending { it.costUs }.forEach { timing ->
                    val label = buildString {
                        append(timing.type)
                        val component = timing.componentClass.ifBlank { timing.prescription }
                        if (component.isNotBlank()) {
                            append(" · ")
                            append(component)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(text = label, fontSize = 13.sp)
                            Text(text = formatMs(timing.costMs), fontSize = 13.sp)
                        }
                        val details = listOfNotNull(
                            timing.prescription.takeIf { it.isNotBlank() },
                            timing.nameSpace.takeIf { it.isNotBlank() }?.let { "ns=$it" },
                            if (!timing.success) stringResource(R.string.bench_component_failed) else null,
                        ).joinToString(" · ")
                        if (details.isNotBlank()) {
                            Text(
                                text = details,
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.bench_export),
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.bench_delete),
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Text(
            text = value,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(text = message, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = dismissText,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun yesNo(value: Boolean): String = stringResource(
    if (value) R.string.bench_yes else R.string.bench_no,
)

private fun formatDate(timestamp: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestamp))

private fun formatUs(value: Double): String = if (value >= 1000.0) {
    String.format(Locale.US, "%.2f ms", value / 1000.0)
} else {
    String.format(Locale.US, "%.1f μs", value)
}

private fun formatMs(value: Double): String = if (value >= 1000.0) {
    String.format(Locale.US, "%.2f s", value / 1000.0)
} else {
    String.format(Locale.US, "%.1f ms", value)
}

private fun formatMb(value: Double): String = String.format(Locale.US, "%.1f MB", value)

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
