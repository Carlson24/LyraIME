/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.util

import kotlin.properties.Delegates

class NaiveDustman<T> {

    private val initialValues = mutableMapOf<String, T>()

    private val dirtyStatus = mutableSetOf<String>()

    var dirty by Delegates.observable(false) { _, old, new ->
        if (old != new) {
            if (new) {
                onDirty?.invoke()
            } else {
                onClean?.invoke()
            }
        }
    }
        private set

    var onDirty: (() -> Unit)? = null
    var onClean: (() -> Unit)? = null

    fun forceDirty() {
        dirty = true
    }

    private fun updateDirtyStatus(key: String, boolean: Boolean) {
        if (boolean) {
            dirtyStatus.add(key)
        } else {
            dirtyStatus.remove(key)
        }
        dirty = dirtyStatus.isNotEmpty()
    }

    fun addOrUpdate(key: String, value: T) {
        if (initialValues.containsKey(key)) {
            updateDirtyStatus(key, initialValues[key] != value)
        } else {
            updateDirtyStatus(key, true)
        }
    }

    fun remove(key: String) {
        updateDirtyStatus(key, initialValues.containsKey(key))
    }

    fun reset(initial: Map<String, T>) {
        dirty = false
        dirtyStatus.clear()
        initialValues.putAll(initial)
    }
}
