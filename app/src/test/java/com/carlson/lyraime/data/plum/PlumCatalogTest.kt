/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files
import java.util.Locale

class PlumCatalogTest :
    StringSpec({
        val officialToml = """
            [recipes.preset]
            name = "預設基礎配方集"
            description = "包含默認配置與常用基礎輸入方案"
            dependencies = ["prelude", "luna-pinyin"]

            [recipes.prelude]
            name = "默認基礎配置"
            source = "rime/rime-prelude"
            provides = ["config:default", "config:symbols"]
            license = "LGPL-3.0-only"

            [recipes.luna-pinyin]
            name = "朙月拼音"
            source = "rime/rime-luna-pinyin"
            dependencies = ["prelude"]
            category = "chinese/mandarin"
            tags = ["pinyin"]
            provides = [
              "schema:luna_pinyin",
              "schema:luna_pinyin_simp",
            ]

            [recipes.octagram]
            name = "八股文語言模型"
            dependencies = ["octagram-{variant}"]

            [recipes.octagram.params]
            variant = { default = "hant", values = ["hant", "hans"], description = "字形變體" }
            schema = { required = true, description = "目標輸入方案標識" }

            [[recipes.octagram.steps]]
            patch = { config = "{schema}", key = "__include", value = "grammar:/{variant}" }

            [recipes.octagram-hant]
            name = "八股文語言模型數據 (傳統漢字)"
            source = "lotem/rime-octagram-data@hant"

            [recipes.octagram-hans]
            name = "八股文語言模型數據 (簡化字)"
            source = "lotem/rime-octagram-data@hans"

            [recipes.octagram-branch]
            name = "八股文語言模型分支"
            source = "lotem/rime-octagram-data@{variant}"

            [recipes.octagram-branch.params]
            variant = { default = "hant", values = ["hant", "hans"] }

            [recipes.pinyin-simp]
            name = "袖珍簡化字拼音"
            source = "rime/rime-pinyin-simp"
            provides = ["schema:pinyin_simp"]

            [recipes.broken]
            name = "損壞的配方"
            dependencies = ["missing-{unknown}"]
        """.trimIndent()

        fun catalog(): PlumCatalogRepository.Catalog {
            val recipes = PlumCatalogParser.parse(officialToml, PlumCatalogKind.OFFICIAL)
            return PlumCatalogRepository.Catalog(recipes = recipes, fetchedAt = 1L, fromCache = false)
        }

        "parse recipes with metadata, dependencies and params" {
            val recipes = PlumCatalogParser.parse(officialToml, PlumCatalogKind.OFFICIAL).associateBy { it.id }
            val luna = recipes.getValue("luna-pinyin")
            luna.name shouldBe "朙月拼音"
            luna.source shouldBe "rime/rime-luna-pinyin"
            luna.dependencies shouldContainExactly listOf("prelude")
            luna.category shouldBe "chinese/mandarin"
            luna.tags shouldContainExactly listOf("pinyin")
            luna.schemaCount shouldBe 2
            luna.isMeta shouldBe false

            val preset = recipes.getValue("preset")
            preset.isMeta shouldBe true

            val octagram = recipes.getValue("octagram")
            octagram.hasSteps shouldBe true
            octagram.params.map { it.name } shouldContainExactly listOf("schema", "variant")
            val variant = octagram.params.first { it.name == "variant" }
            variant.defaultValue shouldBe "hant"
            variant.values shouldContainExactly listOf("hant", "hans")
            val schema = octagram.params.first { it.name == "schema" }
            schema.required shouldBe true
        }

        "resolve dependencies before dependents" {
            val resolved = PlumResolver.resolve(catalog(), "preset")
            resolved.map { it.recipe.id } shouldContainExactly listOf("prelude", "luna-pinyin", "preset")
            resolved.first().source shouldBe PlumSource("rime/rime-prelude", "")
            resolved.last().source shouldBe null
        }

        "resolve parameter placeholders and source branches" {
            val resolved = PlumResolver.resolve(
                catalog(),
                "octagram",
                mapOf("schema" to "luna_pinyin", "variant" to "hans"),
            )
            resolved.map { it.recipe.id } shouldContainExactly listOf("octagram-hans", "octagram")
            resolved.first().source shouldBe PlumSource("lotem/rime-octagram-data", "hans")
            resolved.first().source?.cacheKey shouldBe "lotem_rime-octagram-data@hans"
            resolved.first().source?.url shouldBe "https://github.com/lotem/rime-octagram-data.git"
        }

        "reject missing required params and invalid values" {
            shouldThrow<PlumResolveException> {
                PlumResolver.resolve(catalog(), "octagram")
            }
            shouldThrow<PlumResolveException> {
                PlumResolver.resolve(catalog(), "octagram", mapOf("schema" to "a", "variant" to "unknown"))
            }
            shouldThrow<PlumResolveException> {
                PlumResolver.resolve(catalog(), "missing")
            }
        }

        "hide recipes shipped with the app or needing unsupported steps" {
            val recipes = PlumCatalogParser.parse(officialToml, PlumCatalogKind.OFFICIAL).associateBy { it.id }
            listOf("luna-pinyin", "preset").forEach {
                PlumCatalogVisibility.isBrowsable(recipes.getValue(it)) shouldBe true
            }
            PlumCatalogVisibility.isBrowsable(recipes.getValue("prelude")) shouldBe false
            PlumCatalogVisibility.isBrowsable(recipes.getValue("pinyin-simp")) shouldBe false
            PlumCatalogVisibility.isBrowsable(recipes.getValue("octagram")) shouldBe false
            PlumCatalogVisibility.isBrowsable(recipes.getValue("octagram-hans")) shouldBe false
            // Branch suffixes must not bypass the hidden source list.
            PlumCatalogVisibility.isBrowsable(
                recipes.getValue("prelude").copy(source = "rime/rime-prelude@master"),
            ) shouldBe false
            // Hiding only affects browsing: the dependency tree still resolves the hidden recipes.
            PlumResolver.resolve(catalog(), "preset").map { it.recipe.id } shouldContainExactly
                listOf("prelude", "luna-pinyin", "preset")
        }

        "parse sources and reject malformed ones" {
            PlumResolver.parseSource("rime/rime-prelude") shouldBe PlumSource("rime/rime-prelude", "")
            PlumResolver.parseSource("iDvel/rime-ice@main") shouldBe PlumSource("iDvel/rime-ice", "main")
            shouldThrow<PlumResolveException> { PlumResolver.parseSource("only-owner") }
        }

        "substitute placeholders without relying on platform regex" {
            val resolved = PlumResolver.resolve(catalog(), "octagram-branch", mapOf("variant" to "hans"))
            resolved.single().recipe.id shouldBe "octagram-branch"
            resolved.single().source shouldBe PlumSource("lotem/rime-octagram-data", "hans")
            resolved.single().source?.cacheKey shouldBe "lotem_rime-octagram-data@hans"

            val error = shouldThrow<PlumResolveException> {
                PlumResolver.resolve(catalog(), "broken")
            }
            // Unknown placeholders are kept verbatim so the error names the offending recipe.
            (error.message ?: "").contains("missing-{unknown}") shouldBe true
        }

        "hash is stable across locales" {
            val dir = Files.createTempDirectory("lyra-plum-hash").toFile()
            val original = Locale.getDefault()
            try {
                val file = File(dir, "a.txt").apply { writeText("abc\n") }
                Locale.setDefault(Locale.ROOT)
                val rootHash = PlumFileSync.sha256(file)
                Locale.setDefault(Locale.forLanguageTag("ar-EG"))
                val arabicHash = PlumFileSync.sha256(file)
                arabicHash shouldBe rootHash
                rootHash.length shouldBe 64
            } finally {
                Locale.setDefault(original)
                dir.deleteRecursively()
            }
        }

        "select data files following plum rules" {
            PlumFileRules.isDataFile("luna_pinyin.schema.yaml") shouldBe true
            PlumFileRules.isDataFile("default.yaml") shouldBe true
            PlumFileRules.isDataFile("essay.txt") shouldBe true
            PlumFileRules.isDataFile("zh-hant.gram") shouldBe true
            PlumFileRules.isDataFile("opencc/t2s.json") shouldBe true
            PlumFileRules.isDataFile("opencc/t2s.ocd2") shouldBe false
            PlumFileRules.isDataFile("opencc/t2s.ocd") shouldBe true
            PlumFileRules.isDataFile("rime.js") shouldBe true
            PlumFileRules.isDataFile("js/date_translator.js") shouldBe true
            PlumFileRules.isDataFile("js/luna_pinyin/date_translator.js") shouldBe true
            PlumFileRules.isDataFile("js/luna_pinyin/utils/date.js") shouldBe true
            PlumFileRules.isDataFile("luna_pinyin.custom.yaml") shouldBe false
            PlumFileRules.isDataFile("recipe.yaml") shouldBe false
            PlumFileRules.isDataFile("foo.recipe.yaml") shouldBe false
            PlumFileRules.isDataFile(".gitignore") shouldBe false
            PlumFileRules.isDataFile("other.js") shouldBe false
            PlumFileRules.isDataFile("build/foo.yaml") shouldBe false
            PlumFileRules.isDataFile("nested/other.yaml") shouldBe false
            PlumFileRules.isDataFile("js/readme.txt") shouldBe false
            PlumFileRules.isDataFile("js/.hidden.js") shouldBe false
            PlumFileRules.isDataFile("js/../escape.js") shouldBe false
        }

        "file sync installs, skips shared duplicates and reports local edits" {
            val root = Files.createTempDirectory("lyra-plum-sync").toFile()
            val source = File(root, "source").apply { mkdirs() }
            val target = File(root, "target").apply { mkdirs() }
            val shared = File(root, "shared").apply { mkdirs() }
            try {
                File(source, "luna.schema.yaml").writeText("schema v1\n")
                File(source, "essay.txt").writeText("essay\n")
                File(source, "luna.custom.yaml").writeText("ignored\n")
                File(shared, "essay.txt").writeText("essay\n")

                val first = PlumFileSync.sync(source, target, shared, emptyMap(), overwriteConflicts = false)
                first.installed shouldBe 1
                first.skipped shouldBe 1
                first.conflicts shouldBe emptyList()
                File(target, "luna.schema.yaml").readText() shouldBe "schema v1\n"
                File(target, "essay.txt").exists() shouldBe false
                File(target, "luna.custom.yaml").exists() shouldBe false
                first.files.keys shouldContainExactly listOf("luna.schema.yaml")

                File(source, "luna.schema.yaml").writeText("schema v2\n")
                val second = PlumFileSync.sync(source, target, shared, first.files, overwriteConflicts = false)
                second.updated shouldBe 1
                File(target, "luna.schema.yaml").readText() shouldBe "schema v2\n"

                val unchanged = PlumFileSync.sync(source, target, shared, second.files, overwriteConflicts = false)
                unchanged.updated shouldBe 0
                unchanged.skipped shouldBe 2

                File(target, "luna.schema.yaml").writeText("local edit\n")
                File(source, "luna.schema.yaml").writeText("schema v3\n")
                val conflicted = PlumFileSync.sync(source, target, shared, second.files, overwriteConflicts = false)
                conflicted.conflicts shouldContainExactly listOf("luna.schema.yaml")
                File(target, "luna.schema.yaml").readText() shouldBe "local edit\n"
                conflicted.files["luna.schema.yaml"] shouldBe second.files["luna.schema.yaml"]

                val overwritten = PlumFileSync.sync(source, target, shared, second.files, overwriteConflicts = true)
                overwritten.updated shouldBe 1
                File(target, "luna.schema.yaml").readText() shouldBe "schema v3\n"
            } finally {
                root.deleteRecursively()
            }
        }

        "list data files in a recipe checkout" {
            val dir = Files.createTempDirectory("lyra-plum-files").toFile()
            try {
                File(dir, "default.yaml").writeText("a\n")
                File(dir, "default.custom.yaml").writeText("b\n")
                File(dir, "essay.txt").writeText("c\n")
                File(dir, "README.md").writeText("d\n")
                File(dir, "opencc").mkdirs()
                File(dir, "opencc/t2s.json").writeText("{}")
                File(dir, "opencc/notes.md").writeText("e\n")
                File(dir, "rime.js").writeText("export {};\n")
                File(dir, "js/luna_pinyin/utils").mkdirs()
                File(dir, "js/luna_pinyin/date_translator.js").writeText("export {};\n")
                File(dir, "js/luna_pinyin/utils/date.js").writeText("export {};\n")
                File(dir, "js/readme.txt").writeText("f\n")
                PlumFileRules.listDataFiles(dir) shouldContainExactly listOf(
                    "default.yaml",
                    "essay.txt",
                    "js/luna_pinyin/date_translator.js",
                    "js/luna_pinyin/utils/date.js",
                    "opencc/t2s.json",
                    "rime.js",
                )
            } finally {
                dir.deleteRecursively()
            }
        }
    })
