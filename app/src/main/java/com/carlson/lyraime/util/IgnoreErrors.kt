/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.util

/**
 * Runs [block] and swallows any failure.
 *
 * Unlike [runCatching] this returns [Unit], so a fire-and-forget cleanup call does not
 * leave an unused `Result` behind.
 */
inline fun ignoreErrors(block: () -> Unit) {
    try {
        block()
    } catch (_: Throwable) {
        // Intentionally ignored: the caller cannot act on the failure.
    }
}
