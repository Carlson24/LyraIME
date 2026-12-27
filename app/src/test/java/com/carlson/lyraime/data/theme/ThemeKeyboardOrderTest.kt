/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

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

        "keyboard order preference round-trips and drops invalid entries" {
            val encoded = encodeKeyboardOrder(listOf("b", "", "a", "b"))
            decodeKeyboardOrder(encoded) shouldBe listOf("b", "a")
            decodeKeyboardOrder("") shouldBe emptyList()
            decodeKeyboardOrder("not-json") shouldBe emptyList()
        }
    })
