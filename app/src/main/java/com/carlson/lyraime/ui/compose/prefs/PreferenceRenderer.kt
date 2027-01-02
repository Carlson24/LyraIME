@file:Suppress("UNCHECKED_CAST")

/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.compose.prefs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.prefs.PreferenceDelegateProvider
import com.carlson.lyraime.data.prefs.PreferenceDelegateUi
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsValueRow
import com.carlson.lyraime.ui.settings.TextInputDialog
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlaySpinnerPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

@Composable
fun PreferenceRows(
    provider: PreferenceDelegateProvider,
    modifier: Modifier = Modifier,
    excludedKeys: Set<String> = emptySet(),
    includedKeys: Set<String>? = null,
    rowOverrides: Map<String, @Composable () -> Unit> = emptyMap(),
) {
    val version = rememberPreferenceProviderVersion(provider)
    val items = provider.preferenceDelegatesUi.filter {
        (includedKeys == null || it.key in includedKeys) && it.key !in excludedKeys
    }
    Column(modifier = modifier.fillMaxWidth()) {
        items.forEachIndexed { index, ui ->
            if (index > 0) {
                top.yukonga.miuix.kmp.basic.HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp),
                    color = MiuixTheme.colorScheme.dividerLine,
                )
            }
            val override = rowOverrides[ui.key]
            if (override != null) override() else UiRow(provider, ui, version)
        }
    }
}

@Composable
private fun UiRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi<*>,
    version: Int,
) {
    val enabled = remember(version) { ui.isEnabled() }
    when (ui) {
        is PreferenceDelegateUi.Switch -> SwitchRow(provider, ui, enabled)
        is PreferenceDelegateUi.StringList<*> -> StringListRow(provider, ui, enabled)
        is PreferenceDelegateUi.UniversalStringList<*> -> UniversalStringListRow(provider, ui, enabled)
        is PreferenceDelegateUi.EditText -> EditTextRow(provider, ui, enabled)
        is PreferenceDelegateUi.EditTextInt -> EditTextIntRow(provider, ui, enabled)
        is PreferenceDelegateUi.SeekBarInt -> SeekBarRow(provider, ui, enabled)
        is PreferenceDelegateUi.SeekBarFloat -> FloatSeekBarRow(provider, ui, enabled)
        is PreferenceDelegateUi.StringLike -> StringLikeRow(provider, ui, enabled)
        else -> Unit
    }
}

@Composable
private fun SwitchRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.Switch,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<Boolean> ?: return
    val value by delegate.rememberPreferenceValue()
    SwitchPreference(
        title = context.getString(ui.title),
        summary = ui.summary?.let(context::getString),
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        checked = value,
        onCheckedChange = { delegate.setValue(it) },
        enabled = enabled,
    )
}

@Composable
private fun StringListRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.StringList<*>,
    enabled: Boolean,
) {
    val context = LocalContext.current

    @Suppress("UNCHECKED_CAST")
    val typed = ui as PreferenceDelegateUi.StringList<Any>

    @Suppress("UNCHECKED_CAST")
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<Any> ?: return
    val value by delegate.rememberPreferenceValue()
    val labels = typed.entryLabels.map(context::getString)
    val index = typed.entryValues.indexOfFirst { typed.serializer.serialize(it) == typed.serializer.serialize(value) }
    OverlaySpinnerPreference(
        title = context.getString(ui.title),
        items = labels.map { DropdownItem(text = it) },
        selectedIndex = index,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onSelectedIndexChange = { i ->
            typed.entryValues.getOrNull(i)?.let(delegate::setValue)
        },
        enabled = enabled,
    )
}

@Composable
private fun UniversalStringListRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.UniversalStringList<*>,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<String> ?: return
    val value by delegate.rememberPreferenceValue()
    val values = ui.entryValues()
    val labels = ui.entryLabels(context)
    val index = values.indexOf(value)
    OverlaySpinnerPreference(
        title = context.getString(ui.title),
        items = labels.map { DropdownItem(text = it.toString()) },
        selectedIndex = index,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onSelectedIndexChange = { i -> values.getOrNull(i)?.let(delegate::setValue) },
        enabled = enabled,
    )
}

@Composable
private fun EditTextRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.EditText,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<String> ?: return
    val value by delegate.rememberPreferenceValue()
    var showDialog by remember { mutableStateOf(false) }
    val summary = when {
        ui.password -> if (value.isEmpty()) context.getString(R.string.disable) else "••••••••"

        ui.summaryCountFormat != null -> {
            val count = value.lines().count { it.isNotBlank() }
            if (count == 0) context.getString(R.string.disable) else context.getString(ui.summaryCountFormat, count)
        }

        else -> value.ifEmpty { context.getString(R.string.disable) }
    }
    SettingsValueRow(
        title = context.getString(ui.title),
        value = summary,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onClick = { showDialog = true },
        holdDownState = showDialog,
        enabled = enabled,
    )
    if (showDialog) {
        TextInputDialog(
            title = context.getString(ui.title),
            initial = value,
            multiline = ui.onBindEditText != null,
            monospace = ui.onBindEditText != null,
            onDismiss = { showDialog = false },
            onConfirm = {
                delegate.setValue(it)
                showDialog = false
            },
        )
    }
}

