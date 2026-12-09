/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.prefs

import android.content.Context
import androidx.annotation.StringRes

/**
 * UI metadata for a [PreferenceDelegate].
 *
 * Compose settings render this metadata with Miuix components.
 */
abstract class PreferenceDelegateUi<T>(
    val key: String,
    private val enableUiOn: (() -> Boolean)? = null,
) {
    fun isEnabled() = enableUiOn?.invoke() ?: true

    class StringLike(
        @StringRes val title: Int,
        key: String,
        val defaultValue: String,
        @StringRes val summary: Int? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Any>(key, enableUiOn)

    class Switch(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Boolean,
        @StringRes val summary: Int? = null,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Boolean>(key, enableUiOn)

    class StringList<T : Any>(
        @StringRes val title: Int,
        key: String,
        val defaultValue: T,
        val serializer: PreferenceDelegate.Serializer<T>,
        val entryValues: List<T>,
        @StringRes val entryLabels: List<Int>,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<T>(key, enableUiOn)

    class UniversalStringList<T : Any>(
        @StringRes val title: Int,
        key: String,
        val defaultValue: T,
        val entryValues: () -> List<String>,
        val entryLabels: (Context) -> List<CharSequence>,
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<T>(key, enableUiOn)

    class EditText(
        @StringRes val title: Int,
        key: String,
        val defaultValue: String,
        @StringRes val message: Int? = null,
        enableUiOn: (() -> Boolean)? = null,
        val onBindEditText: ((android.widget.EditText) -> Unit)? = null,
        @StringRes val summaryCountFormat: Int? = null,
        val password: Boolean = false,
    ) : PreferenceDelegateUi<String>(key, enableUiOn)

    class EditTextInt(
        @StringRes val title: Int,
        key: String,
        val defaultValue: Int,
        val min: Int,
        val max: Int,
        val unit: String = "",
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Int>(key, enableUiOn)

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
        enableUiOn: (() -> Boolean)? = null,
    ) : PreferenceDelegateUi<Int>(key, enableUiOn)
}
