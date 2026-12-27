/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.KeyStyle
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyStyleResolverTest :
    StringSpec({
        val builtinResolvable: (String) -> Boolean = { key ->
            ThemeBuiltinFallbacks.colorFallbacks.containsKey(key)
        }

        "builtin styles exist without theme key_styles" {
            val q = KeyStyleResolver.resolve("q", emptyMap(), ThemeBuiltinKeyStyles.parents, builtinResolvable)
            q.back shouldBe "q_key_back_color"
            q.text shouldBe "q_key_text_color"
            q.symbol shouldBe "q_key_symbol_color"
            q.border shouldBe "q_key_border_color"
            q.pressedBack shouldBe "q_hilited_key_back_color"
            q.pressedText shouldBe "q_hilited_key_text_color"
            q.pressedSymbol shouldBe "q_hilited_key_symbol_color"
            // per-key off/on roles are not built in; they inherit the global default roles
            q.offBack shouldBe "off_key_back_color"
            q.onText shouldBe "on_key_text_color"

            val num0 = KeyStyleResolver.resolve("num0", emptyMap(), ThemeBuiltinKeyStyles.parents, builtinResolvable)
            num0.back shouldBe "num0_key_back_color"
            val enter = KeyStyleResolver.resolve("enter", emptyMap(), ThemeBuiltinKeyStyles.parents, builtinResolvable)
            enter.back shouldBe "enter_key_back_color"
            enter.text shouldBe "enter_key_text_color"
            enter.pressedBack shouldBe "enter_hilited_key_back_color"
            val func = KeyStyleResolver.resolve("func", emptyMap(), ThemeBuiltinKeyStyles.parents, builtinResolvable)
            func.back shouldBe "func_key_back_color"
            val space = KeyStyleResolver.resolve("space", emptyMap(), ThemeBuiltinKeyStyles.parents, builtinResolvable)
            space.back shouldBe "space_key_back_color"
        }

        "builtin style roles fall back to parent when the role is not resolvable" {
            val resolvable: (String) -> Boolean = { key ->
                key == "top_row_key_back_color"
            }
            val q = KeyStyleResolver.resolve("q", emptyMap(), ThemeBuiltinKeyStyles.parents, resolvable)
            q.back shouldBe "top_row_key_back_color"
        }

        "explicit theme key_styles override builtin styles" {
            val resolvable: (String) -> Boolean = { key ->
                key == "custom_q_back" || ThemeBuiltinFallbacks.colorFallbacks.containsKey(key)
            }
            val themeStyles = mapOf(
                "q" to KeyStyle(back = "custom_q_back"),
            )
            val q = KeyStyleResolver.resolve("q", themeStyles, ThemeBuiltinKeyStyles.parents, resolvable)
            q.back shouldBe "custom_q_back"
            q.text shouldBe "key_text_color"
            q.pressedBack shouldBe "hilited_key_back_color"
        }

        "explicit style can extend a builtin style or theme default" {
            val resolvable: (String) -> Boolean = { key ->
                ThemeBuiltinFallbacks.colorFallbacks.containsKey(key) || key == "custom_default_back"
            }
            val themeStyles = mapOf(
                "default" to KeyStyle(back = "custom_default_back"),
                "q" to KeyStyle(extends = "top_row"),
                "enter" to KeyStyle(extends = "func"),
            )
            val q = KeyStyleResolver.resolve("q", themeStyles, ThemeBuiltinKeyStyles.parents, resolvable)
            q.back shouldBe "top_row_key_back_color"
            q.text shouldBe "top_row_key_text_color"

            val base = KeyStyleResolver.resolve("default", themeStyles, ThemeBuiltinKeyStyles.parents, resolvable)
            base.back shouldBe "custom_default_back"
        }

        "effective style prefers explicit style and otherwise derives from click" {
            val emptyStyles = emptyMap<String, KeyStyle>()
            KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Direct("q"),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "q"
            KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Direct(","),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "comma"
            KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Direct(":"),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "colon"
            KeyStyleResolver.resolveEffectiveStyleName(
                "w",
                ActionValue.Direct("q"),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "w"
            KeyStyleResolver.resolveEffectiveStyleName(
                "default",
                ActionValue.Direct("q"),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "default"
            KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Spec(ActionSpec(send = "Control+Return")),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "enter"
            KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Spec(ActionSpec(command = "set_schema")),
                emptyStyles,
                ThemeBuiltinKeyStyles.parents,
            ) shouldBe "default"
        }

        "derived style uses theme custom key_styles and resolves ascii symbol roles" {
            val resolvable: (String) -> Boolean = { key ->
                key == "custom_q_back" || ThemeBuiltinFallbacks.colorFallbacks.containsKey(key)
            }
            val themeStyles = mapOf(
                "q" to KeyStyle(back = "custom_q_back"),
            )
            val effectiveQ = KeyStyleResolver.resolveEffectiveStyleName(
                "",
                ActionValue.Direct("q"),
                themeStyles,
                ThemeBuiltinKeyStyles.parents,
            )
            KeyStyleResolver.resolve(effectiveQ, themeStyles, ThemeBuiltinKeyStyles.parents, resolvable).back shouldBe "custom_q_back"

            val colon = KeyStyleResolver.resolve("colon", emptyMap(), ThemeBuiltinKeyStyles.parents, resolvable)
            colon.back shouldBe "colon_key_back_color"
            colon.text shouldBe "colon_key_text_color"
            colon.pressedBack shouldBe "colon_hilited_key_back_color"
            colon.offBack shouldBe "off_key_back_color"
            colon.onSymbol shouldBe "on_key_symbol_color"
        }

        "explicit style inheritance cycles are rejected" {
            val themeStyles = mapOf(
                "a" to KeyStyle(extends = "b"),
                "b" to KeyStyle(extends = "a"),
            )
            shouldThrow<IllegalArgumentException> {
                KeyStyleResolver.resolve("a", themeStyles, emptyMap(), builtinResolvable)
            }
        }
    })
