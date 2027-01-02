/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.content.Context
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ime.keyboard.KeyboardPrefs.isLandscapeMode
import kotlin.math.roundToInt

object KeyboardHeightResolver {
    fun resolvePercent(
        landscape: Boolean,
        prefs: AppPrefs.Keyboard = AppPrefs.defaultInstance().keyboard,
    ): Int = (
        if (landscape) {
            prefs.keyboardHeightLandscape.getValue()
        } else {
            prefs.keyboardHeightPortrait.getValue()
        }
        ).coerceIn(
        AppPrefs.Keyboard.KEYBOARD_HEIGHT_MIN_PERCENT,
        AppPrefs.Keyboard.KEYBOARD_HEIGHT_MAX_PERCENT,
    )

    fun resolvePx(
        context: Context,
        landscape: Boolean = context.isLandscapeMode(),
        prefs: AppPrefs.Keyboard = AppPrefs.defaultInstance().keyboard,
    ): Int = computeHeightPx(
        screenHeightPx = context.resources.displayMetrics.heightPixels,
        percent = resolvePercent(landscape, prefs),
    )

    fun computeHeightPx(
        screenHeightPx: Int,
        percent: Int,
    ): Int {
        val clamped = percent.coerceIn(
            AppPrefs.Keyboard.KEYBOARD_HEIGHT_MIN_PERCENT,
            AppPrefs.Keyboard.KEYBOARD_HEIGHT_MAX_PERCENT,
        )
        return (screenHeightPx * clamped / 100f).roundToInt().coerceAtLeast(1)
    }
}
