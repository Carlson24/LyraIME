/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

/**
 * Parses a keyboard `key_xlit` declaration in the form `from>to`.
 *
 * An empty declaration means the keyboard uses the normal 26-key layout.
 * A non-empty declaration must contain exactly one separator, non-empty
 * sides, and both sides must have the same length.
 */
data class KeyXlitMapping(
    val from: String,
    val to: String,
) {
    fun transform(input: String): String = buildString(input.length) {
        for (ch in input) {
            val index = from.indexOf(ch)
            append(if (index >= 0) to[index] else ch)
        }
    }

    companion object {
        fun validate(raw: String) {
            if (raw.isEmpty()) return
            parse(raw) ?: throw IllegalArgumentException(
                "Invalid key_xlit '$raw': expected a single '>' with non-empty, equal-length sides",
            )
        }

        fun parse(raw: String): KeyXlitMapping? {
            if (raw.isEmpty()) return null
            val separator = raw.indexOf('>')
            if (separator <= 0 || separator != raw.lastIndexOf('>') || separator == raw.lastIndex) return null
            val from = raw.substring(0, separator)
            val to = raw.substring(separator + 1)
            if (from.isEmpty() || to.isEmpty() || from.length != to.length) return null
            return KeyXlitMapping(from, to)
        }
    }
}
