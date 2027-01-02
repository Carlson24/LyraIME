/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

val String.Companion.EMPTY: String
    get() = ""

fun CharSequence.splitWithSurrogates(): List<String> = buildList {
    var sur = Char(0)
    for (ch in this@splitWithSurrogates) {
        if (ch.isHighSurrogate()) {
            sur = ch
        } else if (ch.isLowSurrogate()) {
            add(String(charArrayOf(sur, ch)))
        } else {
            add(ch.toString())
        }
    }
}
