/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json

class ThemeKeyboardOrderTest :
    StringSpec({
        val available = listOf("a", "b", "c", "d")

        "configured keyboard order comes first and unlisted layouts keep default order" {
            orderKeyboardNames(listOf("c", "a"), available) shouldBe listOf("c", "a", "b", "d")
        }

        "empty configuration preserves available order" {
            orderKeyboardNames(emptyList(), available) shouldBe available
        }

        "unknown and duplicate entries are ignored" {
            orderKeyboardNames(listOf("missing", "b", "b", "a"), available) shouldBe
                listOf("b", "a", "c", "d")
        }

        "keyboard order issues are reported" {
            val json = Json
            fun issue(raw: String): String? = findKeyboardOrderIssue(json.parseToJsonElement(raw).let { it as kotlinx.serialization.json.JsonObject })

            issue(
                """{"preset_keyboards":{"a":{},"b":{}},"keyboard_order":["b","a"]}""",
            ) shouldBe null
            issue(
                """{"preset_keyboards":{"a":{},"b":{}},"keyboard_order":["b","b"]}""",
            ) shouldBe "keyboard_order[1]: duplicate keyboard id 'b'"
            issue(
                """{"preset_keyboards":{"a":{}},"keyboard_order":["missing"]}""",
            ) shouldBe "keyboard_order[0]: unknown keyboard id 'missing'"
            issue(
                """{"preset_keyboards":{"a":{}},"keyboard_order":[""]}""",
            ) shouldBe "keyboard_order[0]: keyboard id must not be empty"
        }
    })
