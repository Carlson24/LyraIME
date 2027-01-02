/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.ime.keyboard.KeyBehavior
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.encodeToString

class TextKeyboardStructureTest :
    StringSpec({
        "dynamic bindings mark a keyboard as dynamic" {
            val dynamic = Theme.json.decodeFromString<TextKeyboard>(
                """{"rows":[{"keys":[{"dynamic":"lssp_two_b1_bzy"}]}]}""",
            )
            dynamic.hasDynamicKeys shouldBe true
            val normal = Theme.json.decodeFromString<TextKeyboard>(
                """{"rows":[{"keys":[{"actions":{"click":"q"}}]}]}""",
            )
            normal.hasDynamicKeys shouldBe false
        }

        "dynamic_original decodes and round-trips" {
            val keyboard = Theme.json.decodeFromString<TextKeyboard>(
                """{"name":"动态","dynamic_original":"wanlssp","rows":[{"keys":[{"dynamic":"lssp_two_b1_bzy"}]}]}""",
            )
            keyboard.dynamicOriginal shouldBe "wanlssp"
            keyboard.hasDynamicKeys shouldBe true
            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            Theme.json.decodeFromString<TextKeyboard>(encoded).dynamicOriginal shouldBe "wanlssp"
        }

        "nested actions and geometry decode" {
            val json =
                """
                {
                  "round_corner": { "all": 5 },
                  "offset": { "text": { "x": 2, "y": -1 } },
                  "shadow": { "radius": 3, "direction": ["right", "down"] },
                  "border": { "width": 2 },
                  "rows": [
                    {
                      "keys": [
                        {
                          "actions": {
                            "click": "q",
                            "long_click": { "send": "BackSpace", "repeatable": true },
                            "swipe": { "up": "`" },
                            "state": { "has_menu": "Tab" }
                          },
                          "offset": { "text": { "x": 3, "y": 0 } },
                          "round_corner": { "all": 6, "top_left": 4 },
                          "shadow": { "radius": 2, "direction": ["right"] },
                          "fonts": { "key": 19, "symbol": 10, "hint": 9 },
                          "border": { "width": 1, "color": "key_border_color" }
                        }
                      ]
                    }
                  ]
                }
                """.trimIndent()
            val keyboard = Theme.json.decodeFromString<TextKeyboard>(json)
            keyboard.roundCorner.all shouldBe 5f
            keyboard.offset.text.x shouldBe 2f
            keyboard.shadow.radius shouldBe 3f
            keyboard.border.width shouldBe 2
            val key = keyboard.rows.single().keys.single()
            key.actions.click shouldBe ActionValue.Direct("q")
            (key.actions.longClick as ActionValue.Spec).spec.repeatable shouldBe true
            key.actions.swipe.up shouldBe ActionValue.Direct("`")
            key.actions.state.hasMenu shouldBe ActionValue.Direct("Tab")
            key.actions.toBehaviorMap().keys shouldBe
                setOf(
                    KeyBehavior.CLICK,
                    KeyBehavior.LONG_CLICK,
                    KeyBehavior.SWIPE_UP,
                    KeyBehavior.HAS_MENU,
                )
            key.offset.text.x shouldBe 3f
            key.roundCorner.all shouldBe 6f
            key.roundCorner.topLeft shouldBe 4f
            key.shadow.radius shouldBe 2f
            key.fonts.key shouldBe 19f
            key.border.width shouldBe 1
            key.border.color shouldBe "key_border_color"

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
            decoded shouldBe keyboard
        }

        "key style defaults to empty for click derivation and keeps explicit default" {
            val omitted = Theme.json.decodeFromString<TextKeyboard>(
                """{"rows":[{"keys":[{"actions":{"click":"q"}}]}]}""",
            )
            omitted.rows.single().keys.single().style shouldBe ""
            val explicitDefault = Theme.json.decodeFromString<TextKeyboard>(
                """{"rows":[{"keys":[{"style":"default","actions":{"click":"q"}}]}]}""",
            )
            explicitDefault.rows.single().keys.single().style shouldBe "default"
            val explicit = Theme.json.decodeFromString<TextKeyboard>(
                """{"rows":[{"keys":[{"style":"w","actions":{"click":"q"}}]}]}""",
            )
            explicit.rows.single().keys.single().style shouldBe "w"
            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), omitted)
            Theme.json.decodeFromString<TextKeyboard>(encoded).rows.single().keys.single().style shouldBe ""
        }

        "navbar flag decodes and round-trips" {
            val keyboard = Theme.json.decodeFromString<TextKeyboard>(
                """{"name":"设置与导航","navbar":true,"rows":[{"keys":[]}]}""",
            )
            keyboard.navbar shouldBe true
            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            Theme.json.decodeFromString<TextKeyboard>(encoded).navbar shouldBe true
            Theme.json.decodeFromString<TextKeyboard>("{}").navbar shouldBe false
        }

        "legacy flat key fields are rejected with migration hints" {
            val json =
                """
                {
                  "rows": [
                    { "keys": [ { "click": "q" } ] }
                  ]
                }
                """.trimIndent()
            val error = shouldThrow<Exception> { Theme.json.decodeFromString<TextKeyboard>(json) }
            (error.message.orEmpty()).contains("use actions.click") shouldBe true
        }

        "lazy_double_click is rejected" {
            val json =
                """
                {
                  "rows": [
                    { "keys": [ { "actions": {}, "lazy_double_click": "x" } ] }
                  ]
                }
                """.trimIndent()
            val error = shouldThrow<Exception> { Theme.json.decodeFromString<TextKeyboard>(json) }
            (error.message.orEmpty()).contains("lazy_double_click") shouldBe true
        }

        "round_corner corners are rejected on keyboard level" {
            val error = shouldThrow<Exception> {
                Theme.json.decodeFromString<TextKeyboard>("""{"round_corner":{"all":1,"top_left":2}}""")
            }
            error.message.orEmpty().contains("only allows 'all'") shouldBe true
        }

        "unknown action group field is rejected" {
            val error = shouldThrow<Exception> {
                Theme.json.decodeFromString<TextKeyboard>(
                    """{"rows":[{"keys":[{"actions":{"swipe":{"diagonal":"x"}}}]}]}""",
                )
            }
            error.message.orEmpty().contains("diagonal") shouldBe true
        }
    })
