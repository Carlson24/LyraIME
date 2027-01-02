/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.ActionValueSerializer
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString

class ActionValueTest :
    StringSpec({
        "string action decodes as Direct" {
            val value = Theme.json.decodeFromString(ActionValueSerializer, "\"q\"")
            value shouldBe ActionValue.Direct("q")
        }

        "object action decodes as Spec" {
            val value = Theme.json.decodeFromString(
                ActionValueSerializer,
                """{"send":"BackSpace","repeatable":true,"label":"⌫"}""",
            ) as ActionValue.Spec
            value.spec.send shouldBe "BackSpace"
            value.spec.repeatable shouldBe true
            value.spec.label shouldBe listOf(TextKeyboard.LabelSegment(text = "⌫"))
        }

        "unknown ActionSpec field is rejected" {
            shouldThrow<SerializationException> {
                Theme.json.decodeFromString(ActionValueSerializer, """{"send":"a","unknown":1}""")
            }
        }

        "unresolved ref is rejected" {
            shouldThrow<SerializationException> {
                Theme.json.decodeFromString(ActionValueSerializer, """{"${'$'}ref":"abcd"}""")
            }
        }

        "spec with sequence and rich label round-trips" {
            val spec = ActionSpec(
                send = "Eisu_toggle",
                sequence = listOf(ActionValue.Direct("Left"), ActionValue.Spec(ActionSpec(commit = "()"))),
                label = listOf(TextKeyboard.LabelSegment(text = "(", color = "red", align = TextKeyboard.Align.LEFT)),
                popupLabel = "pop",
                preview = "preview",
                shiftLock = "long",
                states = listOf("a", "b"),
                sticky = true,
                repeatable = true,
                slideCursor = true,
                slideDelete = true,
                functional = true,
            )
            val encoded = Theme.json.encodeToString(ActionValueSerializer, ActionValue.Spec(spec))
            val decoded = Theme.json.decodeFromString(ActionValueSerializer, encoded) as ActionValue.Spec
            decoded.spec shouldBe spec
        }

        "all action fields decode" {
            val json =
                """
                {
                  "send": "a", "command": "cmd", "option": "opt", "select": "sel",
                  "toggle": "toggle", "commit": "commit", "text": "text",
                  "sequence": ["Left", {"send": "Right"}],
                  "label": {"text": ["A", "B"], "color": ["red", "blue"]},
                  "ascii_label": "A", "popup_label": "pop", "preview": "pv",
                  "shift_lock": "click", "states": ["on", "off"],
                  "sticky": true, "repeatable": true, "slide_cursor": true,
                  "slide_delete": true, "functional": true
                }
                """.trimIndent()
            val spec = Theme.json.decodeFromString(ActionSpec.serializer(), json)
            spec.command shouldBe "cmd"
            spec.option shouldBe "opt"
            spec.select shouldBe "sel"
            spec.toggle shouldBe "toggle"
            spec.commit shouldBe "commit"
            spec.text shouldBe "text"
            spec.sequence.size shouldBe 2
            spec.label.size shouldBe 2
            spec.label[0].color shouldBe "red"
            spec.asciiLabel shouldBe listOf(TextKeyboard.LabelSegment(text = "A"))
            spec.popupLabel shouldBe "pop"
            spec.preview shouldBe "pv"
            spec.shiftLock shouldBe "click"
            spec.states shouldBe listOf("on", "off")
            spec.sticky shouldBe true
            spec.functional shouldBe true
        }
    })
