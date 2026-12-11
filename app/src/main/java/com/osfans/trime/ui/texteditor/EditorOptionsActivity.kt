/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package com.osfans.trime.ui.texteditor

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ZoomOut
import top.yukonga.miuix.kmp.preference.SliderPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class FontEntry(val name: String, var enabled: Boolean)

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
        private const val DISABLED_PREFIX = '!'

        fun scanFontEntries(raw: String): List<FontEntry> {
            val onDisk = FontLoader.listFontFiles().toMutableSet()
            val ordered = mutableListOf<FontEntry>()
            raw.split(',').forEach { token ->
                val t = token.trim()
                if (t.isEmpty()) return@forEach
                val disabled = t.startsWith(DISABLED_PREFIX)
                val name = if (disabled) t.substring(1) else t
                if (name in onDisk) {
                    ordered.add(FontEntry(name, enabled = !disabled))
                    onDisk.remove(name)
                }
            }
            onDisk.sorted().forEach { ordered.add(FontEntry(it, enabled = false)) }
            return ordered
        }

        fun encodeFontOrder(entries: List<FontEntry>): String = entries.joinToString(",") {
            if (it.enabled) it.name else "$DISABLED_PREFIX${it.name}"
        }

        fun enabledFontFiles(raw: String): List<String> = raw.split(',').mapNotNull { token ->
            val t = token.trim()
            when {
                t.isEmpty() -> null
                t.startsWith(DISABLED_PREFIX) -> null
                else -> t
            }
        }
    }
}

@Composable
private fun EditorOptionsScreen(
    prefs: SharedPreferences,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val fonts = remember { mutableStateListOf<FontEntry>() }
    var tabWidth by remember { androidx.compose.runtime.mutableIntStateOf(prefs.getInt(EditorOptionsActivity.PREF_TAB_WIDTH, EditorOptionsActivity.DEFAULT_TAB_WIDTH)) }
    var fontSize by remember { androidx.compose.runtime.mutableIntStateOf(prefs.getInt(EditorOptionsActivity.PREF_FONT_SIZE, EditorOptionsActivity.DEFAULT_FONT_SIZE)) }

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
                SliderPreference(
                    title = stringResource(R.string.text_editor_tab_width),
                    summary = stringResource(R.string.text_editor_tab_width_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Keyboard) },
                    value = tabWidth.toFloat(),
                    onValueChange = { tabWidth = it.toInt() },
                    onValueChangeFinished = {
                        prefs.edit().putInt(EditorOptionsActivity.PREF_TAB_WIDTH, tabWidth).apply()
                    },
                    valueRange = EditorOptionsActivity.MIN_TAB_WIDTH.toFloat()..EditorOptionsActivity.MAX_TAB_WIDTH.toFloat(),
                    steps = EditorOptionsActivity.MAX_TAB_WIDTH - EditorOptionsActivity.MIN_TAB_WIDTH - 1,
                )
                SliderPreference(
                    title = stringResource(R.string.text_editor_font_size),
                    summary = stringResource(R.string.text_editor_font_size_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.ZoomOut) },
                    value = fontSize.toFloat(),
                    onValueChange = { fontSize = it.toInt() },
                    onValueChangeFinished = {
                        prefs.edit().putInt(EditorOptionsActivity.PREF_FONT_SIZE, fontSize).apply()
                    },
                    valueRange = EditorOptionsActivity.MIN_FONT_SIZE.toFloat()..EditorOptionsActivity.MAX_FONT_SIZE.toFloat(),
                    steps = EditorOptionsActivity.MAX_FONT_SIZE - EditorOptionsActivity.MIN_FONT_SIZE - 1,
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
                }
                fonts.forEachIndexed { index, entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            state = if (entry.enabled) ToggleableState.On else ToggleableState.Off,
                            onClick = {
                                fonts[index] = entry.copy(enabled = !entry.enabled)
                                persistFonts()
                            },
                        )
                        Text(
                            text = entry.name,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val previous = fonts[index - 1]
                                    fonts[index - 1] = fonts[index]
                                    fonts[index] = previous
                                    persistFonts()
                                }
                            },
                            enabled = index > 0,
                        ) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp).rotate(180f),
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < fonts.lastIndex) {
                                    val next = fonts[index + 1]
                                    fonts[index + 1] = fonts[index]
                                    fonts[index] = next
                                    persistFonts()
                                }
                            },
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
