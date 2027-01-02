/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.model.KeyboardRow
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Menu
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal data class EditorKeyPath(
    val row: Int,
    val key: Int,
)

internal data class KeyDropTarget(
    val row: Int,
    val index: Int,
)

internal data class KeyDragState(
    val source: EditorKeyPath,
    val pointer: Offset,
    val title: String,
    val target: KeyDropTarget? = null,
)

internal fun KeyDropTarget.isNoOp(source: EditorKeyPath): Boolean = row == source.row && (index == source.key || index == source.key + 1)

internal fun computeKeyDropTarget(
    pointer: Offset,
    rows: List<KeyboardRow>,
    rowBounds: Map<Int, Rect>,
    keyBounds: Map<EditorKeyPath, Rect>,
): KeyDropTarget? {
    if (rows.isEmpty()) return null
    val targetRow =
        rowBounds.entries
            .filter { (rowIndex, rect) ->
                rowIndex in rows.indices && !rect.isEmpty
            }.minByOrNull { (_, rect) ->
                when {
                    pointer.y < rect.top -> rect.top - pointer.y
                    pointer.y > rect.bottom -> pointer.y - rect.bottom
                    else -> 0f
                }
            }?.key ?: return null
    var insertIndex = 0
    rows[targetRow].keys.indices.forEach { keyIndex ->
        val rect = keyBounds[EditorKeyPath(targetRow, keyIndex)] ?: return@forEach
        if (pointer.y > rect.center.y) {
            insertIndex = keyIndex + 1
        }
    }
    return KeyDropTarget(targetRow, insertIndex)
}

@Composable
internal fun KeyListRow(
    title: String,
    value: String,
    dragDescription: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptic = LocalHapticFeedback.current
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDrag by rememberUpdatedState(onDrag)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .onGloballyPositioned { handleCoordinates = it }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val rootOffset = handleCoordinates?.localToRoot(offset) ?: offset
                            latestOnDragStart(rootOffset)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            latestOnDrag(dragAmount)
                        },
                        onDragEnd = { latestOnDragEnd() },
                        onDragCancel = { latestOnDragCancel() },
                    )
                }
                .semantics { contentDescription = dragDescription },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Menu),
                contentDescription = dragDescription,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ).padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                style = MiuixTheme.textStyles.body1,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun KeyDragGhost(
    title: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .width(180.dp)
            .shadow(6.dp, shape)
            .background(MiuixTheme.colorScheme.surface, shape)
            .border(1.dp, MiuixTheme.colorScheme.primary.copy(alpha = 0.5f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun LayoutPopupMenuItem(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isDestructive: Boolean = false,
) {
    val color = when {
        !enabled -> MiuixTheme.colorScheme.disabledOnSecondaryVariant
        isDestructive -> MiuixTheme.colorScheme.error
        else -> MiuixTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = text,
            style = MiuixTheme.textStyles.body1,
            color = color,
            maxLines = 1,
        )
    }
}

@Composable
internal fun LayoutPopupDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
    )
}

@Composable
internal fun KeyActionMenuContent(
    onEdit: () -> Unit,
    onInsertBefore: () -> Unit,
    onInsertAfter: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    ListPopupColumn {
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_key_edit),
            onClick = onEdit,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_key_insert_before),
            onClick = onInsertBefore,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_key_insert_after),
            onClick = onInsertAfter,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_key_duplicate),
            onClick = onDuplicate,
        )
        LayoutPopupDivider()
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_key_delete),
            onClick = onDelete,
            isDestructive = true,
        )
    }
}

@Composable
internal fun RowActionMenuContent(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onInsertAbove: () -> Unit,
    onInsertBelow: () -> Unit,
    onDuplicate: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    ListPopupColumn {
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_insert_above),
            onClick = onInsertAbove,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_insert_below),
            onClick = onInsertBelow,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_duplicate),
            onClick = onDuplicate,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_up),
            onClick = onMoveUp,
            enabled = canMoveUp,
        )
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_down),
            onClick = onMoveDown,
            enabled = canMoveDown,
        )
        LayoutPopupDivider()
        LayoutPopupMenuItem(
            text = stringResource(R.string.layout_editor_row_delete),
            onClick = onDelete,
            isDestructive = true,
        )
    }
}
