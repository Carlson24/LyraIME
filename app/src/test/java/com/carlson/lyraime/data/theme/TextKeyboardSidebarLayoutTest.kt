/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.SidebarLayoutConfig
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TextKeyboardSidebarLayoutTest :
    StringSpec({
        "legacy sidebar_layout string survives decoding and serialization" {
            val keyboard =
                Theme.json.decodeFromString<TextKeyboard>(
                    """{"sidebar_layout":"keyboard_zrm"}""",
                )
            keyboard.sidebarLayout shouldBe "keyboard_zrm"
            keyboard.sidebarLayoutConfig shouldBe null

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
            decoded.sidebarLayout shouldBe "keyboard_zrm"
            decoded.sidebarLayoutConfig shouldBe null
        }

        "custom sidebar_layout table survives decoding and serialization" {
            val json =
                """
                {
                  "sidebar_layout": {
                    "keys": "keyboard",
                    "scheme": {
                      "initials": {"zh": "v", "ch": "i", "sh": "u"},
                      "finals": {"a": "a", "ai": "l", "ang": "h"},
                      "zero_initials": {"a": "aa", "ai": "ai"},
                      "zero_initial_alts": {"ai": "al"}
                    },
                    "segment_alias": true
                  }
                }
                """.trimIndent()
            val keyboard = Theme.json.decodeFromString<TextKeyboard>(json)
            keyboard.sidebarLayout shouldBe ""
            val config = keyboard.sidebarLayoutConfig
            config shouldBe
                SidebarLayoutConfig(
                    keys = "keyboard",
                    initials = mapOf("zh" to "v", "ch" to "i", "sh" to "u"),
                    finals = mapOf("a" to "a", "ai" to "l", "ang" to "h"),
                    zeroInitials = mapOf("a" to "aa", "ai" to "ai"),
                    zeroInitialAlts = mapOf("ai" to "al"),
                    segmentAlias = true,
                )

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
            decoded.sidebarLayoutConfig shouldBe config
        }

        "custom sidebar_layout with preset scheme name survives decoding" {
            val keyboard =
                Theme.json.decodeFromString<TextKeyboard>(
                    """{"sidebar_layout":{"keys":"keyboard","scheme":"flypy"}}""",
                )
            keyboard.sidebarLayoutConfig shouldBe
                SidebarLayoutConfig(keys = "keyboard", scheme = "flypy")

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
            decoded.sidebarLayoutConfig shouldBe keyboard.sidebarLayoutConfig
        }
    })