@Composable
private fun EditTextIntRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.EditTextInt,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<Int> ?: return
    val value by delegate.rememberPreferenceValue()
    var showDialog by remember { mutableStateOf(false) }
    SettingsValueRow(
        title = context.getString(ui.title),
        value = "${value}${if (ui.unit.isBlank()) "" else " ${ui.unit}"}",
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onClick = { showDialog = true },
        holdDownState = showDialog,
        enabled = enabled,
    )
    if (showDialog) {
        TextInputDialog(
            title = context.getString(ui.title),
            initial = value.toString(),
            keyboardType = KeyboardType.Number,
            onDismiss = { showDialog = false },
            onConfirm = { text ->
                text.toIntOrNull()?.let { delegate.setValue(it.coerceIn(ui.min, ui.max)) }
                showDialog = false
            },
        )
    }
}

@Composable
private fun SeekBarRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.SeekBarInt,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<Int> ?: return
    val value by delegate.rememberPreferenceValue()
    var showDialog by remember { mutableStateOf(false) }
    val step = ui.step.coerceAtLeast(1)
    val base = if (ui.useMinAsDefault) ui.min else ui.defaultValue
    val label = if (ui.defaultLabel != null && value == base) {
        context.getString(ui.defaultLabel)
    } else {
        "${value}${if (ui.unit.isBlank()) "" else " ${ui.unit}"}"
    }
    SettingsValueRow(
        title = context.getString(ui.title),
        value = label,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onClick = { showDialog = true },
        holdDownState = showDialog,
        enabled = enabled,
    )
    if (showDialog) {
        TextInputDialog(
            title = context.getString(ui.title),
            initial = value.toString(),
            keyboardType = KeyboardType.Number,
            onDismiss = { showDialog = false },
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let { input ->
                    val offset = input.toLong() - ui.min.toLong()
                    val rounded = (ui.min.toLong() + (offset.toDouble() / step).roundToInt() * step.toLong())
                        .coerceIn(ui.min.toLong(), ui.max.toLong())
                        .toInt()
                    delegate.setValue(rounded)
                }
                showDialog = false
            },
        )
    }
}

@Composable
private fun FloatSeekBarRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.SeekBarFloat,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) as? PreferenceDelegate<Float> ?: return
    val value by delegate.rememberPreferenceValue()
    var showDialog by remember { mutableStateOf(false) }
    val step = ui.step.takeIf { it > 0f } ?: 1f
    val base = if (ui.useMinAsDefault) ui.min else ui.defaultValue
    val label = if (ui.defaultLabel != null && kotlin.math.abs(value - base) < 0.001f) {
        context.getString(ui.defaultLabel)
    } else {
        val formatted = if (step < 1f) "%.2f".format(value) else value.roundToInt().toString()
        "$formatted${if (ui.unit.isBlank()) "" else " ${ui.unit}"}"
    }
    SettingsValueRow(
        title = context.getString(ui.title),
        value = label,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        onClick = { showDialog = true },
        holdDownState = showDialog,
        enabled = enabled,
    )
    if (showDialog) {
        TextInputDialog(
            title = context.getString(ui.title),
            initial = if (step < 1f) "%.2f".format(value) else value.roundToInt().toString(),
            keyboardType = KeyboardType.Decimal,
            onDismiss = { showDialog = false },
            onConfirm = { text ->
                text.trim().replace(',', '.').toFloatOrNull()
                    ?.takeIf { it.isFinite() }
                    ?.let { input ->
                        val rounded = (ui.min + ((input - ui.min) / step).roundToInt() * step)
                            .coerceIn(ui.min, ui.max)
                        delegate.setValue(rounded)
                    }
                showDialog = false
            },
        )
    }
}

@Composable
private fun StringLikeRow(
    provider: PreferenceDelegateProvider,
    ui: PreferenceDelegateUi.StringLike,
    enabled: Boolean,
) {
    val context = LocalContext.current
    val delegate = provider.getPreferenceDelegate(ui.key) ?: return
    val summary = ui.summary?.let(context::getString) ?: delegate.getValue().toString()
    ArrowPreference(
        title = context.getString(ui.title),
        summary = summary,
        startAction = { ui.icon?.let { DialogRowIcon(it) } },
        enabled = enabled,
    )
}
