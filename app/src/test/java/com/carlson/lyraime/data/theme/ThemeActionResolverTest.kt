/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject

class ThemeActionResolverTest :
    StringSpec({
        val json = Json

        "action_defs and refs expand inline including nested sequences" {
            val root = json.parseToJsonElement(
                """
                {
                  "action_defs": {
                    "seq": { "label": "(", "sequence": [ { "${'$'}ref": "left" }, "V" ] },
                    "left": { "send": "Left" }
                  },
                  "tool_bar": { "buttons": [ { "action": { "${'$'}ref": "seq" } } ] },
                  "keyboards": {
                    "default": {
                      "rows": [
                        { "keys": [ { "actions": { "click": { "${'$'}ref": "left" } } } ] }
                      ]
                    }
                  }
                }
                """.trimIndent(),
            ).jsonObject
            val resolved = ThemeActionResolver.resolve(root)
            resolved.containsKey("action_defs") shouldBe false

            val button = resolved["tool_bar"]!!.jsonObject["buttons"]!!.let { it as kotlinx.serialization.json.JsonArray }[0].jsonObject
            val action = button["action"]!!.jsonObject
            action["label"].toString() shouldBe "\"(\""
            val sequence = action["sequence"] as kotlinx.serialization.json.JsonArray
            sequence[0].jsonObject["send"].toString() shouldBe "\"Left\""

            val keyboard = themeJsonFormat.decodeFromJsonElement<TextKeyboard>(
                resolved["keyboards"]!!.jsonObject["default"]!!,
            )
            keyboard.rows.single().keys.single().actions.click shouldBe
                ActionValue.Spec(com.carlson.lyraime.data.theme.model.ActionSpec(send = "Left"))
        }

        "unknown ref is rejected" {
            val root = json.parseToJsonElement(
                """{"action_defs":{},"keyboards":{"default":{"rows":[{"keys":[{"actions":{"click":{"${'$'}ref":"missing"}}}]}]}}}""",
            ).jsonObject
            shouldThrow<IllegalArgumentException> { ThemeActionResolver.resolve(root) }
        }

        "cyclic ref is rejected" {
            val root = json.parseToJsonElement(
                """
                {
                  "action_defs": {
                    "a": { "sequence": [ { "${'$'}ref": "b" } ] },
                    "b": { "sequence": [ { "${'$'}ref": "a" } ] }
                  },
                  "keyboards": {
                    "default": { "rows": [ { "keys": [ { "actions": { "click": { "${'$'}ref": "a" } } } ] } ] }
                  }
                }
                """.trimIndent(),
            ).jsonObject
            shouldThrow<IllegalArgumentException> { ThemeActionResolver.resolve(root) }
        }
    })
