/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.link.QnnDspManager
import com.carlson.lyraime.link.SherpaSpeechClient
import com.carlson.lyraime.link.VoiceBackend
import com.carlson.lyraime.link.VoiceBackendSelector
import com.carlson.lyraime.link.VoiceModelManager
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.PreferenceRows
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import com.carlson.lyraime.util.FileDownloader
import com.carlson.lyraime.util.InputMethodUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Import
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.io.FileOutputStream

@Composable
internal fun currentVoiceInputSummary(): String {
    val context = LocalContext.current
    val prefs = AppPrefs.defaultInstance().voiceInput
    val aidlEnabled by prefs.asrkbAidlVoiceInputEnabled.rememberPreferenceValue()
    val preferredVoiceInput by prefs.preferredVoiceInput.rememberPreferenceValue()
    var modelStatusVersion by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { modelStatusVersion++ }
    val externalLabel = remember(preferredVoiceInput) {
        InputMethodUtils.voiceInputMethods()
            .firstOrNull { it.first.packageName == preferredVoiceInput }
            ?.first?.loadLabel(context.packageManager)?.toString()
    }
    return when {
        aidlEnabled -> stringResource(R.string.asrkb_aidl_voice_input)

        preferredVoiceInput == InputMethodUtils.BUILTIN_VOICE_INPUT -> {
            val backend = remember(modelStatusVersion) {
                VoiceModelManager.resolveActiveModelFiles()?.backend
            }
            val backendLabel = when (backend) {
                VoiceBackend.QNN -> stringResource(R.string.voice_backend_qnn)
                VoiceBackend.CPU -> stringResource(R.string.voice_backend_cpu)
                null -> stringResource(R.string.voice_model_status_not_installed)
            }
            stringResource(R.string.voice_input_builtin_summary, backendLabel)
        }

        externalLabel != null -> externalLabel

        else -> stringResource(R.string.no_voice_input_installed)
    }
}

