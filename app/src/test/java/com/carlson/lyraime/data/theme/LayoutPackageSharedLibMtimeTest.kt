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

class LayoutPackageSharedLibMtimeTest :
    StringSpec({
        "shared lib mtime picks newest file across shared directories" {
            val root = Files.createTempDirectory("trime-shared-lib").toFile()
            try {
                val shared = File(root, "lib/actions").apply { mkdirs() }
                val legacy = File(root, "layouts/lib").apply { mkdirs() }
                File(legacy, "layout_metrics.libsonnet").apply {
                    writeText("-- old")
                    setLastModified(10_000L)
                }
                File(shared, "init.libsonnet").apply {
                    writeText("-- new")
                    setLastModified(60_000L)
                }
                val mtime =
                    latestSharedLibMtime(
                        listOf(File(root, "lib"), File(root, "layouts/lib")),
                    )
                mtime shouldBe 60_000L
            } finally {
                root.deleteRecursively()
            }
        }

        "shared lib mtime ignores missing directories" {
            val root = Files.createTempDirectory("trime-shared-lib-missing").toFile()
            try {
                latestSharedLibMtime(
                    listOf(File(root, "lib"), File(root, "layouts/lib")),
                ) shouldBe 0L
            } finally {
                root.deleteRecursively()
            }
        }
    })
