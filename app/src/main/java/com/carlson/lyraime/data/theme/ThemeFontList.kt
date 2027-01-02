/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.base.DataManager
import java.io.File

data class FontEntry(
    val name: String,
    val enabled: Boolean,
)

/**
 * Scans and encodes the font fallback list stored in `files/fonts`.
 *
 * The persisted format is a comma-separated list of file names; disabled entries are prefixed
 * with `!`. This keeps the user's order intact while still allowing fonts to be toggled off.
 */
object ThemeFontList {
    private const val DISABLED_PREFIX = '!'

    private val fontExtensions = setOf("ttf", "otf", "ttc", "otc")

    fun fontsDir(): File = DataManager.fontsDir

    fun listFontFiles(): List<String> = fontsDir()
        .listFiles { file -> file.isFile && file.extension.lowercase() in fontExtensions }
        ?.map { it.name }
        ?.sorted()
        ?: emptyList()

    /**
     * Merges the persisted order and enabled state with the fonts currently on disk.
     *
     * Known fonts keep their persisted order and state, newly discovered fonts are appended and
     * disabled, and entries whose files no longer exist are dropped.
     */
    fun scan(raw: String): List<FontEntry> {
        val onDisk = listFontFiles().toMutableSet()
        val ordered = mutableListOf<FontEntry>()
        raw.split(',').forEach { token ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) return@forEach
            val disabled = trimmed.startsWith(DISABLED_PREFIX)
            val name = if (disabled) trimmed.substring(1) else trimmed
            if (name in onDisk) {
                ordered.add(FontEntry(name, enabled = !disabled))
                onDisk.remove(name)
            }
        }
        onDisk.sorted().forEach { ordered.add(FontEntry(it, enabled = false)) }
        return ordered
    }

    fun encode(entries: List<FontEntry>): String = entries.joinToString(",") {
        if (it.enabled) it.name else "$DISABLED_PREFIX${it.name}"
    }

    fun enabledFiles(raw: String): List<String> = raw.split(',').mapNotNull { token ->
        val trimmed = token.trim()
        when {
            trimmed.isEmpty() -> null
            trimmed.startsWith(DISABLED_PREFIX) -> null
            else -> trimmed
        }
    }
}
