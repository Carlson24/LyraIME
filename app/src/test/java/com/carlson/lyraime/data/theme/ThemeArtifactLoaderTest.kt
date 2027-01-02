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

class ThemeArtifactLoaderTest :
    StringSpec({
        "latest file modified time handles single files and directories" {
            val root = Files.createTempDirectory("theme-artifact-stamp").toFile()
            try {
                val single = File(root, "single.jsonnet").apply {
                    writeText("// single")
                    setLastModified(10_000L)
                }
                latestFileModifiedTime(single) shouldBe 10_000L

                val dir = File(root, "theme").apply { mkdirs() }
                File(dir, "a.jsonnet").apply {
                    writeText("// a")
                    setLastModified(20_000L)
                }
                File(dir, "sub").apply { mkdirs() }
                File(dir, "sub/b.jsonnet").apply {
                    writeText("// b")
                    setLastModified(30_000L)
                }
                latestFileModifiedTime(dir) shouldBe 30_000L

                latestFileModifiedTime(File(root, "missing")) shouldBe 0L
            } finally {
                root.deleteRecursively()
            }
        }
    })
