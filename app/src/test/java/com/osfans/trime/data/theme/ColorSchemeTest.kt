/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.theme.model.ColorScheme
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.encodeToString

class ColorSchemeTest :
    StringSpec({
        "structured scheme fields round-trip" {
            val scheme = ColorScheme(
                id = "default",
                name = "灰白",
                appearance = "light",
                pair = "default_dark",
                palette = "latte",
                colors = mapOf("back_color" to "base", "text_color" to "text"),
            )
            val encoded = Theme.json.encodeToString(ColorScheme.serializer(), scheme)
            val decoded = Theme.json.decodeFromString<ColorScheme>(encoded)
            decoded shouldBe scheme
        }

        "theme decodes palettes, appearance and key_styles" {
            val theme = Theme.json.decodeFromString<Theme>(
                """
                {
                  "name": "t",
                  "style": {},
                  "palettes": { "latte": { "base": "#eff1f5", "text": "#4c4f69" } },
                  "appearance": { "light": "default", "dark": "default_dark" },
                  "key_styles": {
                    "default": { "back": "key_back_color", "text": "key_text_color" },
                    "func": { "extends": "default", "back": "func_key_back_color" }
                  },
                  "preset_color_schemes": [
                    {
                      "id": "default",
                      "name": "Default",
                      "appearance": "light",
                      "pair": "default_dark",
                      "palette": "latte",
                      "colors": { "back_color": "base", "text_color": "text" }
                    }
                  ]
                }
                """.trimIndent(),
            )
            theme.palettes.getValue("latte").getValue("base") shouldBe "#eff1f5"
            theme.appearance.light shouldBe "default"
            theme.appearance.dark shouldBe "default_dark"
            theme.keyStyles.getValue("func").extends shouldBe "default"
            theme.keyStyles.getValue("func").back shouldBe "func_key_back_color"
            theme.colorSchemes.single().name shouldBe "Default"
            theme.colorSchemes.single().palette shouldBe "latte"
        }

        "legacy fallback_colors and colors special keys are rejected" {
            shouldThrow<Exception> {
                Theme.json.decodeFromString<Theme>(
                    """{"name":"t","style":{},"fallback_colors":{"a":"b"}}""",
                )
            }
            shouldThrow<Exception> {
                Theme.json.decodeFromString<Theme>(
                    """{"name":"t","style":{},"preset_keys":{"a":{}}}""",
                )
            }
        }

        "builtin fallback chain is acyclic" {
            val fallbacks = ThemeBuiltinFallbacks.colorFallbacks
            for (start in fallbacks.keys) {
                val seen = mutableSetOf<String>()
                var current = start
                while (true) {
                    if (!seen.add(current)) error("Cycle in builtin fallback chain at $current")
                    val next = fallbacks[current] ?: break
                    current = next
                }
            }
        }
    })
