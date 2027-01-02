/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import android.view.KeyEvent
import com.carlson.lyraime.data.theme.model.KeyXlitMapping

/**
 * Maps key actions to the canonical keys shown in the statistics heatmap.
 *
 * Heatmap ids deliberately differ from physical keyboard positions: shared-key layouts
 * (`key_xlit`) attribute one press to every logical letter represented by that key.
 */
object InputStatsKeys {
    const val SHIFT = "shift"
    const val BACKSPACE = "backspace"
    const val VOICE = "voice"
    const val COMMA = "comma"
    const val SPACE = "space"
    const val PERIOD = "period"
    const val ENTER = "enter"
    const val SEMICOLON = "semicolon"

    data class KeySpec(
        val keyIds: List<String>,
        val isTypingKey: Boolean,
        val isCodeCandidate: Boolean,
    )

    fun classify(
        code: Int,
        text: String?,
        keyXlit: String?,
    ): KeySpec? {
        val lower = text?.trim()?.lowercase().orEmpty()
        val textChar = lower.singleOrNull()

        if (code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z) {
            val letter = 'a' + (code - KeyEvent.KEYCODE_A)
            return KeySpec(
                keyIds = coKeyLetters(letter, keyXlit),
                isTypingKey = true,
                isCodeCandidate = true,
            )
        }
        if (code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
            val digit = '0' + (code - KeyEvent.KEYCODE_0)
            return KeySpec(listOf(digit.toString()), isTypingKey = true, isCodeCandidate = true)
        }

        return when (code) {
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT ->
                KeySpec(listOf(SHIFT), isTypingKey = false, isCodeCandidate = false)

            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL ->
                KeySpec(listOf(BACKSPACE), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_VOICE_ASSIST ->
                KeySpec(listOf(VOICE), isTypingKey = false, isCodeCandidate = false)

            KeyEvent.KEYCODE_COMMA ->
                KeySpec(listOf(COMMA), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_SPACE ->
                KeySpec(listOf(SPACE), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_PERIOD ->
                KeySpec(listOf(PERIOD), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER ->
                KeySpec(listOf(ENTER), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_SEMICOLON ->
                KeySpec(listOf(SEMICOLON), isTypingKey = true, isCodeCandidate = false)

            KeyEvent.KEYCODE_UNKNOWN -> classifyText(textChar, keyXlit)

            else -> when {
                isOtherTypingKey(code) -> KeySpec(emptyList(), isTypingKey = true, isCodeCandidate = false)
                textChar != null && textChar.isLetterOrDigit() -> classifyText(textChar, keyXlit)?.takeIf { it.isTypingKey }
                textChar != null && textChar in ",，.。;；" -> classifyText(textChar, keyXlit)
                else -> null
            }
        }
    }

    /**
     * Returns every logical letter sharing the physical key used for [letter].
     *
     * For example a layout mapping `w -> q` makes the Q key represent both `q` and `w`;
     * pressing either key credits both letters in the heatmap.
     */
    fun coKeyLetters(
        letter: Char,
        keyXlit: String?,
    ): List<String> {
        val normalized = letter.lowercaseChar()
        val mapping = KeyXlitMapping.parse(keyXlit.orEmpty()) ?: return listOf(normalized.toString())
        val target = mapping.transform(normalized.toString()).singleOrNull()?.lowercaseChar()
            ?: return listOf(normalized.toString())
        val shared =
            mapping.from.indices
                .filter { mapping.to[it].lowercaseChar() == target }
                .map { mapping.from[it].lowercaseChar().toString() }
                .distinct()
        return shared.ifEmpty { listOf(normalized.toString()) }
    }

    private fun classifyText(
        char: Char?,
        keyXlit: String?,
    ): KeySpec? {
        if (char == null) return null
        return when {
            char in 'a'..'z' -> KeySpec(coKeyLetters(char, keyXlit), isTypingKey = true, isCodeCandidate = true)
            char in '0'..'9' -> KeySpec(listOf(char.toString()), isTypingKey = true, isCodeCandidate = true)
            char == ',' || char == '，' -> KeySpec(listOf(COMMA), isTypingKey = true, isCodeCandidate = false)
            char == '.' || char == '。' -> KeySpec(listOf(PERIOD), isTypingKey = true, isCodeCandidate = false)
            char == ';' || char == '；' -> KeySpec(listOf(SEMICOLON), isTypingKey = true, isCodeCandidate = false)
            char == ' ' -> KeySpec(listOf(SPACE), isTypingKey = true, isCodeCandidate = false)
            char == '\n' -> KeySpec(listOf(ENTER), isTypingKey = true, isCodeCandidate = false)
            char.isLetterOrDigit() -> KeySpec(emptyList(), isTypingKey = true, isCodeCandidate = true)
            !char.isISOControl() -> KeySpec(emptyList(), isTypingKey = true, isCodeCandidate = false)
            else -> null
        }
    }

    private fun isOtherTypingKey(code: Int): Boolean = code in KeyEvent.KEYCODE_GRAVE..KeyEvent.KEYCODE_SLASH ||
        code in KeyEvent.KEYCODE_LEFT_BRACKET..KeyEvent.KEYCODE_RIGHT_BRACKET ||
        code in KeyEvent.KEYCODE_AT..KeyEvent.KEYCODE_PLUS ||
        code == KeyEvent.KEYCODE_APOSTROPHE ||
        code == KeyEvent.KEYCODE_BACKSLASH ||
        code == KeyEvent.KEYCODE_TAB
}
