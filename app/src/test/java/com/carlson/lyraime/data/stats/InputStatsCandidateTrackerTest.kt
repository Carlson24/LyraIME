/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import com.carlson.lyraime.core.CandidateProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class InputStatsCandidateTrackerTest :
    StringSpec({
        fun candidate(
            text: String,
            type: String,
        ) = CandidateProto(text = text, comment = "", type = type, label = "1")

        "returns the highlighted candidate type when it matches the commit" {
            InputStatsCandidateTracker.update(
                arrayOf(candidate("你好", "phrase"), candidate("你好世界啊", "sentence")),
                highlightedIndex = 1,
            )
            InputStatsCandidateTracker.consumeType("你好世界啊") shouldBe "sentence"
        }

        "falls back to an exact candidate text match" {
            InputStatsCandidateTracker.update(
                arrayOf(candidate("你好", "phrase"), candidate("你好世界啊", "sentence")),
                highlightedIndex = 0,
            )
            InputStatsCandidateTracker.consumeType("你好世界啊") shouldBe "sentence"
        }

        "clears state after consuming and on explicit clear" {
            InputStatsCandidateTracker.update(arrayOf(candidate("你好世界啊", "sentence")), 0)
            InputStatsCandidateTracker.consumeType("你好世界啊") shouldBe "sentence"
            InputStatsCandidateTracker.consumeType("你好世界啊") shouldBe null
            InputStatsCandidateTracker.update(arrayOf(candidate("你好世界啊", "sentence")), 0)
            InputStatsCandidateTracker.clear()
            InputStatsCandidateTracker.consumeType("你好世界啊") shouldBe null
        }
    })
