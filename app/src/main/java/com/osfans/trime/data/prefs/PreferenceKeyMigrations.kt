/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.prefs

import android.content.SharedPreferences
import androidx.core.content.edit
import timber.log.Timber

/**
 * Maps legacy, inconsistently named preference keys to their namespaced replacements.
 * Internal/runtime-state keys are intentionally not included.
 */
object PreferenceKeyMigrations {
    val renamedKeys: Map<String, String> = mapOf(
        // General
        "inline_preedit_mode" to "general_inline_preedit_mode",
        "ascii_switch_tips" to "general_ascii_switch_tips",
        "inline_suggestions" to "general_inline_suggestions",
        "hide_static_switcher" to "general_hide_static_switcher",
        "input_statistics" to "general_input_statistics",
        // Voice input
        "asrkb_aidl_voice_input" to "voice_aidl_enabled",
        "preferred_voice_input" to "voice_preferred_input",
        // Preedit / sync input
        "use_soft_cursor" to "preedit_use_soft_cursor",
        "floating_sync_input" to "sync_input_floating",
        // Key feedback
        "sound_on_keypress" to "key_feedback_sound_on_keypress",
        "sound_volume" to "key_feedback_sound_volume",
        "custom_sound_effect_enabled" to "key_feedback_custom_sound_effect_enabled",
        "custom_sound_effect_name" to "key_feedback_custom_sound_effect_name",
        "vibrate_on_key_press" to "key_feedback_vibrate_on_key_press",
        "vibrate_on_key_release" to "key_feedback_vibrate_on_key_release",
        "vibrate_on_key_repeat" to "key_feedback_vibrate_on_key_repeat",
        "vibration_duration" to "key_feedback_vibration_duration",
        "vibration_amplitude" to "key_feedback_vibration_amplitude",
        // Keyboard
        "hide_input_bar" to "keyboard_hide_input_bar",
        "speak_on_keypress" to "keyboard_speak_on_keypress",
        "speak_on_commit" to "keyboard_speak_on_commit",
        "show_key_popup" to "keyboard_show_key_popup",
        "expand_keypress_area" to "keyboard_expand_keypress_area",
        "key_swipe_travel" to "keyboard_swipe_travel",
        "key_swipe_velocity" to "keyboard_swipe_velocity",
        "key_long_press_timeout" to "keyboard_long_press_timeout",
        "key_repeat_interval" to "keyboard_repeat_interval",
        "key_double_tap_timeout" to "keyboard_double_tap_timeout",
        "key_slide_step_size" to "keyboard_slide_step_size",
        "auto_float_landscape" to "keyboard_auto_float_landscape",
        "sidebar_width_override" to "keyboard_sidebar_width",
        "sidebar_position_override" to "keyboard_sidebar_position",
        "sidebar_span_rows_override" to "keyboard_sidebar_span_rows",
        "sidebar_show_items_override" to "keyboard_sidebar_show_items",
        "sidebar_text_size_override" to "keyboard_sidebar_text_size",
        "sidebar_symbols_override" to "keyboard_sidebar_symbols",
        "sidebar_round_corner_override" to "keyboard_sidebar_round_corner",
        "liquid_columns_override" to "keyboard_liquid_columns",
        "liquid_rows_override" to "keyboard_liquid_rows",
        "liquid_bottom_padding_override" to "keyboard_liquid_bottom_padding",
        "layout_package" to "keyboard_layout_package",
        "keyboard_order" to "keyboard_layout_order",
        "manual_layout_mode" to "keyboard_manual_layout_mode",
        // Candidates
        "show_candidates_window" to "candidate_mode",
        "candidates_layout" to "candidate_layout",
        "candidates_window_position" to "candidate_position",
        "disable_window_on_landscape" to "candidate_disable_window_on_landscape",
        "reverse_vertical_candidates" to "candidate_reverse_vertical",
        "horizontal_candidate_mode" to "candidate_horizontal_mode",
        "max_span_count" to "candidate_max_span_count",
        // Toolbar
        "candidates_tool_config_json" to "toolbar_candidates_config_json",
        // Profile
        "webdav_enabled" to "profile_webdav_enabled",
        "webdav_url" to "profile_webdav_url",
        "webdav_username" to "profile_webdav_username",
        "webdav_password" to "profile_webdav_password",
        "webdav_remote_path" to "profile_webdav_remote_path",
        "periodic_background_sync" to "profile_periodic_background_sync",
        "periodic_background_sync_time" to "profile_periodic_background_sync_time",
        // Clipboard
        "clipboard_clipboard_limit" to "clipboard_limit",
        "clipboard_clipboard_compare" to "clipboard_compare",
        "clipboard_clipboard_output" to "clipboard_output",
        "sync_clipboard_enabled" to "clipboard_sync_enabled",
        "sync_clipboard_server_base" to "clipboard_sync_server_base",
        "sync_clipboard_username" to "clipboard_sync_username",
        "sync_clipboard_password" to "clipboard_sync_password",
        "sync_clipboard_auto_pull" to "clipboard_sync_auto_pull",
        "sync_clipboard_pull_interval_sec" to "clipboard_sync_pull_interval_sec",
        "sync_clipboard_last_uploaded_hash" to "clipboard_sync_last_uploaded_hash",
        "sync_clipboard_last_file_name" to "clipboard_sync_last_file_name",
        "sync_clipboard_server_type" to "clipboard_sync_server_type",
        "sync_clipboard_s3_region" to "clipboard_sync_s3_region",
        "sync_clipboard_s3_bucket" to "clipboard_sync_s3_bucket",
        "sync_clipboard_s3_object_prefix" to "clipboard_sync_s3_object_prefix",
        "sync_clipboard_s3_force_path_style" to "clipboard_sync_s3_force_path_style",
        "sync_clipboard_signalr_enabled" to "clipboard_sync_signalr_enabled",
        "sync_clipboard_auto_download_max_size" to "clipboard_sync_auto_download_max_size",
        "sync_clipboard_webdav_remote_path" to "clipboard_sync_webdav_remote_path",
        // Advanced
        "ui_mode" to "advanced_ui_mode",
        "show_app_icon" to "advanced_show_app_icon",
        "ignore_system_gesture_insets" to "advanced_ignore_system_gesture_insets",
        "custom_gesture_inset_height" to "advanced_custom_gesture_inset_height",
        // Theme
        "selected_theme" to "theme_selected",
        "normal_mode_color" to "theme_normal_mode_color",
        "follow_system_day_night" to "theme_follow_system_day_night",
        "navbar_background" to "theme_navbar_background",
    )

