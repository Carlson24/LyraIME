/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.view.KeyEvent
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class KeyActionTest :
    StringSpec({
        "ActionSpec populates KeyAction fields and flags" {
            val spec = ActionSpec(
                command = "sidebar_clear",
                option = "opt",
                select = "keyboard",
                toggle = "ascii_mode",
                commit = "hello",
                text = "txt",
                popupLabel = "pop",
                preview = "preview",
                shiftLock = "long",
                states = listOf("a", "b"),
                sticky = true,
                repeatable = true,
                slideCursor = true,
                slideDelete = true,
                functional = true,
                sequence = listOf(ActionValue.Direct("x"), ActionValue.Spec(ActionSpec(commit = "y"))),
                label = listOf(TextKeyboard.LabelSegment(text = "label")),
            )
            val action = KeyAction(ActionValue.Spec(spec))
            action.code shouldBe KeyEvent.KEYCODE_FUNCTION
            action.command shouldBe "sidebar_clear"
            action.option shouldBe "opt"
            action.select shouldBe "keyboard"
            action.toggle shouldBe "ascii_mode"
            action.commit shouldBe "hello"
            action.shiftLock shouldBe "long"
            action.popupLabel shouldBe "pop"
            action.isSticky shouldBe true
            action.isRepeatable shouldBe true
            action.isSlideCursor shouldBe true
            action.isSlideDelete shouldBe true
            action.isFunctional shouldBe true
            action.sequence.size shouldBe 2
            action.sequence[1] shouldBe ActionValue.Spec(ActionSpec(commit = "y"))
        }

        "empty Direct remains safe" {
            val action = KeyAction("")
            action.code shouldBe KeyEvent.KEYCODE_UNKNOWN
            action.sequence shouldBe emptyList()
        }

        "ActionValue cache reuses equal actions" {
            KeyActionManager.resetCache()
            val label = listOf(TextKeyboard.LabelSegment(text = "label"))
            val value = ActionValue.Spec(ActionSpec(command = "sidebar_clear", label = label))
            val first = KeyActionManager.getAction(value)
            val second = KeyActionManager.getAction(ActionValue.Spec(ActionSpec(command = "sidebar_clear", label = label)))
            first shouldBe second
            (first === second) shouldBe true

            val other = KeyActionManager.getAction(ActionValue.Spec(ActionSpec(command = "dynamic_clear", label = label)))
            other shouldNotBe first
        }
    })
