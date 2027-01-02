/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings.dicttool

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.carlson.lyraime.data.dicttool.AuxCodeTable
import com.carlson.lyraime.data.dicttool.DictProcessReport
import com.carlson.lyraime.data.dicttool.DictProcessor
import com.carlson.lyraime.data.dicttool.DictReportFormatter
import com.carlson.lyraime.data.dicttool.DictReportRecord
import com.carlson.lyraime.data.dicttool.DictReportStore
import com.carlson.lyraime.data.dicttool.DictToolOptions
import com.carlson.lyraime.data.dicttool.DictToolOutputMode
import com.carlson.lyraime.data.dicttool.PinyinTable
import com.carlson.lyraime.data.dicttool.PinyinTableLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.UUID

/**
 * Runs the dictionary processing batch and owns the persisted report list.
 */
class DictToolViewModel(
    private val appContext: Context,
) : ViewModel() {
    data class InputFile(
        val uri: Uri,
        val name: String,
    )

    data class RunRequest(
        val inputs: List<InputFile>,
        val auxUri: Uri?,
        val supplementUri: Uri?,
        val options: DictToolOptions,
        val outputMode: DictToolOutputMode,
        val outputTreeUri: Uri?,
    )

    sealed interface FailureReason {
        data class Header(val reason: DictProcessor.FormatException.Reason) : FailureReason

        data class Message(val message: String?) : FailureReason
    }

    data class Failure(
        val fileName: String,
        val reason: FailureReason,
    )

    sealed interface State {
        data object Idle : State

        data class Running(
            val fileName: String,
            val index: Int,
            val total: Int,
        ) : State

        data class Deciding(
            val request: DictProcessor.DecisionRequest,
            val progress: DictProcessor.Progress,
            val fileName: String,
            val index: Int,
            val total: Int,
        ) : State

        data class SaveAsNeeded(
            val fileName: String,
            val suggestedName: String,
        ) : State

        data class Finished(
            val processed: Int,
            val failures: List<Failure>,
            val elapsedMs: Long,
        ) : State

        data class Failed(val message: String?) : State
    }

    private val reportStore = DictReportStore(appContext)
    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _records = MutableStateFlow<List<DictReportRecord>>(emptyList())
    val records: StateFlow<List<DictReportRecord>> = _records.asStateFlow()

    private val _progress = MutableStateFlow(DictProcessor.Progress(0, 0))
    val progress: StateFlow<DictProcessor.Progress> = _progress.asStateFlow()

    private var job: Job? = null
    private var pendingDecision: CompletableDeferred<DictProcessor.ReadingChoice>? = null
    private var saveAsDeferred: CompletableDeferred<Uri?>? = null
    private var lastProgress = DictProcessor.Progress(0, 0)
    private var lastProgressEmit = 0L
    private var currentFileName = ""
    private var currentIndex = 0
    private var currentTotal = 0
    private var cancelRequested = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            _records.value = reportStore.pruneExpired()
        }
    }

    fun start(request: RunRequest) {
        if (job?.isActive == true) return
        cancelRequested = false
        lastProgress = DictProcessor.Progress(0, 0)
        job = viewModelScope.launch {
            val startedAt = SystemClock.elapsedRealtime()
            val failures = mutableListOf<Failure>()
            var processed = 0
            try {
                _records.value = withContext(Dispatchers.IO) { reportStore.pruneExpired() }
                val pinyin = if (request.options.addPinyin) {
                    withContext(Dispatchers.IO) { loadPinyin(request.supplementUri) }
                } else {
                    null
                }
                val aux = if (request.options.addAux) {
                    withContext(Dispatchers.IO) { loadAux(request.auxUri) }
                } else {
                    null
                }
                request.inputs.forEachIndexed { index, input ->
                    currentCoroutineContext().ensureActive()
                    currentFileName = input.name
                    currentIndex = index
                    currentTotal = request.inputs.size
                    lastProgress = DictProcessor.Progress(0, 0)
                    lastProgressEmit = 0L
                    _progress.value = lastProgress
                    _state.value = State.Running(input.name, index, request.inputs.size)
                    val temp = File(appContext.cacheDir, "dict-tool-${System.nanoTime()}.yaml")
                    try {
                        val report = withContext(Dispatchers.IO) {
                            processFile(input, request.options, pinyin, aux, temp, index, request.inputs.size)
                        }
                        _progress.value = lastProgress
                        val outputName = deliverOutput(request, input, temp, index, request.inputs.size)
                        withContext(Dispatchers.IO) {
                            saveRecord(input.name, report, outputName)
                        }?.let { _records.value = it }
                        processed++
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: DictProcessor.FormatException) {
                        failures += Failure(input.name, FailureReason.Header(e.reason))
                    } catch (e: Exception) {
                        failures += Failure(input.name, FailureReason.Message(e.message))
                    } finally {
                        temp.delete()
                    }
                }
                _state.value = State.Finished(
                    processed = processed,
                    failures = failures,
                    elapsedMs = SystemClock.elapsedRealtime() - startedAt,
                )
            } catch (e: CancellationException) {
                if (cancelRequested) _state.value = State.Idle
                throw e
            } catch (e: Exception) {
                _state.value = State.Failed(e.message)
            }
        }
    }

    fun resolveDecision(choice: DictProcessor.ReadingChoice) {
        val deferred = pendingDecision ?: return
        _state.value = State.Running(currentFileName, currentIndex, currentTotal)
        deferred.complete(choice)
    }

    fun cancel() {
        cancelRequested = true
        pendingDecision?.cancel()
        pendingDecision = null
        saveAsDeferred?.cancel()
        saveAsDeferred = null
        job?.cancel()
        job = null
        _state.value = State.Idle
    }

    fun saveAs(uri: Uri) {
        saveAsDeferred?.complete(uri)
    }

    fun dismissSaveAs() {
        saveAsDeferred?.complete(null)
    }

    fun reset() {
        _state.value = State.Idle
    }

    fun removeRecord(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            _records.value = reportStore.remove(id)
        }
    }

    suspend fun readReport(record: DictReportRecord): String? = withContext(Dispatchers.IO) {
        reportStore.read(record)
    }

    fun exportSuggestedName(record: DictReportRecord): String = reportStore.exportSuggestedName(record)

    private fun loadAux(uri: Uri?): AuxCodeTable {
        val source = uri ?: throw IllegalArgumentException("Auxiliary code file is missing")
        return appContext.contentResolver.openInputStream(source)
            ?.bufferedReader(Charsets.UTF_8)
            ?.use { reader -> AuxCodeTable.parse(reader.lineSequence()) }
            ?: throw IllegalArgumentException("Cannot open auxiliary code file")
    }

    private fun loadPinyin(supplementUri: Uri?): PinyinTable {
        val base = PinyinTableLoader.load(appContext)
        val supplement = supplementUri?.let { uri ->
            appContext.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { reader -> PinyinTable.parse(reader.lineSequence()) }
                ?: throw IllegalArgumentException("Cannot open pinyin supplement file")
        }
        return if (supplement != null) base.merge(supplement) else base
    }

    private suspend fun processFile(
        input: InputFile,
        options: DictToolOptions,
        pinyin: PinyinTable?,
        aux: AuxCodeTable?,
        temp: File,
        index: Int,
        total: Int,
    ): DictProcessReport {
        val processor = DictProcessor(options, pinyin, aux)
        val raw = appContext.contentResolver.openInputStream(input.uri)
            ?: throw IllegalArgumentException("Cannot open dictionary file")
        raw.use { stream ->
            val sniffed = sniff(stream)
            sniffed.stream.bufferedReader(Charsets.UTF_8).use { reader ->
                temp.bufferedWriter(Charsets.UTF_8).use { writer ->
                    return processor.process(
                        reader = reader,
                        writer = writer,
                        eol = sniffed.eol,
                        onDecision = { requestDecision(it, input.name, index, total) },
                        onProgress = { progress ->
                            lastProgress = progress
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastProgressEmit >= PROGRESS_EMIT_INTERVAL_MS) {
                                lastProgressEmit = now
                                _progress.value = progress
                            }
                        },
                    )
                }
            }
        }
    }

    private suspend fun requestDecision(
        request: DictProcessor.DecisionRequest,
        fileName: String,
        index: Int,
        total: Int,
    ): DictProcessor.ReadingChoice {
        val deferred = CompletableDeferred<DictProcessor.ReadingChoice>()
        pendingDecision = deferred
        _state.value = State.Deciding(request, lastProgress, fileName, index, total)
        try {
            return deferred.await()
        } finally {
            pendingDecision = null
        }
    }

    private suspend fun deliverOutput(
        request: RunRequest,
        input: InputFile,
        temp: File,
        index: Int,
        total: Int,
    ): String? {
        if (request.options.previewOnly) return null
        if (request.outputMode == DictToolOutputMode.DIRECTORY) {
            val treeUri = request.outputTreeUri
                ?: throw IllegalArgumentException("Output directory is missing")
            return withContext(Dispatchers.IO) { writeToDirectory(treeUri, input.name, temp) }
        }
        val success = withContext(Dispatchers.IO) {
            runCatching { copyToUri(input.uri, temp) }.isSuccess
        }
        if (success) return input.name
        val target = awaitSaveAs(input)
        if (target == null) return null
        _state.value = State.Running(input.name, index, total)
        withContext(Dispatchers.IO) { copyToUri(target, temp) }
        return displayName(target)
    }

    private suspend fun awaitSaveAs(input: InputFile): Uri? {
        val deferred = CompletableDeferred<Uri?>()
        saveAsDeferred = deferred
        _state.value = State.SaveAsNeeded(input.name, input.name)
        return try {
            deferred.await()
        } finally {
            saveAsDeferred = null
        }
    }

    private fun saveRecord(
        fileName: String,
        report: DictProcessReport,
        outputName: String?,
    ): List<DictReportRecord>? {
        val createdAt = System.currentTimeMillis()
        val text = DictReportFormatter.format(appContext, report, fileName, createdAt, outputName)
        val storedName = reportStore.saveReport(fileName, text, createdAt) ?: return null
        return reportStore.add(
            DictReportRecord(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                reportFile = storedName,
                createdAt = createdAt,
                entryCount = report.entryCount,
                commentedCount = report.commentedCount,
                previewOnly = report.previewOnly,
            ),
        )
    }

    private fun writeToDirectory(
        treeUri: Uri,
        inputName: String,
        temp: File,
    ): String {
        val dir = DocumentFile.fromTreeUri(appContext, treeUri)
            ?: throw IllegalArgumentException("Cannot open output directory")
        val name = uniqueName(dir, inputName)
        val document = dir.createFile(MIME_TYPE, name)
            ?: throw IllegalArgumentException("Cannot create output file")
        try {
            copyToUri(document.uri, temp)
        } catch (e: Exception) {
            try {
                document.delete()
            } catch (_: Exception) {
                // Keep the original failure.
            }
            throw e
        }
        return document.name ?: name
    }

    private fun uniqueName(
        dir: DocumentFile,
        name: String,
    ): String {
        if (dir.findFile(name) == null) return name
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "${base}_$index$extension"
            if (dir.findFile(candidate) == null) return candidate
            index++
        }
    }

    private fun copyToUri(
        uri: Uri,
        source: File,
    ) {
        appContext.contentResolver.openOutputStream(uri, "wt")?.use { output ->
            source.inputStream().use { it.copyTo(output) }
        } ?: throw IllegalArgumentException("Cannot open output stream")
    }

    private fun displayName(uri: Uri): String = runCatching {
        DocumentFile.fromSingleUri(appContext, uri)?.name
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: DEFAULT_NAME

    private class Sniffed(
        val stream: InputStream,
        val eol: String,
    )

    private fun sniff(input: InputStream): Sniffed {
        val stream = if (input is BufferedInputStream) input else BufferedInputStream(input)
        stream.mark(SNIFF_SIZE)
        val buffer = ByteArray(SNIFF_SIZE)
        val read = stream.read(buffer)
        stream.reset()
        if (read <= 0) return Sniffed(stream, "\n")
        val eol = if (String(buffer, 0, read, Charsets.UTF_8).contains("\r\n")) "\r\n" else "\n"
        return Sniffed(stream, eol)
    }

    companion object {
        private const val MIME_TYPE = "application/octet-stream"
        private const val SNIFF_SIZE = 8192
        private const val DEFAULT_NAME = "dictionary.yaml"
        private const val PROGRESS_EMIT_INTERVAL_MS = 200L

        fun factory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = DictToolViewModel(context.applicationContext) as T
        }
    }
}
