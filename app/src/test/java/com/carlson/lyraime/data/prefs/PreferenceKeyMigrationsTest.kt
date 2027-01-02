/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.prefs

import com.carlson.lyraime.data.backup.BackupData
import com.carlson.lyraime.data.backup.BackupManager
import com.carlson.lyraime.data.backup.BackupPreference
import com.carlson.lyraime.data.backup.PreferenceType
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.JsonPrimitive

class PreferenceKeyMigrationsTest :
    StringSpec({
        "renamed keys have unique canonical targets without chaining" {
            val targets = PreferenceKeyMigrations.renamedKeys.values.toSet()
            PreferenceKeyMigrations.renamedKeys.values.toList().size shouldBe targets.size
            (PreferenceKeyMigrations.renamedKeys.keys intersect targets).shouldBeEmpty()
            PreferenceKeyMigrations.renamedKeys["selected_theme"] shouldBe "theme_selected"
            PreferenceKeyMigrations.renamedKeys["layout_package"] shouldBe "keyboard_layout_package"
            PreferenceKeyMigrations.renamedKeys["sync_clipboard_enabled"] shouldBe "clipboard_sync_enabled"
        }

        "backup keys are remapped and canonical keys win on collision" {
            val legacy = mapOf(
                "selected_theme" to "old-theme",
                "theme_selected" to "new-theme",
                "layout_package" to "NekoCatppuccin",
                "advanced_ui_mode" to "AUTO",
                "internal__initialize_keyboard_id" to "default",
            )
            PreferenceKeyMigrations.remapBackupKeys(legacy) shouldBe mapOf(
                "theme_selected" to "new-theme",
                "keyboard_layout_package" to "NekoCatppuccin",
                "advanced_ui_mode" to "AUTO",
                "internal__initialize_keyboard_id" to "default",
            )
        }

        "legacy backup preferences are migrated to canonical keys" {
            val legacy = BackupData(
                version = 4,
                preferences = mapOf(
                    "selected_theme" to BackupPreference(JsonPrimitive("NekoCatppuccin"), PreferenceType.STRING),
                    "layout_package" to BackupPreference(JsonPrimitive("NekoCatppuccin"), PreferenceType.STRING),
                ),
            )
            val migrated = BackupManager.migrateBackup(legacy)
            migrated.version shouldBe BackupData.CURRENT_VERSION
            migrated.preferences?.keys shouldBe setOf("theme_selected", "keyboard_layout_package")
        }
    })
