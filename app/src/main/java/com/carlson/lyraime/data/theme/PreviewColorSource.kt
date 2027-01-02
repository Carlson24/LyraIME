/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.annotation.ColorInt
import androidx.collection.LruCache
import androidx.core.math.MathUtils
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.util.ColorUtils

/** Isolated color resolver for theme-editor previews; does not touch [ColorManager]. */
class PreviewColorSource(
    private val theme: Theme,
    scheme: ColorScheme,
    private val themeId: String,
) : ThemeColorSource {
    private val colorResolver = ColorResolver(theme, scheme)
    private val colorCache = LruCache<String, Int>(128)
    private val keyStyleCache = mutableMapOf<String, ResolvedKeyColors>()
    private val drawableLoader = ThemeDrawableLoader().apply { init() }
    private val backgroundFolder get() = theme.generalStyle.backgroundFolder

    private fun isColorResolvable(key: String): Boolean = colorResolver.isResolvable(key)

    @ColorInt
    private fun resolveColor(key: String): Int = colorCache.get(key) ?: run {
        val color =
            try {
                val value = colorResolver.resolveTarget(key)
                if (SUPPORTED_IMAGE_FORMATS.any { value.endsWith(it, ignoreCase = true) }) {
                    throw IllegalArgumentException("Color key '$key' resolved to image file '$value'")
                }
                ColorUtils.parseColor(value)
            } catch (_: IllegalArgumentException) {
                try {
                    ColorUtils.parseColor(key)
                } catch (_: IllegalArgumentException) {
                    Color.TRANSPARENT
                }
            }
        colorCache.put(key, color)
        color
    }

    override fun resolveKeyStyle(styleName: String, click: ActionValue?): ResolvedKeyColors {
        val effectiveStyle =
            KeyStyleResolver.resolveEffectiveStyleName(
                styleName,
                click,
                theme.keyStyles,
                ThemeBuiltinKeyStyles.parents,
            )
        val cacheKey = effectiveStyle.ifEmpty { "default" }
        keyStyleCache[cacheKey]?.let { return it }
        val result = KeyStyleResolver.resolve(
            cacheKey,
            theme.keyStyles,
            ThemeBuiltinKeyStyles.parents,
            ::isColorResolvable,
        )
        keyStyleCache[cacheKey] = result
        return result
    }

    override fun getColor(key: String): Int = resolveColor(key)

    override fun getDrawable(key: String): Drawable? = try {
        drawableLoader.resolveDrawable(colorResolver, themeId, backgroundFolder, key)
    } catch (_: Exception) {
        null
    }

    override fun getDecorDrawable(
        colorKey: String,
        borderColorKey: String?,
        borderPx: Int,
        cornerRadius: Float,
        alpha: Int,
    ): Drawable? = when (val drawable = getDrawable(colorKey)) {
        is GradientDrawable ->
            drawable.also {
                it.cornerRadius = cornerRadius
                it.alpha = MathUtils.clamp(alpha, 0, 255)
                if (!borderColorKey.isNullOrEmpty()) {
                    try {
                        it.setStroke(borderPx, getColor(borderColorKey))
                    } catch (_: Exception) {
                    }
                }
            }

        else -> drawable?.also { it.alpha = MathUtils.clamp(alpha, 0, 255) }
    }
}
