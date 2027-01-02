/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

/**
 * Tracks the triggers produced by one physical press/hold of a repeatable key.
 *
 * The first trigger is a normal key press; later triggers in the same hold are
 * continuations that execute the key action but must not be counted as new key
 * statistics.
 */
internal class RepeatTriggerState {
    var hasTriggered: Boolean = false
        private set

    fun nextTrigger(): Boolean {
        val continuation = hasTriggered
        hasTriggered = true
        return continuation
    }

    fun reset() {
        hasTriggered = false
    }
}
