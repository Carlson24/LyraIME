/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.main

import android.content.ClipData
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osfans.trime.R
import com.osfans.trime.TrimeApplication
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import com.osfans.trime.util.DeviceInfo
import com.osfans.trime.util.Logcat
import com.osfans.trime.util.iso8601UTCDateTime
import com.osfans.trime.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.systemservices.clipboardManager
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The activity to show the app log.
 */
class LogActivity : AppCompatActivity() {
    companion object {
        const val FROM_CRASH = "from_crash"
        const val FROM_DEPLOY = "from_deploy"
        const val CRASH_STACK_TRACE = "crash_stack_trace"
        const val DEPLOY_FAILURE_TRACE = "deploy_failure_trace"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrimeComposeTheme {
                LogScreen(
                    fromCrash = intent.hasExtra(FROM_CRASH),
                    fromDeploy = intent.hasExtra(FROM_DEPLOY),
                    crashTrace = intent.getStringExtra(CRASH_STACK_TRACE),
                    deployTrace = intent.getStringExtra(DEPLOY_FAILURE_TRACE),
                    onFinish = { finish() },
                )
            }
        }
    }
}

@Composable
private fun LogScreen(
    fromCrash: Boolean,
    fromDeploy: Boolean,
    crashTrace: String?,
    deployTrace: String?,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lines = remember { mutableStateListOf<AnnotatedString>() }
    val listState = rememberLazyListState()
    var initialized by remember { mutableStateOf(false) }
    val logcat = remember { if (fromCrash) Logcat(TrimeApplication.getLastPid()) else Logcat() }
    val colorScheme = MiuixTheme.colorScheme
    val colors = remember(colorScheme) {
        mapOf(
            'V' to colorScheme.onSurfaceVariantSummary,
            'D' to colorScheme.onSurfaceVariantSummary,
            'I' to colorScheme.primary,
            'W' to Color(0xFFFFB74D),
            'E' to Color(0xFFE57373),
            'F' to Color(0xFFEF5350),
        )
    }

    fun appendColored(text: String) {
        val color = text.getOrNull(19)?.let { colors[it] } ?: colorScheme.onSurface
        lines.add(
            buildAnnotatedString {
                pushStyle(SpanStyle(color = color))
                append(text)
                pop()
            },
        )
    }

    LaunchedEffect(Unit) {
        if (fromCrash) {
            lines.add(buildAnnotatedString { append("--------- Crash stacktrace") })
            lines.add(buildAnnotatedString { append(crashTrace ?: "<empty>") })
            logcat.initLogFlow()
            logcat.logFlow.onEach(::appendColored).launchIn(this)
        } else if (fromDeploy) {
            lines.add(buildAnnotatedString { append(deployTrace ?: "<empty>") })
        } else {
            logcat.initLogFlow()
            logcat.logFlow.onEach(::appendColored).launchIn(this)
        }
        initialized = true
    }

    LaunchedEffect(lines.size) {
        if (initialized && lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.bufferedWriter().use {
                            it.write(DeviceInfo.get(context))
                            lines.forEach { line ->
                                it.write(line.text)
                                it.write("\n")
                            }
                        }
                    } ?: error("Cannot open output")
                }.isSuccess
            }
            context.toast(if (ok) R.string.stats_export_success else R.string.stats_export_failure)
        }
    }

    SettingsPage(
        title = stringResource(
            when {
                fromCrash -> R.string.crash_logs
                fromDeploy -> R.string.deploy_failure
                else -> R.string.real_time_logs
            },
        ),
        onBack = {
            if (fromCrash || fromDeploy) onFinish() else onFinish()
        },
        actions = {
            if (!fromCrash) {
                TextButton(
                    text = stringResource(R.string.clear),
                    onClick = {
                        lines.clear()
                        logcat.clearLog()
                    },
                )
            }
            TextButton(
                text = stringResource(R.string.export),
                onClick = { exportLauncher.launch("${context.packageName}-${iso8601UTCDateTime()}.txt") },
            )
            if (!fromCrash && !fromDeploy) {
                TextButton(
                    text = stringResource(android.R.string.copy),
                    onClick = {
                        val data = ClipData.newPlainText("log", lines.joinToString("\n") { it.text })
                        clipboardManager.setPrimaryClip(data)
                        if (clipboardManager.hasPrimaryClip()) context.toast(R.string.copy_done)
                    },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                itemsIndexed(lines) { _, line ->
                    Text(
                        text = line,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    text = stringResource(R.string.scroll_to_bottom),
                    onClick = {
                        scope.launch {
                            if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
                        }
                    },
                )
            }
        }
    }
}
