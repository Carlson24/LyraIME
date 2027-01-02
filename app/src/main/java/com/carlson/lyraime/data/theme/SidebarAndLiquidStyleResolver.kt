/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.model.TextKeyboard

data class ResolvedSidebarStyle(
    val widthRatio: Float,
    val position: String,
    val spanRows: Int,
    val showItems: Int,
    val textSize: Float,
    val symbols: List<String>,
    val roundCorner: Float?,
)

object SidebarStyleResolver {
    fun resolve(
        theme: Theme,
        keyboard: TextKeyboard?,
    ): ResolvedSidebarStyle {
        val width = keyboard?.sidebarWidth ?: 0.15f
        val position = keyboard?.sidebarPosition?.ifBlank { "left" } ?: "left"
        val spanRows = keyboard?.sidebarSpanRows ?: 3
        val showItems = keyboard?.sidebarShowItems ?: 4
        val textSize =
            keyboard?.sidebarTextSize?.takeIf { it > 0f }
                ?: theme.generalStyle.fonts.sidebar.takeIf { it > 0f }
                ?: theme.generalStyle.fonts.key
        val symbols = keyboard?.sidebarSymbols.orEmpty()
        val roundCorner = keyboard?.sidebarRoundCorner?.takeIf { it >= 0f }
        return ResolvedSidebarStyle(
            widthRatio = width,
            position = position,
            spanRows = spanRows,
            showItems = showItems,
            textSize = textSize,
            symbols = symbols,
            roundCorner = roundCorner,
        )
    }
}

data class ResolvedLiquidStyle(
    val columns: Int,
    val rows: Int,
    val bottomPadding: Int,
)

object LiquidStyleResolver {
    fun resolve(
        prefs: AppPrefs.Keyboard = AppPrefs.defaultInstance().keyboard,
    ): ResolvedLiquidStyle = ResolvedLiquidStyle(
        columns = prefs.liquidColumns.getValue().coerceAtLeast(1),
        rows = prefs.liquidRows.getValue().coerceAtLeast(1),
        bottomPadding = prefs.liquidBottomPadding.getValue().coerceAtLeast(0),
    )
}
