/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import java.io.File

class ThemeSchemaGeneratedTest :
    StringSpec({
        "generated schema assets exist and document the new DSL" {
            val repoRoot = File("..").canonicalFile
            val dsl = File(repoRoot, "doc/theme-dsl.lua").readText()
            dsl shouldContain "---@class ActionSpec"
            dsl shouldContain "---@class KeyActions"
            dsl shouldContain "function action(t) return t end"
            File(repoRoot, "app/src/main/builtin-assets/theme/theme_schema.lua").exists() shouldBe true
            File(repoRoot, "app/src/main/builtin-assets/theme/theme_stdlib.lua").exists() shouldBe true
        }

        "built-in catppuccin theme and layout package use the new structure" {
            val repoRoot = File("..").canonicalFile
            val theme = File(repoRoot, "app/src/main/builtin-assets/themes/catppuccin.lua").readText()
            theme shouldContain "palette"
            theme shouldContain "key_styles"
            (theme.contains("preset_keyboards")) shouldBe false
            (theme.contains("action {")) shouldBe false
            (theme.contains("preset_keys")) shouldBe false
            (theme.contains("fallback_colors")) shouldBe false
            (theme.contains("lazy_double_click")) shouldBe false

            val layoutPackage =
                File(repoRoot, "app/src/main/builtin-assets/themes/layouts/catppuccin/layouts.lua").readText()
            layoutPackage shouldContain "layout_package"
            layoutPackage shouldContain "action {"
            layoutPackage shouldContain "keyboards"

            val dsl = File(repoRoot, "doc/theme-dsl.lua").readText()
            val keyList = File(repoRoot, "app/src/main/builtin-assets/themes/layouts/catppuccin/key_list.lua").readText()
            keyList shouldContain "key_list"
            keyList shouldContain "toolbar"
            keyList shouldContain "candidate_popup"
            (dsl.contains("---@class KeyList")) shouldBe true
            (dsl.contains("---@class KeyPreset")) shouldBe true
            (dsl.contains("function key_list(t) return t end")) shouldBe true
            (dsl.contains("function liquid_keyboards(t) return t end")) shouldBe true
        }
    })
