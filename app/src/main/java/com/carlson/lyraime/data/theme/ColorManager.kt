/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.annotation.ColorInt
import androidx.collection.LruCache
import androidx.core.math.MathUtils
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.util.ColorUtils
import com.carlson.lyraime.util.WeakHashSet
import com.carlson.lyraime.util.isNightMode
import timber.log.Timber

data class ResolvedKeyColors(
    val back: String,
    val text: String,
    val symbol: String,
    val border: String,
    val pressedBack: String,
    val pressedText: String,
    val pressedSymbol: String,
    val offBack: String,
    val offText: String,
    val offSymbol: String,
    val onBack: String,
    val onText: String,
    val onSymbol: String,
)

object ColorManager {
    data class BitmapCacheStats(
        val bytes: Long,
        val entryCount: Int,
    )

    private lateinit var theme: Theme
    private var activeThemeId: String = ""
    private var prefs: ThemePrefs? = null
    private var isNightMode = false

    private val colorCache = LruCache<String, Int>(128)
    private val keyStyleCache = mutableMapOf<String, ResolvedKeyColors>()
    private val drawableLoader = ThemeDrawableLoader()

    private var colorResolver: ColorResolver? = null

    private lateinit var _activeColorScheme: ColorScheme

    var activeColorScheme: ColorScheme
        get() = _activeColorScheme
        private set(value) {
            applyColorScheme(value)
        }

    val activeColorSchemeOrNull: ColorScheme?
        get() = if (::_activeColorScheme.isInitialized) _activeColorScheme else null

    private val backgroundFolder get() = theme.generalStyle.backgroundFolder

    fun bitmapCacheStats(): BitmapCacheStats? = drawableLoader.stats()

    fun interface OnColorChangeListener {
        fun onColorChange(theme: Theme)
    }

    private val onChangeListeners = WeakHashSet<OnColorChangeListener>()

    fun addOnChangedListener(listener: OnColorChangeListener) {
        onChangeListeners.add(listener)
    }

    fun removeOnChangedListener(listener: OnColorChangeListener) {
        onChangeListeners.remove(listener)
    }

    private fun fireChange() {
        onChangeListeners.forEach { it.onColorChange(theme) }
    }

    fun bindPrefs(themePrefs: ThemePrefs) {
        prefs = themePrefs
    }

    private fun applyColorScheme(
        scheme: ColorScheme,
        forceFire: Boolean = false,
    ) {
        val old = if (::_activeColorScheme.isInitialized) _activeColorScheme else null
        _activeColorScheme = scheme
        colorResolver = if (::theme.isInitialized) ColorResolver(theme, scheme) else null
        if (old != scheme) {
            keyStyleCache.clear()
            if (forceFire || old != null) fireChange()
        } else if (forceFire) {
            keyStyleCache.clear()
            fireChange()
        }
    }

    fun init(configuration: Configuration) {
        isNightMode = configuration.isNightMode()
        drawableLoader.init()
        applyColorScheme(evaluateActiveColorScheme())
    }

    fun refreshColorScheme() {
        if (!::theme.isInitialized) return
        colorCache.evictAll()
        applyColorScheme(evaluateActiveColorScheme())
    }

    fun onSystemNightModeChange(isNight: Boolean) {
        isNightMode = isNight
        colorCache.evictAll()
        applyColorScheme(evaluateActiveColorScheme())
    }

    private fun evaluateActiveColorScheme(): ColorScheme {
        val themePrefs = prefs
        val normalModeColor = themePrefs?.normalModeColor?.getValue() ?: "default"
        val followSystemDayNight = themePrefs?.followSystemDayNight?.getValue() ?: false
        return ColorSchemeSelector.evaluate(
            theme = theme,
            normalModeColor = normalModeColor,
            followSystemDayNight = followSystemDayNight,
            night = isNightMode,
        )
    }

    /** 每次切换主题后，都要调用此函数，初始化配色 */
    fun switchTheme(
        theme: Theme,
        themeId: String,
        suppressFireChange: Boolean = false,
    ) {
        drawableLoader.evictAll()
        colorCache.evictAll()
        keyStyleCache.clear()
        this.theme = theme
        activeThemeId = themeId
        val scheme = evaluateActiveColorScheme()
        _activeColorScheme = scheme
        colorResolver = ColorResolver(theme, scheme)
        if (!suppressFireChange) {
            keyStyleCache.clear()
            fireChange()
        }
    }

    fun setColorScheme(scheme: ColorScheme) {
        colorCache.evictAll()
        applyColorScheme(scheme)
        prefs?.normalModeColor?.setValue(scheme.id)
    }

    @ColorInt
    private fun resolveColor(key: String): Int = colorCache.get(key) ?: run {
        val resolver = colorResolver
        val color =
            try {
                if (resolver == null) throw IllegalArgumentException("Color resolver not initialized")
                val value = resolver.resolveTarget(key)
                if (SUPPORTED_IMAGE_FORMATS.any { value.endsWith(it, ignoreCase = true) }) {
                    throw IllegalArgumentException(
                        "Color key '$key' resolved to image file '$value' - use a color, not an image",
                    )
                }
                ColorUtils.parseColor(value)
            } catch (e: IllegalArgumentException) {
                if (e.message?.contains("image file") == true) throw e
                try {
                    ColorUtils.parseColor(key)
                } catch (_: IllegalArgumentException) {
                    Timber.w(e, "Color key '$key' not resolved, falling back to transparent")
                    Color.TRANSPARENT
                }
            }
        colorCache.put(key, color)
        color
    }

    private fun resolveDrawable(key: String): Drawable? {
        val resolver = colorResolver ?: return null
        return drawableLoader.resolveDrawable(resolver, activeThemeId, backgroundFolder, key)
    }

    private fun isColorResolvable(key: String): Boolean = colorResolver?.isResolvable(key) ?: false

    fun resolveKeyStyle(
        styleName: String,
        click: ActionValue? = null,
    ): ResolvedKeyColors {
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

    @ColorInt
    fun getColor(key: String): Int = resolveColor(key)

    fun getDrawable(key: String): Drawable? = resolveDrawable(key)

    fun getDecorDrawable(
        colorKey: String,
        borderColorKey: String? = null,
        borderPx: Int = 0,
        cornerRadius: Float = 0f,
        alpha: Int = 255,
    ): Drawable? = when (val drawable = getDrawable(colorKey)) {
        is GradientDrawable ->
            drawable.also {
                it.cornerRadius = cornerRadius
                it.alpha = MathUtils.clamp(alpha, 0, 255)
                if (!borderColorKey.isNullOrEmpty()) {
                    try {
                        val borderColor = getColor(borderColorKey)
                        it.setStroke(borderPx, borderColor)
                    } catch (_: Exception) {
                    }
                }
            }

        else -> drawable?.also { it.alpha = MathUtils.clamp(alpha, 0, 255) }
    }
}
