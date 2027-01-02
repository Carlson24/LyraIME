/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.stats.InputStatsRank
import com.carlson.lyraime.data.stats.InputStatsRepository
import com.carlson.lyraime.data.stats.InputStatsSnapshot
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.util.getUriForFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val distributionColors =
    listOf(
        Color(0xFF4F7CFF),
        Color(0xFF31B7A0),
        Color(0xFFF4A340),
        Color(0xFFE8647A),
        Color(0xFF9B6BDF),
        Color(0xFF6C8E3D),
    )

private data class MetricItem(
    val value: String,
    val label: String,
    val unit: String? = null,
    val detail: String? = null,
)

private enum class HeatIcon {
    SHIFT,
    BACKSPACE,
    VOICE,
    SPACE,
    ENTER,
}

private data class HeatKey(
    val id: String,
    val label: String = "",
    val weight: Float = 1f,
    val accessibleLabel: String? = null,
    val icon: HeatIcon? = null,
)

@Composable
fun InputStatsSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    var pendingExport by remember { mutableStateOf<File?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSharingImage by remember { mutableStateOf(false) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    val captureLayer = rememberGraphicsLayer()

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            val now = LocalDate.now()
            if (now != today) {
                today = now
                InputStatsRepository.flushAsync()
            }
        }
    }

    val snapshot by produceState(InputStatsSnapshot(), today) {
        InputStatsRepository.flushAsync()
        InputStatsRepository.refreshExternalStats()
        InputStatsRepository.observeSnapshot().collect { value = it }
    }

    fun formatNumber(value: Long) = numberFormat.format(value)

    fun formatDecimal(
        value: Double?,
        digits: Int = 1,
    ): String = value?.let {
        String.format(Locale.getDefault(), "%.${digits}f", it)
    } ?: "--"

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val file = pendingExport
        pendingExport = null
        if (uri == null || file == null || !file.isFile) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        file.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            file.delete()
            Toast.makeText(
                context,
                if (success) R.string.stats_export_success else R.string.stats_export_failure,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun startExport() {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                File(context.cacheDir, "input_stats_export.json").apply { delete() }
            }
            val result = withContext(Dispatchers.IO) { InputStatsRepository.exportToFile(file) }
            if (result.isFailure) {
                file.delete()
                Toast.makeText(context, R.string.stats_export_failure, Toast.LENGTH_SHORT).show()
                return@launch
            }
            pendingExport = file
            val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            exportLauncher.launch("input_stats_$timestamp.json")
        }
    }

    fun startShareImage() {
        if (isSharingImage) return
        isSharingImage = true
        scope.launch {
            val result = runCatching {
                withFrameNanos { }
                val bitmap = captureLayer.toImageBitmap().asAndroidBitmap()
                val file = withContext(Dispatchers.IO) { saveStatsImageToCache(context, bitmap) }
                val uri = context.getUriForFile(file)
                val sendIntent =
                    Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        clipData = ClipData.newUri(context.contentResolver, "input_career", uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                val chooser =
                    Intent.createChooser(sendIntent, context.getString(R.string.stats_share_image_title)).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                context.startActivity(chooser)
            }
            isSharingImage = false
            if (result.isFailure) {
                Timber.w(result.exceptionOrNull(), "Failed to share input statistics image")
                Toast.makeText(context, R.string.stats_share_image_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.cacheDir, "input_stats_import.json").also { target ->
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Cannot open input stream")
                    }
                }.getOrNull()
            }
            if (file == null || !file.isFile || file.length() == 0L) {
                file?.delete()
                Toast.makeText(context, R.string.stats_import_invalid, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val result = withContext(Dispatchers.IO) { InputStatsRepository.importFromFile(file) }
            file.delete()
            Toast.makeText(
                context,
                if (result.isSuccess) R.string.stats_import_success else R.string.stats_import_failure,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val schemaName =
        snapshot.activeSchemaName.ifBlank {
            snapshot.schemas.maxByOrNull { it.lastUsedAt }?.schemaName.orEmpty()
        }.ifBlank { stringResource(R.string.stats_unknown_schema) }
    val rank = stringResource(InputStatsRank.labelResFor(snapshot.keyboard.chars))

    val todayVoiceDuration = formatVoiceDuration(snapshot.voiceDurationMsToday)
    val totalVoiceDuration = formatVoiceDuration(snapshot.voiceDurationMs)
    val todayTitle = stringResource(R.string.stats_today_title)
    val speedTitle = stringResource(R.string.stats_speed)
    val totalsTitle = stringResource(R.string.stats_totals_title)
    val distributionTitle = stringResource(R.string.stats_distribution_title)
    val heatmapTitle = stringResource(R.string.stats_heatmap_title)
    val moreDescription = stringResource(R.string.stats_more)
    val shareDescription = stringResource(R.string.stats_share_image)

    SettingsPage(
        title = stringResource(R.string.stats_career_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = { startShareImage() },
                enabled = !isSharingImage,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Share),
                    contentDescription = shareDescription,
                )
            }
            Box {
                IconButton(onClick = { showMoreMenu = true }) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                        contentDescription = moreDescription,
                    )
                }
                OverlayListPopup(
                    show = showMoreMenu,
                    alignment = PopupPositionProvider.Align.End,
                    enableWindowDim = false,
                    onDismissRequest = { showMoreMenu = false },
                ) {
                    ListPopupColumn {
                        StatsPopupMenuItem(
                            text = stringResource(R.string.stats_export),
                            onClick = {
                                showMoreMenu = false
                                startExport()
                            },
                        )
                        StatsPopupMenuItem(
                            text = stringResource(R.string.stats_import),
                            onClick = {
                                showMoreMenu = false
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                        )
                        Box(
                            modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .height(1.dp)
                                .background(MiuixTheme.colorScheme.dividerLine),
                        )
                        StatsPopupMenuItem(
                            text = stringResource(R.string.stats_clear),
                            isDestructive = true,
                            onClick = {
                                showMoreMenu = false
                                showClearConfirm = true
                            },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier =
            Modifier
                .fillMaxSize()
                .padding(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding(),
                ),
        ) {
            Column(
                modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier =
                    Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            captureLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(captureLayer)
                        }
                        .background(MiuixTheme.colorScheme.background)
                        .padding(top = 12.dp, bottom = 24.dp),
                ) {
                    Column(
                        modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.stats_career_subtitle,
                                schemaName,
                                stringResource(R.string.trime_app_name),
                                rank,
                            ),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                    }
                    StatsSection(title = speedTitle) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val minuteUnit = stringResource(R.string.stats_unit_chars_per_minute)
                            MetricGrid(
                                listOf(
                                    MetricItem(
                                        formatDecimal(snapshot.fastestSpeedCharsPerMinute),
                                        stringResource(R.string.stats_fastest_label),
                                        minuteUnit,
                                    ),
                                    MetricItem(
                                        formatDecimal(snapshot.keyboardSpeedCharsPerMinute),
                                        stringResource(R.string.stats_average_label),
                                        minuteUnit,
                                    ),
                                    MetricItem(
                                        formatDecimal(snapshot.keystrokesPerSecond, 2),
                                        stringResource(R.string.stats_keystroke_rate_label),
                                        stringResource(R.string.stats_unit_keys_per_second),
                                    ),
                                    MetricItem(
                                        formatDecimal(snapshot.codeLength, 2),
                                        stringResource(R.string.stats_code_length_label),
                                        stringResource(R.string.stats_unit_keys_per_char),
                                    ),
                                ),
                            )
                        }
                    }
                    StatsSection(title = todayTitle) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            MetricGrid(
                                listOf(
                                    MetricItem(formatNumber(snapshot.keyboardToday.entries), stringResource(R.string.stats_entries_label)),
                                    MetricItem(formatNumber(snapshot.keyboardToday.chars), stringResource(R.string.stats_chars_label)),
                                    MetricItem(formatNumber(snapshot.keyboardKeystrokesToday), stringResource(R.string.stats_keystrokes_label)),
                                    MetricItem(
                                        value = snapshot.misTouchRateToday?.let { "${formatDecimal(it, 1)}%" } ?: "--",
                                        label = stringResource(R.string.stats_mis_touch_rate_label),
                                    ),
                                ),
                            )
                        }
                    }
                    StatsSection(title = totalsTitle) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            MetricGrid(
                                listOf(
                                    MetricItem(formatNumber(snapshot.keyboard.entries), stringResource(R.string.stats_entries_label)),
                                    MetricItem(formatNumber(snapshot.keyboard.chars), stringResource(R.string.stats_chars_label)),
                                    MetricItem(formatNumber(snapshot.keyboardKeystrokes), stringResource(R.string.stats_keystrokes_label)),
                                    MetricItem(
                                        value = formatNumber(snapshot.activeDays.toLong()),
                                        label = stringResource(R.string.stats_active_days),
                                    ),
                                ),
                            )
                        }
                    }
                    StatsSection(title = stringResource(R.string.stats_voice_category)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            MetricGrid(
                                listOf(
                                    MetricItem(
                                        value = formatNumber(snapshot.voiceToday.chars),
                                        label = stringResource(R.string.stats_voice_today_chars_label),
                                    ),
                                    MetricItem(
                                        value = todayVoiceDuration,
                                        label = stringResource(R.string.stats_voice_today_duration_label),
                                    ),
                                    MetricItem(
                                        value = formatNumber(snapshot.voice.chars),
                                        label = stringResource(R.string.stats_voice_total_chars_label),
                                    ),
                                    MetricItem(
                                        value = totalVoiceDuration,
                                        label = stringResource(R.string.stats_voice_total_duration_label),
                                    ),
                                ),
                            )
                        }
                    }
                    StatsSection(title = distributionTitle) {
                        InputDistribution(snapshot)
                    }
                    StatsSection(title = heatmapTitle) {
                        InputHeatmap(snapshot)
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.stats_clear),
            message = stringResource(R.string.stats_clear_confirm),
            onConfirm = {
                InputStatsRepository.clear()
                Toast.makeText(context, R.string.stats_cleared, Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun StatsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    SmallTitle(text = title)
    Card(
        modifier =
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

private fun saveStatsImageToCache(
    context: Context,
    source: Bitmap,
): File {
    val maxDimension = 12_000
    val maxPixels = 20_000_000L
    val longSide = maxOf(source.width, source.height).coerceAtLeast(1)
    val scale =
        minOf(
            1f,
            maxDimension.toFloat() / longSide,
            kotlin.math.sqrt(maxPixels.toDouble() / (source.width.toLong() * source.height.coerceAtLeast(1))).toFloat(),
        )
    val bitmap =
        if (scale < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * scale).toInt().coerceAtLeast(1),
                (source.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            source
        }
    try {
        val dir = File(context.cacheDir, "stats_share").apply { mkdirs() }
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1_000L
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                file.delete()
            }
        }
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        val file = File(dir, "input_career_$timestamp.png")
        FileOutputStream(file).use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                "Failed to encode statistics image"
            }
        }
        return file
    } finally {
        if (bitmap !== source) {
            bitmap.recycle()
        }
    }
}

