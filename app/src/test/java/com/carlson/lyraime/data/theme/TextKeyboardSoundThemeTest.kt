/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe

class TextKeyboardSoundThemeTest :
    BehaviorSpec({
        Given("a keyboard with a bound sound theme") {
            When("decoded from JSON") {
                val keyboard =
                    Theme.json.decodeFromString<TextKeyboard>(
                        """
                        {
                          "sound_theme": "typewriter"
                        }
                        """.trimIndent(),
                    )

                Then("the sound theme is preserved") {
                    keyboard.soundTheme shouldBe "typewriter"
                }

                Then("it survives a serialization round trip") {
                    val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
                    val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
                    decoded.soundTheme shouldBe "typewriter"
                }
            }
        }

        Given("a keyboard without a sound theme") {
            When("decoded from JSON") {
                val keyboard = Theme.json.decodeFromString<TextKeyboard>("{}")

                Then("the sound theme is empty") {
                    keyboard.soundTheme shouldBe ""
                }
            }
        }
    })
