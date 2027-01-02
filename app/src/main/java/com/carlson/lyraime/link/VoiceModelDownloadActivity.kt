/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.link

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.settings.ProgressDialog
import com.carlson.lyraime.util.FileDownloader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

class VoiceModelDownloadActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (VoiceModelManager.checkModelFiles()) {
            setResult(RESULT_OK)
            finish()
            return
        }
        setContent {
            TrimeComposeTheme {
                VoiceModelDownloadScreen(
                    onDone = {
                        setResult(RESULT_OK)
                        finish()
                    },
                    onCancel = {
                        setResult(RESULT_CANCELED)
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun VoiceModelDownloadScreen(
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(Phase.ASK) }
    var progress by remember { mutableFloatStateOf(0f) }
    var indeterminate by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var workJob by remember { mutableStateOf<Job?>(null) }
    var cancelling by remember { mutableStateOf(false) }
    val cancelFlag = remember { AtomicBoolean(false) }

    fun cancelWork() {
        cancelFlag.set(true)
        cancelling = true
        workJob?.cancel()
    }

    fun importUri(uri: Uri) {
        phase = Phase.WORKING
        indeterminate = true
        cancelling = false
        cancelFlag.set(false)
        workJob = scope.launch {
            var tempFile: File? = null
            try {
                val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                } ?: "voice_model_selected"
                val file = File(context.cacheDir, "voice_selected_$displayName")
                tempFile = file
                withContext(Dispatchers.IO) {
                    val isCancelled = { cancelFlag.get() || !isActive }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(file).use { output ->
                            copyCancellable(input, output, isCancelled)
                        }
                    } ?: error("Cannot open file")
                    if (isCancelled()) throw CancellationException("Cancelled")
                    if (!VoiceModelManager.verifySha256AnyVariant(file)) {
                        throw SecurityException(context.getString(R.string.voice_model_verification_failed))
                    }
                    if (isCancelled()) throw CancellationException("Cancelled")
                    if (!VoiceModelManager.hasEnoughSpace(file.length() * 2)) {
                        throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                    }
                    if (isCancelled()) throw CancellationException("Cancelled")
                    VoiceModelManager.installArchive(file, displayName)
                    SherpaSpeechClient.initializeAfterInstall()
                }
                file.delete()
                tempFile = null
                onDone()
            } catch (_: CancellationException) {
                phase = Phase.ASK
            } catch (e: Exception) {
                if (cancelFlag.get()) {
                    phase = Phase.ASK
                } else {
                    Timber.e(e, "Voice model import failed")
                    error = e.message ?: context.getString(R.string.voice_model_download_failed, "")
                    phase = Phase.ASK
                }
            } finally {
                tempFile?.delete()
                cancelling = false
                workJob = null
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(::importUri)
    }

    fun startDownload() {
        phase = Phase.WORKING
        indeterminate = true
        progress = 0f
        message = "0%"
        cancelling = false
        cancelFlag.set(false)
        workJob = scope.launch {
            var dest: File? = null
            try {
                val url = VoiceModelManager.getDownloadUrl()
                val file = File(context.cacheDir, "voice_model_download${VoiceModelManager.archiveExtensionFromUrl(url)}")
                dest = file
                if (!VoiceModelManager.hasEnoughSpace(VoiceModelManager.getRequiredFreeSpaceBytes())) {
                    throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                }
                withContext(Dispatchers.IO) {
                    val isCancelled = { cancelFlag.get() || !isActive }
                    FileDownloader.download(
                        url = url,
                        destFile = file,
                        expectedSha256 = VoiceModelManager.getExpectedSha256(),
                        onProgress = { p, downloaded, total ->
                            scope.launch(Dispatchers.Main) {
                                if (!cancelFlag.get()) {
                                    indeterminate = p < 0
                                    progress = p.coerceIn(0f, 1f)
                                    message = if (p >= 0f && total > 0) {
                                        "${(p * 100).toInt()}% ${formatBytes(downloaded)}/${formatBytes(total)}"
                                    } else {
                                        "${(p * 100).toInt()}%"
                                    }
                                }
                            }
                        },
                        isCancelled = isCancelled,
                    )
                    if (isCancelled()) throw CancellationException("Cancelled")
                    VoiceModelManager.installArchive(file, url.substringAfterLast('/'))
                    SherpaSpeechClient.initializeAfterInstall()
                }
                file.delete()
                dest = null
                onDone()
            } catch (_: CancellationException) {
                phase = Phase.ASK
            } catch (e: Exception) {
                if (cancelFlag.get()) {
                    phase = Phase.ASK
                } else {
                    Timber.e(e, "Voice model download failed")
                    error = e.message ?: context.getString(R.string.voice_model_download_failed, "")
                    phase = Phase.ASK
                }
            } finally {
                dest?.delete()
                cancelling = false
                workJob = null
            }
        }
    }

    when (phase) {
        Phase.ASK -> {
            OverlayDialog(
                show = true,
                title = stringResource(R.string.voice_model_missing_title),
                summary = error ?: (
                    stringResource(R.string.voice_model_missing_message) + "\n\n" +
                        VoiceModelManager.getDownloadFileName()
                    ),
                onDismissRequest = null,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TextButton(
                            text = stringResource(R.string.voice_model_download),
                            onClick = { startDownload() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = stringResource(R.string.voice_model_select_file),
                            onClick = { fileLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = onCancel,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        Phase.WORKING -> {
            ProgressDialog(
                title = stringResource(R.string.voice_model_downloading),
                message = message,
                progress = if (indeterminate) null else progress,
                onCancel = { cancelWork() },
                cancelling = cancelling,
            )
        }
    }
}

private enum class Phase {
    ASK,
    WORKING,
}

private fun copyCancellable(
    input: InputStream,
    output: OutputStream,
    isCancelled: () -> Boolean,
) {
    val buffer = ByteArray(64 * 1024)
    while (true) {
        if (isCancelled()) throw CancellationException("Cancelled")
        val read = input.read(buffer)
        if (read < 0) break
        output.write(buffer, 0, read)
    }
    output.flush()
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fM", bytes / (1024.0 * 1024.0))
}
