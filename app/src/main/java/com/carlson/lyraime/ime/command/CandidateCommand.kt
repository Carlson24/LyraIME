/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.command

import com.carlson.lyraime.core.CandidateProto
import com.carlson.lyraime.core.MenuProto
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.util.customFormatDateTime

sealed interface CandidateCommand {
    data class Run(
        val target: String,
    ) : CandidateCommand

    data class Send(
        val keySpec: String,
    ) : CandidateCommand

    data class Toggle(
        val option: String,
    ) : CandidateCommand

    data class Date(
        val pattern: String,
    ) : CandidateCommand

    data class Text(
        val text: String,
    ) : CandidateCommand

    data class Unknown(
        val name: String,
        val argument: String,
    ) : CandidateCommand
}

data class CommandCandidate(
    val displayText: String,
    val command: CandidateCommand,
)

private val COMPLETE_DATE_MARKER = Regex("""date\[[^\[\]]+]""")

fun String.hasCompleteDateMarker(): Boolean = COMPLETE_DATE_MARKER.containsMatchIn(this)

fun CommandCandidate.resolveDisplayText(
    formatDate: (String) -> String = ::customFormatDateTime,
): String = when (val cmd = command) {
    is CandidateCommand.Date ->
        if (displayText.hasCompleteDateMarker()) {
            runCatching { formatDate(cmd.pattern) }
                .getOrNull()
                ?.let { formatted ->
                    COMPLETE_DATE_MARKER.replace(displayText) { formatted }
                }
                ?: displayText
        } else {
            displayText
        }

    else -> displayText
}

object CandidateCommandParser {
    private const val PREFIX = "\$CMD("
    private const val HEX_DIGITS = "0123456789abcdefABCDEF"

    private data class ParsedString(
        val value: String,
        val next: Int,
    )

    fun parse(candidate: String): CommandCandidate? {
        val input = candidate.trim()
        if (!input.startsWith(PREFIX)) return null

        var index = PREFIX.length
        val label = parseQuotedString(input, skipWhitespace(input, index)) ?: return null
        index = skipWhitespace(input, label.next)
        if (input.getOrNull(index) != ',') return null

        index = skipWhitespace(input, index + 1)
        val command = parseQuotedString(input, index) ?: return null
        index = skipWhitespace(input, command.next)
        if (input.getOrNull(index) != ')') return null

        index = skipWhitespace(input, index + 1)
        if (index != input.length) return null

        return CommandCandidate(
            displayText = label.value,
            command = parseCommand(command.value),
        )
    }

    fun displayText(
        candidate: String,
        formatDate: (String) -> String = ::customFormatDateTime,
    ): String = parse(candidate)?.resolveDisplayText(formatDate) ?: candidate

    fun isCommandCandidate(candidate: String): Boolean = parse(candidate) != null

    private fun parseCommand(expression: String): CandidateCommand {
        val input = expression.trim()
        val open = input.indexOf('(')
        val close = input.lastIndexOf(')')
        if (open <= 0 || close != input.lastIndex || close <= open) {
            return CandidateCommand.Unknown(input, "")
        }

        val name = input.substring(0, open).trim()
        if (name.isEmpty()) return CandidateCommand.Unknown(input, "")
        val argument = input.substring(open + 1, close)
        return when (name) {
            "ime.run" -> CandidateCommand.Run(argument.trim())
            "ime.send" -> CandidateCommand.Send(argument.trim())
            "ime.toggle" -> CandidateCommand.Toggle(argument.trim())
            "type.date" -> CandidateCommand.Date(argument)
            "type.text" -> CandidateCommand.Text(argument)
            else -> CandidateCommand.Unknown(name, argument)
        }
    }

    private fun parseQuotedString(
        source: String,
        start: Int,
    ): ParsedString? {
        if (source.getOrNull(start) != '"') return null
        val value = StringBuilder()
        var index = start + 1
        while (index < source.length) {
            val char = source[index++]
            when (char) {
                '"' -> return ParsedString(value.toString(), index)

                '\\' -> {
                    if (index >= source.length) return null
                    when (val escaped = source[index++]) {
                        '\\' -> value.append('\\')

                        '"' -> value.append('"')

                        'n' -> value.append('\n')

                        'r' -> value.append('\r')

                        't' -> value.append('\t')

                        'b' -> value.append('\b')

                        'f' -> value.append('\u000C')

                        'u' -> {
                            val code =
                                if (index + 4 <= source.length) {
                                    source.substring(index, index + 4)
                                        .takeIf { hex -> hex.all { it in HEX_DIGITS } }
                                        ?.toInt(16)
                                } else {
                                    null
                                }
                            if (code != null) {
                                value.append(code.toChar())
                                index += 4
                            } else {
                                value.append('\\').append('u')
                            }
                        }

                        else -> value.append('\\').append(escaped)
                    }
                }

                else -> value.append(char)
            }
        }
        return null
    }

    private fun skipWhitespace(
        source: String,
        start: Int,
    ): Int {
        var index = start
        while (index < source.length && source[index].isWhitespace()) {
            index++
        }
        return index
    }
}

fun CandidateProto.withCommandDisplayText(
    formatDate: (String) -> String = ::customFormatDateTime,
): CandidateProto {
    val displayText = CandidateCommandParser.displayText(text, formatDate)
    return if (displayText == text) this else copy(text = displayText)
}

fun Array<CandidateProto>.withCommandDisplayText(
    formatDate: (String) -> String = ::customFormatDateTime,
): Array<CandidateProto> {
    if (isEmpty()) return this
    var changed = false
    val mapped =
        map { candidate ->
            val converted = candidate.withCommandDisplayText(formatDate)
            if (converted !== candidate) changed = true
            converted
        }
    return if (changed) mapped.toTypedArray() else this
}

fun MenuProto.withCommandDisplayText(
    formatDate: (String) -> String = ::customFormatDateTime,
): MenuProto {
    val mapped = candidates.withCommandDisplayText(formatDate)
    return if (mapped === candidates) this else copy(candidates = mapped)
}

fun RimeMessage.CandidateListMessage.Data.withCommandDisplayText(
    formatDate: (String) -> String = ::customFormatDateTime,
): RimeMessage.CandidateListMessage.Data {
    val mapped = candidates.withCommandDisplayText(formatDate)
    return if (mapped === candidates) this else copy(candidates = mapped)
}
