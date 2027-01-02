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
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class LayoutPackageInheritanceTest :
    StringSpec({
        val json = Json

        fun expand(source: String) = LayoutPackageLoader.expandLayoutInheritance(
            json.parseToJsonElement(source).jsonObject,
        )

        "extends merges objects deeply and arrays index-wise with null placeholders" {
            val expanded = expand(
                """
                {
                  "name": "Demo",
                  "templates": {
                    "_template": {
                      "extends": "base",
                      "rows": [
                        null,
                        { "keys": [ null, { "label": [{ "text": "x" }], "fonts": { "key": 13 } } ] }
                      ]
                    }
                  },
                  "keyboards": {
                    "base": {
                      "name": "Base",
                      "rows": [
                        { "height": 0.2, "keys": [ { "actions": { "click": "a" }, "label": [{ "text": "A" }] } ] },
                        { "keys": [ { "actions": { "click": "b" }, "label": [{ "text": "B" }] } ] }
                      ]
                    },
                    "child": {
                      "extends": "_template",
                      "name": "Child",
                      "rows": [ null, null, { "keys": [ null, { "label": [{ "color": "red" }] } ] } ]
                    }
                  }
                }
                """.trimIndent(),
            )
            expanded.keys.contains("templates") shouldBe false
            val keyboards = expanded.getValue("keyboards").jsonObject
            keyboards.keys shouldBe setOf("base", "child")
            val child = keyboards.getValue("child").jsonObject
            child.getValue("name").toString() shouldBe "\"Child\""
            val rows = child.getValue("rows").toString()
            // 第一行保留基类；第二行替换 label 并保留 fonts；第三行保留来自模板的嵌套合并。
            rows shouldContain "\"height\":0.2"
            rows shouldContain "\"text\":\"x\""
            rows shouldContain "\"fonts\":{\"key\":13}"
            rows shouldContain "\"color\":\"red\""
        }

        "missing parent and inheritance cycles are rejected" {
            val missing = shouldThrow<IllegalArgumentException> {
                expand("""{"keyboards":{"demo":{"extends":"missing"}}}""")
            }
            missing.message.orEmpty() shouldContain "missing"

            val cycle = shouldThrow<IllegalArgumentException> {
                expand(
                    """{"keyboards":{"a":{"extends":"b"},"b":{"extends":"a"}}}""",
                )
            }
            cycle.message.orEmpty() shouldContain "cycle"
        }
    })
