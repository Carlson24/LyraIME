/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.FontEntry
import com.carlson.lyraime.data.theme.ThemeFontList
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ui.compose.components.ReorderableFontList
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ThemeFontsScreen(onBack: () -> Unit) {
    val prefs = ThemeManager.prefs
    val fonts = remember { mutableStateListOf<FontEntry>() }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            ThemeFontList.scan(prefs.themeFontList.getValue())
        }
        fonts.clear()
        fonts.addAll(loaded)
    }

    fun persist() {
        prefs.themeFontList.setValue(ThemeFontList.encode(fonts.toList()))
    }

    SettingsPage(title = stringResource(R.string.theme_font_list), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "theme-fonts") {
                Text(
                    text = stringResource(R.string.theme_font_list_hint),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (fonts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.theme_font_list_empty),
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    ReorderableFontList(fonts = fonts, onChanged = ::persist)
                }
            }
        }
    }
}