    /** Remaps legacy keys in a backup preference map; canonical keys win on collision. */
    fun <T> remapBackupKeys(keys: Map<String, T>): Map<String, T> {
        if (keys.isEmpty()) return keys
        val result = LinkedHashMap<String, T>()
        for ((key, value) in keys) {
            if (key !in renamedKeys) result[key] = value
        }
        for ((key, value) in keys) {
            val target = renamedKeys[key] ?: continue
            if (target !in result) result[target] = value
        }
        return result
    }

    fun migrateLegacyKeys(sharedPreferences: SharedPreferences) {
        val all = sharedPreferences.all
        val pending = renamedKeys.entries.filter { (oldKey, _) -> oldKey in all }
        if (pending.isEmpty()) return
        var migrated = 0
        sharedPreferences.edit(commit = true) {
            for ((oldKey, newKey) in pending) {
                if (!sharedPreferences.contains(newKey)) {
                    when (val value = all[oldKey]) {
                        is Boolean -> putBoolean(newKey, value)
                        is Int -> putInt(newKey, value)
                        is Long -> putLong(newKey, value)
                        is Float -> putFloat(newKey, value)
                        is String -> putString(newKey, value)
                        is Set<*> -> putStringSet(newKey, value.filterIsInstance<String>().toSet())
                    }
                    migrated++
                }
                remove(oldKey)
            }
        }
        Timber.i("Migrated %d legacy preference keys", migrated)
    }
}
