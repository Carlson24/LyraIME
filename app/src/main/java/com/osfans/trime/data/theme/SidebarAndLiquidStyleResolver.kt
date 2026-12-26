/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.TextKeyboard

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
        prefs: AppPrefs.Keyboard = AppPrefs.defaultInstance().keyboard,
    ): ResolvedSidebarStyle {
        val widthPref = prefs.sidebarWidth.getValue()
        val width = if (widthPref >= 0) widthPref / 100f else keyboard?.sidebarWidth ?: 0.15f
        val position =
            when (prefs.sidebarPosition.getValue()) {
                AppPrefs.Keyboard.SidebarPosition.FOLLOW_THEME -> keyboard?.sidebarPosition ?: "left"
                AppPrefs.Keyboard.SidebarPosition.LEFT -> "left"
                AppPrefs.Keyboard.SidebarPosition.RIGHT -> "right"
            }
        val spanRows =
            prefs.sidebarSpanRows.getValue().takeIf { it >= 0 }
                ?: keyboard?.sidebarSpanRows
                ?: 3
        val showItems =
            prefs.sidebarShowItems.getValue().takeIf { it >= 0 }
                ?: keyboard?.sidebarShowItems
                ?: 4
        val textSize =
            prefs.sidebarTextSize.getValue().takeIf { it > 0f }
                ?: keyboard?.sidebarTextSize?.takeIf { it > 0f }
                ?: theme.generalStyle.fonts.sidebar.takeIf { it > 0f }
                ?: theme.generalStyle.fonts.key
        val symbols =
            prefs.sidebarSymbols.getValue().takeIf { it.isNotBlank() }
                ?.split('|')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: keyboard?.sidebarSymbols.orEmpty()
        val roundCorner =
            prefs.sidebarRoundCorner.getValue().takeIf { it >= 0f }
                ?: theme.generalStyle.sidebarRoundCorner.takeIf { it >= 0f }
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
        theme: Theme,
        prefs: AppPrefs.Keyboard = AppPrefs.defaultInstance().keyboard,
    ): ResolvedLiquidStyle {
        val columns = prefs.liquidColumns.getValue().takeIf { it >= 0 } ?: theme.liquidKeyboard.columns
        val rows = prefs.liquidRows.getValue().takeIf { it >= 0 } ?: theme.liquidKeyboard.rows
        val bottomPadding =
            prefs.liquidBottomPadding.getValue().takeIf { it >= 0 }
                ?: theme.liquidKeyboard.bottomPadding
                ?: 0
        return ResolvedLiquidStyle(
            columns = columns.coerceAtLeast(1),
            rows = rows.coerceAtLeast(1),
            bottomPadding = bottomPadding.coerceAtLeast(0),
        )
    }
}
