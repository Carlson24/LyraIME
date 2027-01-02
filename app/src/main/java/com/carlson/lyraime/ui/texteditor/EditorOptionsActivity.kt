/*
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 *
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package com.carlson.lyraime.ui.texteditor

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.FontEntry
import com.carlson.lyraime.data.theme.ThemeFontList
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.ReorderableFontList
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.SettingsValueRow
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.settings.TextInputDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ZoomOut
import top.yukonga.miuix.kmp.theme.MiuixTheme

class EditorOptionsActivity : AppCompatActivity() {
    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        setContent {
            TrimeComposeTheme {
                EditorOptionsScreen(prefs = prefs, onBack = { finish() })
            }
        }
    }

    companion object {
        const val PREFS_NAME = "text_editor"
        const val PREF_TAB_WIDTH = "tab_width"
        const val PREF_FONT_FALLBACK = "font_fallback_files"
        const val DEFAULT_TAB_WIDTH = 4
        const val MIN_TAB_WIDTH = 1
        const val MAX_TAB_WIDTH = 16
        const val PREF_FONT_SIZE = "font_size"
        const val DEFAULT_FONT_SIZE = 14
        const val MIN_FONT_SIZE = 10
        const val MAX_FONT_SIZE = 24

        fun scanFontEntries(raw: String): List<FontEntry> = ThemeFontList.scan(raw)

        fun encodeFontOrder(entries: List<FontEntry>): String = ThemeFontList.encode(entries)

        fun enabledFontFiles(raw: String): List<String> = ThemeFontList.enabledFiles(raw)
    }
}

@Composable
private fun EditorOptionsScreen(
    prefs: SharedPreferences,
    onBack: () -> Unit,
) {
    val fonts = remember { mutableStateListOf<FontEntry>() }
    var tabWidth by remember { androidx.compose.runtime.mutableIntStateOf(prefs.getInt(EditorOptionsActivity.PREF_TAB_WIDTH, EditorOptionsActivity.DEFAULT_TAB_WIDTH)) }
    var fontSize by remember { androidx.compose.runtime.mutableIntStateOf(prefs.getInt(EditorOptionsActivity.PREF_FONT_SIZE, EditorOptionsActivity.DEFAULT_FONT_SIZE)) }
    var showTabWidthDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }

    fun persistFonts() {
        prefs.edit()
            .putString(EditorOptionsActivity.PREF_FONT_FALLBACK, EditorOptionsActivity.encodeFontOrder(fonts))
            .apply()
    }

    LaunchedEffect(Unit) {
        val entries = withContext(Dispatchers.IO) {
            EditorOptionsActivity.scanFontEntries(
                prefs.getString(EditorOptionsActivity.PREF_FONT_FALLBACK, null).orEmpty(),
            )
        }
        fonts.clear()
        fonts.addAll(entries)
        persistFonts()
    }

    val fontTitle = stringResource(R.string.text_editor_font_fallback)
    SettingsPage(title = stringResource(R.string.text_editor_editor_options), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "editor-options") {
                SettingsValueRow(
                    title = stringResource(R.string.text_editor_tab_width),
                    value = tabWidth.toString(),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    onClick = { showTabWidthDialog = true },
                    holdDownState = showTabWidthDialog,
                )
                SettingsValueRow(
                    title = stringResource(R.string.text_editor_font_size),
                    value = "$fontSize sp",
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ZoomOut) },
                    onClick = { showFontSizeDialog = true },
                    holdDownState = showFontSizeDialog,
                )
            }
            settingsSection(title = fontTitle) {
                Text(
                    text = stringResource(R.string.text_editor_font_fallback_hint),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (fonts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.text_editor_font_fallback_empty),
                        modifier = Modifier.padding(16.dp),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                } else {
                    ReorderableFontList(
                        fonts = fonts,
                        onChanged = ::persistFonts,
                        showDividers = false,
                    )
                }
            }
        }
    }

    if (showTabWidthDialog) {
        TextInputDialog(
            title = stringResource(R.string.text_editor_tab_width),
            initial = tabWidth.toString(),
            keyboardType = KeyboardType.Number,
            onDismiss = { showTabWidthDialog = false },
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let { input ->
                    val width = input.coerceIn(
                        EditorOptionsActivity.MIN_TAB_WIDTH,
                        EditorOptionsActivity.MAX_TAB_WIDTH,
                    )
                    tabWidth = width
                    prefs.edit().putInt(EditorOptionsActivity.PREF_TAB_WIDTH, width).apply()
                }
                showTabWidthDialog = false
            },
        )
    }

    if (showFontSizeDialog) {
        TextInputDialog(
            title = stringResource(R.string.text_editor_font_size),
            initial = fontSize.toString(),
            keyboardType = KeyboardType.Number,
            onDismiss = { showFontSizeDialog = false },
            onConfirm = { text ->
                text.trim().toIntOrNull()?.let { input ->
                    val size = input.coerceIn(
                        EditorOptionsActivity.MIN_FONT_SIZE,
                        EditorOptionsActivity.MAX_FONT_SIZE,
                    )
                    fontSize = size
                    prefs.edit().putInt(EditorOptionsActivity.PREF_FONT_SIZE, size).apply()
                }
                showFontSizeDialog = false
            },
        )
    }
}
