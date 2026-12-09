/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.link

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
import com.osfans.trime.R
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import com.osfans.trime.ui.settings.ProgressDialog
import com.osfans.trime.util.FileDownloader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import java.io.File
import java.io.FileOutputStream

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

    fun importUri(uri: Uri) {
        phase = Phase.WORKING
        scope.launch {
            val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            } ?: "voice_model_selected"
            try {
                val tempFile = File(context.cacheDir, "voice_selected_$displayName")
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                    } ?: error("Cannot open file")
                    if (!VoiceModelManager.verifySha256AnyVariant(tempFile)) {
                        tempFile.delete()
                        throw SecurityException(context.getString(R.string.voice_model_verification_failed))
                    }
                    if (!VoiceModelManager.hasEnoughSpace(tempFile.length() * 2)) {
                        tempFile.delete()
                        throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                    }
                    VoiceModelManager.installArchive(tempFile, displayName)
                    tempFile.delete()
                    SherpaSpeechClient.initializeAfterInstall()
                }
                onDone()
            } catch (e: Exception) {
                Timber.e(e, "Voice model import failed")
                error = e.message ?: context.getString(R.string.voice_model_download_failed, "")
                phase = Phase.ASK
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
        scope.launch {
            try {
                val url = VoiceModelManager.getDownloadUrl()
                val dest = File(context.cacheDir, "voice_model_download${VoiceModelManager.archiveExtensionFromUrl(url)}")
                if (!VoiceModelManager.hasEnoughSpace(VoiceModelManager.getRequiredFreeSpaceBytes())) {
                    throw RuntimeException(context.getString(R.string.voice_model_not_enough_space))
                }
                withContext(Dispatchers.IO) {
                    FileDownloader.download(
                        url = url,
                        destFile = dest,
                        expectedSha256 = VoiceModelManager.getExpectedSha256(),
                        onProgress = { p, downloaded, total ->
                            scope.launch(Dispatchers.Main) {
                                indeterminate = p < 0
                                progress = p.coerceIn(0f, 1f)
                                message = if (p >= 0f && total > 0) {
                                    "${(p * 100).toInt()}% ${formatBytes(downloaded)}/${formatBytes(total)}"
                                } else {
                                    "${(p * 100).toInt()}%"
                                }
                            }
                        },
                    )
                    VoiceModelManager.installArchive(dest, url.substringAfterLast('/'))
                    dest.delete()
                    SherpaSpeechClient.initializeAfterInstall()
                }
                onDone()
            } catch (_: CancellationException) {
                phase = Phase.ASK
            } catch (e: Exception) {
                Timber.e(e, "Voice model download failed")
                error = e.message ?: context.getString(R.string.voice_model_download_failed, "")
                phase = Phase.ASK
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
                onCancel = { onCancel() },
            )
        }
    }
}

private enum class Phase {
    ASK,
    WORKING,
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024}KB"
    else -> String.format("%.1fM", bytes / (1024.0 * 1024.0))
}
