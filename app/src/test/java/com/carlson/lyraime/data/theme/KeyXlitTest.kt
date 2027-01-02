/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.KeyXlitMapping
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyXlitTest :
    StringSpec({
        val layout14 = "qwertyuiopasdfghjklzxcvbnm>qqeettuuooaaddggjjlzzccbbm"
        val layout18 = "qwertyuiopasdfghjklzxcvbnm>qwwrryuiipassffhjjlzxxvbbm"

        "empty key_xlit is the default 26-key layout" {
            val keyboard = Theme.json.decodeFromString<TextKeyboard>("{}")
            keyboard.keyXlit shouldBe ""
            Theme.json.decodeFromString<TextKeyboard>("""{"key_xlit": ""}""").keyXlit shouldBe ""
        }

        "valid key_xlit survives decoding and serialization" {
            val keyboard =
                Theme.json.decodeFromString<TextKeyboard>(
                    """{"key_xlit": "$layout14"}""",
                )
            keyboard.keyXlit shouldBe layout14

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            Theme.json.decodeFromString<TextKeyboard>(encoded).keyXlit shouldBe layout14
        }

        "key_xlit parser accepts both shared-key layouts" {
            val parsed14 = KeyXlitMapping.parse(layout14)!!
            parsed14.from.length shouldBe parsed14.to.length
            parsed14.transform("qwerty") shouldBe "qqeett"

            val parsed18 = KeyXlitMapping.parse(layout18)!!
            parsed18.from.length shouldBe parsed18.to.length
            parsed18.transform("qwerty") shouldBe "qwwrry"
        }

        "non-empty key_xlit with mismatched lengths is a theme error" {
            shouldThrow<IllegalArgumentException> {
                Theme.json.decodeFromString<TextKeyboard>(
                    """{"key_xlit": "abc>de"}""",
                )
            }
        }

        "non-empty key_xlit without a valid separator is a theme error" {
            shouldThrow<IllegalArgumentException> {
                Theme.json.decodeFromString<TextKeyboard>("""{"key_xlit": "abc"}""")
            }
            shouldThrow<IllegalArgumentException> {
                Theme.json.decodeFromString<TextKeyboard>("""{"key_xlit": "abc>de>f"}""")
            }
            shouldThrow<IllegalArgumentException> {
                Theme.json.decodeFromString<TextKeyboard>("""{"key_xlit": ">abc"}""")
            }
        }
    })
