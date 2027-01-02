/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import android.view.KeyEvent
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsKeysTest :
    StringSpec({
        val layout14 = "qwertyuiopasdfghjklzxcvbnm>qqeettuuooaaddggjjlzzccbbm"

        "shared key letters credit every represented letter" {
            InputStatsKeys.classify(KeyEvent.KEYCODE_Q, null, layout14)?.keyIds shouldBe listOf("q", "w")
            InputStatsKeys.classify(KeyEvent.KEYCODE_W, null, layout14)?.keyIds shouldBe listOf("q", "w")
            InputStatsKeys.classify(KeyEvent.KEYCODE_E, null, layout14)?.keyIds shouldBe listOf("e", "r")
            InputStatsKeys.coKeyLetters('Q', layout14) shouldBe listOf("q", "w")
        }

        "ordinary layouts keep letters separate and store digits" {
            InputStatsKeys.classify(KeyEvent.KEYCODE_Q, null, "")?.keyIds shouldBe listOf("q")
            val digit = InputStatsKeys.classify(KeyEvent.KEYCODE_7, null, "")!!
            digit.keyIds shouldBe listOf("7")
            digit.isTypingKey shouldBe true
            digit.isCodeCandidate shouldBe true
        }

        "functional keys are heatmap-only when appropriate" {
            val shift = InputStatsKeys.classify(KeyEvent.KEYCODE_SHIFT_LEFT, null, "")!!
            shift.keyIds shouldBe listOf(InputStatsKeys.SHIFT)
            shift.isTypingKey shouldBe false
            shift.isCodeCandidate shouldBe false

            val voice = InputStatsKeys.classify(KeyEvent.KEYCODE_VOICE_ASSIST, null, "")!!
            voice.keyIds shouldBe listOf(InputStatsKeys.VOICE)
            voice.isTypingKey shouldBe false

            val backspace = InputStatsKeys.classify(KeyEvent.KEYCODE_DEL, null, "")!!
            backspace.keyIds shouldBe listOf(InputStatsKeys.BACKSPACE)
            backspace.isTypingKey shouldBe true
            backspace.isCodeCandidate shouldBe false
        }

        "punctuation keys map to canonical heatmap ids" {
            InputStatsKeys.classify(KeyEvent.KEYCODE_SEMICOLON, null, "")?.keyIds shouldBe
                listOf(InputStatsKeys.SEMICOLON)
            InputStatsKeys.classify(KeyEvent.KEYCODE_COMMA, null, "")?.keyIds shouldBe listOf(InputStatsKeys.COMMA)
            InputStatsKeys.classify(KeyEvent.KEYCODE_PERIOD, null, "")?.keyIds shouldBe listOf(InputStatsKeys.PERIOD)
            InputStatsKeys.classify(KeyEvent.KEYCODE_SPACE, null, "")?.keyIds shouldBe listOf(InputStatsKeys.SPACE)
            InputStatsKeys.classify(KeyEvent.KEYCODE_ENTER, null, "")?.keyIds shouldBe listOf(InputStatsKeys.ENTER)
        }
    })