@Composable
private fun StatsPopupMenuItem(
    text: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
) {
    Row(
        modifier =
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = if (isDestructive) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun MetricGrid(items: List<MetricItem>) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 280.dp) 4 else 2
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items.chunked(columns).forEach { rowItems ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    rowItems.forEach { item ->
                        MetricCell(item, Modifier.weight(1f))
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCell(
    item: MetricItem,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = item.value,
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (item.detail != null) {
            Text(
                text = item.detail,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        if (item.unit != null) {
            Text(
                text = item.unit,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.label,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InputDistribution(snapshot: InputStatsSnapshot) {
    val labels =
        listOf(
            stringResource(R.string.stats_bucket_single),
            stringResource(R.string.stats_bucket_two),
            stringResource(R.string.stats_bucket_three),
            stringResource(R.string.stats_bucket_four),
            stringResource(R.string.stats_bucket_more),
            stringResource(R.string.stats_bucket_sentence),
        )
    val counts = (1..6).map { snapshot.buckets[it]?.entries ?: 0L }
    val chars = (1..6).map { snapshot.buckets[it]?.chars ?: 0L }
    val numberFormat = remember { NumberFormat.getIntegerInstance() }
    val total = counts.sum()
    if (total <= 0L) {
        Text(
            text = stringResource(R.string.stats_distribution_empty),
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PieChart(
            counts = counts,
            modifier = Modifier.size(112.dp),
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            counts.forEachIndexed { index, count ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier =
                        Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(distributionColors[index]),
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = stringResource(
                            R.string.stats_bucket_with_count,
                            labels[index],
                            numberFormat.format(chars[index]),
                        ),
                        modifier = Modifier.weight(1f),
                        color = MiuixTheme.colorScheme.onSurface,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = String.format(Locale.getDefault(), "%.1f%%", count * 100.0 / total),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun PieChart(
    counts: List<Long>,
    modifier: Modifier = Modifier,
) {
    val total = counts.sum().coerceAtLeast(1L)
    val separatorColor = MiuixTheme.colorScheme.surfaceContainer
    Canvas(modifier = modifier) {
        val diameter = minOf(size.width, size.height)
        val radius = diameter / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(diameter, diameter)
        val visibleSlices = counts.count { it > 0L }
        var startAngle = -90f
        counts.forEachIndexed { index, count ->
            if (count <= 0L) return@forEachIndexed
            val sweep = count * 360f / total
            drawArc(
                color = distributionColors[index],
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = arcSize,
                style = androidx.compose.ui.graphics.drawscope.Fill,
            )
            if (visibleSlices > 1) {
                val radians = Math.toRadians(startAngle.toDouble())
                drawLine(
                    color = separatorColor,
                    start = center,
                    end =
                    Offset(
                        center.x + kotlin.math.cos(radians).toFloat() * radius,
                        center.y + kotlin.math.sin(radians).toFloat() * radius,
                    ),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }
            startAngle += sweep
        }
    }
}

@Composable
private fun InputHeatmap(snapshot: InputStatsSnapshot) {
    val shift = stringResource(R.string.stats_heatmap_shift)
    val voice = stringResource(R.string.stats_heatmap_voice)
    val space = stringResource(R.string.stats_heatmap_space)
    val enter = stringResource(R.string.stats_heatmap_enter)
    val backspace = stringResource(R.string.stats_heatmap_backspace)
    val semicolon = stringResource(R.string.stats_heatmap_semicolon)
    val comma = stringResource(R.string.stats_heatmap_comma)
    val period = stringResource(R.string.stats_heatmap_period)

    val rows =
        listOf(
            "qwertyuiop".map { HeatKey(it.toString(), it.uppercaseChar().toString()) },
            "asdfghjkl".map { HeatKey(it.toString(), it.uppercaseChar().toString()) } +
                HeatKey("semicolon", ";", accessibleLabel = semicolon),
            listOf(
                HeatKey("shift", weight = 1.5f, accessibleLabel = shift, icon = HeatIcon.SHIFT),
            ) +
                "zxcvbnm".map { HeatKey(it.toString(), it.uppercaseChar().toString()) } +
                HeatKey("backspace", weight = 1.5f, accessibleLabel = backspace, icon = HeatIcon.BACKSPACE),
            listOf(
                HeatKey("voice", weight = 1.5f, accessibleLabel = voice, icon = HeatIcon.VOICE),
                HeatKey("comma", ",", 1.3f, comma),
                HeatKey("space", weight = 4.4f, accessibleLabel = space, icon = HeatIcon.SPACE),
                HeatKey("period", ".", 1.3f, period),
                HeatKey("enter", weight = 1.5f, accessibleLabel = enter, icon = HeatIcon.ENTER),
            ),
        )

    val usage = snapshot.keyUsage
    val displayedTotal = rows.flatten().sumOf { usage[it.id] ?: 0L }
    val maxCount = rows.flatten().maxOfOrNull { usage[it.id] ?: 0L }?.coerceAtLeast(1L) ?: 1L
    val cardColor = MiuixTheme.colorScheme.surfaceContainer
    val primary = MiuixTheme.colorScheme.primary

    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (displayedTotal <= 0L) {
            Text(
                text = stringResource(R.string.stats_heatmap_empty),
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { key ->
                    val count = usage[key.id] ?: 0L
                    val percent = if (displayedTotal > 0L) count * 100.0 / displayedTotal else 0.0
                    val intensity = (count.toFloat() / maxCount.coerceAtLeast(1L)).coerceIn(0f, 1f)
                    val background = lerp(cardColor, primary, 0.08f + 0.62f * intensity)
                    val foreground =
                        if (background.luminance() < 0.42f) {
                            Color.White
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        }
                    val label = key.accessibleLabel ?: key.label
                    Column(
                        modifier =
                        Modifier
                            .weight(key.weight)
                            .clip(RoundedCornerShape(7.dp))
                            .background(background)
                            .padding(horizontal = 1.dp, vertical = 6.dp)
                            .semantics {
                                contentDescription = "$label ${"%.1f".format(Locale.getDefault(), percent)}%"
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.height(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (key.icon != null) {
                                HeatmapKeyIcon(
                                    icon = key.icon,
                                    color = foreground.copy(alpha = 0.78f),
                                    modifier = Modifier.size(12.dp),
                                )
                            } else {
                                Text(
                                    text = key.label,
                                    color = foreground,
                                    fontSize = if (key.label.length > 3) 9.sp else 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        Text(
                            text = String.format(Locale.getDefault(), "%.1f%%", percent),
                            color = foreground.copy(alpha = 0.82f),
                            fontSize = 9.sp,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapKeyIcon(
    icon: HeatIcon,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke =
            Stroke(
                width = 1.2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            )
        when (icon) {
            HeatIcon.SHIFT -> {
                val path =
                    Path().apply {
                        moveTo(w * 0.5f, h * 0.08f)
                        lineTo(w * 0.96f, h * 0.52f)
                        lineTo(w * 0.67f, h * 0.52f)
                        lineTo(w * 0.67f, h * 0.9f)
                        lineTo(w * 0.33f, h * 0.9f)
                        lineTo(w * 0.33f, h * 0.52f)
                        lineTo(w * 0.04f, h * 0.52f)
                        close()
                    }
                drawPath(path, color, style = stroke)
            }

            HeatIcon.BACKSPACE -> {
                val path =
                    Path().apply {
                        moveTo(w * 0.34f, h * 0.12f)
                        lineTo(w * 0.94f, h * 0.12f)
                        lineTo(w * 0.94f, h * 0.88f)
                        lineTo(w * 0.34f, h * 0.88f)
                        lineTo(w * 0.06f, h * 0.5f)
                        close()
                    }
                drawPath(path, color, style = stroke)
                drawLine(color, Offset(w * 0.48f, h * 0.34f), Offset(w * 0.75f, h * 0.66f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.75f, h * 0.34f), Offset(w * 0.48f, h * 0.66f), stroke.width, StrokeCap.Round)
            }

            HeatIcon.VOICE -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.36f, h * 0.06f),
                    size = Size(w * 0.28f, h * 0.52f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f),
                    style = stroke,
                )
                drawArc(
                    color = color,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.22f, h * 0.24f),
                    size = Size(w * 0.56f, h * 0.52f),
                    style = stroke,
                )
                drawLine(color, Offset(w * 0.5f, h * 0.76f), Offset(w * 0.5f, h * 0.94f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.34f, h * 0.94f), Offset(w * 0.66f, h * 0.94f), stroke.width, StrokeCap.Round)
            }

            HeatIcon.SPACE -> {
                val path =
                    Path().apply {
                        moveTo(w * 0.14f, h * 0.42f)
                        lineTo(w * 0.14f, h * 0.68f)
                        lineTo(w * 0.86f, h * 0.68f)
                        lineTo(w * 0.86f, h * 0.42f)
                    }
                drawPath(path, color, style = stroke)
            }

            HeatIcon.ENTER -> {
                val path =
                    Path().apply {
                        moveTo(w * 0.78f, h * 0.14f)
                        lineTo(w * 0.78f, h * 0.58f)
                        lineTo(w * 0.16f, h * 0.58f)
                        moveTo(w * 0.42f, h * 0.34f)
                        lineTo(w * 0.16f, h * 0.58f)
                        lineTo(w * 0.42f, h * 0.82f)
                    }
                drawPath(path, color, style = stroke)
            }
        }
    }
}

@Composable
private fun formatVoiceDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        stringResource(R.string.stats_voice_duration_hours, hours, minutes)
    } else {
        stringResource(R.string.stats_voice_duration_minutes, totalSeconds / 60, seconds)
    }
}
