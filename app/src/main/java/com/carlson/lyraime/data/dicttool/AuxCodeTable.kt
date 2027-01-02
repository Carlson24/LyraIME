/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

import java.io.BufferedReader

/**
 * Character to auxiliary code lookup, parsed from a user supplied file.
 */
class AuxCodeTable private constructor(
    private val table: Map<Char, List<String>>,
) {
    fun codes(char: Char): List<String> = table[char].orEmpty()

    fun contains(char: Char): Boolean = table.containsKey(char)

    val size: Int get() = table.size

    companion object {
        private const val BOM = '\uFEFF'

        fun parse(lines: Sequence<String>): AuxCodeTable {
            val result = HashMap<Char, MutableList<String>>()
            lines.forEach { raw ->
                val line = raw.removeSuffix("\r").removePrefix(BOM.toString())
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEach
                val cols = line.split('\t')
                if (cols.size < 2) return@forEach
                val char = cols[0].trim().singleOrNull() ?: return@forEach
                val codes = cols[1]
                    .split(',')
                    .map { code -> code.filterNot { it.isWhitespace() } }
                    .filter { it.isNotEmpty() }
                if (codes.isEmpty()) return@forEach
                val bucket = result.getOrPut(char) { mutableListOf() }
                codes.forEach { code ->
                    if (code !in bucket) bucket += code
                }
            }
            return AuxCodeTable(result)
        }

        fun read(reader: BufferedReader): AuxCodeTable = reader.use {
            parse(it.lineSequence())
        }

        fun empty(): AuxCodeTable = AuxCodeTable(emptyMap())
    }
}
