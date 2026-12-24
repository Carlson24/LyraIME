// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.data.theme

import com.osfans.trime.data.theme.model.GeneralStyle
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import java.io.File

class GeneralStyleTest :
    BehaviorSpec({
        Given("Correct trime.json") {
            val dir = File("src/test/assets")
            When("loaded") {
                val json = File(dir, "trime.json").readText()
                val generalStyle = Theme.json.decodeFromString<Theme>(json).generalStyle

                Then("it should not be null") {
                    generalStyle shouldNotBe null
                    generalStyle.autoCaps shouldBe false
                    generalStyle.candidateViewHeight shouldBe 28
                    generalStyle.commentPosition shouldBe GeneralStyle.CommentPosition.RIGHT
                    generalStyle.enterLabel.go shouldBe "前往"
                    generalStyle.shadow.radius shouldBe 4f
                    generalStyle.shadow.direction shouldBe listOf("down", "right")
                    generalStyle.roundCorner.all shouldBe 8f
                    generalStyle.border.width shouldBe 1
                    generalStyle.offset.text.x shouldBe 1f
                    generalStyle.offset.symbol.y shouldBe 4f
                    generalStyle.fonts.candidate shouldBe 22f
                    generalStyle.fonts.key shouldBe 22f
                }
            }
        }

        Given("Empty style json") {
            val dir = File("src/test/assets")
            When("loaded") {
                val json = File(dir, "incorrect.json").readText()
                val generalStyle = Theme.json.decodeFromString<Theme>(json).generalStyle

                Then("with default value without exception") {
                    generalStyle.autoCaps shouldBe false
                    generalStyle.candidateBorder shouldBe 0
                    generalStyle.commentPosition shouldBe GeneralStyle.CommentPosition.RIGHT
                    generalStyle.enterLabel shouldNotBe null
                    generalStyle.enterLabel.go shouldBe "go"
                    generalStyle.roundCorner.all shouldBe 0f
                    generalStyle.shadow.radius shouldBe 0f
                    generalStyle.border.width shouldBe 0
                }
            }
        }

        Given("legacy flat style fields") {
            When("decoded") {
                Then("they are rejected") {
                    shouldThrow<Exception> {
                        Theme.json.decodeFromString<Theme>(
                            """{"name":"t","style":{"key_border":1}}""",
                        )
                    }
                }
            }
        }
    })
