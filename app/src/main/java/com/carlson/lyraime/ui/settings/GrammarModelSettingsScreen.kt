/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.carlson.lyraime.data.grammar.GrammarModel
import com.carlson.lyraime.data.grammar.GrammarModelManager
import com.carlson.lyraime.data.grammar.GrammarModelState
import com.carlson.lyraime.data.grammar.GrammarRelease
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun GrammarModelSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = AppPrefs.defaultInstance().grammar
    val selectedModelName by prefs.selectedModel.rememberPreferenceValue()

    var states by remember { mutableStateOf<Map<GrammarModel, GrammarModelState>?>(null) }
    var checking by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<GrammarModel?>(null) }
    var downloading by remember { mutableStateOf<GrammarModel?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var downloadCancelling by remember { mutableStateOf(false) }
    val downloadCancelFlag = remember { AtomicBoolean(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var indeterminate by remember { mutableStateOf(true) }
    var progressText by remember { mutableStateOf("") }

    suspend fun check(showFailureToast: Boolean) {
        if (checking) return
        checking = true
        try {
            val result = withContext(Dispatchers.IO) { GrammarModelManager.checkAll() }
            states = result
            if (showFailureToast && result.values.none { it.remote != null }) {
                Toast.makeText(context, R.string.grammar_model_remote_unavailable, Toast.LENGTH_SHORT).show()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Grammar model update check failed")
            if (showFailureToast) {
                Toast.makeText(context, R.string.grammar_model_remote_unavailable, Toast.LENGTH_SHORT).show()
            }
        } finally {
            checking = false
        }
    }

    fun startDownload(model: GrammarModel) {
        val modelTitle = context.getString(model.titleRes)
        if (downloadJob?.isActive == true) return
        downloadCancelFlag.set(false)
        downloadCancelling = false
        downloading = model
        progress = 0f
        indeterminate = true
        progressText = modelTitle
        downloadJob = scope.launch {
            try {
                val remote = GrammarModelManager.fetchRemote(model)
                    ?: throw IllegalStateException(context.getString(R.string.grammar_model_remote_unavailable))
                if (downloadCancelFlag.get()) throw CancellationException("Cancelled")
                val required = GrammarModelManager.requiredFreeSpace(model, remote)
                if (!GrammarModelManager.hasEnoughSpace(required)) {
                    throw IllegalStateException(
                        context.getString(R.string.grammar_model_not_enough_space, formatBytes(required)),
                    )
                }
                indeterminate = false
                progress = 0f
                withContext(Dispatchers.IO) {
                    GrammarModelManager.download(
                        model = model,
                        remote = remote,
                        onProgress = { p, downloaded, total ->
                            scope.launch(Dispatchers.Main) {
                                if (!downloadCancelFlag.get()) {
                                    if (p < 0f) {
                                        indeterminate = true
                                    } else {
                                        indeterminate = false
                                        progress = p.coerceIn(0f, 1f)
                                    }
                                    progressText = "$modelTitle — ${formatDownloadStatus(p, downloaded, total)}"
                                }
                            }
                        },
                        isCancelled = { downloadCancelFlag.get() },
                    )
                }
                if (downloadCancelFlag.get()) throw CancellationException("Cancelled")
                Toast.makeText(context, R.string.grammar_model_downloaded, Toast.LENGTH_SHORT).show()
            } catch (_: CancellationException) {
                Toast.makeText(context, R.string.operation_cancelled, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                if (downloadCancelFlag.get()) {
                    Toast.makeText(context, R.string.operation_cancelled, Toast.LENGTH_SHORT).show()
                } else {
                    Timber.e(e, "Grammar model download failed")
                    Toast.makeText(
                        context,
                        e.message ?: context.getString(R.string.grammar_model_download_failed, ""),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } finally {
                downloading = null
                downloadJob = null
                downloadCancelling = false
                scope.launch { check(false) }
            }
        }
    }

    LaunchedEffect(Unit) {
        check(false)
    }

    SettingsPage(title = stringResource(R.string.grammar_model_title), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "grammar-check") {
                ArrowPreference(
                    title = stringResource(R.string.grammar_model_check_update),
                    summary = if (checking) {
                        stringResource(R.string.grammar_model_checking)
                    } else {
                        stringResource(R.string.grammar_model_check_update_summary)
                    },
                    startAction = {
                        DialogRowIcon(MiuixIcons.Symbol.Refresh)
                    },
                    onClick = { scope.launch { check(true) } },
                    enabled = !checking && downloading == null,
                )
            }

            GrammarModel.entries.groupBy { it.release }.forEach { (release, models) ->
                settingsSection(
                    title = context.getString(
                        when (release) {
                            GrammarRelease.WANXIANG -> R.string.grammar_model_group_wanxiang
                            GrammarRelease.OCTAGRAM -> R.string.grammar_model_group_octagram
                        },
                    ),
                    key = "grammar-${release.name.lowercase()}",
                ) {
                    models.forEach { model ->
                        val state = states?.get(model)
                        val installed = state?.installed == true
                        RadioButtonPreference(
                            title = stringResource(model.titleRes),
                            summary = grammarStatusText(context, state, checking),
                            selected = selectedModelName == model.name,
                            startAction = {
                                DialogRowIcon(MiuixIcons.Symbol.Book)
                            },
                            onClick = { prefs.selectedModel.setValue(model.name) },
                            endActions = {
                                Row(modifier = Modifier.padding(end = 4.dp)) {
                                    if (state != null && (!installed || state.updateAvailable)) {
                                        IconButton(
                                            onClick = { startDownload(model) },
                                            enabled = downloading == null && !checking,
                                        ) {
                                            Icon(
                                                painter = rememberSymbolPainter(
                                                    if (state.updateAvailable) {
                                                        MiuixIcons.Symbol.Update
                                                    } else {
                                                        MiuixIcons.Symbol.Download
                                                    },
                                                ),
                                                contentDescription = stringResource(
                                                    if (state.updateAvailable) {
                                                        R.string.grammar_model_update_action
                                                    } else {
                                                        R.string.grammar_model_download_action
                                                    },
                                                ),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                    if (installed) {
                                        IconButton(
                                            onClick = { deleteTarget = model },
                                            enabled = downloading == null,
                                        ) {
                                            Icon(
                                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                                contentDescription = stringResource(R.string.delete),
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { model ->
        ConfirmDialog(
            title = stringResource(R.string.grammar_model_delete_title),
            message = stringResource(
                R.string.grammar_model_delete_message,
                stringResource(model.titleRes),
            ),
            onConfirm = {
                if (GrammarModelManager.delete(model)) {
                    Toast.makeText(context, R.string.grammar_model_deleted, Toast.LENGTH_SHORT).show()
                    scope.launch { check(false) }
                } else {
                    Toast.makeText(context, R.string.grammar_model_delete_failed, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { deleteTarget = null },
        )
    }

    if (downloading != null) {
        ProgressDialog(
            title = stringResource(R.string.grammar_model_downloading),
            message = progressText,
            progress = if (indeterminate) null else progress,
            onCancel = {
                downloadCancelFlag.set(true)
                downloadCancelling = true
                downloadJob?.cancel()
            },
            cancelling = downloadCancelling,
        )
    }
}

private fun grammarStatusText(
    context: Context,
    state: GrammarModelState?,
    checking: Boolean,
): String {
    if (state == null) {
        return context.getString(
            if (checking) R.string.grammar_model_checking else R.string.grammar_model_status_not_downloaded,
        )
    }
    val localSize = formatBytes(state.localSize)
    val remoteSize = state.remote?.size?.takeIf { it > 0 }?.let(::formatBytes)
    return when {
        !state.installed -> remoteSize?.let {
            context.getString(R.string.grammar_model_status_not_downloaded_size, it)
        } ?: context.getString(R.string.grammar_model_status_not_downloaded)

        state.remote == null -> context.getString(R.string.grammar_model_status_downloaded, localSize)

        !state.hashChecked -> context.getString(R.string.grammar_model_status_unverifiable, localSize)

        state.updateAvailable -> context.getString(
            R.string.grammar_model_status_update_available,
            remoteSize ?: localSize,
        )

        else -> context.getString(R.string.grammar_model_status_up_to_date, localSize)
    }
}

private fun formatDownloadStatus(
    progress: Float,
    downloaded: Long,
    total: Long,
): String = when {
    progress >= 0f && total > 0 ->
        "${(progress * 100).toInt()}% — ${formatBytes(downloaded)}/${formatBytes(total)}"

    progress >= 0f -> "${(progress * 100).toInt()}%"

    else -> formatBytes(downloaded)
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"

    bytes < 1024 * 1024 -> "${bytes / 1024} KB"

    bytes < 1024L * 1024 * 1024 ->
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))

    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
