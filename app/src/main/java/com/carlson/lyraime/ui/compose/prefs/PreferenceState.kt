/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.compose.prefs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.prefs.PreferenceDelegateProvider

@Composable
fun <T : Any> PreferenceDelegate<T>.rememberPreferenceValue(): State<T> {
    val state = remember(this) { mutableStateOf(getValue()) }
    val listener = remember(this) {
        PreferenceDelegate.OnChangeListener<T> { _, value -> state.value = value }
    }
    DisposableEffect(this) {
        registerOnChangeListener(listener)
        onDispose { unregisterOnChangeListener(listener) }
    }
    return state
}

/**
 * Increments whenever any preference of the provider changes.
 *
 * [com.carlson.lyraime.data.prefs.PreferenceDelegateUi.isEnabled] may read arbitrary preferences,
 * so rows need to be re-evaluated when the provider changes.
 */
@Composable
fun rememberPreferenceProviderVersion(provider: PreferenceDelegateProvider): Int {
    var version by remember(provider) { mutableIntStateOf(0) }
    val listener = remember(provider) {
        PreferenceDelegateProvider.OnChangeListener { version++ }
    }
    DisposableEffect(provider) {
        provider.registerOnChangeListener(listener)
        onDispose { provider.unregisterOnChangeListener(listener) }
    }
    return version
}
