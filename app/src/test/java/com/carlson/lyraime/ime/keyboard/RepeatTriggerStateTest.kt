/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class RepeatTriggerStateTest :
    StringSpec({
        "treats the first trigger as a press and later triggers as continuations" {
            val state = RepeatTriggerState()

            state.hasTriggered shouldBe false
            state.nextTrigger() shouldBe false
            state.hasTriggered shouldBe true
            state.nextTrigger() shouldBe true
            state.nextTrigger() shouldBe true
        }

        "starts a new sequence after reset" {
            val state = RepeatTriggerState()
            state.nextTrigger() shouldBe false
            state.nextTrigger() shouldBe true

            state.reset()

            state.hasTriggered shouldBe false
            state.nextTrigger() shouldBe false
            state.nextTrigger() shouldBe true
        }

        "supports separate bursts without leaking state" {
            val state = RepeatTriggerState()
            repeat(3) {
                state.nextTrigger() shouldBe (it > 0)
            }
            state.reset()
            repeat(2) {
                state.nextTrigger() shouldBe (it > 0)
            }
        }
    })
