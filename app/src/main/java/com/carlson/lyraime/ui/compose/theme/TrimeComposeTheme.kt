/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.compose.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.defaultTextStyles

private val TrimeKeyColor = Color(0xFF1E66F5)

@Composable
fun TrimeComposeTheme(
    fillMaxSize: Boolean = true,
    content: @Composable () -> Unit,
) {
    val uiModePref = runCatching { AppPrefs.defaultInstance().advanced.uiMode }.getOrNull()
    val uiMode by (uiModePref?.rememberPreferenceValue() ?: remember { androidx.compose.runtime.mutableStateOf(AppPrefs.Advanced.UiMode.AUTO) })
    val dark = isSystemInDarkTheme()
    val controller = remember(uiMode, dark) {
        val mode = when (uiMode) {
            AppPrefs.Advanced.UiMode.AUTO -> ColorSchemeMode.MonetSystem
            AppPrefs.Advanced.UiMode.LIGHT -> ColorSchemeMode.MonetLight
            AppPrefs.Advanced.UiMode.DARK -> ColorSchemeMode.MonetDark
        }
        ThemeController(
            colorSchemeMode = mode,
            keyColor = TrimeKeyColor,
            isDark = dark,
        )
    }
    val view = LocalView.current
    val textStyles = remember { defaultTextStyles().withTrimeFont() }
    SideEffect {
        if (!view.isInEditMode) {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
            }
        }
    }
    MiuixTheme(controller = controller, textStyles = textStyles) {
        Box(
            modifier = if (fillMaxSize) {
                Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.background)
            } else {
                Modifier
                    .fillMaxWidth()
                    .background(MiuixTheme.colorScheme.background)
            },
        ) {
            content()
        }
    }
}
