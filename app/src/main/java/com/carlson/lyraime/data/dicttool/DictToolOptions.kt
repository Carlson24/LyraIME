/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

/**
 * Immutable options for one processing run.
 */
data class DictToolOptions(
    val addPinyin: Boolean,
    val addAux: Boolean,
    val ignoreChars: Set<Char>,
    val auxSeparator: String,
    val defaultWeight: String,
    val overwriteExistingCode: Boolean,
    val manualReading: Boolean,
    val previewOnly: Boolean,
) {
    val effectiveSeparator: String
        get() = auxSeparator.ifEmpty { DEFAULT_SEPARATOR }

    companion object {
        const val DEFAULT_SEPARATOR = ";"
        const val DEFAULT_WEIGHT = "1"

        fun parseIgnoreChars(raw: String): Set<Char> = raw.filterNot { it.isWhitespace() }.toSet()

        fun normalizeSeparator(raw: String): String = raw.trim().ifBlank { DEFAULT_SEPARATOR }

        fun normalizeWeight(raw: String): String = raw.trim().takeIf { it.toLongOrNull() != null } ?: DEFAULT_WEIGHT
    }
}
