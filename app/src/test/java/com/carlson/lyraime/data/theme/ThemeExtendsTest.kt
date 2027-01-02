/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class ThemeExtendsTest :
    StringSpec({
        val json = Json

        "extends accepts a string or a list of strings" {
            ThemeLoader.parseParentIds(json.parseToJsonElement("{}").jsonObject) shouldBe emptyList()
            ThemeLoader.parseParentIds(json.parseToJsonElement("""{"extends":"Base"}""").jsonObject) shouldBe listOf("Base")
            ThemeLoader.parseParentIds(
                json.parseToJsonElement("""{"extends":["Base","Variant"]}""").jsonObject,
            ) shouldBe listOf("Base", "Variant")
        }

        "invalid extends values are rejected" {
            shouldThrow<IllegalArgumentException> {
                ThemeLoader.parseParentIds(json.parseToJsonElement("""{"extends":""}""").jsonObject)
            }
            shouldThrow<IllegalArgumentException> {
                ThemeLoader.parseParentIds(json.parseToJsonElement("""{"extends":[1]}""").jsonObject)
            }
            shouldThrow<IllegalArgumentException> {
                ThemeLoader.parseParentIds(json.parseToJsonElement("""{"extends":{}}""").jsonObject)
            }
        }

        "mergeJson deep-merges objects and replaces arrays" {
            val base = json.parseToJsonElement(
                """{"a":{"x":1,"y":2},"arr":[1,2],"keep":true,"action_defs":{"one":{"send":"a"}}}""",
            )
            val override = json.parseToJsonElement(
                """{"a":{"y":3,"z":4},"arr":[3],"child":"c","action_defs":{"two":{"send":"b"}}}""",
            )
            val merged = ThemeLoader.mergeJson(base, override)
            merged shouldBe
                json.parseToJsonElement(
                    """{"a":{"x":1,"y":3,"z":4},"arr":[3],"keep":true,"action_defs":{"one":{"send":"a"},"two":{"send":"b"}},"child":"c"}""",
                )
        }

        "mergeJson child scalar replaces parent object and vice versa" {
            val obj = json.parseToJsonElement("""{"a":{"x":1}}""")
            val scalar = json.parseToJsonElement("""{"a":"plain"}""")
            ThemeLoader.mergeJson(obj, scalar) shouldBe scalar
            ThemeLoader.mergeJson(scalar, obj) shouldBe obj
        }
    })
