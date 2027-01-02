/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.bench

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.carlson.lyraime.R
import com.carlson.lyraime.core.RimeBench
import com.carlson.lyraime.data.bench.BenchHistoryItem
import com.carlson.lyraime.data.bench.BenchResult
import com.carlson.lyraime.data.bench.BenchSchema
import com.carlson.lyraime.data.bench.BenchStore
import com.carlson.lyraime.data.bench.BenchUserData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

sealed interface BenchRunState {
    data object Idle : BenchRunState

    data object Preparing : BenchRunState

    data class Running(
        val stage: Int = 0,
        val current: Int = 0,
        val total: Int = 0,
        val cancelling: Boolean = false,
    ) : BenchRunState

    data object Cancelled : BenchRunState

    data class Failed(
        val message: String,
    ) : BenchRunState

    data class Finished(
        val item: BenchHistoryItem,
    ) : BenchRunState
}

data class BenchUiState(
    val schemasLoading: Boolean = true,
    val schemas: List<BenchSchema> = emptyList(),
    val selectedSchema: String = "",
    val warmupIndex: Int = 1,
    val repeatIndex: Int = 2,
    val withContext: Boolean = true,
    val maintenance: Boolean = true,
    val useSnapshot: Boolean = true,
    val corpusName: String? = null,
    val corpusLines: List<String> = emptyList(),
    val corpusError: String? = null,
    val snapshotBusy: Boolean = false,
    val run: BenchRunState = BenchRunState.Idle,
    val history: List<BenchHistoryItem> = emptyList(),
    val viewing: BenchHistoryItem? = null,
) {
    val busy: Boolean
        get() = run is BenchRunState.Preparing || run is BenchRunState.Running
}

