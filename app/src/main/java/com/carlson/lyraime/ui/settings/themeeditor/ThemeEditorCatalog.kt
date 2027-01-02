/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.themeeditor

import androidx.annotation.StringRes
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.model.KeyStyle

object ThemeEditorCatalog {
    val colorRoles: List<String> = listOf(
        "text_color",
        "back_color",
        "border_color",
        "candidate_separator_color",
        "candidate_separator_color_unrolled",
        "candidate_text_color",
        "comment_text_color",
        "label_color",
        "hilited_text_color",
        "hilited_back_color",
        "hilited_candidate_text_color",
        "hilited_candidate_back_color",
        "hilited_candidate_button_color",
        "hilited_label_color",
        "hilited_comment_text_color",
        "key_back_color",
        "key_text_color",
        "key_symbol_color",
        "key_border_color",
        "hilited_key_back_color",
        "hilited_key_text_color",
        "hilited_key_symbol_color",
        "off_key_back_color",
        "off_key_text_color",
        "off_key_symbol_color",
        "on_key_back_color",
        "on_key_text_color",
        "on_key_symbol_color",
        "hilited_off_key_back_color",
        "hilited_off_key_text_color",
        "hilited_off_key_symbol_color",
        "hilited_on_key_back_color",
        "hilited_on_key_text_color",
        "hilited_on_key_symbol_color",
        "preview_back_color",
        "preview_text_color",
        "hilited_preview_back_color",
        "hilited_preview_text_color",
        "popup_back_color",
        "popup_text_color",
        "hilited_popup_back_color",
        "hilited_popup_text_color",
        "shadow_color",
        "key_shadow_color",
        "root_background",
        "candidate_background",
        "candidate_border_color",
        "keyboard_back_color",
        "keyboard_background",
        "liquid_keyboard_background",
        "liquid_keyboard_board",
        "liquid_keyboard_divider_color",
        "text_back_color",
        "long_text_color",
        "long_text_back_color",
        "clipboard_category_back_color",
        "clipboard_category_selected_back_color",
        "clipboard_category_selected_text_color",
        "clipboard_entry_back_color",
        "hilited_clipboard_entry_back_color",
        "clipboard_checkbox_color",
        "sidebar_back_color",
        "sidebar_hilited_back_color",
        "sidebar_text_color",
        "sidebar_border_color",
        "sidebar_spacing_color",
    )

    data class KeyStyleField(
        val key: String,
        @StringRes val labelRes: Int,
        val get: (KeyStyle) -> String,
        val set: (KeyStyle, String) -> KeyStyle,
    )

    val keyStyleFields: List<KeyStyleField> = listOf(
        KeyStyleField("extends", R.string.theme_editor_style_extends, { it.extends }, { s, v -> s.copy(extends = v) }),
        KeyStyleField("back", R.string.theme_editor_style_back, { it.back }, { s, v -> s.copy(back = v) }),
        KeyStyleField("text", R.string.theme_editor_style_text, { it.text }, { s, v -> s.copy(text = v) }),
        KeyStyleField("symbol", R.string.theme_editor_style_symbol, { it.symbol }, { s, v -> s.copy(symbol = v) }),
        KeyStyleField("border", R.string.theme_editor_style_border, { it.border }, { s, v -> s.copy(border = v) }),
        KeyStyleField("pressed_back", R.string.theme_editor_style_pressed_back, { it.pressedBack }, { s, v -> s.copy(pressedBack = v) }),
        KeyStyleField("pressed_text", R.string.theme_editor_style_pressed_text, { it.pressedText }, { s, v -> s.copy(pressedText = v) }),
        KeyStyleField("pressed_symbol", R.string.theme_editor_style_pressed_symbol, { it.pressedSymbol }, { s, v -> s.copy(pressedSymbol = v) }),
        KeyStyleField("off_back", R.string.theme_editor_style_off_back, { it.offBack }, { s, v -> s.copy(offBack = v) }),
        KeyStyleField("off_text", R.string.theme_editor_style_off_text, { it.offText }, { s, v -> s.copy(offText = v) }),
        KeyStyleField("off_symbol", R.string.theme_editor_style_off_symbol, { it.offSymbol }, { s, v -> s.copy(offSymbol = v) }),
        KeyStyleField("on_back", R.string.theme_editor_style_on_back, { it.onBack }, { s, v -> s.copy(onBack = v) }),
        KeyStyleField("on_text", R.string.theme_editor_style_on_text, { it.onText }, { s, v -> s.copy(onText = v) }),
        KeyStyleField("on_symbol", R.string.theme_editor_style_on_symbol, { it.onSymbol }, { s, v -> s.copy(onSymbol = v) }),
    )
}
