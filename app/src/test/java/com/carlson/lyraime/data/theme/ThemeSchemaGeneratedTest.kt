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
        "generated schema assets exist and document the Jsonnet DSL" {
            val repoRoot = File("..").canonicalFile
            val dsl = File(repoRoot, "doc/theme-dsl.jsonnet").readText()
            dsl shouldContain "local lyra = import 'lyra.libsonnet'"
            dsl shouldContain "preset_color_schemes"
            dsl shouldContain "key_styles"
            File(repoRoot, "app/src/main/builtin-assets/theme/theme_schema.json").exists() shouldBe true
            File(repoRoot, "app/src/main/builtin-assets/theme/lyra.libsonnet").exists() shouldBe true
            File(repoRoot, "app/src/main/builtin-assets/theme/theme_schema.lua").exists() shouldBe false
            File(repoRoot, "app/src/main/builtin-assets/theme/theme_stdlib.lua").exists() shouldBe false
        }

        "built-in catppuccin theme, layout package and key list use Jsonnet" {
            val repoRoot = File("..").canonicalFile
            val theme = File(repoRoot, "app/src/main/builtin-assets/themes/catppuccin.jsonnet").readText()
            theme shouldContain "import 'lyra.libsonnet'"
            theme shouldContain "palettes"
            theme shouldContain "key_styles"
            (theme.contains("preset_keyboards")) shouldBe false
            (theme.contains("preset_keys")) shouldBe false
            (theme.contains("fallback_colors")) shouldBe false
            (theme.contains("lazy_double_click")) shouldBe false

            val layoutPackage =
                File(repoRoot, "app/src/main/builtin-assets/themes/layouts/catppuccin/layouts.jsonnet").readText()
            layoutPackage shouldContain "keyboards"
            layoutPackage shouldContain "local A = {"

            val keyList =
                File(repoRoot, "app/src/main/builtin-assets/themes/layouts/catppuccin/key_list.jsonnet").readText()
            keyList shouldContain "toolbar"
            keyList shouldContain "candidate_popup"
        }
    })
