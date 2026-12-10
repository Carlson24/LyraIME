/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.dicttool

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.BufferedReader
import java.io.Writer

/**
 * Processes a Rime dictionary line by line.
 *
 * The header (from the first `---` up to and including the closing `...`) is copied verbatim.
 * Comments, blank lines and lines without a usable code are passed through unchanged.
 */
class DictProcessor(
    private val options: DictToolOptions,
    private val pinyinTable: PinyinTable?,
    private val auxTable: AuxCodeTable?,
) {
    class FormatException(
        val reason: Reason,
        message: String,
    ) : Exception(message) {
        enum class Reason {
            MISSING_START,
            MISSING_END,
        }
    }

    data class DecisionRequest(
        val word: String,
        val charIndex: Int,
        val char: Char,
        val candidates: List<PinyinTable.Reading>,
        val lineNumber: Long,
        val entries: Long,
    )

    sealed interface ReadingChoice {
        data class Use(val reading: PinyinTable.Reading) : ReadingChoice

        data object CommentLine : ReadingChoice
    }

    data class Progress(
        val lines: Long,
        val entries: Long,
    )

    suspend fun process(
        reader: BufferedReader,
        writer: Writer,
        eol: String = "\n",
        onDecision: suspend (DecisionRequest) -> ReadingChoice = { ReadingChoice.Use(it.candidates.first()) },
        onProgress: (Progress) -> Unit = {},
    ): DictProcessReport {
        if (options.addPinyin && pinyinTable == null) {
            throw IllegalArgumentException("Pinyin table is required when adding codes")
        }

        val stats = Stats()
        val header = readHeader(reader)
        header.forEach {
            writer.write(it)
            writer.write(eol)
        }

        var lineNumber = header.size.toLong()
        while (true) {
            currentCoroutineContext().ensureActive()
            val line = reader.readLine() ?: break
            lineNumber++
            stats.bodyLines++
            writer.write(processLine(line, lineNumber, onDecision, stats))
            writer.write(eol)
            if (stats.bodyLines % PROGRESS_INTERVAL == 0L) {
                onProgress(Progress(lineNumber, stats.entries))
            }
        }
        writer.flush()
        onProgress(Progress(lineNumber, stats.entries))

        return DictProcessReport(
            bodyLineCount = stats.bodyLines,
            entryCount = stats.entries,
            generatedCodeCount = stats.generated,
            keptCodeCount = stats.kept,
            commentedCount = stats.commented,
            untouchedLineCount = stats.untouched,
            autoReadings = stats.autoReadings.toList(),
            autoReadingCount = stats.autoReadingCount,
            autoReadingsTruncated = stats.autoReadingCount > stats.autoReadings.size,
            commentedEntries = stats.commentedEntries.toList(),
            commentedEntriesTruncated = stats.commentedTruncated,
            missingAux = stats.missingAux.entries
                .sortedByDescending { it.value }
                .map { DictProcessReport.MissingAux(it.key, it.value) },
            previewOnly = options.previewOnly,
        )
    }

    private suspend fun processLine(
        line: String,
        lineNumber: Long,
        onDecision: suspend (DecisionRequest) -> ReadingChoice,
        stats: Stats,
    ): String {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) {
            stats.untouched++
            return line
        }
        if (!options.addPinyin && !options.addAux) {
            stats.untouched++
            return line
        }

        val cols = line.split('\t')
        val word = cols[0]
        if (word.isEmpty()) {
            return comment(line, word, lineNumber, DictProcessReport.Reason.EmptyWord, stats)
        }

        val code = extractCode(cols)
        if (!options.addPinyin && code.isEmpty()) {
            stats.untouched++
            return line
        }

        stats.entries++
        val chars = word.filterNot { it in options.ignoreChars }.toList()
        if (chars.isEmpty()) {
            stats.untouched++
            return line
        }

        val regenerate = options.addPinyin && (code.isEmpty() || options.overwriteExistingCode)
        val syllables = if (regenerate) {
            val unmapped = chars.firstOrNull { pinyinTable?.readings(it).isNullOrEmpty() }
            if (unmapped != null) {
                return comment(
                    line,
                    word,
                    lineNumber,
                    DictProcessReport.Reason.UnmappedCharacter(unmapped),
                    stats,
                )
            }
            generateCode(word, chars, lineNumber, stats, onDecision)
                ?: return comment(line, word, lineNumber, DictProcessReport.Reason.UserSkipped, stats)
        } else {
            val parts = splitCode(code)
            if (parts.size != chars.size) {
                return comment(
                    line,
                    word,
                    lineNumber,
                    DictProcessReport.Reason.CodeMismatch(parts.size, chars.size),
                    stats,
                )
            }
            stats.kept++
            parts
        }

        val finalSyllables = if (options.addAux) {
            applyAux(syllables, chars, stats)
        } else {
            syllables
        }
        if (regenerate) stats.generated++

        return buildLine(cols, finalSyllables)
    }

    private suspend fun generateCode(
        word: String,
        chars: List<Char>,
        lineNumber: Long,
        stats: Stats,
        onDecision: suspend (DecisionRequest) -> ReadingChoice,
    ): List<String>? {
        val table = pinyinTable ?: return null
        val result = ArrayList<String>(chars.size)
        for ((index, char) in chars.withIndex()) {
            val readings = table.readings(char)
                ?: error("Missing pinyin for character $char")
            val chosen = if (readings.size == 1) {
                readings.first()
            } else if (!options.manualReading) {
                readings.first().also { stats.recordAuto(char, it, lineNumber, word) }
            } else {
                when (
                    val choice = onDecision(
                        DecisionRequest(
                            word = word,
                            charIndex = index,
                            char = char,
                            candidates = readings,
                            lineNumber = lineNumber,
                            entries = stats.entries,
                        ),
                    )
                ) {
                    is ReadingChoice.Use -> choice.reading
                    ReadingChoice.CommentLine -> return null
                }
            }
            result += chosen.pinyin
        }
        return result
    }

    private fun applyAux(
        syllables: List<String>,
        chars: List<Char>,
        stats: Stats,
    ): List<String> {
        val separator = options.effectiveSeparator
        return syllables.mapIndexed { index, syllable ->
            val base = stripAux(syllable)
            val char = chars[index]
            val codes = auxTable?.codes(char).orEmpty()
            if (codes.isEmpty()) {
                stats.missingAux.merge(char, 1, Int::plus)
                base + separator
            } else {
                base + separator + codes.joinToString(",")
            }
        }
    }

    private fun stripAux(syllable: String): String {
        val separator = options.effectiveSeparator
        val at = syllable.indexOf(separator)
        return if (at >= 0) syllable.substring(0, at) else syllable
    }

    private fun splitCode(code: String): List<String> = code
        .trim()
        .split(WHITESPACE)
        .filter { it.isNotEmpty() }
        .map { stripAux(it) }

    private fun extractCode(cols: List<String>): String {
        if (cols.size >= 3) return cols[1].trim()
        if (cols.size == 2) {
            val second = cols[1].trim()
            return if (second.isEmpty() || second.toLongOrNull() != null) "" else second
        }
        return ""
    }

    private fun extractWeight(cols: List<String>): String? = when {
        cols.size >= 3 -> cols[2].trim().ifEmpty { null }
        cols.size == 2 -> cols[1].trim().takeIf { it.toLongOrNull() != null }
        else -> null
    }

    private fun buildLine(
        cols: List<String>,
        syllables: List<String>,
    ): String = buildString {
        append(cols[0])
        append('\t')
        append(syllables.joinToString(" "))
        append('\t')
        append(extractWeight(cols) ?: options.defaultWeight)
        cols.drop(3).forEach {
            append('\t')
            append(it)
        }
    }

    private fun comment(
        line: String,
        word: String,
        lineNumber: Long,
        reason: DictProcessReport.Reason,
        stats: Stats,
    ): String {
        stats.commented++
        stats.addCommented(lineNumber, word, reason)
        return "#$line"
    }

    private fun readHeader(reader: BufferedReader): List<String> {
        val header = mutableListOf<String>()
        var started = false
        while (true) {
            val line = reader.readLine() ?: break
            header += line
            val trimmed = line.removePrefix("\uFEFF").trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            if (!started) {
                if (trimmed != DOC_START) {
                    throw FormatException(
                        FormatException.Reason.MISSING_START,
                        "Dictionary header must start with '$DOC_START'",
                    )
                }
                started = true
                continue
            }
            if (trimmed == DOC_END) return header
        }
        throw FormatException(
            if (started) {
                FormatException.Reason.MISSING_END
            } else {
                FormatException.Reason.MISSING_START
            },
            "Dictionary header is invalid",
        )
    }

    private class Stats {
        var bodyLines = 0L
        var entries = 0L
        var generated = 0L
        var kept = 0L
        var commented = 0L
        var untouched = 0L
        var commentedTruncated = false
        var autoReadingCount = 0L
        val autoReadings = ArrayList<DictProcessReport.AutoReading>()
        val commentedEntries = ArrayList<DictProcessReport.CommentedEntry>()
        val missingAux = LinkedHashMap<Char, Int>()

        fun recordAuto(
            char: Char,
            reading: PinyinTable.Reading,
            lineNumber: Long,
            word: String,
        ) {
            autoReadingCount++
            if (autoReadings.size >= MAX_AUTO_READINGS) return
            autoReadings += DictProcessReport.AutoReading(
                char = char,
                chosen = reading.pinyin,
                weight = reading.weight,
                lineNumber = lineNumber,
                word = word,
            )
        }

        fun addCommented(
            lineNumber: Long,
            word: String,
            reason: DictProcessReport.Reason,
        ) {
            if (commentedEntries.size >= MAX_REPORTED_ENTRIES) {
                commentedTruncated = true
                return
            }
            commentedEntries += DictProcessReport.CommentedEntry(lineNumber, word, reason)
        }
    }

    companion object {
        const val DOC_START = "---"
        const val DOC_END = "..."

        private const val PROGRESS_INTERVAL = 100L
        private const val MAX_REPORTED_ENTRIES = 2000
        private const val MAX_AUTO_READINGS = 50
        private val WHITESPACE = Regex("\\s+")
    }
}
