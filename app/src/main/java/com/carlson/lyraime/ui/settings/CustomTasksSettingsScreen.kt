/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.util.AppPathDisplay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Blocklist
import top.yukonga.miuix.kmp.icon.symbol.Compress
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun CustomTasksSettingsScreen(
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    state: CustomTasksState,
) {
    val selectedCount = state.selectedCount
    SettingsPage(
        title = stringResource(R.string.custom_title),
        onBack = onBack,
        actions = {
            if (selectedCount > 0) {
                IconButton(onClick = { state.deleteSelected() }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = {
                val task = state.addTask()
                onOpenTask(task.id)
            }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        },
    ) { padding ->
        SettingsList(padding) {
            if (selectedCount > 0) {
                settingsSection(key = "batch") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.custom_batch_queue))
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            text = stringResource(R.string.custom_batch_execute),
                            onClick = { state.executeBatch() },
                            enabled = !state.isBusy,
                        )
                    }
                }
            }
            if (state.tasks.isEmpty()) {
                settingsSection(key = "empty") {
                    Text(
                        text = stringResource(R.string.custom_no_tasks),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            state.tasks.forEach { task ->
                settingsSection(key = task.id) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (task.isSelected) ToggleableState.On else ToggleableState.Off,
                            onClick = {
                                state.update(task) { it.copy(isSelected = !it.isSelected) }
                            },
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenTask(task.id) }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.name.ifBlank { stringResource(R.string.custom_default_name) },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val summary = when {
                                    state.runningId == task.id ->
                                        state.status.ifBlank { stringResource(R.string.custom_task_running) }

                                    task.url.isBlank() -> stringResource(R.string.custom_url_or_path)

                                    else -> task.url
                                }
                                Text(
                                    text = summary,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Forward),
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 8.dp).size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    if (state.batchStates.isNotEmpty()) {
        BatchProgressDialog(
            states = state.batchStates,
            running = state.batchRunning,
            cancelling = state.batchCancelling,
            onCancel = { state.cancelTasks() },
            onDismiss = { state.dismissBatchResult() },
        )
    }
}

private enum class EditField {
    Name,
    Url,
    ExcludeRules,
}

private fun targetPathLabel(
    context: Context,
    path: String,
): String = if (path == "DEFAULT") {
    context.getString(R.string.custom_default)
} else {
    AppPathDisplay.labelForTreeUri(context, path) ?: path
}

@Composable
fun CustomTaskDetailScreen(
    taskId: String,
    onBack: () -> Unit,
    state: CustomTasksState,
) {
    val context = LocalContext.current
    val task = state.tasks.firstOrNull { it.id == taskId }
    var editTarget by remember { mutableStateOf<EditField?>(null) }
    var removePathTarget by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val pathLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        state.updateById(taskId) { it.copy(boundPaths = it.boundPaths + uri.toString()) }
    }

    if (task == null) {
        val missing = stringResource(R.string.custom_task_not_found)
        SettingsPage(title = stringResource(R.string.custom_title), onBack = onBack) { padding ->
            SettingsList(padding) {
                settingsSection(key = "custom-task-missing") {
                    Text(
                        text = missing,
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
        return
    }

    val pageTitle = task.name.ifBlank { stringResource(R.string.custom_default_name) }
    val deleteLabel = stringResource(R.string.custom_delete_task)
    val deleteConfirmMessage = stringResource(R.string.custom_delete_task_confirm)

    SettingsPage(title = pageTitle, onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "custom-task-config") {
                ArrowPreference(
                    title = stringResource(R.string.custom_task_alias),
                    summary = task.name.ifBlank { stringResource(R.string.custom_default_name) },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Edit) },
                    onClick = { editTarget = EditField.Name },
                )
                SwitchPreference(
                    title = stringResource(R.string.custom_must_decompress),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Compress) },
                    checked = task.needsDecompress,
                    onCheckedChange = { checked ->
                        state.updateById(taskId) { it.copy(needsDecompress = checked) }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.custom_url_or_path),
                    summary = task.url,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Link) },
                    onClick = { editTarget = EditField.Url },
                )
                ArrowPreference(
                    title = stringResource(R.string.custom_tasks_exclude_rules),
                    summary = task.excludeRules.lines().count { it.isNotBlank() }.takeIf { it > 0 }?.toString(),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Blocklist) },
                    onClick = { editTarget = EditField.ExcludeRules },
                )
                ArrowPreference(
                    title = stringResource(R.string.custom_target_path),
                    summary = "${task.boundPaths.size}",
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                    onClick = { pathLauncher.launch(null) },
                )
                task.boundPaths.forEach { path ->
                    BasicComponent(
                        title = targetPathLabel(context, path),
                        endActions = {
                            IconButton(onClick = { removePathTarget = path }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                    )
                }
            }
            settingsSection(key = "custom-task-execute") {
                if (state.runningId == taskId) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            progress = if (state.indeterminate) null else state.progress,
                        )
                        if (state.status.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(state.status)
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            text = stringResource(if (state.cancelling) R.string.cancelling else android.R.string.cancel),
                            onClick = { state.cancelTasks() },
                            enabled = !state.cancelling,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    TextButton(
                        text = stringResource(R.string.custom_execute_task),
                        onClick = { state.execute(task) },
                        enabled = state.canExecute(task),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
            settingsSection(key = "custom-task-delete") {
                TextButton(
                    text = deleteLabel,
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    editTarget?.let { field ->
        val title = when (field) {
            EditField.Name -> stringResource(R.string.custom_task_alias)
            EditField.Url -> stringResource(R.string.custom_url_or_path)
            EditField.ExcludeRules -> stringResource(R.string.custom_tasks_exclude_rules)
        }
        val initial = when (field) {
            EditField.Name -> task.name
            EditField.Url -> task.url
            EditField.ExcludeRules -> task.excludeRules
        }
        TextInputDialog(
            title = title,
            initial = initial,
            multiline = field == EditField.ExcludeRules,
            monospace = field == EditField.ExcludeRules,
            onDismiss = { editTarget = null },
            onConfirm = { value ->
                state.updateById(taskId) {
                    when (field) {
                        EditField.Name -> it.copy(name = value)
                        EditField.Url -> it.copy(url = value.trim())
                        EditField.ExcludeRules -> it.copy(excludeRules = value)
                    }
                }
                editTarget = null
            },
        )
    }
    removePathTarget?.let { path ->
        ConfirmDialog(
            title = stringResource(R.string.custom_delete_path_confirm),
            message = targetPathLabel(context, path),
            onConfirm = {
                state.updateById(taskId) { it.copy(boundPaths = it.boundPaths - path) }
                removePathTarget = null
            },
            onDismiss = { removePathTarget = null },
        )
    }
    if (showDeleteConfirm) {
        ConfirmDialog(
            title = deleteLabel,
            message = deleteConfirmMessage,
            confirmText = deleteLabel,
            onConfirm = {
                state.deleteTask(taskId)
                showDeleteConfirm = false
                onBack()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun BatchProgressDialog(
    states: List<BatchTaskState>,
    running: Boolean,
    cancelling: Boolean,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val finishedCount = states.count {
        it.phase == BatchPhase.SUCCESS || it.phase == BatchPhase.FAILED || it.phase == BatchPhase.CANCELLED
    }
    val overallProgress = if (states.isEmpty()) 0f else finishedCount.toFloat() / states.size
    OverlayDialog(
        show = true,
        title = stringResource(
            if (running) R.string.custom_batch_running else R.string.custom_batch_finished,
        ),
        onDismissRequest = if (running) null else onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.custom_batch_progress, finishedCount, states.size))
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                progress = if (running && finishedCount == 0) null else overallProgress,
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                states.forEach { item ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(item.name)
                        val label = when (item.phase) {
                            BatchPhase.PENDING -> stringResource(R.string.custom_task_pending)
                            BatchPhase.RUNNING -> item.status.ifBlank { stringResource(R.string.custom_task_running) }
                            BatchPhase.SUCCESS -> item.status.ifBlank { stringResource(R.string.custom_dl_done) }
                            BatchPhase.FAILED -> item.status.ifBlank { stringResource(R.string.custom_dl_all_failed) }
                            BatchPhase.CANCELLED -> stringResource(R.string.custom_dl_cancelled)
                        }
                        Text(
                            text = label,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        if (item.phase == BatchPhase.RUNNING) {
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                progress = if (item.progress < 0f) null else item.progress,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (running) {
                    TextButton(
                        text = stringResource(if (cancelling) R.string.cancelling else android.R.string.cancel),
                        onClick = onCancel,
                        enabled = !cancelling,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    TextButton(
                        text = stringResource(R.string.custom_batch_close),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}
