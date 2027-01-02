/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme

internal object ColorSchemeSelector {
    private val fallbackScheme = ColorScheme(
        id = "default",
        name = "Default",
        appearance = "light",
        colors = mapOf(
            "text_color" to "#000000",
            "back_color" to "#FFFFFF",
        ),
    )

    private fun colorScheme(
        theme: Theme,
        id: String,
    ): ColorScheme? = theme.colorSchemes.find { it.id == id }

    fun defaultSchemeForMode(
        theme: Theme,
        normalModeColor: String,
        night: Boolean,
    ): ColorScheme? {
        val want = if (night) "dark" else "light"
        val configuredId = if (night) theme.appearance.dark else theme.appearance.light
        if (configuredId.isNotEmpty()) {
            colorScheme(theme, configuredId)?.let { return it }
        }
        val base =
            colorScheme(theme, normalModeColor)
                ?: colorScheme(theme, "default")
                ?: theme.colorSchemes.firstOrNull()
                ?: return null
        val baseAppearance = base.appearance.lowercase()
        if (baseAppearance == want) return base
        if (baseAppearance.isNotEmpty() && baseAppearance != want) {
            base.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(theme, it) }?.let { return it }
        }
        base.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(theme, it) }?.let { pair ->
            if (pair.appearance.equals(want, ignoreCase = true)) return pair
        }
        return base
    }

    fun schemeForMode(
        theme: Theme,
        scheme: ColorScheme,
        normalModeColor: String,
        night: Boolean,
    ): ColorScheme? {
        val want = if (night) "dark" else "light"
        val appearance = scheme.appearance.lowercase()
        if (appearance == want) return scheme
        if (appearance.isNotEmpty() && appearance != want) {
            scheme.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(theme, it) }?.let { return it }
            defaultSchemeForMode(theme, normalModeColor, night)?.let { return it }
        }
        val pair = scheme.pair.takeIf { it.isNotEmpty() }?.let { colorScheme(theme, it) }
        if (pair != null && pair.appearance.equals(want, ignoreCase = true)) return pair
        return null
    }

    fun evaluate(
        theme: Theme,
        normalModeColor: String,
        followSystemDayNight: Boolean,
        night: Boolean,
    ): ColorScheme {
        val selected = if (followSystemDayNight) {
            val userScheme = colorScheme(theme, normalModeColor)
            val defaultModeScheme = defaultSchemeForMode(theme, normalModeColor, night)
            if (userScheme != null) {
                schemeForMode(theme, userScheme, normalModeColor, night) ?: defaultModeScheme ?: userScheme
            } else {
                defaultModeScheme
            }
        } else {
            colorScheme(theme, normalModeColor)
        }
        return selected
            ?: colorScheme(theme, "default")
            ?: theme.colorSchemes.firstOrNull()
            ?: fallbackScheme
    }

    fun normalizeNormalModeColor(
        theme: Theme,
        preferred: String,
    ): String = when {
        theme.colorSchemes.any { it.id == preferred } -> preferred
        theme.colorSchemes.any { it.id == "default" } -> "default"
        theme.colorSchemes.isNotEmpty() -> theme.colorSchemes.first().id
        else -> preferred
    }
}
