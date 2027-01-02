/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.packaging

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SchemaPackageManagerTest :
    StringSpec({
        "keeps the preferred schema when it is still enabled" {
            SchemaPackageManager.resolveSchemaId(
                packageSchemaIds = listOf("a", "b"),
                enabledIds = listOf("a", "b"),
                preferredSchemaId = "b",
            ) shouldBe "b"
        }

        "falls back to the first enabled schema when preferred is disabled" {
            SchemaPackageManager.resolveSchemaId(
                packageSchemaIds = listOf("a", "b"),
                enabledIds = listOf("a"),
                preferredSchemaId = "b",
            ) shouldBe "a"
        }

        "ignores enabled schemas that do not belong to the package" {
            SchemaPackageManager.resolveSchemaId(
                packageSchemaIds = listOf("a", "b"),
                enabledIds = listOf("other", "b"),
                preferredSchemaId = "other",
            ) shouldBe "b"
        }

        "returns null when no enabled schema belongs to the package" {
            SchemaPackageManager.resolveSchemaId(
                packageSchemaIds = listOf("a", "b"),
                enabledIds = listOf("other"),
                preferredSchemaId = "a",
            ) shouldBe null
        }
    })
