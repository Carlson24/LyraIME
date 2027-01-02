/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.ui.compose.theme.TrimeUiFontFamily
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ConfirmDialog(
    title: String,
    message: String? = null,
    confirmText: String? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        summary = message,
        onDismissRequest = onDismiss,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = confirmText ?: stringResource(android.R.string.ok),
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}

@Composable
fun SingleChoiceDialog(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        summary = if (items.isEmpty()) stringResource(R.string.no_items) else null,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (items.isNotEmpty()) {
                val state = rememberLazyListState()
                LazyColumn(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = dialogListMaxHeight()),
                ) {
                    itemsIndexed(items) { index, item ->
                        RadioButtonPreference(
                            title = item,
                            selected = index == selectedIndex,
                            onClick = {
                                onSelect(index)
                                onDismiss()
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = androidx.compose.ui.res.stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    multiline: Boolean = false,
    monospace: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val state = rememberTextFieldState(initial)
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(
                state = state,
                label = title,
                lineLimits = if (multiline) {
                    TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8)
                } else {
                    TextFieldLineLimits.SingleLine
                },
                textStyle = if (monospace) TextStyle(fontFamily = TrimeUiFontFamily) else MiuixTheme.textStyles.main,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = { onConfirm(state.text.toString()) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
fun MultiChoiceDialog(
    title: String,
    items: List<String>,
    checked: BooleanArray,
    onDismiss: () -> Unit,
    onConfirm: (BooleanArray) -> Unit,
    highlightedIndices: Set<Int> = emptySet(),
    highlightLabel: String? = null,
) {
    val checkedState = remember {
        mutableStateListOf(*Array(items.size) { checked.getOrElse(it) { false } })
    }
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (items.isNotEmpty()) {
                val state = rememberLazyListState()
                LazyColumn(
                    state = state,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = dialogListMaxHeight()),
                ) {
                    itemsIndexed(items) { index, item ->
                        val highlighted = index in highlightedIndices
                        val highlightColor = MiuixTheme.colorScheme.primary
                        top.yukonga.miuix.kmp.preference.CheckboxPreference(
                            title = item,
                            checked = checkedState.getOrElse(index) { false },
                            onCheckedChange = { checkedState[index] = it },
                            modifier = if (highlighted) {
                                Modifier
                                    .fillMaxWidth()
                                    .background(MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
                            } else {
                                Modifier
                            },
                            titleColor = BasicComponentDefaults.titleColor(
                                color = if (highlighted) highlightColor else MiuixTheme.colorScheme.onBackground,
                            ),
                            summary = if (highlighted) highlightLabel else null,
                            summaryColor = BasicComponentDefaults.summaryColor(color = highlightColor),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = { onConfirm(checkedState.toBooleanArray()) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun dialogListMaxHeight(): Dp {
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    return (windowHeight - 200.dp).coerceIn(120.dp, 448.dp)
}

@Composable
fun ProgressDialog(
    title: String,
    message: String,
    progress: Float?,
    onCancel: (() -> Unit)? = null,
    cancelling: Boolean = false,
) {
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (message.isNotEmpty()) {
                Text(message)
                Spacer(Modifier.height(12.dp))
            }
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), progress = progress)
            if (onCancel != null) {
                Spacer(Modifier.height(12.dp))
                TextButton(
                    text = stringResource(if (cancelling) R.string.cancelling else android.R.string.cancel),
                    onClick = onCancel,
                    enabled = !cancelling,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
