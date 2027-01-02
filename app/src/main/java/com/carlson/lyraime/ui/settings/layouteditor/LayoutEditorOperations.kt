/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import com.carlson.lyraime.data.theme.model.KeyboardRow
import com.carlson.lyraime.data.theme.model.TextKeyboard

internal data class KeyMoveResult(
    val keyboard: TextKeyboard,
    val row: Int,
    val key: Int,
)

internal fun TextKeyboard.moveKeyResult(
    fromRow: Int,
    fromKey: Int,
    toRow: Int,
    insertIndex: Int,
): KeyMoveResult? {
    val sourceRow = rows.getOrNull(fromRow) ?: return null
    val key = sourceRow.keys.getOrNull(fromKey) ?: return null
    if (toRow !in rows.indices) return null
    val rowsMutable = rows.toMutableList()
    if (fromRow == toRow) {
        if (insertIndex == fromKey || insertIndex == fromKey + 1) return null
        val keys = sourceRow.keys.toMutableList()
        keys.removeAt(fromKey)
        val adjusted = if (insertIndex > fromKey) insertIndex - 1 else insertIndex
        val destination = adjusted.coerceIn(0, keys.size)
        keys.add(destination, key)
        rowsMutable[fromRow] = sourceRow.copy(keys = keys)
        return KeyMoveResult(copy(rows = rowsMutable), fromRow, destination)
    }
    val sourceKeys = sourceRow.keys.toMutableList()
    sourceKeys.removeAt(fromKey)
    rowsMutable[fromRow] = sourceRow.copy(keys = sourceKeys)
    val targetRow = rowsMutable[toRow]
    val targetKeys = targetRow.keys.toMutableList()
    val destination = insertIndex.coerceIn(0, targetKeys.size)
    targetKeys.add(destination, key)
    rowsMutable[toRow] = targetRow.copy(keys = targetKeys)
    return KeyMoveResult(copy(rows = rowsMutable), toRow, destination)
}

internal fun TextKeyboard.insertKeyAt(
    rowIndex: Int,
    insertionIndex: Int,
    key: TextKeyboard.TextKey = TextKeyboard.TextKey(),
): TextKeyboard {
    val row = rows.getOrNull(rowIndex) ?: return this
    val keys = row.keys.toMutableList()
    keys.add(insertionIndex.coerceIn(0, keys.size), key)
    val rowsMutable = rows.toMutableList()
    rowsMutable[rowIndex] = row.copy(keys = keys)
    return copy(rows = rowsMutable)
}

internal fun TextKeyboard.duplicateKeyAt(
    rowIndex: Int,
    keyIndex: Int,
): TextKeyboard {
    val row = rows.getOrNull(rowIndex) ?: return this
    val key = row.keys.getOrNull(keyIndex) ?: return this
    return insertKeyAt(rowIndex, keyIndex + 1, key)
}

internal fun TextKeyboard.deleteKeyAt(
    rowIndex: Int,
    keyIndex: Int,
): TextKeyboard {
    val row = rows.getOrNull(rowIndex) ?: return this
    if (keyIndex !in row.keys.indices) return this
    val keys = row.keys.toMutableList()
    keys.removeAt(keyIndex)
    val rowsMutable = rows.toMutableList()
    rowsMutable[rowIndex] = row.copy(keys = keys)
    return copy(rows = rowsMutable)
}

internal fun TextKeyboard.insertRowAt(
    insertionIndex: Int,
    row: KeyboardRow = KeyboardRow(keys = listOf(TextKeyboard.TextKey())),
): TextKeyboard {
    val rowsMutable = rows.toMutableList()
    rowsMutable.add(insertionIndex.coerceIn(0, rowsMutable.size), row)
    return copy(rows = rowsMutable)
}

internal fun TextKeyboard.duplicateRowAt(rowIndex: Int): TextKeyboard {
    val row = rows.getOrNull(rowIndex) ?: return this
    return insertRowAt(rowIndex + 1, row)
}

internal fun TextKeyboard.deleteRowAt(rowIndex: Int): TextKeyboard {
    if (rowIndex !in rows.indices) return this
    val rowsMutable = rows.toMutableList()
    rowsMutable.removeAt(rowIndex)
    return copy(rows = rowsMutable)
}

internal fun TextKeyboard.moveRow(
    fromIndex: Int,
    toIndex: Int,
): TextKeyboard {
    if (fromIndex !in rows.indices || toIndex !in rows.indices || fromIndex == toIndex) return this
    val rowsMutable = rows.toMutableList()
    val row = rowsMutable.removeAt(fromIndex)
    rowsMutable.add(toIndex, row)
    return copy(rows = rowsMutable)
}
