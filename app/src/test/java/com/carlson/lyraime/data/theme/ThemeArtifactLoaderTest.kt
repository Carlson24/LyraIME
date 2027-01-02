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
import kotlinx.coroutines.CancellationException
import java.io.File
import java.nio.file.Files

class ThemeArtifactLoaderTest :
    StringSpec({
        "loads artifact when cancellation check returns false and cancels only when true" {
            val root = Files.createTempDirectory("theme-artifact-cancel").toFile()
            try {
                val entry = File(root, "entry.jsonnet").apply { writeText("{}") }
                val cache = File(root, "cache.json")
                fun config(isCancelled: () -> Boolean) = ThemeArtifactConfig(
                    id = "test",
                    label = "theme",
                    userEntry = entry,
                    assetEntryPath = null,
                    cacheFile = cache,
                    legacyCacheFiles = emptyList(),
                    cacheVersion = 1,
                    sourceStamp = { 0L },
                    executeUser = { """{"name":"Test"}""" },
                    executeAsset = { _, _ -> "{}" },
                    checkCancelled = isCancelled,
                )

                ThemeArtifactLoader.loadObject(config { false }, useCache = false).keys shouldBe setOf("name")
                shouldThrow<CancellationException> {
                    ThemeArtifactLoader.loadObject(config { true }, useCache = false)
                }
            } finally {
                root.deleteRecursively()
            }
        }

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
