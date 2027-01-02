/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.carlson.lyraime.R
import com.carlson.lyraime.data.customtask.CustomTask
import com.carlson.lyraime.data.customtask.DownloadManager
import com.carlson.lyraime.data.customtask.TaskState
import com.carlson.lyraime.data.customtask.loadCustomTasks
import com.carlson.lyraime.data.customtask.saveCustomTasks
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

enum class BatchPhase {
    PENDING,
    RUNNING,
    SUCCESS,
    FAILED,
    CANCELLED,
}

data class BatchTaskState(
    val id: String,
    val name: String,
    val phase: BatchPhase = BatchPhase.PENDING,
    val progress: Float = -1f,
    val status: String = "",
)

@Composable
fun rememberCustomTasksState(): CustomTasksState {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val sharedPref = remember(context) {
        context.getSharedPreferences("CustomTaskPrefs", Context.MODE_PRIVATE)
    }
    return remember(context, sharedPref, scope) {
        CustomTasksState(context, sharedPref, scope)
    }
}

class CustomTasksState(
    private val context: Context,
    private val sharedPref: SharedPreferences,
    private val scope: kotlinx.coroutines.CoroutineScope,
) {
    val tasks = mutableStateListOf<CustomTask>().apply {
        addAll(loadCustomTasks(sharedPref.getString("custom_tasks_data", "[]").orEmpty()))
    }

    var runningId by mutableStateOf<String?>(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var indeterminate by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var cancelling by mutableStateOf(false)
        private set
    private var job: Job? = null
    private val cancelFlag = AtomicBoolean(false)

    var batchStates by mutableStateOf<List<BatchTaskState>>(emptyList())
        private set
    var batchRunning by mutableStateOf(false)
        private set
    var batchCancelling by mutableStateOf(false)
        private set

    val selectedCount: Int
        get() = tasks.count { it.isSelected }

    val isBusy: Boolean
        get() = job?.isActive == true || runningId != null || batchRunning

    fun taskDisplayName(task: CustomTask): String = task.name.ifBlank { context.getString(R.string.custom_default_name) }

    fun taskTitle(task: CustomTask): String = "${taskDisplayName(task)} (${task.url.substringAfterLast("/")})"

    fun save() = saveCustomTasks(tasks.toList(), sharedPref)

    fun addTask(): CustomTask {
        val task = CustomTask(
            id = UUID.randomUUID().toString(),
            name = context.getString(R.string.custom_default_name),
        )
        tasks.add(task)
        save()
        return task
    }

    fun deleteTask(id: String) {
        tasks.removeAll(tasks.filter { it.id == id }.toSet())
        save()
    }

    fun deleteSelected() {
        tasks.removeAll(tasks.filter { it.isSelected }.toSet())
        save()
    }

    fun update(task: CustomTask, transform: (CustomTask) -> CustomTask) {
        updateById(task.id, transform)
    }

    fun updateById(id: String, transform: (CustomTask) -> CustomTask) {
        val index = tasks.indexOfFirst { it.id == id }
        if (index >= 0) {
            tasks[index] = transform(tasks[index])
            save()
        }
    }

    fun canExecute(task: CustomTask): Boolean = !isBusy && task.url.isNotBlank()

    private fun updateBatchState(id: String, transform: (BatchTaskState) -> BatchTaskState) {
        batchStates = batchStates.map { if (it.id == id) transform(it) else it }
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

    private fun startTasks(taskList: List<CustomTask>, isBatch: Boolean) {
        if (taskList.isEmpty()) return
        if (isBusy) return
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
}
