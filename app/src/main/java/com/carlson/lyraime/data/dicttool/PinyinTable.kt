/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

import android.content.Context
import java.io.BufferedReader

/**
 * Character to pinyin lookup backed by the bundled `zi.csv` asset.
 *
 * The pinyin is kept exactly as written in the asset, tone marks included. Characters with more
 * than one entry are treated as polyphonic and ordered by descending weight.
 */
class PinyinTable private constructor(
    private val table: Map<Char, List<Reading>>,
) {
    data class Reading(
        val pinyin: String,
        val weight: Long,
    )

    val size: Int get() = table.size

    fun readings(char: Char): List<Reading>? = table[char]

    fun isPolyphonic(char: Char): Boolean = (table[char]?.size ?: 0) > 1

    /**
     * Appends readings from [supplement] that do not exist yet. Existing readings and their
     * weights always win; duplicates are matched by the exact pinyin.
     */
    fun merge(supplement: PinyinTable): PinyinTable {
        if (supplement.table.isEmpty()) return this
        val merged = HashMap<Char, MutableList<Reading>>(table.size + supplement.table.size)
        table.forEach { (char, readings) -> merged[char] = readings.toMutableList() }
        supplement.table.forEach { (char, readings) ->
            val existing = merged.getOrPut(char) { mutableListOf() }
            readings.forEach { reading ->
                if (existing.none { it.pinyin == reading.pinyin }) existing += reading
            }
        }
        return PinyinTable(
            merged.mapValues { (_, readings) ->
                readings.sortedByDescending { it.weight }
            },
        )
    }

    companion object {
        private const val BOM = '\uFEFF'

        fun parse(lines: Sequence<String>): PinyinTable {
            val result = HashMap<Char, MutableList<Reading>>()
            lines.forEach { raw ->
                val line = raw.removeSuffix("\r").removePrefix(BOM.toString())
                if (line.isBlank()) return@forEach
                val cols = line.split('\t')
                if (cols.size < 2) return@forEach
                val char = cols[0].trim().singleOrNull() ?: return@forEach
                val pinyin = cols[1].trim()
                if (pinyin.isEmpty()) return@forEach
                val weight = cols.getOrNull(2)?.trim()?.toLongOrNull() ?: 0L
                result.getOrPut(char) { mutableListOf() } += Reading(pinyin, weight)
            }
            return PinyinTable(
                result.mapValues { (_, readings) ->
                    readings.sortedByDescending { it.weight }
                },
            )
        }

        fun read(reader: BufferedReader): PinyinTable = reader.use {
            parse(it.lineSequence())
        }

        fun empty(): PinyinTable = PinyinTable(emptyMap())
    }
}

/**
 * Lazily loads [PinyinTable] from the bundled `zi.csv` asset and keeps it in memory.
 */
object PinyinTableLoader {
    private const val ASSET_NAME = "zi.csv"

    @Volatile
    private var cached: PinyinTable? = null

    fun load(context: Context): PinyinTable {
        cached?.let { return it }
        return synchronized(this) {
            cached ?: context.applicationContext.assets
                .open(ASSET_NAME)
                .bufferedReader(Charsets.UTF_8)
                .use { reader -> PinyinTable.parse(reader.lineSequence()) }
                .also { cached = it }
        }
    }
}
