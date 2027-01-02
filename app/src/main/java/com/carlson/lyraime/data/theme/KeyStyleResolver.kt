/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.KeyStyle

internal object KeyStyleResolver {
    val defaultKeyColors =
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

    private fun builtinStyle(
        id: String,
        parent: String,
    ): KeyStyle = KeyStyle(
        extends = parent,
        back = "${id}_key_back_color",
        text = "${id}_key_text_color",
        symbol = "${id}_key_symbol_color",
        border = "${id}_key_border_color",
        pressedBack = "${id}_hilited_key_back_color",
        pressedText = "${id}_hilited_key_text_color",
        pressedSymbol = "${id}_hilited_key_symbol_color",
        offBack = "${id}_off_key_back_color",
        offText = "${id}_off_key_text_color",
        offSymbol = "${id}_off_key_symbol_color",
        onBack = "${id}_on_key_back_color",
        onText = "${id}_on_key_text_color",
        onSymbol = "${id}_on_key_symbol_color",
    )

    private fun pickRole(
        override: String,
        base: String,
        isResolvable: (String) -> Boolean,
    ): String = if (override.isNotEmpty() && isResolvable(override)) override else base

    private fun mergeKeyStyle(
        base: ResolvedKeyColors,
        style: KeyStyle,
        isResolvable: (String) -> Boolean,
    ): ResolvedKeyColors = base.copy(
        back = pickRole(style.back, base.back, isResolvable),
        text = pickRole(style.text, base.text, isResolvable),
        symbol = pickRole(style.symbol, base.symbol, isResolvable),
        border = pickRole(style.border, base.border, isResolvable),
        pressedBack = pickRole(style.pressedBack, base.pressedBack, isResolvable),
        pressedText = pickRole(style.pressedText, base.pressedText, isResolvable),
        pressedSymbol = pickRole(style.pressedSymbol, base.pressedSymbol, isResolvable),
        offBack = pickRole(style.offBack, base.offBack, isResolvable),
        offText = pickRole(style.offText, base.offText, isResolvable),
        offSymbol = pickRole(style.offSymbol, base.offSymbol, isResolvable),
        onBack = pickRole(style.onBack, base.onBack, isResolvable),
        onText = pickRole(style.onText, base.onText, isResolvable),
        onSymbol = pickRole(style.onSymbol, base.onSymbol, isResolvable),
    )

    fun resolveEffectiveStyleName(
        explicitStyle: String,
        click: ActionValue?,
        themeStyles: Map<String, KeyStyle>,
        builtinParents: Map<String, String>,
    ): String {
        if (explicitStyle.isNotEmpty()) return explicitStyle
        val derived = KeyStyleDerivation.fromClick(click) ?: return "default"
        return if (derived == "default" || themeStyles.containsKey(derived) || builtinParents.containsKey(derived)) {
            derived
        } else {
            "default"
        }
    }

    fun resolve(
        styleName: String,
        themeStyles: Map<String, KeyStyle>,
        builtinParents: Map<String, String>,
        isResolvable: (String) -> Boolean,
    ): ResolvedKeyColors {
        val cacheKey = styleName.ifEmpty { "default" }
        val baseDefault = themeStyles["default"]?.let {
            mergeKeyStyle(defaultKeyColors, it, isResolvable)
        } ?: defaultKeyColors
        if (cacheKey == "default") return baseDefault

        val chain = mutableListOf<KeyStyle>()
        val seen = mutableSetOf<String>()
        var current: String? = cacheKey
        while (!current.isNullOrEmpty()) {
            if (current == "default") break
            if (!seen.add(current)) {
                throw IllegalArgumentException("Key style inheritance cycle at '$current'")
            }
            val explicit = themeStyles[current]
            if (explicit != null) {
                chain.add(explicit)
                current = explicit.extends.ifEmpty { null }
                continue
            }
            val parent = builtinParents[current]
            if (parent != null) {
                chain.add(builtinStyle(current, parent))
                current = if (parent == "default") null else parent
                continue
            }
            if (chain.isEmpty() && current == cacheKey) {
                return baseDefault
            }
            break
        }

        var result = baseDefault
        for (style in chain.reversed()) {
            result = mergeKeyStyle(result, style, isResolvable)
        }
        return result
    }
}
