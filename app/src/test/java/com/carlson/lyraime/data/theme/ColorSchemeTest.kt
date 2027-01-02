/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme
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

        "scheme colors allow custom/theme-specific roles" {
            val scheme = Theme.json.decodeFromString<ColorScheme>(
                """{"id":"default","colors":{"back_color":"base","q_key_back_color":"red","func_key_back_color":"surface0"}}""",
            )
            scheme.colors["q_key_back_color"] shouldBe "red"
            scheme.colors["func_key_back_color"] shouldBe "surface0"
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

        "builtin per-key fallback chains resolve to global roles" {
            fun chain(key: String): List<String> {
                val result = mutableListOf(key)
                var current = key
                while (true) {
                    current = BuiltinColorFallbacks.fallbackFor(current) ?: break
                    result += current
                }
                return result
            }
            chain("q_key_back_color") shouldBe listOf(
                "q_key_back_color",
                "top_row_key_back_color",
                "mainkey_key_back_color",
                "key_back_color",
                "back_color",
            )
            chain("num0_key_text_color") shouldBe listOf(
                "num0_key_text_color",
                "num_row_key_text_color",
                "func_key_text_color",
                "key_text_color",
                "candidate_text_color",
                "text_color",
            )
            chain("colon_key_back_color") shouldBe listOf(
                "colon_key_back_color",
                "func_key_back_color",
                "key_back_color",
                "back_color",
            )
            chain("comma_hilited_key_text_color") shouldBe listOf(
                "comma_hilited_key_text_color",
                "func_hilited_key_text_color",
                "hilited_key_text_color",
                "hilited_candidate_text_color",
                "hilited_text_color",
                "text_color",
            )
            chain("shift_hilited_key_back_color") shouldBe listOf(
                "shift_hilited_key_back_color",
                "func_hilited_key_back_color",
                "hilited_key_back_color",
                "hilited_candidate_back_color",
                "hilited_back_color",
                "back_color",
            )
        }

        "builtin fallback chain is acyclic" {
            val suffixes = listOf(
                "key_back_color",
                "key_text_color",
                "key_symbol_color",
                "key_border_color",
                "hilited_key_back_color",
                "hilited_key_text_color",
                "hilited_key_symbol_color",
            )
            val keyRoles = ThemeBuiltinKeyStyles.parents.keys.flatMap { id -> suffixes.map { "${id}_$it" } }
            for (start in ThemeBuiltinFallbacks.colorFallbacks.keys + keyRoles) {
                val seen = mutableSetOf<String>()
                var current = start
                while (true) {
                    if (!seen.add(current)) error("Cycle in builtin fallback chain at $current")
                    val next = BuiltinColorFallbacks.fallbackFor(current) ?: break
                    current = next
                }
            }
        }
    })
