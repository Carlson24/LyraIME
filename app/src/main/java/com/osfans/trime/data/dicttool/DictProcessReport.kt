/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.dicttool

/**
 * Result of one processing run. Line numbers refer to the original dictionary file (1-based).
 */
data class DictProcessReport(
    val bodyLineCount: Long,
    val entryCount: Long,
    val generatedCodeCount: Long,
    val keptCodeCount: Long,
    val commentedCount: Long,
    val untouchedLineCount: Long,
    val autoReadings: List<AutoReading>,
    val autoReadingCount: Long,
    val autoReadingsTruncated: Boolean,
    val commentedEntries: List<CommentedEntry>,
    val commentedEntriesTruncated: Boolean,
    val missingAux: List<MissingAux>,
    val previewOnly: Boolean,
) {
    data class AutoReading(
        val char: Char,
        val chosen: String,
        val weight: Long,
        val lineNumber: Long,
        val word: String,
    )

    data class CommentedEntry(
        val lineNumber: Long,
        val word: String,
        val reason: Reason,
    )

    data class MissingAux(
        val char: Char,
        val occurrences: Int,
    )

    sealed interface Reason {
        data class UnmappedCharacter(val char: Char) : Reason

        data class CodeMismatch(
            val syllableCount: Int,
            val characterCount: Int,
        ) : Reason

        data object UserSkipped : Reason

        data object EmptyWord : Reason
    }
}
