/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import com.osfans.trime.R
import com.osfans.trime.data.prefs.PreferenceDelegateEnum
import com.osfans.trime.data.prefs.PreferenceDelegateOwner
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BottomSplitScreen1
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.ThemeCategories

class ThemePrefs(
    sharedPrefs: SharedPreferences,
) : PreferenceDelegateOwner(sharedPrefs, R.string.theme) {
    val selectedTheme =
        string(
            R.string.selected_theme,
            SELECTED_THEME,
            DEFAULT_THEME_ID,
            R.string.selected_theme_summary,
            icon = MiuixIcons.Symbol.Theme,
        )

    val layoutPackage =
        string(
            R.string.layout_package,
            LAYOUT_PACKAGE,
            "",
            R.string.layout_package_summary,
            icon = MiuixIcons.Symbol.Keyboard,
        )

    val normalModeColor =
        string(
            R.string.normal_mode_color,
            NORMAL_MODE_COLOR,
            "default",
            R.string.normal_mode_color_summary,
            icon = MiuixIcons.Symbol.ThemeCategories,
        )

    enum class NavbarBackground(
        override val stringRes: Int,
    ) : PreferenceDelegateEnum {
        NONE(R.string.navbar_bkg_none),
        COLOR_ONLY(R.string.navbar_bkg_color_only),
        FULL(R.string.navbar_bkg_full),
    }

    val navbarBackground =
        enum(
            R.string.navbar_background,
            NAVBAR_BACKGROUND,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                NavbarBackground.FULL
            } else {
                NavbarBackground.COLOR_ONLY
            },
            enableUiOn = { Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM },
            icon = MiuixIcons.Symbol.BottomSplitScreen1,
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                sharedPreferences.edit {
                    remove(this@apply.key)
                }
            }
        }

    val followSystemDayNight =
        switch(
            R.string.follow_system_day_night_color,
            FOLLOW_SYSTEM_DAY_NIGHT,
            false,
            icon = MiuixIcons.Symbol.DisplayBrightness,
        )

    /** Global keyboard font fallback list, shared by all themes. */
    val themeFontList = string(THEME_FONT_LIST, "")

    /** User-defined keyboard layout order, stored as a JSON string list. */
    val keyboardOrder = string(THEME_KEYBOARD_ORDER, "")

    val manualLayoutMode =
        switch(
            R.string.manual_layout_mode,
            MANUAL_LAYOUT_MODE,
            false,
            R.string.manual_layout_mode_summary,
            icon = MiuixIcons.Symbol.Keyboard,
        )

    companion object {
        const val SELECTED_THEME = "selected_theme"
        const val LAYOUT_PACKAGE = "layout_package"
        const val NORMAL_MODE_COLOR = "normal_mode_color"
        const val FOLLOW_SYSTEM_DAY_NIGHT = "follow_system_day_night"
        const val NAVBAR_BACKGROUND = "navbar_background"
        const val THEME_FONT_LIST = "theme_font_list"
        const val THEME_KEYBOARD_ORDER = "keyboard_order"
        const val MANUAL_LAYOUT_MODE = "manual_layout_mode"
    }
}
