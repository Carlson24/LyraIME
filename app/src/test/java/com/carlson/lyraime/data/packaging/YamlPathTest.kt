/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.packaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class YamlPathTest :
    StringSpec({
        "reads nested scalar string values" {
            val root = Files.createTempDirectory("yaml-path-test").toFile()
            try {
                val file = File(root, "demo.schema.yaml").apply {
                    writeText(
                        """
                        schema:
                          schema_id: demo
                          name: "演示方案"
                        """.trimIndent(),
                    )
                }
                YamlPath.readString(file, "schema.name") shouldBe "演示方案"
                YamlPath.readString(file, "schema.name.missing") shouldBe null
            } finally {
                root.deleteRecursively()
            }
        }

        "reads schema_list entries from patch" {
            val root = Files.createTempDirectory("yaml-path-test").toFile()
            try {
                val file = File(root, "default.custom.yaml").apply {
                    writeText(
                        """
                        patch:
                          schema_list:
                            - schema: pinyin_simp
                            - schema: demo
                        """.trimIndent(),
                    )
                }
                val list = YamlPath.read(file, "patch.schema_list") as List<*>
                list.mapNotNull { (it as? Map<*, *>)?.get("schema") as? String } shouldBe
                    listOf("pinyin_simp", "demo")
            } finally {
                root.deleteRecursively()
            }
        }
    })
