/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.data.customtask.CustomTask
import com.osfans.trime.data.customtask.DownloadManager
import com.osfans.trime.data.customtask.TaskState
import com.osfans.trime.data.customtask.loadCustomTasks
import com.osfans.trime.data.customtask.saveCustomTasks
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.util.AppPathDisplay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun CustomTasksSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val sharedPref = remember { context.getSharedPreferences("CustomTaskPrefs", Context.MODE_PRIVATE) }
    val tasks = remember {
        mutableStateListOf<CustomTask>().apply {
            addAll(loadCustomTasks(sharedPref.getString("custom_tasks_data", "[]").orEmpty()))
        }
    }
    val scope = rememberCoroutineScope()
    var pendingPathTaskId by remember { mutableStateOf<String?>(null) }
    var editTarget by remember { mutableStateOf<Pair<CustomTask, EditField>?>(null) }
    var removePathTarget by remember { mutableStateOf<Pair<CustomTask, String>?>(null) }
    var runningId by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var indeterminate by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var cancelling by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val cancelFlag = remember { AtomicBoolean(false) }
    var batchStates by remember { mutableStateOf<List<BatchTaskState>>(emptyList()) }
    var batchRunning by remember { mutableStateOf(false) }
    var batchCancelling by remember { mutableStateOf(false) }

    fun save() = saveCustomTasks(tasks.toList(), sharedPref)

    fun targetPathLabel(path: String): String {
        if (path == "DEFAULT") return context.getString(R.string.custom_default)
        return AppPathDisplay.labelForTreeUri(context, path) ?: path
    }

    fun update(task: CustomTask, transform: (CustomTask) -> CustomTask) {
        val index = tasks.indexOfFirst { it.id == task.id }
        if (index >= 0) {
            tasks[index] = transform(tasks[index])
            save()
        }
    }

    fun taskDisplayName(task: CustomTask): String = task.name.ifBlank { context.getString(R.string.custom_default_short) }

    fun taskTitle(task: CustomTask): String = "${taskDisplayName(task)} (${task.url.substringAfterLast("/")})"

    fun updateBatchState(id: String, transform: (BatchTaskState) -> BatchTaskState) {
        batchStates = batchStates.map { if (it.id == id) transform(it) else it }
    }

    fun startTasks(taskList: List<CustomTask>, isBatch: Boolean) {
        if (taskList.isEmpty()) return
        if (job?.isActive == true || batchRunning || runningId != null) return
        val flag = cancelFlag
        flag.set(false)
        if (isBatch) {
            batchStates = taskList.map {
                BatchTaskState(id = it.id, name = taskDisplayName(it))
            }
            batchRunning = true
            batchCancelling = false
        } else {
            cancelling = false
        }
        job = scope.launch {
            var cancelled = false
            try {
                for (task in taskList) {
                    if (flag.get() || !isActive) {
                        cancelled = true
                        break
                    }
                    if (isBatch) {
                        updateBatchState(task.id) {
                            it.copy(phase = BatchPhase.RUNNING, progress = -1f, status = "")
                        }
                    } else {
                        update(task) { it.copy(isExpanded = true) }
                        runningId = task.id
                        cancelling = false
                        progress = 0f
                        indeterminate = true
                        status = ""
                    }
                    val state = TaskState(
                        title = taskTitle(task),
                        url = task.url,
                        needsDecompress = task.needsDecompress,
                    )
                    try {
                        DownloadManager.downloadAndDeploy(
                            task = state,
                            token = "",
                            context = context,
                            rules = task.excludeRules.lines().filter { it.isNotBlank() },
                            targetPaths = task.boundPaths,
                            onProgress = { t ->
                                scope.launch(Dispatchers.Main) {
                                    if (isBatch) {
                                        updateBatchState(task.id) { item ->
                                            if (item.phase == BatchPhase.PENDING || item.phase == BatchPhase.RUNNING) {
                                                item.copy(
                                                    progress = t.progress,
                                                    status = t.status,
                                                    phase = when {
                                                        t.isFinished -> BatchPhase.SUCCESS

                                                        t.isError -> BatchPhase.FAILED

                                                        t.status == context.getString(R.string.custom_dl_cancelled) ->
                                                            BatchPhase.CANCELLED

                                                        else -> item.phase
                                                    },
                                                )
                                            } else {
                                                item
                                            }
                                        }
                                    } else if (runningId == task.id) {
                                        progress = t.progress
                                        indeterminate = t.progress < 0
                                        status = t.status
                                    }
                                }
                            },
                            isCancelled = { flag.get() },
                        )
                        if (flag.get() || !isActive) throw CancellationException("Cancelled")
                        if (isBatch) {
                            updateBatchState(task.id) {
                                it.copy(
                                    phase = if (state.isError) BatchPhase.FAILED else BatchPhase.SUCCESS,
                                    progress = state.progress,
                                    status = state.status,
                                )
                            }
                        }
                    } catch (_: CancellationException) {
                        cancelled = true
                        if (isBatch) {
                            updateBatchState(task.id) {
                                it.copy(
                                    phase = BatchPhase.CANCELLED,
                                    progress = -1f,
                                    status = context.getString(R.string.custom_dl_cancelled),
                                )
                            }
                        } else {
                            indeterminate = false
                            status = context.getString(R.string.custom_dl_cancelled)
                        }
                    } catch (e: Exception) {
                        if (isBatch) {
                            updateBatchState(task.id) {
                                it.copy(
                                    phase = BatchPhase.FAILED,
                                    progress = -1f,
                                    status = e.message ?: e.javaClass.simpleName,
                                )
                            }
                        } else if (runningId == task.id) {
                            indeterminate = false
                            status = e.message ?: e.javaClass.simpleName
                        }
                    } finally {
                        if (!isBatch) {
                            runningId = null
                            indeterminate = false
                        }
                    }
                    if (cancelled) break
                }
                if (cancelled && isBatch) {
                    batchStates = batchStates.map {
                        if (it.phase == BatchPhase.PENDING) {
                            it.copy(
                                phase = BatchPhase.CANCELLED,
                                progress = -1f,
                                status = context.getString(R.string.custom_dl_cancelled),
                            )
                        } else {
                            it
                        }
                    }
                }
            } finally {
                if (isBatch) {
                    batchRunning = false
                    batchCancelling = false
                } else {
                    runningId = null
                    indeterminate = false
                    cancelling = false
                }
                job = null
            }
        }
    }

    fun execute(task: CustomTask) {
        if (task.url.isBlank()) return
        startTasks(listOf(task), isBatch = false)
    }

    fun executeBatch() {
        val selected = tasks.filter { it.isSelected && it.url.isNotBlank() }
        if (selected.isEmpty()) return
        startTasks(selected, isBatch = true)
    }

    fun cancelTasks() {
        cancelFlag.set(true)
        if (batchRunning) {
            batchCancelling = true
        } else if (runningId != null) {
            cancelling = true
        }
        job?.cancel()
    }

    fun dismissBatchResult() {
        if (!batchRunning) {
            batchStates = emptyList()
            batchCancelling = false
        }
    }

    val pathLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val id = pendingPathTaskId
        pendingPathTaskId = null
        if (uri == null || id == null) return@rememberLauncherForActivityResult
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        tasks.firstOrNull { it.id == id }?.let { task ->
            update(task) { it.copy(boundPaths = it.boundPaths + uri.toString()) }
        }
    }

    val selectedCount = tasks.count { it.isSelected }
    SettingsPage(
        title = stringResource(R.string.custom_title),
        onBack = onBack,
        actions = {
            if (selectedCount > 0) {
                IconButton(onClick = {
                    tasks.removeAll(tasks.filter { it.isSelected }.toSet())
                    save()
                }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            IconButton(onClick = {
                tasks.add(
                    CustomTask(
                        id = UUID.randomUUID().toString(),
                        name = context.getString(R.string.custom_default_name),
                    ),
                )
                save()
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
                            onClick = { executeBatch() },
                            enabled = job?.isActive != true && runningId == null && !batchRunning,
                        )
                    }
                }
            }
            if (tasks.isEmpty()) {
                settingsSection(key = "empty") {
                    Text(
                        text = stringResource(R.string.custom_no_tasks),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            tasks.forEach { task ->
                settingsSection(key = task.id) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                state = if (task.isSelected) ToggleableState.On else ToggleableState.Off,
                                onClick = {
                                    update(task) { it.copy(isSelected = !it.isSelected) }
                                },
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { update(task) { it.copy(isExpanded = !it.isExpanded) } }
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = task.name.ifBlank { context.getString(R.string.custom_default_name) },
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    painter = rememberSymbolPainter(
                                        if (task.isExpanded) {
                                            MiuixIcons.Symbol.ExpandLess
                                        } else {
                                            MiuixIcons.Symbol.ExpandMore1
                                        },
                                    ),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(start = 8.dp).size(18.dp),
                                )
                            }
                            IconButton(onClick = { editTarget = task to EditField.Name }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                                    contentDescription = stringResource(R.string.custom_task_alias),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { execute(task) },
                                enabled = job?.isActive != true && runningId == null && !batchRunning && task.url.isNotBlank(),
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Play),
                                    contentDescription = stringResource(R.string.custom_execute_task),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = { removePathTarget = task to "" }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = task.isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column {
                                SwitchPreference(
                                    title = stringResource(R.string.custom_must_decompress),
                                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Compress) },
                                    checked = task.needsDecompress,
                                    onCheckedChange = { checked ->
                                        update(task) { it.copy(needsDecompress = checked) }
                                    },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.custom_url_or_path),
                                    summary = task.url,
                                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Link) },
                                    onClick = { editTarget = task to EditField.Url },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.custom_tasks_exclude_rules),
                                    summary = task.excludeRules.lines().count { it.isNotBlank() }.takeIf { it > 0 }?.toString(),
                                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Blocklist) },
                                    onClick = { editTarget = task to EditField.ExcludeRules },
                                )
                                ArrowPreference(
                                    title = stringResource(R.string.custom_target_path),
                                    summary = "${task.boundPaths.size}",
                                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                                    onClick = {
                                        pendingPathTaskId = task.id
                                        pathLauncher.launch(null)
                                    },
                                )
                                task.boundPaths.forEach { path ->
                                    BasicComponent(
                                        title = targetPathLabel(path),
                                        endActions = {
                                            IconButton(onClick = { removePathTarget = task to path }) {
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
                                if (runningId == task.id) {
                                    Spacer(Modifier.height(8.dp))
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                        progress = if (indeterminate) null else progress,
                                    )
                                    if (status.isNotEmpty()) {
                                        Text(status)
                                    }
                                    TextButton(
                                        text = stringResource(if (cancelling) R.string.cancelling else android.R.string.cancel),
                                        onClick = { cancelTasks() },
                                        enabled = !cancelling,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editTarget?.let { (task, field) ->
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
                update(task) {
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
    removePathTarget?.let { (task, path) ->
        if (path.isEmpty()) {
            ConfirmDialog(
                title = stringResource(R.string.custom_delete_task_confirm),
                onConfirm = {
                    tasks.removeAll(tasks.filter { it.id == task.id }.toSet())
                    save()
                },
                onDismiss = { removePathTarget = null },
            )
        } else {
            ConfirmDialog(
                title = stringResource(R.string.custom_delete_path_confirm),
                message = targetPathLabel(path),
                onConfirm = {
                    update(task) { it.copy(boundPaths = it.boundPaths - path) }
                },
                onDismiss = { removePathTarget = null },
            )
        }
    }
    if (batchStates.isNotEmpty()) {
        BatchProgressDialog(
            states = batchStates,
            running = batchRunning,
            cancelling = batchCancelling,
            onCancel = { cancelTasks() },
            onDismiss = { dismissBatchResult() },
        )
    }
}

private enum class EditField {
    Name,
    Url,
    ExcludeRules,
}

private enum class BatchPhase {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    CANCELLED,
}

private data class BatchTaskState(
    val id: String,
    val name: String,
    val phase: BatchPhase = BatchPhase.PENDING,
    val progress: Float = -1f,
    val status: String = "",
)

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
