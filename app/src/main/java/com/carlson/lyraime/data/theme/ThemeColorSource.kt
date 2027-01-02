/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.graphics.drawable.Drawable
import com.carlson.lyraime.data.theme.model.ActionValue

/** Color/style resolution used by keyboard rendering, runtime or preview. */
interface ThemeColorSource {
    fun resolveKeyStyle(styleName: String, click: ActionValue? = null): ResolvedKeyColors

    fun getColor(key: String): Int

    fun getDrawable(key: String): Drawable?

    fun getDecorDrawable(
        colorKey: String,
        borderColorKey: String? = null,
        borderPx: Int = 0,
        cornerRadius: Float = 0f,
        alpha: Int = 255,
    ): Drawable?
}

object RuntimeThemeColorSource : ThemeColorSource {
    override fun resolveKeyStyle(styleName: String, click: ActionValue?): ResolvedKeyColors = ColorManager.resolveKeyStyle(styleName, click)

    override fun getColor(key: String): Int = ColorManager.getColor(key)

    override fun getDrawable(key: String): Drawable? = ColorManager.getDrawable(key)

    override fun getDecorDrawable(
        colorKey: String,
        borderColorKey: String?,
        borderPx: Int,
        cornerRadius: Float,
        alpha: Int,
    ): Drawable? = ColorManager.getDecorDrawable(colorKey, borderColorKey, borderPx, cornerRadius, alpha)
}
