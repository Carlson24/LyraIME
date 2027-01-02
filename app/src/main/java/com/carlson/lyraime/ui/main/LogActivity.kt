/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.main

import android.content.ClipData
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.carlson.lyraime.R
import com.carlson.lyraime.TrimeApplication
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.compose.theme.TrimeUiFontFamily
import com.carlson.lyraime.ui.settings.ConfirmDialog
import com.carlson.lyraime.util.DeviceInfo
import com.carlson.lyraime.util.LogLevel
import com.carlson.lyraime.util.LogLevelFilter
import com.carlson.lyraime.util.LogLineInfo
import com.carlson.lyraime.util.LogSourceFilter
import com.carlson.lyraime.util.Logcat
import com.carlson.lyraime.util.defaultSharedPreferences
import com.carlson.lyraime.util.iso8601UTCDateTime
import com.carlson.lyraime.util.parseLogLineInfo
import com.carlson.lyraime.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.systemservices.clipboardManager
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.CallOutMenu
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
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

/** A rendered log line together with its parsed filter metadata. */
private data class LogEntry(
    val text: AnnotatedString,
    val info: LogLineInfo?,
)

private val LogLevelFilter.titleRes: Int
    get() = when (this) {
        LogLevelFilter.All -> R.string.log_level_all
        LogLevelFilter.Verbose -> R.string.log_level_verbose
        LogLevelFilter.Debug -> R.string.log_level_debug
        LogLevelFilter.Info -> R.string.log_level_info
        LogLevelFilter.Warn -> R.string.log_level_warn
        LogLevelFilter.Error -> R.string.log_level_error
        LogLevelFilter.Fatal -> R.string.log_level_fatal
    }

