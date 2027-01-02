/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.encodeKeyboardOrder
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun KeyboardOrderDialog(
    onDismiss: () -> Unit,
) {
    val prefs = AppPrefs.defaultInstance().keyboard
    val available = remember { ThemeManager.selectableKeyboardNames }
    val order = remember { mutableStateListOf(*available.toTypedArray()) }
    fun move(from: Int, to: Int) {
        if (to !in order.indices || from !in order.indices) return
        val item = order.removeAt(from)
        order.add(to, item)
    }
    fun save() {
        prefs.keyboardOrder.setValue(
            encodeKeyboardOrder(order.filter { it in available }),
        )
        onDismiss()
    }

    OverlayDialog(
        show = true,
        title = stringResource(R.string.keyboard_order),
        summary = stringResource(R.string.keyboard_order_summary),
        onDismissRequest = onDismiss,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(order) { index, id ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val name = ThemeManager.getKeyboard(id)?.name?.takeIf { it.isNotBlank() } ?: id
                    Text(
                        text = name,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "↑",
                        onClick = { move(index, index - 1) },
                        enabled = index > 0,
                    )
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        text = "↓",
                        onClick = { move(index, index + 1) },
                        enabled = index < order.lastIndex,
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(
                text = stringResource(R.string.keyboard_order_reset),
                onClick = {
                    prefs.keyboardOrder.setValue("")
                    onDismiss()
                },
                modifier = Modifier.weight(1f),
            )
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = ::save,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
