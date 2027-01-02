/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.compose.components

import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.carlson.lyraime.data.theme.FontEntry
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Underline
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ReorderableFontList(
    fonts: SnapshotStateList<FontEntry>,
    onChanged: () -> Unit,
    showDividers: Boolean = true,
) {
    var draggingName by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<String, Int>() }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnChanged = rememberUpdatedState(onChanged)
    val fallbackHeight = with(density) { 52.dp.toPx() }

    fun persist() {
        latestOnChanged.value()
    }

    fun move(index: Int, offset: Int) {
        val target = index + offset
        if (index !in fonts.indices || target !in fonts.indices) return
        val item = fonts.removeAt(index)
        fonts.add(target, item)
        persist()
    }

    fun settleDrag() {
        val remaining = dragOffset
        if (remaining == 0f) {
            draggingName = null
            return
        }
        scope.launch {
            animate(
                initialValue = remaining,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ) { value, _ ->
                dragOffset = value
            }
            draggingName = null
            dragOffset = 0f
        }
    }

    LookaheadScope {
        Column {
            fonts.forEachIndexed { index, entry ->
                if (showDividers && index > 0) SettingsRowDivider()
                key(entry.name) {
                    val isDragging = draggingName == entry.name
                    Row(
                        modifier = Modifier
                            .then(
                                if (isDragging) {
                                    Modifier
                                } else {
                                    Modifier.animateBounds(lookaheadScope = this@LookaheadScope)
                                },
                            )
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffset else 0f
                                alpha = if (isDragging) 0.92f else 1f
                            }
                            .onGloballyPositioned { coords ->
                                heights[entry.name] = coords.size.height
                            }
                            .pointerInput(entry.name) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingName = entry.name
                                        dragOffset = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingName != entry.name) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        val currentIndex = fonts.indexOfFirst { it.name == entry.name }
                                        if (currentIndex < 0) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        var offset = dragOffset + dragAmount.y
                                        if (offset > 0f && currentIndex < fonts.lastIndex) {
                                            val nextName = fonts[currentIndex + 1].name
                                            val height =
                                                (heights[nextName] ?: fallbackHeight.toInt()).toFloat()
                                            if (offset >= height * 0.45f) {
                                                val moved = fonts.removeAt(currentIndex)
                                                fonts.add(currentIndex + 1, moved)
                                                persist()
                                                offset -= height
                                            }
                                        } else if (offset < 0f && currentIndex > 0) {
                                            val prevName = fonts[currentIndex - 1].name
                                            val height =
                                                (heights[prevName] ?: fallbackHeight.toInt()).toFloat()
                                            if (offset <= -height * 0.45f) {
                                                val moved = fonts.removeAt(currentIndex)
                                                fonts.add(currentIndex - 1, moved)
                                                persist()
                                                offset += height
                                            }
                                        }
                                        dragOffset = offset
                                    },
                                    onDragEnd = { settleDrag() },
                                    onDragCancel = {
                                        dragOffset = 0f
                                        draggingName = null
                                    },
                                )
                            }
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (entry.enabled) ToggleableState.On else ToggleableState.Off,
                            onClick = {
                                val currentIndex = fonts.indexOfFirst { it.name == entry.name }
                                if (currentIndex >= 0) {
                                    fonts[currentIndex] = entry.copy(enabled = !entry.enabled)
                                    persist()
                                }
                            },
                        )
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Underline),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(horizontal = 8.dp).size(20.dp),
                        )
                        Text(
                            text = entry.name,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        IconButton(
                            onClick = {
                                val currentIndex = fonts.indexOfFirst { it.name == entry.name }
                                if (currentIndex >= 0) move(currentIndex, -1)
                            },
                            enabled = index > 0,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).rotate(180f),
                            )
                        }
                        IconButton(
                            onClick = {
                                val currentIndex = fonts.indexOfFirst { it.name == entry.name }
                                if (currentIndex >= 0) move(currentIndex, 1)
                            },
                            enabled = index < fonts.lastIndex,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
