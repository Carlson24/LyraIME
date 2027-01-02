/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.main.settings

import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.LifecycleCoroutineScope
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ui.common.pickSingle

object ColorPickerDialog {
    fun build(
        scope: LifecycleCoroutineScope,
        context: Context,
        afterConfirm: (suspend () -> Unit)? = null,
    ): AlertDialog {
        val presetSchemes = ThemeManager.activeTheme.colorSchemes
        val currentScheme = ColorManager.activeColorScheme
        val currentIndex = presetSchemes.indexOfFirst { it.id == currentScheme.id }
        return context.pickSingle(
            scope = scope,
            title = R.string.normal_mode_color,
            items = presetSchemes.map { it.name.ifEmpty { it.id } }.toTypedArray(),
            selectedIndex = currentIndex,
            emptyMessage = R.string.no_color_to_select,
            onSelect = { index ->
                afterConfirm?.invoke()
                if (index != currentIndex) {
                    ColorManager.setColorScheme(presetSchemes[index])
                }
            },
        )
    }
}
