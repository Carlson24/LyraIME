/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class StorageUsageScannerTest :
    StringSpec({
        "classifies files once and keeps overlapping roots from double counting" {
            val root = Files.createTempDirectory("storage-scan").toFile()
            try {
                val dataDir = File(root, "internal")
                val externalDir = File(root, "external")
                val sharedDir = File(externalDir, "shared")
                val grammarFile = File(sharedDir, "model.gram")
                val userDir = File(externalDir, "user")
                val voiceDir = File(dataDir, "files/voice-cpu/100ms")
                val fontsDir = File(externalDir, "fonts")
                val clipboardDb = File(dataDir, "databases/clipboard.db")
                val clipboardWal = File(dataDir, "databases/clipboard.db-wal")
                val clipboardDir = File(dataDir, "files/clipboard")
                val statsDb = File(dataDir, "databases/input_stats.db")
                val logsDir = File(externalDir, "logs")
                val cacheDir = File(dataDir, "cache")
                val codeCacheDir = File(dataDir, "code_cache")

                writeFile(File(sharedDir, "schema.bin"), 20)
                writeFile(grammarFile, 13)
                writeFile(File(userDir, "pkg/custom.yaml"), 8)
                writeFile(File(voiceDir, "encoder.onnx"), 100)
                writeFile(File(fontsDir, "font.ttf"), 9)
                writeFile(clipboardDb, 10)
                writeFile(clipboardWal, 5)
                writeFile(File(clipboardDir, "image.bin"), 7)
                writeFile(statsDb, 11)
                writeFile(File(logsDir, "crash.txt"), 12)
                writeFile(File(cacheDir, "temp.bin"), 3)
                writeFile(File(codeCacheDir, "classes.dex"), 4)
                writeFile(File(dataDir, "shared_prefs/prefs.xml"), 6)

                val rules = listOf(
                    StoragePathRule(StorageCategory.SHARED_DATA, sharedDir.absolutePath, false),
                    StoragePathRule(StorageCategory.GRAMMAR_MODELS, grammarFile.absolutePath, true),
                    StoragePathRule(StorageCategory.USER_DATA, userDir.absolutePath, false),
                    StoragePathRule(StorageCategory.VOICE_MODELS, File(dataDir, "files/voice-cpu").absolutePath, false),
                    StoragePathRule(StorageCategory.THEMES_FONTS, fontsDir.absolutePath, false),
                    StoragePathRule(StorageCategory.CLIPBOARD, clipboardDb.absolutePath, true),
                    StoragePathRule(StorageCategory.CLIPBOARD, clipboardWal.absolutePath, true),
                    StoragePathRule(StorageCategory.CLIPBOARD, clipboardDir.absolutePath, false),
                    StoragePathRule(StorageCategory.INPUT_STATS, statsDb.absolutePath, true),
                    StoragePathRule(StorageCategory.LOGS, logsDir.absolutePath, false),
                    StoragePathRule(StorageCategory.CACHE, cacheDir.absolutePath, false),
                    StoragePathRule(StorageCategory.CACHE, codeCacheDir.absolutePath, false),
                )
                val scanner = StorageUsageScanner(
                    scanRoots = listOf(dataDir, externalDir, sharedDir),
                    rules = rules,
                )

                val result = scanner.scan()

                result.totalBytes shouldBe 208L
                result.categoryBytes[StorageCategory.SHARED_DATA] shouldBe 20L
                result.categoryBytes[StorageCategory.GRAMMAR_MODELS] shouldBe 13L
                result.categoryBytes[StorageCategory.USER_DATA] shouldBe 8L
                result.categoryBytes[StorageCategory.VOICE_MODELS] shouldBe 100L
                result.categoryBytes[StorageCategory.THEMES_FONTS] shouldBe 9L
                result.categoryBytes[StorageCategory.CLIPBOARD] shouldBe 22L
                result.categoryBytes[StorageCategory.INPUT_STATS] shouldBe 11L
                result.categoryBytes[StorageCategory.LOGS] shouldBe 12L
                result.categoryBytes[StorageCategory.CACHE] shouldBe 7L
                result.categoryBytes[StorageCategory.OTHER] shouldBe 6L
                result.categoryBytes.values.sum() shouldBe result.totalBytes
                result.skippedCount shouldBe 0
            } finally {
                root.deleteRecursively()
            }
        }
    })

private fun writeFile(file: File, size: Int) {
    file.parentFile?.mkdirs()
    file.writeBytes(ByteArray(size))
}