@Composable
fun VoiceInputSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = AppPrefs.defaultInstance().voiceInput
    val scope = rememberCoroutineScope()
    val preferredVoiceInput by prefs.preferredVoiceInput.rememberPreferenceValue()
    val aidlEnabled by prefs.asrkbAidlVoiceInputEnabled.rememberPreferenceValue()
    var modelVersion by remember { mutableIntStateOf(0) }
    var qnnVersion by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { qnnVersion++ }

    val qnnVariant = remember { QnnDspManager.deviceVariant() }
    val qnnInstalled = remember(qnnVersion) { QnnDspManager.isInstalled() }

    val installed = remember(modelVersion) { VoiceModelManager.checkModelFiles() }
    val installedSummary = remember(modelVersion, installed) {
        if (!installed) {
            context.getString(R.string.voice_model_status_not_installed)
        } else {
            val backend = context.getString(
                when (VoiceModelManager.resolveActiveModelFiles()?.backend ?: VoiceBackendSelector.preferred()) {
                    VoiceBackend.QNN -> R.string.voice_backend_qnn
                    VoiceBackend.CPU -> R.string.voice_backend_cpu
                },
            )
            "${context.getString(R.string.voice_model_status_installed)} · $backend"
        }
    }
    val localVoiceEnabled = preferredVoiceInput == InputMethodUtils.BUILTIN_VOICE_INPUT && !aidlEnabled

    var confirmDownload by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmImport by remember { mutableStateOf(false) }
    var confirmQnnRedownload by remember { mutableStateOf(false) }
    var downloadDialog by remember { mutableStateOf(false) }
    var downloadCompleted by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var indeterminate by remember { mutableStateOf(true) }
    var progressTitle by remember { mutableStateOf("") }
    var progressText by remember { mutableStateOf("") }
    var qnnDownloadDialog by remember { mutableStateOf(false) }
    var qnnDownloadCompleted by remember { mutableStateOf(false) }
    var qnnDownloadJob by remember { mutableStateOf<Job?>(null) }
    var qnnProgress by remember { mutableFloatStateOf(0f) }
    var qnnIndeterminate by remember { mutableStateOf(true) }
    var qnnProgressTitle by remember { mutableStateOf("") }
    var qnnProgressText by remember { mutableStateOf("") }

    fun startDownload() {
        val downloadUrl = VoiceModelManager.getDownloadUrl()
        val ext = VoiceModelManager.archiveExtensionFromUrl(downloadUrl)
        val destName = "voice_model_download$ext"
        val taskTitle = context.getString(R.string.voice_model_download_action)
        progressTitle = context.getString(R.string.voice_model_downloading)
        progressText = taskTitle
        progress = 0f
        indeterminate = true
        downloadCompleted = false
        downloadDialog = true
        downloadJob = scope.launch {
            try {
                val destFile = File(context.cacheDir, destName)
                if (!VoiceModelManager.hasEnoughSpace(VoiceModelManager.getRequiredFreeSpaceBytes())) {
                    throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                }
                withContext(Dispatchers.IO) {
                    FileDownloader.download(
                        url = downloadUrl,
                        destFile = destFile,
                        expectedSha256 = VoiceModelManager.getExpectedSha256(),
                        onProgress = { p, downloaded, total ->
                            scope.launch(Dispatchers.Main) {
                                progressText = formatDownloadStatus(context, p, downloaded, total)
                                if (p < 0f) {
                                    indeterminate = true
                                } else {
                                    indeterminate = false
                                    progress = p.coerceIn(0f, 1f)
                                }
                            }
                        },
                        isCancelled = { downloadJob?.isActive != true },
                    )
                }
                progressText = context.getString(R.string.voice_model_extracting)
                indeterminate = true
                withContext(Dispatchers.IO) {
                    VoiceModelManager.installArchive(destFile, downloadUrl.substringAfterLast('/'))
                    destFile.delete()
                }
                progressText = context.getString(R.string.voice_model_initializing)
                withContext(Dispatchers.IO) { SherpaSpeechClient.initializeAfterInstall() }
                indeterminate = false
                progress = 1f
                progressTitle = context.getString(R.string.voice_model_installed)
                progressText = VoiceModelManager.getDownloadFileName()
                downloadCompleted = true
            } catch (_: CancellationException) {
                withContext(Dispatchers.IO) { File(context.cacheDir, destName).delete() }
                downloadDialog = false
            } catch (e: Exception) {
                Timber.e(e, "Voice model download/install failed")
                withContext(Dispatchers.IO) { File(context.cacheDir, destName).delete() }
                downloadDialog = false
                Toast.makeText(
                    context,
                    e.message ?: context.getString(R.string.voice_model_download_failed, ""),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                modelVersion++
            }
        }
    }

    fun startQnnDownload(redownload: Boolean = false) {
        val variant = qnnVariant ?: return
        qnnProgressTitle = context.getString(R.string.voice_qnn_downloading)
        qnnProgressText = context.getString(R.string.voice_qnn_download_action)
        qnnProgress = 0f
        qnnIndeterminate = true
        qnnDownloadCompleted = false
        qnnDownloadDialog = true
        qnnDownloadJob = scope.launch {
            try {
                val libs = withContext(Dispatchers.IO) {
                    QnnDspManager.downloadAndInstall(
                        onProgress = { p, downloaded, total ->
                            scope.launch(Dispatchers.Main) {
                                qnnProgressText = formatDownloadStatus(context, p, downloaded, total)
                                if (p < 0f) {
                                    qnnIndeterminate = true
                                } else {
                                    qnnIndeterminate = false
                                    qnnProgress = p.coerceIn(0f, 1f)
                                }
                            }
                        },
                        isCancelled = { qnnDownloadJob?.isActive != true },
                        force = redownload,
                    )
                }
                if (libs == null) {
                    throw RuntimeException(context.getString(R.string.voice_qnn_download_failed))
                }
                withContext(Dispatchers.IO) { SherpaSpeechClient.resetEngine() }
                qnnIndeterminate = false
                qnnProgress = 1f
                qnnProgressTitle = context.getString(R.string.voice_qnn_installed)
                qnnProgressText = if (redownload) {
                    context.getString(R.string.voice_qnn_redownload_restart_required)
                } else {
                    variant
                }
                qnnDownloadCompleted = true
            } catch (_: CancellationException) {
                qnnDownloadDialog = false
            } catch (e: Exception) {
                Timber.e(e, "QNN runtime download failed")
                qnnDownloadDialog = false
                Toast.makeText(
                    context,
                    e.message ?: context.getString(R.string.voice_qnn_download_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                qnnDownloadJob = null
                qnnVersion++
                modelVersion++
            }
        }
    }

    fun importUri(uri: Uri) {
        val displayName = queryDisplayName(context, uri) ?: "voice_model_selected"
        progressTitle = context.getString(R.string.voice_model_importing)
        progressText = context.getString(R.string.voice_model_importing)
        progress = 0f
        indeterminate = true
        downloadCompleted = false
        downloadDialog = true
        downloadJob = scope.launch {
            val tempFile = File(context.cacheDir, "voice_selected_$displayName")
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                    } ?: error("Cannot open file")
                }
                progressText = context.getString(R.string.voice_model_verifying)
                val valid = withContext(Dispatchers.IO) { VoiceModelManager.verifySha256AnyVariant(tempFile) }
                if (!valid) {
                    tempFile.delete()
                    throw SecurityException(context.getString(R.string.voice_model_verification_failed))
                }
                if (!VoiceModelManager.hasEnoughSpace(tempFile.length() * 2)) {
                    tempFile.delete()
                    throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                }
                progressText = context.getString(R.string.voice_model_extracting)
                val backend = withContext(Dispatchers.IO) {
                    VoiceModelManager.installArchive(tempFile, displayName).also { tempFile.delete() }
                }
                progressText = context.getString(R.string.voice_model_initializing)
                withContext(Dispatchers.IO) { SherpaSpeechClient.initializeAfterInstall() }
                indeterminate = false
                progress = 1f
                progressTitle = context.getString(R.string.voice_model_installed)
                progressText = if (backend != VoiceBackendSelector.preferred()) {
                    displayName + "\n\n" + context.getString(R.string.voice_model_wrong_backend)
                } else {
                    displayName
                }
                downloadCompleted = true
            } catch (e: Exception) {
                Timber.e(e, "Voice model import failed")
                tempFile.delete()
                downloadDialog = false
                Toast.makeText(
                    context,
                    e.message ?: context.getString(R.string.voice_model_download_failed, ""),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                modelVersion++
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importUri)
    }

    SettingsPage(title = stringResource(R.string.voice_input), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "voice-prefs") {
                PreferenceRows(prefs)
            }
            settingsSection(key = "voice-model") {
                ArrowPreference(
                    title = stringResource(
                        if (installed) R.string.voice_model_download_action_reinstall else R.string.voice_model_download_action,
                    ),
                    summary = installedSummary,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Download) },
                    onClick = { confirmDownload = true },
                    enabled = localVoiceEnabled,
                )
                ArrowPreference(
                    title = stringResource(R.string.voice_model_import_action),
                    summary = installedSummary,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Import) },
                    onClick = { confirmImport = true },
                    enabled = localVoiceEnabled,
                )
                ArrowPreference(
                    title = stringResource(R.string.voice_model_delete_action),
                    summary = installedSummary,
                    startAction = {
                        DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error)
                    },
                    onClick = { confirmDelete = true },
                    enabled = localVoiceEnabled && installed,
                )
            }
            if (qnnVariant != null) {
                settingsSection(key = "voice-qnn") {
                    ArrowPreference(
                        title = stringResource(R.string.voice_qnn_runtime_title, qnnVariant),
                        summary = stringResource(
                            if (qnnInstalled) {
                                R.string.voice_qnn_runtime_installed
                            } else {
                                R.string.voice_qnn_runtime_not_installed
                            },
                        ),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Download) },
                        onClick = { startQnnDownload() },
                        enabled = localVoiceEnabled && !qnnInstalled && qnnDownloadJob == null,
                    )
                    if (qnnInstalled) {
                        ArrowPreference(
                            title = stringResource(R.string.voice_qnn_redownload_action),
                            summary = stringResource(R.string.voice_qnn_redownload_summary),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Download) },
                            onClick = { confirmQnnRedownload = true },
                            enabled = localVoiceEnabled && qnnDownloadJob == null,
                        )
                    }
                }
            }
        }
    }

    if (confirmDownload) {
        val fileName = VoiceModelManager.getDownloadFileName()
        ConfirmDialog(
            title = stringResource(if (installed) R.string.voice_model_exists_title else R.string.voice_model_download_action),
            message = if (installed) {
                context.getString(R.string.voice_model_exists_re_download) + "\n\n" + fileName
            } else {
                fileName
            },
            onConfirm = { startDownload() },
            onDismiss = { confirmDownload = false },
        )
    }
    if (confirmImport) {
        ConfirmDialog(
            title = stringResource(if (installed) R.string.voice_model_exists_title else R.string.voice_model_import_action),
            message = if (installed) {
                context.getString(R.string.voice_model_exists_re_import)
            } else {
                null
            },
            onConfirm = {
                importLauncher.launch(
                    arrayOf("application/zip", "application/x-bzip2", "application/x-tar", "application/octet-stream", "*/*"),
                )
            },
            onDismiss = { confirmImport = false },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.voice_model_delete_title),
            message = stringResource(R.string.voice_model_delete_message),
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        SherpaSpeechClient.resetEngine()
                        VoiceModelManager.deleteModel()
                    }
                    modelVersion++
                    Toast.makeText(context, R.string.voice_model_deleted, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmQnnRedownload) {
        ConfirmDialog(
            title = stringResource(R.string.voice_qnn_redownload_title),
            message = stringResource(R.string.voice_qnn_redownload_message),
            onConfirm = { startQnnDownload(redownload = true) },
            onDismiss = { confirmQnnRedownload = false },
        )
    }
    if (downloadDialog) {
        OverlayDialog(
            show = true,
            title = progressTitle,
            onDismissRequest = if (downloadCompleted) {
                {
                    downloadDialog = false
                    downloadJob = null
                }
            } else {
                null
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(progressText)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = if (indeterminate) null else progress,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (downloadCompleted) {
                        TextButton(
                            text = stringResource(android.R.string.ok),
                            onClick = {
                                downloadDialog = false
                                downloadJob = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    } else {
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = {
                                downloadJob?.cancel()
                                downloadDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
    }
    if (qnnDownloadDialog) {
        OverlayDialog(
            show = true,
            title = qnnProgressTitle,
            onDismissRequest = if (qnnDownloadCompleted) {
                {
                    qnnDownloadDialog = false
                    qnnDownloadJob = null
                }
            } else {
                null
            },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(qnnProgressText)
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    progress = if (qnnIndeterminate) null else qnnProgress,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (qnnDownloadCompleted) {
                        TextButton(
                            text = stringResource(android.R.string.ok),
                            onClick = {
                                qnnDownloadDialog = false
                                qnnDownloadJob = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    } else {
                        TextButton(
                            text = stringResource(android.R.string.cancel),
                            onClick = {
                                qnnDownloadJob?.cancel()
                                qnnDownloadDialog = false
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
    }
}

private fun formatDownloadStatus(
    context: android.content.Context,
    progress: Float,
    downloaded: Long,
    total: Long,
): String {
    val pct = (progress * 100).toInt()
    return if (progress >= 0f && total > 0) {
        "$pct% — ${formatBytes(downloaded)}/${formatBytes(total)}"
    } else if (progress >= 0f) {
        "$pct%"
    } else {
        "…"
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fM", bytes / (1024.0 * 1024.0))
}

private fun queryDisplayName(
    context: android.content.Context,
    uri: Uri,
): String? = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) cursor.getString(idx) else null
    } else {
        null
    }
}
