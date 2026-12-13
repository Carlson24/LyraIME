/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.data.theme.FontEntry
import com.osfans.trime.data.theme.ThemeFontList
import com.osfans.trime.data.theme.ThemeManager
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.SettingsRowDivider
import com.osfans.trime.ui.compose.components.settingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ThemeFontsScreen(onBack: () -> Unit) {
    val prefs = ThemeManager.prefs
    var fonts by remember { mutableStateOf<List<FontEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        fonts = withContext(Dispatchers.IO) {
            ThemeFontList.scan(prefs.themeFontList.getValue())
        }
    }

    fun persist(next: List<FontEntry>) {
        fonts = next
        prefs.themeFontList.setValue(ThemeFontList.encode(next))
    }

    fun move(index: Int, offset: Int) {
        val target = index + offset
        if (target !in fonts.indices) return
        persist(
            fonts.toMutableList().apply {
                val item = this[index]
                this[index] = this[target]
                this[target] = item
            },
        )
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
                }
                fonts.forEachIndexed { index, entry ->
                    if (index > 0) SettingsRowDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (entry.enabled) ToggleableState.On else ToggleableState.Off,
                            onClick = {
                                persist(
                                    fonts.toMutableList().apply {
                                        this[index] = entry.copy(enabled = !entry.enabled)
                                    },
                                )
                            },
                        )
                        Text(
                            text = entry.name,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        IconButton(
                            onClick = { move(index, -1) },
                            enabled = index > 0,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).rotate(180f),
                            )
                        }
                        IconButton(
                            onClick = { move(index, 1) },
                            enabled = index < fonts.lastIndex,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
