/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import com.carlson.lyraime.data.theme.model.TextKeyboard

internal fun normalizeLineBreaks(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

internal fun labelText(segments: List<TextKeyboard.LabelSegment>): String = segments.joinToString("") { it.text }

internal const val ENTER_LABELS_TOKEN = "enter_labels"
internal const val SCHEMA_NAME_TOKEN = "schema_name"

internal fun resolveLabelPlaceholders(
    segments: List<TextKeyboard.LabelSegment>,
    enterLabel: String,
    schemaName: String,
): List<TextKeyboard.LabelSegment> {
    if (segments.firstOrNull()?.text == ENTER_LABELS_TOKEN) {
        val replacement = enterLabel.ifBlank { ENTER_LABELS_TOKEN }
        return listOf(segments.first().copy(text = replacement))
    }
    if (schemaName.isBlank()) return segments
    return segments.map { seg -> if (seg.text == SCHEMA_NAME_TOKEN) seg.copy(text = schemaName) else seg }
}

internal fun updateLabelFromDisplay(
    old: List<TextKeyboard.LabelSegment>,
    resolvedDisplay: String,
    newText: String,
): List<TextKeyboard.LabelSegment> {
    if (normalizeLineBreaks(newText) == normalizeLineBreaks(resolvedDisplay)) return old
    return updateLabelSegments(old, newText)
}

internal fun updateLabelSegments(
    old: List<TextKeyboard.LabelSegment>,
    text: String,
): List<TextKeyboard.LabelSegment> {
    val normalized = normalizeLineBreaks(text)
    if (normalized.isEmpty()) return if (old.isEmpty()) emptyList() else listOf(old.first().copy(text = ""))
    val oldText = old.joinToString("") { it.text }
    if (oldText == normalized) return old

    val oldSegments = ArrayList<Int>(oldText.length)
    old.forEachIndexed { segmentIndex, seg ->
        repeat(seg.text.length) { oldSegments.add(segmentIndex) }
    }

    val oldForNew = alignChars(oldText, normalized)
    val segmentForNew = IntArray(normalized.length) { -1 }
    for (index in normalized.indices) {
        val oldIndex = oldForNew[index]
        if (oldIndex >= 0) {
            segmentForNew[index] = oldSegments[oldIndex]
            continue
        }
        var prevOld = -1
        for (cursor in index - 1 downTo 0) {
            if (oldForNew[cursor] >= 0) {
                prevOld = oldForNew[cursor]
                break
            }
        }
        var nextOld = -1
        for (cursor in index + 1 until normalized.length) {
            if (oldForNew[cursor] >= 0) {
                nextOld = oldForNew[cursor]
                break
            }
        }
        val chosenOld = when {
            oldText.isEmpty() -> -1
            prevOld >= 0 && prevOld + 1 < oldText.length -> prevOld + 1
            prevOld >= 0 -> prevOld
            nextOld >= 0 -> nextOld
            else -> 0
        }
        if (chosenOld >= 0) segmentForNew[index] = oldSegments[chosenOld]
    }

    val result = mutableListOf<TextKeyboard.LabelSegment>()
    var currentSegment = Int.MIN_VALUE
    val run = StringBuilder()
    fun flush() {
        if (run.isEmpty()) return
        val style = if (currentSegment >= 0) old[currentSegment].copy(text = "") else TextKeyboard.LabelSegment()
        result.add(style.copy(text = run.toString()))
        run.clear()
    }
    for (index in normalized.indices) {
        val segment = segmentForNew[index]
        if (run.isNotEmpty() && currentSegment != segment) flush()
        currentSegment = segment
        run.append(normalized[index])
    }
    flush()
    return result
}

/**
 * Character-level alignment using LCS. Returns for each index in [newText] the matched index in
 * [oldText], or -1 when the character was inserted/replaced.
 */
private fun alignChars(oldText: String, newText: String): IntArray {
    val n = oldText.length
    val m = newText.length
    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in n - 1 downTo 0) {
        for (j in m - 1 downTo 0) {
            dp[i][j] = if (oldText[i] == newText[j]) {
                dp[i + 1][j + 1] + 1
            } else {
                maxOf(dp[i + 1][j], dp[i][j + 1])
            }
        }
    }
    val mapping = IntArray(m) { -1 }
    var i = 0
    var j = 0
    while (i < n && j < m) {
        when {
            oldText[i] == newText[j] && dp[i][j] == dp[i + 1][j + 1] + 1 -> {
                mapping[j] = i
                i++
                j++
            }

            dp[i + 1][j] >= dp[i][j + 1] -> i++

            else -> j++
        }
    }
    return mapping
}
