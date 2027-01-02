/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyStyleDerivationTest :
    StringSpec({
        fun direct(token: String): String? = KeyStyleDerivation.fromClick(ActionValue.Direct(token))

        val asciiSymbols: Map<Char, String> =
            mapOf(
                '!' to "exclam",
                '"' to "quotedbl",
                '#' to "numbersign",
                '$' to "dollar",
                '%' to "percent",
                '&' to "ampersand",
                '\'' to "apostrophe",
                '(' to "parenleft",
                ')' to "parenright",
                '*' to "asterisk",
                '+' to "plus",
                ',' to "comma",
                '-' to "minus",
                '.' to "period",
                '/' to "slash",
                ':' to "colon",
                ';' to "semicolon",
                '<' to "less",
                '=' to "equal",
                '>' to "greater",
                '?' to "question",
                '@' to "at",
                '[' to "bracketleft",
                '\\' to "backslash",
                ']' to "bracketright",
                '^' to "asciicircum",
                '_' to "underscore",
                '`' to "grave",
                '{' to "braceleft",
                '|' to "bar",
                '}' to "braceright",
                '~' to "asciitilde",
            )

        "derives letters and digits" {
            direct("q") shouldBe "q"
            direct("Q") shouldBe "q"
            direct("0") shouldBe "num0"
            direct("9") shouldBe "num9"
            direct("KP_1") shouldBe "kp1"
            direct("kp9") shouldBe "kp9"
        }

        "maps all printable ASCII symbols to named styles" {
            asciiSymbols.forEach { (symbol, style) ->
                direct(symbol.toString()) shouldBe style
                (style in ThemeBuiltinKeyStyles.parents) shouldBe true
            }
        }

        "derives common function and navigation keys" {
            direct("space") shouldBe "space"
            direct("Space") shouldBe "space"
            direct("Return") shouldBe "enter"
            direct("KP_Enter") shouldBe "enter"
            direct("BackSpace") shouldBe "backspace"
            direct("Shift_L") shouldBe "shift"
            direct("Shift_R") shouldBe "shift"
            direct("Control_L") shouldBe "ctrl"
            direct("Alt_R") shouldBe "alt"
            direct("Caps_Lock") shouldBe "capslock"
            direct("Tab") shouldBe "tab"
            direct("Escape") shouldBe "escape"
            direct("Delete") shouldBe "delete"
            direct("Up") shouldBe "up"
            direct("Down") shouldBe "down"
            direct("Left") shouldBe "left"
            direct("Right") shouldBe "right"
            direct("Clear") shouldBe "clear"
            direct("Lookup") shouldBe "lookup"
        }

        "supports action specs and modifier combinations" {
            KeyStyleDerivation.fromClick(ActionValue.Spec(ActionSpec(send = "q"))) shouldBe "q"
            direct("Control+a") shouldBe "a"
            direct("Control+Return") shouldBe "enter"
            direct("Control+plus") shouldBe "plus"
            direct("+") shouldBe "plus"
            KeyStyleDerivation.fromClick(ActionValue.Spec(ActionSpec(send = "Shift+v"))) shouldBe "v"
        }

        "returns null for unknown or non-key actions" {
            direct("") shouldBe null
            direct("Eisu_toggle") shouldBe null
            KeyStyleDerivation.fromClick(ActionValue.Spec(ActionSpec(command = "set_schema"))) shouldBe null
            KeyStyleDerivation.fromClick(ActionValue.Spec(ActionSpec(select = "settings"))) shouldBe null
            KeyStyleDerivation.fromClick(ActionValue.Spec(ActionSpec(text = ","))) shouldBe null
            KeyStyleDerivation.fromClick(null) shouldBe null
        }
    })
