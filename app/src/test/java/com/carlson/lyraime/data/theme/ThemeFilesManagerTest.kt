/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class ThemeFilesManagerTest :
    StringSpec({
        "lists top-level jsonnet themes and directory themes" {
            val root = Files.createTempDirectory("theme-files-test").toFile()
            try {
                File(root, "alpha.jsonnet").writeText("{\n  name: 'Alpha',\n}\n")
                File(root, "ignored.lua").writeText("return { name = 'Ignored' }\n")
                File(root, "nested").apply { mkdirs() }.let { dir ->
                    File(dir, "theme.jsonnet").writeText("{\n  name: \"Nested\",\n}\n")
                }
                File(root, "layouts").apply { mkdirs() }

                val themes = ThemeFilesManager.listThemes(root)
                themes.map { it.configId to it.name }.toSet() shouldBe
                    setOf("alpha" to "Alpha", "nested" to "Nested")
            } finally {
                root.deleteRecursively()
            }
        }
    })
