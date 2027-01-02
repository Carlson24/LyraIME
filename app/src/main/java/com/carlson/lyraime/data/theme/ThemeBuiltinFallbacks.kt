/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。
 * 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。
 */

package com.carlson.lyraime.data.theme

internal object ThemeBuiltinFallbacks {
    val colorFallbacks: Map<String, String> = mapOf(
        "border_color" to "back_color",
        "candidate_background" to "back_color",
        "candidate_border_color" to "border_color",
        "candidate_separator_color" to "border_color",
        "candidate_separator_color_unrolled" to "candidate_separator_color",
        "candidate_text_color" to "text_color",
        "clipboard_category_back_color" to "key_back_color",
        "clipboard_category_selected_back_color" to "hilited_candidate_back_color",
        "clipboard_category_selected_text_color" to "hilited_candidate_text_color",
        "clipboard_checkbox_color" to "key_text_color",
        "clipboard_entry_back_color" to "key_back_color",
        "comment_text_color" to "candidate_text_color",
        "hilited_back_color" to "back_color",
        "hilited_candidate_back_color" to "hilited_back_color",
        "hilited_candidate_button_color" to "hilited_candidate_back_color",
        "hilited_candidate_text_color" to "hilited_text_color",
        "hilited_clipboard_entry_back_color" to "hilited_candidate_back_color",
        "hilited_comment_text_color" to "comment_text_color",
        "hilited_key_back_color" to "hilited_candidate_back_color",
        "hilited_key_symbol_color" to "hilited_comment_text_color",
        "hilited_key_text_color" to "hilited_candidate_text_color",
        "hilited_label_color" to "hilited_candidate_text_color",
        "hilited_off_key_back_color" to "hilited_key_back_color",
        "hilited_off_key_symbol_color" to "hilited_key_symbol_color",
        "hilited_off_key_text_color" to "hilited_key_text_color",
        "hilited_on_key_back_color" to "hilited_key_back_color",
        "hilited_on_key_symbol_color" to "hilited_key_symbol_color",
        "hilited_on_key_text_color" to "hilited_key_text_color",
        "hilited_popup_back_color" to "hilited_key_back_color",
        "hilited_popup_text_color" to "hilited_key_text_color",
        "hilited_text_color" to "text_color",
        "key_back_color" to "back_color",
        "key_border_color" to "border_color",
        "key_shadow_color" to "shadow_color",
        "key_symbol_color" to "comment_text_color",
        "key_text_color" to "candidate_text_color",
        "keyboard_back_color" to "border_color",
        "keyboard_background" to "keyboard_back_color",
        "label_color" to "candidate_text_color",
        "liquid_keyboard_background" to "keyboard_back_color",
        "liquid_keyboard_board" to "key_border_color",
        "liquid_keyboard_divider_color" to "candidate_separator_color",
        "long_text_back_color" to "key_back_color",
        "long_text_color" to "key_text_color",
        "off_key_back_color" to "key_back_color",
        "off_key_symbol_color" to "key_symbol_color",
        "off_key_text_color" to "key_text_color",
        "on_key_back_color" to "hilited_key_back_color",
        "on_key_symbol_color" to "hilited_key_symbol_color",
        "on_key_text_color" to "hilited_key_text_color",
        "popup_back_color" to "key_back_color",
        "popup_text_color" to "key_text_color",
        "root_background" to "back_color",
        "shadow_color" to "border_color",
        "sidebar_back_color" to "key_back_color",
        "sidebar_border_color" to "key_border_color",
        "sidebar_hilited_back_color" to "hilited_key_back_color",
        "sidebar_spacing_color" to "key_border_color",
        "sidebar_text_color" to "key_text_color",
        "text_back_color" to "back_color",
    )
}
