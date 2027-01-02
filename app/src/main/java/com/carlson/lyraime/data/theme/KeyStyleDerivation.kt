/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionValue

/**
 * Derives a built-in key style id from a key's static click action.
 *
 * Only `actions.click` is considered. Plain character tokens are mapped to the built-in style
 * ids (letters, num0..num9 and the ASCII symbol styles); named key tokens and common aliases are
 * mapped to the matching function style. Unknown or non-key actions yield null so the caller can
 * fall back to the default style.
 */
internal object KeyStyleDerivation {
    private val modifierNames = setOf("shift", "control", "alt", "lock")

    private val asciiSymbolStyles = mapOf(
        ',' to "comma",
        '.' to "period",
        '/' to "slash",
        ';' to "semicolon",
        ':' to "colon",
        '\'' to "apostrophe",
        '"' to "quotedbl",
        '[' to "bracketleft",
        ']' to "bracketright",
        '{' to "braceleft",
        '}' to "braceright",
        '\\' to "backslash",
        '|' to "bar",
        '`' to "grave",
        '~' to "asciitilde",
        '!' to "exclam",
        '@' to "at",
        '#' to "numbersign",
        '$' to "dollar",
        '%' to "percent",
        '^' to "asciicircum",
        '&' to "ampersand",
        '*' to "asterisk",
        '(' to "parenleft",
        ')' to "parenright",
        '-' to "minus",
        '_' to "underscore",
        '+' to "plus",
        '=' to "equal",
        '<' to "less",
        '>' to "greater",
        '?' to "question",
    )

    private val tokenAliases = mapOf(
        "space" to "space",
        "return" to "enter",
        "enter" to "enter",
        "kpenter" to "enter",
        "backspace" to "backspace",
        "shift" to "shift",
        "shiftl" to "shift",
        "shiftr" to "shift",
        "leftshift" to "shift",
        "rightshift" to "shift",
        "tab" to "tab",
        "escape" to "escape",
        "esc" to "escape",
        "delete" to "delete",
        "del" to "delete",
        "forwarddelete" to "delete",
        "capslock" to "capslock",
        "control" to "ctrl",
        "controll" to "ctrl",
        "controlr" to "ctrl",
        "ctrl" to "ctrl",
        "ctrll" to "ctrl",
        "ctrlr" to "ctrl",
        "alt" to "alt",
        "altl" to "alt",
        "altr" to "alt",
        "meta" to "alt",
        "metal" to "alt",
        "metar" to "alt",
        "up" to "up",
        "kpup" to "up",
        "down" to "down",
        "kpdown" to "down",
        "left" to "left",
        "kpleft" to "left",
        "right" to "right",
        "kpright" to "right",
        "clear" to "clear",
        "lookup" to "lookup",
        "num" to "num",
    )

    private val namedSymbolStyles = asciiSymbolStyles.values.associateBy { it }

    fun fromClick(click: ActionValue?): String? {
        val rawToken = when (click) {
            is ActionValue.Direct -> click.token
            is ActionValue.Spec -> click.spec.send
            null -> null
        } ?: return null
        val token = stripModifiers(rawToken.trim())
        if (token.isEmpty()) return null

        if (token.length == 1) {
            val ch = token[0]
            return when {
                ch in 'a'..'z' -> ch.toString()
                ch in 'A'..'Z' -> ch.lowercaseChar().toString()
                ch in '0'..'9' -> "num$ch"
                else -> asciiSymbolStyles[ch]
            }
        }

        val compact = token.lowercase().filter { it.isLetterOrDigit() }
        if (compact.isEmpty()) return null
        tokenAliases[compact]?.let { return it }
        if (compact.startsWith("kp") && compact.length == 3 && compact[2] in '0'..'9') {
            return compact
        }
        if (compact in namedSymbolStyles) return compact
        if (compact in ThemeBuiltinKeyStyles.parents || compact == "default") return compact
        return null
    }

    private fun stripModifiers(token: String): String {
        if (token.isEmpty() || token == "+") return token
        val parts = token.split('+')
        if (parts.size < 2) return token
        val keyPart = parts.last()
        if (keyPart.isEmpty()) return token
        val prefixes = parts.dropLast(1)
        if (prefixes.isEmpty()) return token
        return if (prefixes.all { it.trim().lowercase() in modifierNames }) keyPart.trim() else token
    }
}