private val LogSourceFilter.titleRes: Int
    get() = when (this) {
        LogSourceFilter.All -> R.string.log_source_all
        LogSourceFilter.Rime -> R.string.log_source_rime
        LogSourceFilter.App -> R.string.log_source_app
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
    val lines = remember { mutableStateListOf<LogEntry>() }
    val listState = rememberLazyListState()
    var showClear by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var levelFilter by remember { mutableStateOf(LogLevelFilter.Warn) }
    var sourceFilter by remember { mutableStateOf(LogSourceFilter.All) }
    var wrapLines by remember {
        mutableStateOf(context.defaultSharedPreferences().getBoolean(PREF_WRAP_LINES, true))
    }
    val visibleLines by remember {
        derivedStateOf {
            lines.filter { entry ->
                val info = entry.info
                info == null || info.matches(levelFilter, sourceFilter)
            }
        }
    }
    val horizontalScrollState = rememberScrollState()
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val logTextStyle = remember { TextStyle(fontSize = 13.sp, fontFamily = TrimeUiFontFamily) }
    val contentWidth = remember(visibleLines, wrapLines) {
        if (wrapLines) {
            0.dp
        } else {
            val longest = visibleLines.maxByOrNull { it.text.length }?.text
            if (longest == null || longest.isEmpty()) {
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
            LogLevel.Verbose to colorScheme.onSurfaceVariantSummary,
            LogLevel.Debug to colorScheme.onSurfaceVariantSummary,
            LogLevel.Info to colorScheme.primary,
            LogLevel.Warn to Color(0xFFFFB74D),
            LogLevel.Error to Color(0xFFE57373),
            LogLevel.Fatal to Color(0xFFEF5350),
        )
    }

    fun styleLogLine(text: String, level: LogLevel?): AnnotatedString {
        val color = level?.let { colors[it] } ?: colorScheme.onSurface
        return buildAnnotatedString {
            pushStyle(SpanStyle(color = color))
            append(text)
            pop()
        }
    }

    LaunchedEffect(Unit) {
        if (fromCrash) {
            lines.add(LogEntry(buildAnnotatedString { append("--------- Crash stacktrace") }, null))
            lines.add(LogEntry(buildAnnotatedString { append(crashTrace ?: "<empty>") }, null))
            logcat.initLogFlow()
        } else if (fromDeploy) {
            lines.add(LogEntry(buildAnnotatedString { append(deployTrace ?: "<empty>") }, null))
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
            var lastInfo: LogLineInfo? = null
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
                    lastInfo = null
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
                                lines[lines.lastIndex] = lines[lines.lastIndex].copy(text = collapsed)
                            } else {
                                lines.add(LogEntry(collapsed, lastInfo))
                            }
                        }
                        continue
                    }
                    val info = parseLogLineInfo(text) ?: lastInfo
                    lastInfo = info
                    val styled = styleLogLine(text, info?.level)
                    lines.add(LogEntry(styled, info))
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
                            lines.forEach { entry ->
                                it.write(entry.text.text)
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!fromDeploy) {
                LogFilterBar(
                    levelFilter = levelFilter,
                    onLevelFilterChange = { levelFilter = it },
                    sourceFilter = sourceFilter,
                    onSourceFilterChange = { sourceFilter = it },
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (wrapLines) {
                            Modifier
                        } else {
                            Modifier.horizontalScroll(horizontalScrollState)
                        },
                    ),
            ) {
                if (visibleLines.isEmpty()) {
                    Text(
                        text = stringResource(R.string.log_filter_empty),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    LazyColumn(
                        modifier = if (wrapLines) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.width(contentWidth.coerceAtLeast(1.dp)).fillMaxHeight()
                        },
                        state = listState,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        itemsIndexed(visibleLines) { _, entry ->
                            Text(
                                text = entry.text,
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
                        val data = ClipData.newPlainText("log", lines.joinToString("\n") { it.text.text })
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
                            if (visibleLines.isNotEmpty()) listState.animateScrollToItem(visibleLines.lastIndex)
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
private fun LogFilterBar(
    levelFilter: LogLevelFilter,
    onLevelFilterChange: (LogLevelFilter) -> Unit,
    sourceFilter: LogSourceFilter,
    onSourceFilterChange: (LogSourceFilter) -> Unit,
) {
    var showLevelMenu by remember { mutableStateOf(false) }
    var showSourceMenu by remember { mutableStateOf(false) }
    val levelLabels = LogLevelFilter.entries.map { stringResource(it.titleRes) }
    val sourceLabels = LogSourceFilter.entries.map { stringResource(it.titleRes) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Filter),
            contentDescription = stringResource(R.string.log_filter),
            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.size(20.dp),
        )
        LogFilterDropdown(
            text = stringResource(R.string.log_filter_level_format, levelLabels[levelFilter.ordinal]),
            items = levelLabels,
            selectedIndex = levelFilter.ordinal,
            showMenu = showLevelMenu,
            onShowMenuChange = { show ->
                showLevelMenu = show
                if (show) showSourceMenu = false
            },
            onSelectedIndexChange = { onLevelFilterChange(LogLevelFilter.entries[it]) },
            alignment = PopupPositionProvider.Align.Start,
            modifier = Modifier.weight(1f),
        )
        LogFilterDropdown(
            text = stringResource(R.string.log_filter_source_format, sourceLabels[sourceFilter.ordinal]),
            items = sourceLabels,
            selectedIndex = sourceFilter.ordinal,
            showMenu = showSourceMenu,
            onShowMenuChange = { show ->
                showSourceMenu = show
                if (show) showLevelMenu = false
            },
            onSelectedIndexChange = { onSourceFilterChange(LogSourceFilter.entries[it]) },
            alignment = PopupPositionProvider.Align.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun LogFilterDropdown(
    text: String,
    items: List<String>,
    selectedIndex: Int,
    showMenu: Boolean,
    onShowMenuChange: (Boolean) -> Unit,
    onSelectedIndexChange: (Int) -> Unit,
    alignment: PopupPositionProvider.Align,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Surface(
            onClick = { onShowMenuChange(!showMenu) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MiuixTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = text,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.CallOutMenu),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .padding(start = 4.dp)
                        .size(16.dp),
                )
            }
        }
        OverlayListPopup(
            show = showMenu,
            alignment = alignment,
            onDismissRequest = { onShowMenuChange(false) },
        ) {
            ListPopupColumn {
                items.forEachIndexed { index, label ->
                    DropdownImpl(
                        text = label,
                        optionSize = items.size,
                        isSelected = index == selectedIndex,
                        index = index,
                        onSelectedIndexChange = {
                            onSelectedIndexChange(it)
                            onShowMenuChange(false)
                        },
                    )
                }
            }
        }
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
