/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings.dicttool

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.R
import com.carlson.lyraime.data.dicttool.DictProcessor
import com.carlson.lyraime.data.dicttool.DictReportRecord
import com.carlson.lyraime.data.dicttool.DictToolOptions
import com.carlson.lyraime.data.dicttool.DictToolOutputMode
import com.carlson.lyraime.data.dicttool.DictToolPrefs
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.settings.dicttool.DictToolViewModel.FailureReason
import com.carlson.lyraime.ui.settings.dicttool.DictToolViewModel.State
import com.carlson.lyraime.util.AppPathDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.EyeProtection
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Report
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DictToolSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: DictToolViewModel = viewModel(
        viewModelStoreOwner = owner,
        factory = DictToolViewModel.factory(context),
    )
    val state by viewModel.state.collectAsState()
    val records by viewModel.records.collectAsState()
    val prefs = remember { DictToolPrefs(context) }
    val scope = rememberCoroutineScope()
    val recordDateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    var inputUris by rememberSaveable { mutableStateOf(listOf<String>()) }
    var auxUriString by rememberSaveable { mutableStateOf(prefs.auxUri) }
    var supplementUriString by rememberSaveable { mutableStateOf(prefs.pinyinSupplementUri) }
    var outputTreeString by rememberSaveable { mutableStateOf(prefs.outputTreeUri) }
    var addPinyin by rememberSaveable { mutableStateOf(prefs.addPinyin) }
    var addAux by rememberSaveable { mutableStateOf(prefs.addAux) }
    var overwriteExisting by rememberSaveable { mutableStateOf(prefs.overwriteExistingCode) }
    var manualReading by rememberSaveable { mutableStateOf(prefs.manualReading) }
    var previewOnly by rememberSaveable { mutableStateOf(prefs.previewOnly) }
    var outputMode by rememberSaveable { mutableStateOf(prefs.outputMode) }
    val ignoreState = rememberTextFieldState(prefs.ignoreSymbols)
    val separatorState = rememberTextFieldState(prefs.auxSeparator)
    val weightState = rememberTextFieldState(prefs.defaultWeight)

    var reportViewText by remember { mutableStateOf<String?>(null) }
    var reportToSave by remember { mutableStateOf<String?>(null) }

    val inputFiles = remember(inputUris) {
        inputUris.map { raw ->
            val uri = Uri.parse(raw)
            DictToolViewModel.InputFile(
                uri = uri,
                name = uriName(context, uri) ?: raw,
            )
        }
    }
    val auxUri = auxUriString.toUriOrNull()
    val supplementUri = supplementUriString.toUriOrNull()
    val outputTreeUri = outputTreeString.toUriOrNull()
    val auxName = remember(auxUriString) { auxUri?.let { uriName(context, it) } }
    val supplementName = remember(supplementUriString) { supplementUri?.let { uriName(context, it) } }
    val outputPathLabel = remember(outputTreeString) {
        outputTreeUri?.let { uri ->
            AppPathDisplay.labelForTreeUri(context, outputTreeString) ?: uri.toString()
        }
    }

    fun persist() {
        prefs.auxUri = auxUriString
        prefs.pinyinSupplementUri = supplementUriString
        prefs.outputTreeUri = outputTreeString
        prefs.addPinyin = addPinyin
        prefs.addAux = addAux
        prefs.overwriteExistingCode = overwriteExisting
        prefs.manualReading = manualReading
        prefs.previewOnly = previewOnly
        prefs.outputMode = outputMode
        prefs.ignoreSymbols = ignoreState.text.toString()
        prefs.auxSeparator = separatorState.text.toString()
        prefs.defaultWeight = weightState.text.toString()
    }

    fun notify(text: Int) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    val dictPicker = rememberLauncherForActivityResult(OpenMultipleDocumentsForWrite()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uris.forEach { uri ->
            takePersistable(
                context,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        val existing = inputUris.toMutableList()
        uris.forEach { uri ->
            val raw = uri.toString()
            if (raw !in existing) existing += raw
        }
        inputUris = existing
    }
    val auxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        takePersistable(context, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        auxUriString = uri.toString()
        prefs.auxUri = auxUriString
    }
    val supplementPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        takePersistable(context, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        supplementUriString = uri.toString()
        prefs.pinyinSupplementUri = supplementUriString
    }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        takePersistable(
            context,
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        outputTreeString = uri.toString()
        prefs.outputTreeUri = outputTreeString
    }
    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        if (uri == null) viewModel.dismissSaveAs() else viewModel.saveAs(uri)
    }
    val reportSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        val text = reportToSave
        reportToSave = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray(StandardCharsets.UTF_8))
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            Toast.makeText(
                context,
                if (success) R.string.dict_tool_report_saved else R.string.dict_tool_report_save_failed,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun openReport(record: DictReportRecord) {
        scope.launch {
            val text = viewModel.readReport(record)
            if (text == null) {
                notify(R.string.dict_tool_report_expired)
            } else {
                reportViewText = text
            }
        }
    }

    fun exportReport(record: DictReportRecord) {
        scope.launch {
            val text = viewModel.readReport(record)
            if (text == null) {
                notify(R.string.dict_tool_report_expired)
                return@launch
            }
            reportToSave = text
            reportSaveLauncher.launch(viewModel.exportSuggestedName(record))
        }
    }

    fun startRun() {
        if (inputFiles.isEmpty()) {
            notify(R.string.dict_tool_error_missing_input)
            return
        }
        if (!addPinyin && !addAux) {
            notify(R.string.dict_tool_error_nothing_to_do)
            return
        }
        if (addAux && auxUri == null) {
            notify(R.string.dict_tool_error_missing_aux)
            return
        }
        if (!previewOnly && outputMode == DictToolOutputMode.DIRECTORY && outputTreeUri == null) {
            notify(R.string.dict_tool_error_missing_output)
            return
        }
        persist()
        viewModel.start(
            DictToolViewModel.RunRequest(
                inputs = inputFiles,
                auxUri = auxUri,
                supplementUri = supplementUri,
                options = DictToolOptions(
                    addPinyin = addPinyin,
                    addAux = addAux,
                    ignoreChars = DictToolOptions.parseIgnoreChars(ignoreState.text.toString()),
                    auxSeparator = DictToolOptions.normalizeSeparator(separatorState.text.toString()),
                    defaultWeight = DictToolOptions.normalizeWeight(weightState.text.toString()),
                    overwriteExistingCode = overwriteExisting,
                    manualReading = manualReading,
                    previewOnly = previewOnly,
                ),
                outputMode = outputMode,
                outputTreeUri = outputTreeUri,
            ),
        )
    }

    val busy = state is State.Running || state is State.Deciding || state is State.SaveAsNeeded
    val inputSectionTitle = stringResource(R.string.dict_tool_section_input)
    val actionsSectionTitle = stringResource(R.string.dict_tool_section_actions)
    val optionsSectionTitle = stringResource(R.string.dict_tool_section_options)
    val outputSectionTitle = stringResource(R.string.dict_tool_section_output)
    val runSectionTitle = stringResource(R.string.dict_tool_section_run)
    val reportsSectionTitle = stringResource(R.string.dict_tool_reports)

    SettingsPage(
        title = stringResource(R.string.dict_tool_title),
        onBack = onBack,
    ) { padding ->
        SettingsList(padding) {
            settingsSection(title = inputSectionTitle, key = "input") {
                ArrowPreference(
                    title = stringResource(R.string.dict_tool_add_files),
                    summary = if (inputFiles.isEmpty()) {
                        stringResource(R.string.dict_tool_not_selected)
                    } else {
                        null
                    },
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Add) },
                    onClick = { dictPicker.launch(arrayOf("*/*")) },
                )
                inputFiles.forEachIndexed { index, file ->
                    BasicComponent(
                        title = file.name,
                        endActions = {
                            IconButton(
                                onClick = {
                                    inputUris = inputUris.filterIndexed { i, _ -> i != index }
                                },
                            ) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = stringResource(R.string.dict_tool_remove_file),
                                )
                            }
                        },
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.dict_tool_pinyin_supplement),
                    summary = supplementName ?: stringResource(R.string.dict_tool_pinyin_supplement_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Book) },
                    onClick = { supplementPicker.launch(arrayOf("*/*")) },
                )
                ArrowPreference(
                    title = stringResource(R.string.dict_tool_aux_file),
                    summary = auxName ?: stringResource(R.string.dict_tool_not_selected),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.File) },
                    enabled = addAux,
                    onClick = { auxPicker.launch(arrayOf("*/*")) },
                )
            }

            settingsSection(title = actionsSectionTitle, key = "actions") {
                SwitchPreference(
                    title = stringResource(R.string.dict_tool_add_pinyin),
                    summary = stringResource(R.string.dict_tool_add_pinyin_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Translate) },
                    checked = addPinyin,
                    onCheckedChange = {
                        addPinyin = it
                        prefs.addPinyin = it
                    },
                )
                SwitchPreference(
                    title = stringResource(R.string.dict_tool_add_aux),
                    summary = stringResource(R.string.dict_tool_add_aux_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.File) },
                    checked = addAux,
                    onCheckedChange = {
                        addAux = it
                        prefs.addAux = it
                    },
                )
            }

            settingsSection(title = optionsSectionTitle, key = "options") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    TextField(
                        state = ignoreState,
                        label = stringResource(R.string.dict_tool_ignore_symbols),
                    )
                    Text(
                        text = stringResource(R.string.dict_tool_ignore_symbols_hint),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        state = separatorState,
                        label = stringResource(R.string.dict_tool_separator),
                    )
                    Spacer(Modifier.height(12.dp))
                    TextField(
                        state = weightState,
                        label = stringResource(R.string.dict_tool_default_weight),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.dict_tool_overwrite_code),
                    summary = stringResource(R.string.dict_tool_overwrite_code_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Edit) },
                    checked = overwriteExisting,
                    onCheckedChange = {
                        overwriteExisting = it
                        prefs.overwriteExistingCode = it
                    },
                )
                SwitchPreference(
                    title = stringResource(R.string.dict_tool_manual_reading),
                    summary = stringResource(R.string.dict_tool_manual_reading_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Notes) },
                    checked = manualReading,
                    onCheckedChange = {
                        manualReading = it
                        prefs.manualReading = it
                    },
                )
            }

            settingsSection(title = outputSectionTitle, key = "output") {
                OverlaySpinnerPreference(
                    title = stringResource(R.string.dict_tool_output_mode),
                    items = listOf(
                        DropdownItem(text = stringResource(R.string.dict_tool_output_overwrite)),
                        DropdownItem(text = stringResource(R.string.dict_tool_output_directory)),
                    ),
                    selectedIndex = if (outputMode == DictToolOutputMode.OVERWRITE) 0 else 1,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Save) },
                    onSelectedIndexChange = { index ->
                        val mode = if (index == 0) {
                            DictToolOutputMode.OVERWRITE
                        } else {
                            DictToolOutputMode.DIRECTORY
                        }
                        outputMode = mode
                        prefs.outputMode = mode
                        if (mode == DictToolOutputMode.DIRECTORY && outputTreeUri == null) {
                            treePicker.launch(null)
                        }
                    },
                )
                if (outputMode == DictToolOutputMode.DIRECTORY) {
                    ArrowPreference(
                        title = stringResource(R.string.dict_tool_pick_directory),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                        onClick = { treePicker.launch(null) },
                        bottomAction = {
                            Text(
                                text = outputPathLabel ?: stringResource(R.string.dict_tool_not_selected),
                                modifier = Modifier.fillMaxWidth(),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
                SwitchPreference(
                    title = stringResource(R.string.dict_tool_preview_only),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.EyeProtection) },
                    summary = stringResource(R.string.dict_tool_preview_only_summary),
                    checked = previewOnly,
                    onCheckedChange = {
                        previewOnly = it
                        prefs.previewOnly = it
                    },
                )
            }

            settingsSection(title = runSectionTitle, key = "run") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    when (val current = state) {
                        is State.Running -> {
                            Text(stringResource(R.string.dict_tool_running))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.dict_tool_current_file,
                                    current.fileName,
                                    current.index + 1,
                                    current.total,
                                ),
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            ProgressTextView(viewModel = viewModel)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = null, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                text = stringResource(R.string.dict_tool_cancel),
                                onClick = viewModel::cancel,
                            )
                        }

                        is State.Deciding -> {
                            Text(stringResource(R.string.dict_tool_deciding))
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.dict_tool_current_file,
                                    current.fileName,
                                    current.index + 1,
                                    current.total,
                                ),
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = null, modifier = Modifier.fillMaxWidth())
                        }

                        is State.Finished -> {
                            Text(
                                stringResource(
                                    R.string.dict_tool_batch_done,
                                    current.processed,
                                    elapsedText(current.elapsedMs),
                                ),
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        else -> Unit
                    }
                    TextButton(
                        text = stringResource(R.string.dict_tool_start),
                        onClick = ::startRun,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            settingsSection(title = reportsSectionTitle, key = "reports") {
                if (records.isEmpty()) {
                    Text(
                        text = stringResource(R.string.dict_tool_no_reports),
                        modifier = Modifier.padding(16.dp),
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    records.forEach { record ->
                        BasicComponent(
                            title = record.fileName,
                            summary = stringResource(
                                R.string.dict_tool_record_summary,
                                recordDateFormat.format(Date(record.createdAt)),
                                record.entryCount.toInt(),
                                record.commentedCount.toInt(),
                            ),
                            endActions = {
                                IconButton(onClick = { openReport(record) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Report),
                                        contentDescription = stringResource(R.string.dict_tool_report_open),
                                    )
                                }
                                IconButton(onClick = { exportReport(record) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Save),
                                        contentDescription = stringResource(R.string.dict_tool_report_export),
                                    )
                                }
                                IconButton(onClick = { viewModel.removeRecord(record.id) }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                        contentDescription = stringResource(R.string.dict_tool_report_delete),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    if (state is State.Deciding) {
        val current = state as State.Deciding
        OverlayDialog(
            show = true,
            title = stringResource(R.string.dict_tool_decision_title),
            onDismissRequest = null,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dict_tool_decision_word, current.request.word))
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(
                        R.string.dict_tool_decision_position,
                        current.request.charIndex + 1,
                        current.request.char.toString(),
                    ),
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(
                        R.string.dict_tool_current_file,
                        current.fileName,
                        current.index + 1,
                        current.total,
                    ),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Text(
                    stringResource(
                        R.string.dict_tool_progress,
                        current.progress.lines.toInt(),
                        current.progress.entries.toInt(),
                    ),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    current.request.candidates.forEach { reading ->
                        RadioButtonPreference(
                            title = reading.pinyin,
                            summary = stringResource(R.string.dict_tool_decision_weight, reading.weight),
                            selected = false,
                            onClick = {
                                viewModel.resolveDecision(DictProcessor.ReadingChoice.Use(reading))
                            },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    text = stringResource(R.string.dict_tool_decision_comment),
                    onClick = {
                        viewModel.resolveDecision(DictProcessor.ReadingChoice.CommentLine)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = stringResource(R.string.dict_tool_decision_cancel),
                    onClick = viewModel::cancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    reportViewText?.let { text ->
        DictReportDialog(
            text = text,
            onDismiss = { reportViewText = null },
        )
    }

    if (state is State.SaveAsNeeded) {
        val current = state as State.SaveAsNeeded
        OverlayDialog(
            show = true,
            title = stringResource(R.string.dict_tool_save_as_title),
            onDismissRequest = viewModel::dismissSaveAs,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.dict_tool_save_as_message))
                Spacer(Modifier.height(4.dp))
                Text(
                    text = current.fileName,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                TextButton(
                    text = stringResource(R.string.dict_tool_save_as_action),
                    onClick = { saveAsLauncher.launch(current.suggestedName) },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = stringResource(R.string.dict_tool_discard),
                    onClick = viewModel::dismissSaveAs,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = stringResource(R.string.dict_tool_cancel),
                    onClick = viewModel::cancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (state is State.Finished) {
        val current = state as State.Finished
        if (current.failures.isNotEmpty()) {
            OverlayDialog(
                show = true,
                title = stringResource(R.string.dict_tool_batch_failed_title),
                onDismissRequest = viewModel::reset,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        current.failures.forEach { failure ->
                            Text(
                                text = stringResource(
                                    R.string.dict_tool_batch_failed_item,
                                    failure.fileName,
                                    failureReasonText(failure.reason),
                                ),
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        text = stringResource(R.string.dict_tool_close),
                        onClick = viewModel::reset,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (state is State.Failed) {
        val current = state as State.Failed
        OverlayDialog(
            show = true,
            title = stringResource(R.string.dict_tool_error),
            onDismissRequest = viewModel::reset,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(current.message ?: stringResource(R.string.dict_tool_error_generic))
                Spacer(Modifier.height(12.dp))
                TextButton(
                    text = stringResource(R.string.dict_tool_close),
                    onClick = viewModel::reset,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ProgressTextView(viewModel: DictToolViewModel) {
    val progress by viewModel.progress.collectAsState()
    Text(
        text = stringResource(
            R.string.dict_tool_progress,
            progress.lines.toInt(),
            progress.entries.toInt(),
        ),
        fontSize = 12.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun elapsedText(elapsedMs: Long): String = if (elapsedMs < 60_000) {
    stringResource(
        R.string.dict_tool_duration_seconds,
        String.format(Locale.getDefault(), "%.1f", elapsedMs / 1000.0),
    )
} else {
    stringResource(
        R.string.dict_tool_duration_minutes,
        (elapsedMs / 60_000).toInt(),
        ((elapsedMs % 60_000) / 1000).toInt(),
    )
}

@Composable
private fun failureReasonText(reason: FailureReason): String = when (reason) {
    is FailureReason.Header -> when (reason.reason) {
        DictProcessor.FormatException.Reason.MISSING_START ->
            stringResource(R.string.dict_tool_error_header_start)

        DictProcessor.FormatException.Reason.MISSING_END ->
            stringResource(R.string.dict_tool_error_header_end)
    }

    is FailureReason.Message -> reason.message ?: stringResource(R.string.dict_tool_error_generic)
}

private fun takePersistable(
    context: Context,
    uri: Uri,
    flags: Int,
) {
    try {
        context.contentResolver.takePersistableUriPermission(uri, flags)
    } catch (_: Exception) {
        // Some providers do not offer persistable permissions; the pick result still works
        // for the current session.
    }
}

private fun String.toUriOrNull(): Uri? = takeIf { it.isNotBlank() }?.let(Uri::parse)

private fun uriName(
    context: Context,
    uri: Uri,
): String? = runCatching {
    DocumentFile.fromSingleUri(context, uri)?.name
}.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

private class OpenMultipleDocumentsForWrite : ActivityResultContract<Array<String>, List<Uri>>() {
    override fun createIntent(
        context: Context,
        input: Array<String>,
    ): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        .putExtra(Intent.EXTRA_MIME_TYPES, input)
        .setType("*/*")
        .addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
        )

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clipData = intent.clipData
        if (clipData != null) {
            return (0 until clipData.itemCount).mapNotNull { clipData.getItemAt(it).uri }
        }
        return listOfNotNull(intent.data)
    }
}
