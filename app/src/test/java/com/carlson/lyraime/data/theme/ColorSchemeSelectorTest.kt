/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class ColorSchemeSelectorTest :
    StringSpec({
        val light = ColorScheme(id = "light", appearance = "light", pair = "dark")
        val dark = ColorScheme(id = "dark", appearance = "dark", pair = "light")
        val other = ColorScheme(id = "other", appearance = "light")

        "configured appearance wins for system mode" {
            val theme = Theme(
                name = "t",
                colorSchemes = listOf(light, dark),
                appearance = Appearance(light = "light", dark = "dark"),
            )
            ColorSchemeSelector.evaluate(theme, "light", followSystemDayNight = true, night = false) shouldBe light
            ColorSchemeSelector.evaluate(theme, "light", followSystemDayNight = true, night = true) shouldBe dark
        }

        "pair is used when user scheme appearance mismatches system mode" {
            val theme = Theme(
                name = "t",
                colorSchemes = listOf(light, dark),
            )
            ColorSchemeSelector.evaluate(theme, "light", followSystemDayNight = true, night = true) shouldBe dark
            ColorSchemeSelector.evaluate(theme, "dark", followSystemDayNight = true, night = false) shouldBe light
        }

        "fixed mode uses selected scheme and falls back to default or first" {
            val theme = Theme(name = "t", colorSchemes = listOf(other, dark))
            ColorSchemeSelector.evaluate(theme, "dark", followSystemDayNight = false, night = false) shouldBe dark
            ColorSchemeSelector.evaluate(theme, "missing", followSystemDayNight = false, night = false) shouldBe other
        }

        "fallback scheme keeps required roles resolvable" {
            val theme = Theme(name = "t")
            val scheme = ColorSchemeSelector.evaluate(theme, "missing", followSystemDayNight = false, night = false)
            val resolver = ColorResolver(theme, scheme)
            resolver.resolveTarget("text_color") shouldBe "#000000"
            resolver.resolveTarget("back_color") shouldBe "#FFFFFF"
            resolver.resolveTarget("key_back_color") shouldBe "#FFFFFF"
        }

        "normalize normal mode color prefers existing, default, then first" {
            val theme = Theme(name = "t", colorSchemes = listOf(other, dark))
            ColorSchemeSelector.normalizeNormalModeColor(theme, "dark") shouldBe "dark"
            ColorSchemeSelector.normalizeNormalModeColor(theme, "missing") shouldBe "other"
            val withDefault = Theme(
                name = "t",
                colorSchemes = listOf(other, ColorScheme(id = "default")),
            )
            ColorSchemeSelector.normalizeNormalModeColor(withDefault, "missing") shouldBe "default"
        }
    })