class BenchViewModel(
    private val appContext: Context,
    private val sharedDir: File,
    private val userBaseDir: File,
    schemas: List<BenchSchema>,
    private val versionName: String,
) : ViewModel() {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val store = BenchStore()
    private val _state = MutableStateFlow(
        BenchUiState(
            schemasLoading = false,
            schemas = schemas,
            selectedSchema = schemas.firstOrNull()?.id.orEmpty(),
        ),
    )
    val state: StateFlow<BenchUiState> = _state.asStateFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) { runCatching { store.list() }.getOrDefault(emptyList()) }
            _state.value = _state.value.copy(history = history)
        }
    }

    private fun sourceUserDirFor(schema: BenchSchema): File = if (schema.packageId.isBlank()) {
        userBaseDir
    } else {
        File(userBaseDir, schema.packageId)
    }

    fun selectSchema(id: String) {
        _state.value = _state.value.copy(selectedSchema = id)
    }

    fun selectWarmupIndex(index: Int) {
        _state.value = _state.value.copy(warmupIndex = index.coerceIn(0, WARMUP_VALUES.lastIndex))
    }

    fun selectRepeatIndex(index: Int) {
        _state.value = _state.value.copy(repeatIndex = index.coerceIn(0, REPEAT_VALUES.lastIndex))
    }

    fun setWithContext(value: Boolean) {
        _state.value = _state.value.copy(withContext = value)
    }

    fun setMaintenance(value: Boolean) {
        _state.value = _state.value.copy(maintenance = value)
    }

    fun setUseSnapshot(value: Boolean) {
        _state.value = _state.value.copy(useSnapshot = value)
    }

    fun loadCorpus(uri: Uri, displayName: String?) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val rawLines = mutableListOf<String>()
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        var total = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            total++
                            if (total > MAX_CORPUS_SCAN_LINES) break
                            val trimmed = line.trimEnd('\r', ' ')
                            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                            if (trimmed.length > MAX_KEY_SEQUENCE_LENGTH) continue
                            rawLines.add(trimmed)
                            if (rawLines.size >= MAX_CORPUS_LINES) break
                        }
                    } ?: error(appContext.getString(R.string.bench_corpus_open_failed))
                    check(rawLines.isNotEmpty()) { appContext.getString(R.string.bench_corpus_empty) }
                    rawLines.toList()
                }
            }
            result.fold(
                onSuccess = { lines ->
                    _state.value = _state.value.copy(
                        corpusName = displayName ?: uri.lastPathSegment ?: "corpus",
                        corpusLines = lines,
                        corpusError = null,
                    )
                },
                onFailure = { error ->
                    _state.value = _state.value.copy(
                        corpusError = appContext.getString(
                            R.string.bench_corpus_load_failed,
                            error.message ?: error.javaClass.simpleName,
                        ),
                    )
                },
            )
        }
    }

    fun clearCorpus() {
        _state.value = _state.value.copy(
            corpusName = null,
            corpusLines = emptyList(),
            corpusError = null,
        )
    }

    fun startRun() {
        if (job?.isActive == true) return
        val snapshot = _state.value
        if (snapshot.busy || snapshot.snapshotBusy) return
        val selectedSchema = snapshot.schemas.firstOrNull { it.id == snapshot.selectedSchema }
        if (snapshot.selectedSchema.isBlank() || selectedSchema == null) {
            _state.value = snapshot.copy(run = BenchRunState.Failed(appContext.getString(R.string.bench_error_no_schema)))
            return
        }
        if (snapshot.corpusName != null && snapshot.corpusLines.isEmpty()) {
            _state.value = snapshot.copy(run = BenchRunState.Failed(appContext.getString(R.string.bench_corpus_empty)))
            return
        }

        _state.value = snapshot.copy(
            run = BenchRunState.Preparing,
            viewing = null,
            corpusError = null,
        )
        job = viewModelScope.launch {
            try {
                val schemaId = snapshot.selectedSchema
                val sourceUserDir = sourceUserDirFor(selectedSchema)
                val benchUserDir = withContext(Dispatchers.IO) {
                    if (snapshot.useSnapshot) {
                        if (!BenchUserData.hasSnapshot(appContext, schemaId)) {
                            runCatching { BenchUserData.sync(appContext, schemaId, sourceUserDir).getOrThrow() }
                                .getOrElse { error ->
                                    throw IllegalStateException(
                                        appContext.getString(
                                            R.string.bench_error_snapshot,
                                            error.message ?: error.javaClass.simpleName,
                                        ),
                                        error,
                                    )
                                }
                        }
                        BenchUserData.snapshotDir(appContext, schemaId)
                    } else {
                        sourceUserDir
                    }
                }
                currentCoroutineContext().ensureActive()

                RimeBench.setProgressListener { stage, current, total ->
                    val state = _state.value
                    val cancelling = (state.run as? BenchRunState.Running)?.cancelling ?: false
                    if (state.run is BenchRunState.Preparing || state.run is BenchRunState.Running) {
                        _state.value = state.copy(
                            run = BenchRunState.Running(
                                stage = stage,
                                current = current,
                                total = total,
                                cancelling = cancelling,
                            ),
                        )
                    }
                }
                val warmup = WARMUP_VALUES[snapshot.warmupIndex.coerceIn(0, WARMUP_VALUES.lastIndex)]
                val repeat = REPEAT_VALUES[snapshot.repeatIndex.coerceIn(0, REPEAT_VALUES.lastIndex)]
                val raw = withContext(Dispatchers.IO) {
                    RimeBench.runBench(
                        sharedDir = sharedDir.absolutePath,
                        userDir = benchUserDir.absolutePath,
                        versionName = versionName,
                        schema = snapshot.selectedSchema,
                        corpus = snapshot.corpusLines.toTypedArray(),
                        warmup = warmup,
                        repeat = repeat,
                        withContext = snapshot.withContext,
                        maintenance = snapshot.maintenance,
                    )
                }
                currentCoroutineContext().ensureActive()
                val result = json.decodeFromString<BenchResult>(raw)
                if (result.cancelled) {
                    _state.value = _state.value.copy(run = BenchRunState.Cancelled)
                    return@launch
                }
                val saved = withContext(Dispatchers.IO) {
                    store.save(result.schema.ifBlank { snapshot.selectedSchema }, raw)
                }
                val history = withContext(Dispatchers.IO) { runCatching { store.list() }.getOrDefault(emptyList()) }
                _state.value = _state.value.copy(
                    run = if (saved != null) {
                        BenchRunState.Finished(saved)
                    } else {
                        BenchRunState.Failed(appContext.getString(R.string.bench_save_failed))
                    },
                    history = history,
                    viewing = saved,
                )
            } catch (e: CancellationException) {
                _state.value = _state.value.copy(run = BenchRunState.Cancelled)
                throw e
            } catch (e: Exception) {
                val rawMessage = e.message
                val message = when {
                    rawMessage?.contains("failed to select schema") == true -> appContext.getString(
                        R.string.bench_error_select_schema,
                        snapshot.selectedSchema,
                    )

                    rawMessage?.contains("failed to create Rime session") == true -> appContext.getString(
                        R.string.bench_error_session,
                    )

                    else -> rawMessage ?: appContext.getString(R.string.bench_run_failed)
                }
                _state.value = _state.value.copy(run = BenchRunState.Failed(message))
            } finally {
                RimeBench.setProgressListener(null)
            }
        }
    }

    fun cancelRun() {
        val state = _state.value
        when (val run = state.run) {
            is BenchRunState.Running -> {
                _state.value = state.copy(run = run.copy(cancelling = true))
                RimeBench.cancel()
            }

            is BenchRunState.Preparing -> {
                job?.cancel()
                RimeBench.cancel()
            }

            else -> Unit
        }
    }

    fun viewHistory(item: BenchHistoryItem) {
        _state.value = _state.value.copy(viewing = item)
    }

    fun deleteHistory(item: BenchHistoryItem) {
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) {
                store.delete(item)
                runCatching { store.list() }.getOrDefault(emptyList())
            }
            val current = _state.value
            _state.value = current.copy(
                history = history,
                viewing = if (current.viewing?.file?.absolutePath == item.file.absolutePath) null else current.viewing,
                run = if ((current.run as? BenchRunState.Finished)?.item?.file?.absolutePath == item.file.absolutePath) {
                    BenchRunState.Idle
                } else {
                    current.run
                },
            )
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            val history = withContext(Dispatchers.IO) {
                store.clear()
                runCatching { store.list() }.getOrDefault(emptyList())
            }
            val current = _state.value
            _state.value = current.copy(
                history = history,
                viewing = null,
                run = if (current.run is BenchRunState.Finished) BenchRunState.Idle else current.run,
            )
        }
    }

    fun clearSnapshot(schemaId: String, onResult: (Boolean) -> Unit = {}) {
        runSnapshotOperation(schemaId, onResult) { id ->
            BenchUserData.clear(appContext, id)
        }
    }

    fun syncSnapshot(schemaId: String, onResult: (Boolean) -> Unit = {}) {
        val target = _state.value.schemas.firstOrNull { it.id == schemaId }
        if (target == null) {
            onResult(false)
            return
        }
        runSnapshotOperation(schemaId, onResult) { id ->
            BenchUserData.sync(appContext, id, sourceUserDirFor(target)).getOrThrow()
        }
    }

    fun clearDeploymentFiles(schemaId: String, onResult: (Boolean) -> Unit = {}) {
        runSnapshotOperation(schemaId, onResult) { id ->
            BenchUserData.clearDeploymentFiles(appContext, id).getOrThrow()
        }
    }

    private fun runSnapshotOperation(
        schemaId: String,
        onResult: (Boolean) -> Unit,
        block: (String) -> Unit,
    ) {
        val current = _state.value
        if (schemaId.isBlank() || current.busy || current.snapshotBusy) {
            onResult(false)
            return
        }
        _state.value = current.copy(snapshotBusy = true)
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { block(schemaId) }.isSuccess
            }
            _state.value = _state.value.copy(snapshotBusy = false)
            onResult(ok)
        }
    }

    override fun onCleared() {
        if (job?.isActive == true) {
            RimeBench.cancel()
        }
        super.onCleared()
    }

    companion object {
        val WARMUP_VALUES = listOf(0, 1, 2, 3, 5)
        val REPEAT_VALUES = listOf(1, 3, 5, 10, 20)
        const val MAX_CORPUS_LINES = 500
        private const val MAX_CORPUS_SCAN_LINES = 5000
        private const val MAX_KEY_SEQUENCE_LENGTH = 64

        fun factory(
            context: Context,
            sharedDir: String,
            userBaseDir: String,
            schemas: List<BenchSchema>,
            versionName: String,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = BenchViewModel(
                appContext = context.applicationContext,
                sharedDir = File(sharedDir),
                userBaseDir = File(userBaseDir),
                schemas = schemas,
                versionName = versionName,
            ) as T
        }
    }
}
