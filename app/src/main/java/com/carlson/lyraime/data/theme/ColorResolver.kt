/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme

internal val SUPPORTED_IMAGE_FORMATS = arrayOf(".png", ".webp", ".jpg", ".gif", ".svg")

internal object BuiltinColorFallbacks {
    private val keyColorSuffixes = listOf(
        "key_back_color",
        "key_text_color",
        "key_symbol_color",
        "key_border_color",
        "hilited_key_back_color",
        "hilited_key_text_color",
        "hilited_key_symbol_color",
    )

    private val defaultLiterals = mapOf(
        "text_color" to "#000000",
        "back_color" to "#FFFFFF",
    )

    fun fallbackFor(key: String): String? {
        ThemeBuiltinFallbacks.colorFallbacks[key]?.let { return it }
        for (suffix in keyColorSuffixes) {
            if (!key.endsWith("_$suffix")) continue
            val base = key.removeSuffix("_$suffix")
            if (base.isEmpty()) continue
            val parent = ThemeBuiltinKeyStyles.parents[base] ?: continue
            return if (parent == "default") suffix else "${parent}_$suffix"
        }
        return null
    }

    fun defaultLiteral(key: String): String? = defaultLiterals[key]

    fun contains(key: String): Boolean = fallbackFor(key) != null || defaultLiterals.containsKey(key)
}

internal class ColorResolver(
    private val theme: Theme,
    private val scheme: ColorScheme,
) {
    fun paletteValue(token: String): String? {
        val paletteName = scheme.palette
        if (paletteName.isEmpty()) return null
        return theme.palettes[paletteName]?.get(token)
    }

    fun resolveTarget(key: String): String {
        var currentKey = key
        val visited = mutableSetOf<String>()
        while (true) {
            if (!visited.add(currentKey)) {
                throw IllegalArgumentException("Color reference cycle at '$currentKey'")
            }
            val target = scheme.colors[currentKey]
            if (!target.isNullOrEmpty()) {
                paletteValue(target)?.let { return it }
                if (scheme.colors.containsKey(target) || BuiltinColorFallbacks.contains(target)) {
                    currentKey = target
                    continue
                }
                return target
            }
            paletteValue(currentKey)?.let { return it }
            val fallback = BuiltinColorFallbacks.fallbackFor(currentKey)
            if (!fallback.isNullOrEmpty()) {
                currentKey = fallback
                continue
            }
            BuiltinColorFallbacks.defaultLiteral(currentKey)?.let { return it }
            throw IllegalArgumentException("$key not found")
        }
    }

    fun isResolvable(key: String): Boolean {
        if (key.isEmpty()) return false
        if (scheme.colors.containsKey(key)) return true
        if (paletteValue(key) != null) return true
        if (BuiltinColorFallbacks.contains(key)) return true
        if (key.startsWith("#") || key.startsWith("0x") || key.startsWith("0X")) return true
        if (SUPPORTED_IMAGE_FORMATS.any { key.endsWith(it, ignoreCase = true) }) return true
        return false
    }
}
