/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.data.theme.model.TextKeyboard

/** Immutable snapshot of the currently applied visual theme and keyboard layout. */
data class ActiveAppearance(
    val themeId: String,
    val layoutPackageId: String,
    val theme: Theme,
    val colorScheme: ColorScheme,
    val keyboards: Map<String, TextKeyboard>,
    val keyList: KeyList,
    val liquidKeyboards: List<LiquidKeyboard.Keyboard>,
)
