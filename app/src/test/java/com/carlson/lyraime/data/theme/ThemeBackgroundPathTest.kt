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

class ThemeBackgroundPathTest :
    StringSpec({
        "theme-local backgrounds are searched before global backgrounds" {
            val root = Files.createTempDirectory("trime-backgrounds").toFile()
            try {
                val themesDir = File(root, "themes")
                val themeBackgrounds = File(themesDir, "MyTheme/backgrounds")
                val globalBackgrounds = File(themesDir, "backgrounds")
                val value = "series/light/zj.9.png"
                val backgroundFolder = "custom"
                val candidates = listOf(
                    File(themeBackgrounds, "$backgroundFolder/$value"),
                    File(themeBackgrounds, value),
                    File(globalBackgrounds, "$backgroundFolder/$value"),
                    File(globalBackgrounds, value),
                )

                candidates.forEach { it.parentFile?.mkdirs() }
                candidates.forEach { it.writeText("") }

                fun resolve() = resolveBackgroundImageFile(themesDir, "MyTheme", backgroundFolder, value)

                resolve() shouldBe candidates[0]
                candidates[0].delete()
                resolve() shouldBe candidates[1]
                candidates[1].delete()
                resolve() shouldBe candidates[2]
                candidates[2].delete()
                resolve() shouldBe candidates[3]
            } finally {
                root.deleteRecursively()
            }
        }

        "missing backgrounds fall back to global direct path" {
            val root = Files.createTempDirectory("trime-backgrounds-missing").toFile()
            try {
                val themesDir = File(root, "themes")
                val expected = File(themesDir, "backgrounds/zj.9.png")

                resolveBackgroundImageFile(
                    themesDir,
                    "MyTheme",
                    "custom",
                    "zj.9.png",
                ) shouldBe expected
            } finally {
                root.deleteRecursively()
            }
        }
    })
