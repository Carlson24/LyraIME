/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files

class InputStatsSyncFileTest :
    StringSpec({
        val daily =
            InputStatsBackupDaily(
                day = "2026-11-01",
                origin = InputStats.ORIGIN_RIME,
                dimension = "luna_pinyin",
                bucket = 2,
                entryCount = 3,
                charCount = 6,
                activeMs = 5_000,
                timedChars = 4,
                durationMs = 1_500,
            )

        val schema =
            InputStatsBackupSchema(
                schemaId = "luna_pinyin",
                schemaName = "Luna Pinyin",
                entryCount = 3,
                charCount = 6,
                lastUsedAt = 1_760_000_000_000,
            )

        "round trips through JSON" {
            val data =
                InputStatsSyncFile(
                    installationId = "device-a",
                    exportedAt = 123L,
                    daily = listOf(daily),
                    schemas = listOf(schema),
                    activeDays = listOf("2026-11-01", "2026-11-02"),
                )

            val json = Json { encodeDefaults = true }
            val encoded = json.encodeToString(data)
            json.decodeFromString<InputStatsSyncFile>(encoded) shouldBe data
        }

        "writes and reads back a statistics file" {
            val dir = Files.createTempDirectory("input-stats").toFile()
            try {
                val file = File(dir, InputStatsSyncFile.FILE_NAME)
                val data =
                    InputStatsBackupData(
                        daily = listOf(daily),
                        schemas = listOf(schema),
                        activeDays = listOf("2026-11-01", "2026-11-02"),
                    )

                InputStatsSyncStore.writeStatsFile(
                    file = file,
                    installationId = "device-a",
                    data = data,
                    exportedAt = 123L,
                ).getOrThrow()

                val text = file.readText()
                text.contains("\n\t\"installationId\"") shouldBe true
                val parsed = InputStatsSyncStore.readStatsFile(file).getOrThrow()
                parsed.installationId shouldBe "device-a"
                parsed.exportedAt shouldBe 123L
                parsed.daily shouldBe data.daily
                parsed.schemas shouldBe data.schemas
                parsed.activeDays shouldBe data.activeDays
            } finally {
                dir.deleteRecursively()
            }
        }

        "accepts version 3 files without active dates" {
            val dir = Files.createTempDirectory("input-stats").toFile()
            try {
                val file = File(dir, InputStatsSyncFile.FILE_NAME)
                file.writeText(
                    """
                    {
                        "version": 3,
                        "installationId": "device-a",
                        "exportedAt": 123,
                        "daily": [],
                        "schemas": []
                    }
                    """.trimIndent(),
                )

                val parsed = InputStatsSyncStore.readStatsFile(file).getOrThrow()
                parsed.version shouldBe 3
                parsed.activeDays shouldBe emptyList()
            } finally {
                dir.deleteRecursively()
            }
        }

        "rejects unsupported versions" {
            val dir = Files.createTempDirectory("input-stats").toFile()
            try {
                val file = File(dir, InputStatsSyncFile.FILE_NAME)
                file.writeText("""{"version":999,"daily":[],"schemas":[]}""")

                InputStatsSyncStore.readStatsFile(file).isFailure shouldBe true
            } finally {
                dir.deleteRecursively()
            }
        }

        "rejects broken JSON" {
            val dir = Files.createTempDirectory("input-stats").toFile()
            try {
                val file = File(dir, InputStatsSyncFile.FILE_NAME)
                file.writeText("not a json")

                InputStatsSyncStore.readStatsFile(file).isFailure shouldBe true
            } finally {
                dir.deleteRecursively()
            }
        }
    })
