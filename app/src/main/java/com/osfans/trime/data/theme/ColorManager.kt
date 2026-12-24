// SPDX-FileCopyrightText: 2015 - 2024 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.data.theme

import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.NinePatch
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.NinePatchDrawable
import androidx.annotation.ColorInt
import androidx.collection.LruCache
import androidx.core.graphics.drawable.toDrawable
import androidx.core.math.MathUtils
import com.caverock.androidsvg.SVG
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.theme.model.ColorScheme
import com.osfans.trime.data.theme.model.KeyStyle
import com.osfans.trime.util.ColorUtils
import com.osfans.trime.util.NinePatchBitmapFactory
import com.osfans.trime.util.WeakHashSet
import com.osfans.trime.util.isNightMode
import timber.log.Timber
import java.io.FileInputStream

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
    private val prefs = ThemeManager.prefs
    private var normalModeColor by prefs.normalModeColor
    private val followSystemDayNight by prefs.followSystemDayNight
    private val backgroundFolder get() = theme.generalStyle.backgroundFolder

    private var isNightMode = false

    private val colorCache = LruCache<String, Int>(128)
    private val keyStyleCache = mutableMapOf<String, ResolvedKeyColors>()

    private lateinit var _activeColorScheme: ColorScheme

    var activeColorScheme: ColorScheme
        get() = _activeColorScheme
        private set(value) {
            if (this::_activeColorScheme.isInitialized && _activeColorScheme == value) return
            _activeColorScheme = value
            keyStyleCache.clear()
            fireChange()
        }

    private val builtinFallbackColors =
        mapOf(
            "candidate_text_color" to "text_color",
            "comment_text_color" to "candidate_text_color",
            "border_color" to "back_color",
            "candidate_separator_color" to "border_color",
            "candidate_separator_color_unrolled" to "candidate_separator_color",
            "hilited_text_color" to "text_color",
            "hilited_back_color" to "back_color",
            "hilited_candidate_text_color" to "hilited_text_color",
            "hilited_candidate_back_color" to "hilited_back_color",
            "hilited_candidate_button_color" to "hilited_candidate_back_color",
            "hilited_label_color" to "hilited_candidate_text_color",
            "hilited_comment_text_color" to "comment_text_color",
            "hilited_key_back_color" to "hilited_candidate_back_color",
            "hilited_key_text_color" to "hilited_candidate_text_color",
            "hilited_key_symbol_color" to "hilited_comment_text_color",
            "hilited_off_key_back_color" to "hilited_key_back_color",
            "hilited_on_key_back_color" to "hilited_key_back_color",
            "hilited_off_key_text_color" to "hilited_key_text_color",
            "hilited_on_key_text_color" to "hilited_key_text_color",
            "key_back_color" to "back_color",
            "key_border_color" to "border_color",
            "key_shadow_color" to "shadow_color",
            "key_text_color" to "candidate_text_color",
            "key_symbol_color" to "comment_text_color",
            "label_color" to "candidate_text_color",
            "off_key_back_color" to "key_back_color",
            "off_key_text_color" to "key_text_color",
            "on_key_back_color" to "hilited_key_back_color",
            "on_key_text_color" to "hilited_key_text_color",
            "popup_back_color" to "key_back_color",
            "popup_text_color" to "key_text_color",
            "hilited_popup_back_color" to "hilited_key_back_color",
            "hilited_popup_text_color" to "hilited_key_text_color",
            "shadow_color" to "border_color",
            "root_background" to "back_color",
            "candidate_background" to "back_color",
            "keyboard_back_color" to "border_color",
            "keyboard_background" to "keyboard_back_color",
            "liquid_keyboard_background" to "keyboard_back_color",
            "liquid_keyboard_board" to "key_border_color",
            "liquid_keyboard_divider_color" to "candidate_separator_color",
            "text_back_color" to "back_color",
            "long_text_color" to "key_text_color",
            "long_text_back_color" to "key_back_color",
            "clipboard_category_back_color" to "key_back_color",
            "clipboard_category_selected_back_color" to "hilited_candidate_back_color",
            "clipboard_category_selected_text_color" to "hilited_candidate_text_color",
            "clipboard_entry_back_color" to "key_back_color",
            "hilited_clipboard_entry_back_color" to "hilited_candidate_back_color",
            "clipboard_checkbox_color" to "key_text_color",
            "candidate_border_color" to "border_color",
            "off_key_symbol_color" to "key_symbol_color",
            "on_key_symbol_color" to "hilited_key_symbol_color",
            "hilited_off_key_symbol_color" to "hilited_key_symbol_color",
            "hilited_on_key_symbol_color" to "hilited_key_symbol_color",
            "sidebar_back_color" to "key_back_color",
            "sidebar_hilited_back_color" to "hilited_key_back_color",
            "sidebar_text_color" to "key_text_color",
            "sidebar_border_color" to "key_border_color",
            "sidebar_spacing_color" to "key_border_color",
        )

    private val defaultKeyColors =
        ResolvedKeyColors(
            back = "key_back_color",
            text = "key_text_color",
            symbol = "key_symbol_color",
            border = "key_border_color",
            pressedBack = "hilited_key_back_color",
            pressedText = "hilited_key_text_color",
            pressedSymbol = "hilited_key_symbol_color",
            offBack = "off_key_back_color",
            offText = "off_key_text_color",
            offSymbol = "off_key_symbol_color",
            onBack = "on_key_back_color",
            onText = "on_key_text_color",
            onSymbol = "on_key_symbol_color",
        )

    private var bitmapCache: LruCache<String, Bitmap>? = null
    private var gradientDrawableCache: LruCache<Int, GradientDrawable>? = null

    fun bitmapCacheStats(): BitmapCacheStats? {
        val cache = bitmapCache ?: return null
        return BitmapCacheStats(
            bytes = cache.size().toLong().coerceAtLeast(0L) * 1024L,
            entryCount = cache.snapshot().size,
        )
    }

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

    private fun colorScheme(id: String): ColorScheme? = theme.colorSchemes.find { it.id == id }

    fun init(configuration: Configuration) {
        isNightMode = configuration.isNightMode()
        activeColorScheme = evaluateActiveColorScheme()

        val maxMemory = Runtime.getRuntime().maxMemory() / 1024
        val cacheSize = maxMemory / 8
        bitmapCache =
            object : LruCache<String, Bitmap>(cacheSize.toInt()) {
                override fun sizeOf(
                    key: String,
                    value: Bitmap,
                ): Int = value.byteCount / 1024
            }
        gradientDrawableCache =
            object : LruCache<Int, GradientDrawable>(32) {}
    }

    fun onSystemNightModeChange(isNight: Boolean) {
        isNightMode = isNight
        colorCache.evictAll()
        activeColorScheme = evaluateActiveColorScheme()
    }

    private fun defaultSchemeForMode(night: Boolean): ColorScheme? {
        val want = if (night) "dark" else "light"
        val configuredId = if (night) theme.appearance.dark else theme.appearance.light
        if (configuredId.isNotEmpty()) {
            colorScheme(configuredId)?.let { return it }
        }
        val base = colorScheme(normalModeColor) ?: colorScheme("default") ?: theme.colorSchemes.firstOrNull() ?: return null
        val baseAppearance = base.appearance.lowercase()
        if (baseAppearance == want) return base
        if (baseAppearance.isNotEmpty() && baseAppearance != want) {
            base.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(it) }?.let { return it }
        }
        base.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(it) }?.let { pair ->
            if (pair.appearance.equals(want, ignoreCase = true)) return pair
        }
        return base
    }

    private fun schemeForMode(
        scheme: ColorScheme,
        night: Boolean,
    ): ColorScheme? {
        val want = if (night) "dark" else "light"
        val appearance = scheme.appearance.lowercase()
        if (appearance == want) return scheme
        if (appearance.isNotEmpty() && appearance != want) {
            scheme.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(it) }?.let { return it }
            defaultSchemeForMode(night)?.let { return it }
        }
        val pair = scheme.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(it) }
        if (pair != null && pair.appearance.equals(want, ignoreCase = true)) return pair
        return null
    }

    private fun evaluateActiveColorScheme(): ColorScheme {
        val selected = if (followSystemDayNight) {
            val userScheme = colorScheme(normalModeColor)
            val defaultModeScheme = defaultSchemeForMode(isNightMode)
            if (userScheme != null) {
                schemeForMode(userScheme, isNightMode) ?: defaultModeScheme ?: userScheme
            } else {
                defaultModeScheme
            }
        } else {
            colorScheme(normalModeColor)
        }
        return selected ?: colorScheme("default") ?: theme.colorSchemes.firstOrNull() ?: ColorScheme("default")
    }

    /** 每次切换主题后，都要调用此函数，初始化配色 */
    fun switchTheme(
        theme: Theme,
        suppressFireChange: Boolean = false,
    ) {
        bitmapCache?.evictAll()
        gradientDrawableCache?.evictAll()
        colorCache.evictAll()
        keyStyleCache.clear()
        this.theme = theme
        if (suppressFireChange) {
            _activeColorScheme = evaluateActiveColorScheme()
        } else {
            activeColorScheme = evaluateActiveColorScheme()
        }
    }

    fun setColorScheme(scheme: ColorScheme) {
        colorCache.evictAll()
        activeColorScheme = scheme
        normalModeColor = scheme.id
    }

    private fun paletteValue(token: String): String? {
        val paletteName = activeColorScheme.palette
        if (paletteName.isEmpty()) return null
        val palette = theme.palettes[paletteName] ?: return null
        return palette[token]
    }

    @ColorInt
    private fun resolveColor(key: String): Int = colorCache.get(key) ?: run {
        val color =
            try {
                resolveValue(key) { value ->
                    if (SUPPORTED_IMG_FORMATS.any { value.endsWith(it, ignoreCase = true) }) {
                        throw IllegalArgumentException(
                            "Color key '$key' resolved to image file '$value' - use a color, not an image",
                        )
                    }
                    ColorUtils.parseColor(value)
                }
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
        val drawable =
            try {
                resolveValue(key) { value ->
                    parseDrawable(value)
                }
            } catch (_: IllegalArgumentException) {
                parseDrawable(key)
            }
        return drawable
    }

    private inline fun <T> resolveValue(
        key: String,
        parser: (String) -> T,
    ): T {
        var currentKey = key
        val visited = mutableSetOf<String>()

        while (true) {
            if (!visited.add(currentKey)) {
                throw IllegalArgumentException("Color reference cycle at '$currentKey'")
            }
            val target = activeColorScheme.colors[currentKey]
            if (!target.isNullOrEmpty()) {
                paletteValue(target)?.let { return parser(it) }
                if (activeColorScheme.colors.containsKey(target) ||
                    builtinFallbackColors.containsKey(target)
                ) {
                    currentKey = target
                    continue
                }
                return parser(target)
            }
            paletteValue(currentKey)?.let { return parser(it) }
            val fallback = builtinFallbackColors[currentKey]
            if (!fallback.isNullOrEmpty()) {
                currentKey = fallback
                continue
            }
            throw IllegalArgumentException("$key not found")
        }
    }

    private fun isColorResolvable(key: String): Boolean {
        if (key.isEmpty()) return false
        if (activeColorScheme.colors.containsKey(key)) return true
        if (paletteValue(key) != null) return true
        if (builtinFallbackColors.containsKey(key)) return true
        if (key.startsWith("#") || key.startsWith("0x") || key.startsWith("0X")) return true
        if (SUPPORTED_IMG_FORMATS.any { key.endsWith(it, ignoreCase = true) }) return true
        return false
    }

    private fun pickRole(
        override: String,
        base: String,
    ): String = if (override.isNotEmpty() && isColorResolvable(override)) override else base

    private fun mergeKeyStyle(
        base: ResolvedKeyColors,
        style: KeyStyle,
    ): ResolvedKeyColors = base.copy(
        back = pickRole(style.back, base.back),
        text = pickRole(style.text, base.text),
        symbol = pickRole(style.symbol, base.symbol),
        border = pickRole(style.border, base.border),
        pressedBack = pickRole(style.pressedBack, base.pressedBack),
        pressedText = pickRole(style.pressedText, base.pressedText),
        pressedSymbol = pickRole(style.pressedSymbol, base.pressedSymbol),
        offBack = pickRole(style.offBack, base.offBack),
        offText = pickRole(style.offText, base.offText),
        offSymbol = pickRole(style.offSymbol, base.offSymbol),
        onBack = pickRole(style.onBack, base.onBack),
        onText = pickRole(style.onText, base.onText),
        onSymbol = pickRole(style.onSymbol, base.onSymbol),
    )

    fun resolveKeyStyle(styleName: String): ResolvedKeyColors {
        val cacheKey = styleName.ifEmpty { "default" }
        keyStyleCache[cacheKey]?.let { return it }

        val keyStyles = theme.keyStyles
        val chain = mutableListOf<KeyStyle>()
        var currentName = cacheKey
        val seen = mutableSetOf<String>()
        while (true) {
            if (!seen.add(currentName)) {
                throw IllegalArgumentException("Key style inheritance cycle at '$currentName'")
            }
            val style = keyStyles[currentName] ?: break
            chain.add(style)
            currentName = style.extends
            if (currentName.isEmpty()) break
        }
        if (chain.isEmpty() && cacheKey != "default") {
            keyStyles["default"]?.let { chain.add(it) }
        }

        var result = defaultKeyColors
        for (style in chain.reversed()) {
            result = mergeKeyStyle(result, style)
        }
        keyStyleCache[cacheKey] = result
        return result
    }

    private fun parseDrawable(value: String): Drawable? {
        if (value.isEmpty()) return null
        if (SUPPORTED_IMG_FORMATS.any { value.endsWith(it) }) {
            val path = resolveImageFilePath(value)
            if (value.endsWith(".svg")) {
                val bitmap =
                    bitmapCache?.get(path)
                        ?: loadSvgBitmap(path)?.also {
                            bitmapCache?.put(path, it)
                        } ?: return null
                return bitmap.toDrawable(Resources.getSystem())
            }
            val bitmap =
                bitmapCache?.get(path)
                    ?: BitmapFactory.decodeFile(path)?.also {
                        bitmapCache?.put(path, it)
                    } ?: return null
            if (path.endsWith(".9.png")) {
                val chunk = bitmap.ninePatchChunk
                return if (NinePatch.isNinePatchChunk(chunk)) {
                    // for compiled nine patch image
                    NinePatchDrawable(Resources.getSystem(), bitmap, chunk, null, null)
                } else {
                    // for source nine patch image
                    NinePatchBitmapFactory.createNinePatchDrawable(Resources.getSystem(), bitmap)
                }
            }
            return bitmap.toDrawable(Resources.getSystem())
        } else {
            val color =
                try {
                    ColorUtils.parseColor(value)
                } catch (_: Exception) {
                    Color.TRANSPARENT
                }
            val cached = gradientDrawableCache?.get(color)
            return cached?.constantState?.newDrawable()
                ?: GradientDrawable().apply {
                    setColor(color)
                    gradientDrawableCache?.put(color, this)
                }
        }
    }

    private fun resolveImageFilePath(value: String): String {
        val default = DataManager.themesDir.resolve("backgrounds/$backgroundFolder/$value")
        if (default.exists()) return default.absolutePath
        val fallback = DataManager.themesDir.resolve("backgrounds/$value")
        return fallback.absolutePath
    }

    private fun loadSvgBitmap(path: String): Bitmap? = try {
        val svg = SVG.getFromInputStream(FileInputStream(path))
        val docWidth = svg.documentWidth
        val docHeight = svg.documentHeight
        val width = if (docWidth > 0f) docWidth.toInt() else 256
        val height = if (docHeight > 0f) docHeight.toInt() else 256
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        svg.renderToCanvas(canvas)
        bitmap
    } catch (e: Exception) {
        Timber.w(e, "Failed to load SVG: $path")
        null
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

    private val SUPPORTED_IMG_FORMATS = arrayOf(".png", ".webp", ".jpg", ".gif", ".svg")
}
