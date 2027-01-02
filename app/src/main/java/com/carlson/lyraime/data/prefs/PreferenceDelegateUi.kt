/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.prefs

import android.content.Context
import androidx.annotation.StringRes
import top.yukonga.miuix.kmp.symbol.VariableSymbol

/**
 * UI metadata for a [PreferenceDelegate].
 *
 * Compose settings render this metadata with Miuix components.
 */
abstract class PreferenceDelegateUi<T>(
    val key: String,
    val icon: VariableSymbol? = null,
    private val enableUiOn: (() -> Boolean)? = null,
) {
    fun isEnabled() = enableUiOn?.invoke() ?: true

    class StringLike(
        @StringRes val title: Int,
        key: String,
        val defaultValue: String,
        @StringRes val summary: Int? = null,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Any>(key, icon, enableUiOn)

    class Switch(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Boolean,
        @StringRes val summary: Int? = null,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Boolean>(key, icon, enableUiOn)

    class StringList<T : Any>(
        @StringRes val title: Int,
        key: String,
        val defaultValue: T,
        val serializer: PreferenceDelegate.Serializer<T>,
        val entryValues: List<T>,
        @StringRes val entryLabels: List<Int>,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<T>(key, icon, enableUiOn)

    class UniversalStringList<T : Any>(
        @StringRes val title: Int,
        key: String,
        val defaultValue: T,
        val entryValues: () -> List<String>,
        val entryLabels: (Context) -> List<CharSequence>,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<T>(key, icon, enableUiOn)

    class EditText(
        @StringRes val title: Int,
        key: String,
        val defaultValue: String,
        @StringRes val message: Int? = null,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
        val onBindEditText: ((android.widget.EditText) -> Unit)? = null,
        @StringRes val summaryCountFormat: Int? = null,
        val password: Boolean = false,
    ) : PreferenceDelegateUi<String>(key, icon, enableUiOn)

    class EditTextInt(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Int,
        val min: Int,
        val max: Int,
        val unit: String = "",
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Int>(key, icon, enableUiOn)

    class SeekBarInt(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Int,
        val min: Int,
        val max: Int,
        val unit: String = "",
        val step: Int = 1,
        @StringRes val defaultLabel: Int? = null,
        val useMinAsDefault: Boolean = false,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Int>(key, icon, enableUiOn)

    class SeekBarFloat(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Float,
        val min: Float,
        val max: Float,
        val unit: String = "",
        val step: Float = 1f,
        @StringRes val defaultLabel: Int? = null,
        val useMinAsDefault: Boolean = false,
        icon: VariableSymbol? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Float>(key, icon, enableUiOn)
}
