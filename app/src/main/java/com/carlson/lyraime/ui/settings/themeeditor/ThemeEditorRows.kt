/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.themeeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.ColorResolver
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.ui.compose.components.SettingsValueRow
import com.carlson.lyraime.ui.settings.SingleChoiceDialog
import com.carlson.lyraime.ui.settings.TextInputDialog
import com.carlson.lyraime.util.ColorUtils
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun resolvePreviewSwatch(
    theme: Theme,
    scheme: ColorScheme,
    value: String,
): Int? {
    if (value.isBlank()) return null
    val resolver = ColorResolver(theme, scheme)
    val target = runCatching { resolver.resolveTarget(value) }.getOrNull() ?: value
    return runCatching { ColorUtils.parseColor(target) }.getOrNull()
}

@Composable
internal fun SwatchBox(color: Int?) {
    Box(
        modifier = Modifier
            .padding(end = 12.dp)
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (color == null) Color.Transparent else Color(color))
            .border(1.dp, MiuixTheme.colorScheme.dividerLine, RoundedCornerShape(6.dp)),
    )
}

@Composable
internal fun EditorTextRow(
    title: String,
    value: String,
    emptyTextRes: Int = R.string.theme_editor_unset,
    multiline: Boolean = false,
    onChange: (String) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val emptyText = stringResource(emptyTextRes)
    val displayValue = value.ifBlank { emptyText }.let { text ->
        if (multiline) {
            text.replace("\r\n", "\n").replace('\r', '\n').replace("\n", " / ")
        } else {
            text
        }
    }
    SettingsValueRow(
        title = title,
        value = displayValue,
        onClick = { show = true },
        holdDownState = show,
    )
    if (show) {
        TextInputDialog(
            title = title,
            initial = value,
            multiline = multiline,
            onDismiss = { show = false },
            onConfirm = {
                onChange(it)
                show = false
            },
        )
    }
}

@Composable
internal fun EditorColorRow(
    title: String,
    value: String,
    swatch: Int?,
    emptyTextRes: Int = R.string.theme_editor_auto_inherit,
    onChange: (String) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val emptyText = stringResource(emptyTextRes)
    SettingsValueRow(
        title = title,
        value = value.ifBlank { emptyText },
        startAction = { SwatchBox(swatch) },
        onClick = { show = true },
        holdDownState = show,
    )
    if (show) {
        TextInputDialog(
            title = title,
            initial = value,
            onDismiss = { show = false },
            onConfirm = {
                onChange(it)
                show = false
            },
        )
    }
}

@Composable
internal fun EditorFloatRow(
    title: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val display = if (value == value.toLong().toFloat()) value.toLong().toString() else value.toString()
    SettingsValueRow(
        title = title,
        value = display,
        onClick = { show = true },
        holdDownState = show,
    )
    if (show) {
        TextInputDialog(
            title = title,
            initial = display,
            keyboardType = KeyboardType.Decimal,
            onDismiss = { show = false },
            onConfirm = { text ->
                text.trim().toFloatOrNull()?.let(onChange)
                show = false
            },
        )
    }
}

@Composable
internal fun EditorIntRow(
    title: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    SettingsValueRow(
        title = title,
        value = value.toString(),
        onClick = { show = true },
        holdDownState = show,
    )
    if (show) {
        TextInputDialog(
            title = title,
            initial = value.toString(),
            keyboardType = KeyboardType.Number,
            onDismiss = { show = false },
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let(onChange)
                show = false
            },
        )
    }
}

@Composable
internal fun EditorChoiceRow(
    title: String,
    value: String,
    options: List<String>,
    labels: List<String> = options,
    onSelect: (Int) -> Unit,
    emptyTextRes: Int = R.string.theme_editor_unset,
) {
    var show by remember { mutableStateOf(false) }
    val emptyText = stringResource(emptyTextRes)
    val selectedIndex = options.indexOf(value)
    SettingsValueRow(
        title = title,
        value = labels.getOrNull(selectedIndex) ?: value.ifBlank { emptyText },
        onClick = { show = true },
        holdDownState = show,
    )
    if (show) {
        SingleChoiceDialog(
            title = title,
            items = labels,
            selectedIndex = selectedIndex,
            onDismiss = { show = false },
            onSelect = { index ->
                if (index in options.indices) onSelect(index)
                show = false
            },
        )
    }
}
