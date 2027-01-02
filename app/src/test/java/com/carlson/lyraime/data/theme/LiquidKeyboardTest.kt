/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.ime.symbol.LiquidData
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class LiquidKeyboardTest :
    BehaviorSpec({
        Given("liquid keyboard with mixed shorthand keys") {
            When("decoded from JSON") {
                val json =
                    """
                    [
                      {
                        "id": "common",
                        "type": "SINGLE",
                        "name": "常用",
                        "keys": [",", ".", "?", { "text": "!", "alt_text": "！" }]
                      }
                    ]
                    """.trimIndent()
                val keyboard = Theme.json.decodeFromString<List<LiquidKeyboard.Keyboard>>(json).single()

                Then("both string and object keys are supported") {
                    keyboard.id shouldBe "common"
                    keyboard.type shouldBe LiquidData.Type.SINGLE
                    keyboard.keys shouldBe
                        listOf(
                            LiquidKeyboard.KeyItem(","),
                            LiquidKeyboard.KeyItem("."),
                            LiquidKeyboard.KeyItem("?"),
                            LiquidKeyboard.KeyItem("!", "！"),
                        )
                }
            }
        }

        Given("liquid keyboard with object-only keys") {
            When("decoded from JSON") {
                val json =
                    """
                    [
                      {
                        "id": "math",
                        "type": "SYMBOL",
                        "name": "数学",
                        "keys": [{ "text": "≤", "alt_text": "≤" }, { "text": "≈", "alt_text": "≈" }]
                      }
                    ]
                    """.trimIndent()
                val keyboard = Theme.json.decodeFromString<List<LiquidKeyboard.Keyboard>>(json).single()

                Then("object keys keep alt_text") {
                    keyboard.keys shouldBe
                        listOf(
                            LiquidKeyboard.KeyItem("≤", "≤"),
                            LiquidKeyboard.KeyItem("≈", "≈"),
                        )
                }
            }
        }

        Given("liquid keyboard category selection") {
            val categories = listOf(
                LiquidKeyboard.Keyboard(id = "history", type = LiquidData.Type.HISTORY, name = "常用"),
                LiquidKeyboard.Keyboard(id = "ascii", type = LiquidData.Type.SINGLE, name = "英文"),
                LiquidKeyboard.Keyboard(id = "emoji", type = LiquidData.Type.SINGLE, name = "表情"),
            )
            Then("empty order selects all categories in layout order") {
                LiquidData.selectCategories(categories, "").map { it.id } shouldBe
                    listOf("history", "ascii", "emoji")
            }
            Then("explicit order filters and reorders categories") {
                LiquidData.selectCategories(categories, """["emoji","history","missing"]""").map { it.id } shouldBe
                    listOf("emoji", "history")
            }
        }
    })
