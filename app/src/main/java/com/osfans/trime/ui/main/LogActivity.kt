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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osfans.trime.R
import com.osfans.trime.TrimeApplication
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import com.osfans.trime.ui.compose.theme.TrimeUiFontFamily
import com.osfans.trime.ui.settings.ConfirmDialog
import com.osfans.trime.util.DeviceInfo
import com.osfans.trime.util.Logcat
import com.osfans.trime.util.defaultSharedPreferences
import com.osfans.trime.util.iso8601UTCDateTime
import com.osfans.trime.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.systemservices.clipboardManager
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PREF_WRAP_LINES = "log_wrap_lines"

/** Maximum number of lines kept in the log viewer. Oldest lines are dropped. */
private const val MAX_LOG_LINES = 5000

/** Time window used to accumulate log lines before applying them to the list. */
private const val LOG_FLUSH_INTERVAL_MS = 150L

/** Length of the `MM-DD HH:MM:SS.mmm ` prefix printed by `logcat -v time`. */
private const val LOGCAT_TIME_PREFIX_LENGTH = 19

/**
 * Signature of a log line with the timestamp stripped, so that repeated
 * messages can be detected regardless of when they were printed.
 */
private fun logLineSignature(text: String): String? = if (text.length > LOGCAT_TIME_PREFIX_LENGTH) {
    text.substring(LOGCAT_TIME_PREFIX_LENGTH)
} else {
    null
}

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
    var showClear by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var wrapLines by remember {
        mutableStateOf(context.defaultSharedPreferences().getBoolean(PREF_WRAP_LINES, true))
    }
    val horizontalScrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val logTextStyle = remember { TextStyle(fontSize = 13.sp, fontFamily = TrimeUiFontFamily) }
    val contentWidth = remember(lines.size, wrapLines) {
        if (wrapLines) {
            0.dp
        } else {
            val longest = lines.maxByOrNull { it.length } ?: AnnotatedString("")
            if (longest.isEmpty()) {
                0.dp
            } else {
                val widthPx = textMeasurer.measure(
                    text = AnnotatedString(longest.text),
                    style = logTextStyle,
                    softWrap = false,
                    maxLines = 1,
                ).size.width
                with(density) { (widthPx * 1.15f).toDp() }
            }
        }
    }
    val logcat = remember { if (fromCrash) Logcat(TrimeApplication.getLastPid()) else Logcat() }
    val logQueue = remember { Channel<String>(Channel.UNLIMITED) }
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

    fun styleLogLine(text: String): AnnotatedString {
        val color = text.getOrNull(LOGCAT_TIME_PREFIX_LENGTH)?.let { colors[it] } ?: colorScheme.onSurface
        return buildAnnotatedString {
            pushStyle(SpanStyle(color = color))
            append(text)
            pop()
        }
    }

    LaunchedEffect(Unit) {
        if (fromCrash) {
            lines.add(buildAnnotatedString { append("--------- Crash stacktrace") })
            lines.add(buildAnnotatedString { append(crashTrace ?: "<empty>") })
            logcat.initLogFlow()
        } else if (fromDeploy) {
            lines.add(buildAnnotatedString { append(deployTrace ?: "<empty>") })
            return@LaunchedEffect
        } else {
            logcat.initLogFlow()
        }

        launch {
            logcat.logFlow.collect { logQueue.trySend(it) }
        }
        launch {
            var lastSignature: String? = null
            var lastStyled: AnnotatedString? = null
            var repeats = 1
            while (isActive) {
                val first = logQueue.receive()
                // Collect a short burst so that a flooding source costs one
                // state update per window instead of one per line.
                delay(LOG_FLUSH_INTERVAL_MS)
                val batch = ArrayList<String>(64)
                batch.add(first)
                while (true) {
                    batch.add(logQueue.tryReceive().getOrNull() ?: break)
                }
                if (lines.isEmpty()) {
                    // The list was cleared while these lines were queued.
                    lastSignature = null
                    lastStyled = null
                    repeats = 1
                }
                for (text in batch) {
                    val signature = logLineSignature(text)
                    if (signature != null && signature == lastSignature) {
                        repeats++
                        val base = lastStyled
                        if (base != null) {
                            val collapsed = buildAnnotatedString {
                                append(base)
                                append(" (×$repeats)")
                            }
                            if (lines.isNotEmpty()) {
                                lines[lines.lastIndex] = collapsed
                            } else {
                                lines.add(collapsed)
                            }
                        }
                        continue
                    }
                    val styled = styleLogLine(text)
                    lines.add(styled)
                    lastSignature = signature
                    lastStyled = styled
                    repeats = 1
                }
                if (lines.size > MAX_LOG_LINES) {
                    val kept = lines.takeLast(MAX_LOG_LINES)
                    lines.clear()
                    lines.addAll(kept)
                }
            }
        }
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
            context.toast(if (ok) R.string.log_export_success else R.string.log_export_failure)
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
            IconButton(onClick = { showMore = true }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                    contentDescription = stringResource(R.string.log_more_actions),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .then(
                    if (wrapLines) {
                        Modifier
                    } else {
                        Modifier.horizontalScroll(horizontalScrollState)
                    },
                ),
        ) {
            LazyColumn(
                modifier = if (wrapLines) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.width(contentWidth.coerceAtLeast(1.dp)).fillMaxHeight()
                },
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                itemsIndexed(lines) { _, line ->
                    Text(
                        text = line,
                        style = logTextStyle,
                        color = MiuixTheme.colorScheme.onSurface,
                        softWrap = wrapLines,
                        maxLines = if (wrapLines) Int.MAX_VALUE else 1,
                        overflow = if (wrapLines) TextOverflow.Clip else TextOverflow.Visible,
                        modifier = Modifier
                            .then(if (wrapLines) Modifier.fillMaxWidth() else Modifier)
                            .padding(vertical = 1.dp),
                    )
                }
            }
        }
    }

    if (showMore) {
        OverlayDialog(
            show = true,
            title = null,
            onDismissRequest = { showMore = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SwitchPreference(
                    checked = wrapLines,
                    onCheckedChange = { enabled ->
                        wrapLines = enabled
                        context.defaultSharedPreferences().edit()
                            .putBoolean(PREF_WRAP_LINES, enabled)
                            .apply()
                    },
                    title = stringResource(R.string.log_wrap_lines),
                    startAction = {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Tune),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(end = 16.dp).size(24.dp),
                        )
                    },
                )
                LogActionRow(
                    title = stringResource(R.string.export),
                    icon = MiuixIcons.Symbol.Download,
                ) {
                    showMore = false
                    exportLauncher.launch("${context.packageName}-${iso8601UTCDateTime()}.txt")
                }
                if (!fromCrash && !fromDeploy) {
                    LogActionRow(
                        title = stringResource(android.R.string.copy),
                        icon = MiuixIcons.Symbol.Copy,
                    ) {
                        showMore = false
                        val data = ClipData.newPlainText("log", lines.joinToString("\n") { it.text })
                        clipboardManager.setPrimaryClip(data)
                        if (clipboardManager.hasPrimaryClip()) context.toast(R.string.copy_done)
                    }
                }
                if (!fromCrash && !fromDeploy) {
                    LogActionRow(
                        title = stringResource(R.string.scroll_to_bottom),
                        icon = MiuixIcons.Symbol.ArrowDown,
                    ) {
                        showMore = false
                        scope.launch {
                            if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
                        }
                    }
                    LogActionRow(
                        title = stringResource(R.string.real_time_logs_clear),
                        icon = MiuixIcons.Symbol.Delete,
                        destructive = true,
                    ) {
                        showMore = false
                        showClear = true
                    }
                }
            }
        }
    }

    if (showClear) {
        ConfirmDialog(
            title = stringResource(R.string.real_time_logs_clear),
            message = stringResource(R.string.real_time_logs_confirm),
            onConfirm = {
                lines.clear()
                logcat.clearLog()
                showClear = false
            },
            onDismiss = { showClear = false },
        )
    }
}

@Composable
private fun LogActionRow(
    title: String,
    icon: VariableSymbol,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val errorColor = MiuixTheme.colorScheme.error
    ArrowPreference(
        title = title,
        titleColor = if (destructive) {
            BasicComponentDefaults.titleColor(color = errorColor)
        } else {
            BasicComponentDefaults.titleColor()
        },
        startAction = {
            Icon(
                painter = rememberSymbolPainter(icon),
                contentDescription = null,
                tint = if (destructive) errorColor else MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 16.dp).size(24.dp),
            )
        },
        onClick = onClick,
    )
}
