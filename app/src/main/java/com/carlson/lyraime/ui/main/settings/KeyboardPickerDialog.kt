/*
 * SPDX-FileCopyrightText: 2025 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.main.settings

import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.LifecycleCoroutineScope
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ui.common.pickSingle

object KeyboardPickerDialog {
    fun build(
        scope: LifecycleCoroutineScope,
        context: Context,
        afterConfirm: (suspend () -> Unit)? = null,
        onSelectKeyboard: (String) -> Unit = {},
    ): AlertDialog {
        val allIds = ThemeManager.keyboardNames
        val dynamicTargets =
            allIds
                .asSequence()
                .mapNotNull { ThemeManager.getKeyboard(it) }
                .flatMap { it.rows.asSequence() }
                .flatMap { it.keys.asSequence() }
                .map { it.dynamic }
                .filter { it.isNotEmpty() && it != ".original" }
                .toSet()
        val ids = allIds.filterNot { it in dynamicTargets }
        val items = ids.map { ThemeManager.getKeyboard(it)?.name ?: it }.toTypedArray()
        return context.pickSingle(
            scope = scope,
            title = R.string.keyboard_layout,
            items = items,
            selectedIndex = -1,
            emptyMessage = R.string.no_keyboard_to_select,
            onSelect = { index ->
                afterConfirm?.invoke()
                onSelectKeyboard(ids[index])
            },
        )
    }
}
