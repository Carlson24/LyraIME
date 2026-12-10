/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.dicttool

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.StringReader
import java.io.StringWriter

class PinyinTableTest :
    StringSpec({
        val table = PinyinTable.parse(
            sequenceOf(
                "用\tyòng\t870866",
                "长\tcháng\t36122",
                "长\tzhǎng\t49072",
                "啊\ta\t759839",
                "啊\tā\t11024",
            ),
        )

        "keeps tone marks as written in the source" {
            table.readings('用')?.single()?.pinyin shouldBe "yòng"
        }

        "orders readings by descending weight" {
            table.readings('长')?.map { it.pinyin } shouldContainExactly listOf("zhǎng", "cháng")
        }

        "detects polyphonic characters" {
            table.isPolyphonic('长') shouldBe true
            table.isPolyphonic('用') shouldBe false
        }

        "parses auxiliary codes with multiple values" {
            val aux = AuxCodeTable.parse(
                sequenceOf(
                    "# comment",
                    "",
                    "自\tab,cd",
                    "子\tad, cd ,ef",
                    "自\tab,gh",
                ),
            )
            aux.codes('自') shouldContainExactly listOf("ab", "cd", "gh")
            aux.codes('子') shouldContainExactly listOf("ad", "cd", "ef")
            aux.codes('用') shouldContainExactly emptyList()
        }

        "parses supplement lines without a weight" {
            val supplement = PinyinTable.parse(sequenceOf("龘\tdá"))
            supplement.readings('龘') shouldContainExactly listOf(PinyinTable.Reading("dá", 0))
        }

        "merges only readings missing from the base table" {
            val base = PinyinTable.parse(
                sequenceOf(
                    "长\tzhǎng\t49072",
                    "长\tcháng\t36122",
                ),
            )
            val supplement = PinyinTable.parse(
                sequenceOf(
                    "长\tcháng\t999999",
                    "长\tzhàng\t10",
                    "龘\tdá\t5",
                ),
            )
            val merged = base.merge(supplement)
            merged.readings('长') shouldContainExactly listOf(
                PinyinTable.Reading("zhǎng", 49072),
                PinyinTable.Reading("cháng", 36122),
                PinyinTable.Reading("zhàng", 10),
            )
            merged.readings('龘') shouldContainExactly listOf(PinyinTable.Reading("dá", 5))
        }
    })

class DictProcessorTest :
    StringSpec({
        val pinyin = PinyinTable.parse(
            sequenceOf(
                "用\tyòng\t870866",
                "户\thù\t10805",
                "测\tcè\t8990",
                "试\tshì\t1079",
                "长\tcháng\t36122",
                "长\tzhǎng\t49072",
                "行\tháng\t16297",
                "行\txíng\t92900",
            ),
        )
        val aux = AuxCodeTable.parse(
            sequenceOf(
                "用\tab",
                "户\tcd,ef",
                "自\tab,cd",
            ),
        )

        fun options(
            addPinyin: Boolean = true,
            addAux: Boolean = false,
            ignore: Set<Char> = emptySet(),
            overwrite: Boolean = false,
            manual: Boolean = false,
            preview: Boolean = false,
        ) = DictToolOptions(
            addPinyin = addPinyin,
            addAux = addAux,
            ignoreChars = ignore,
            auxSeparator = ";",
            defaultWeight = "1",
            overwriteExistingCode = overwrite,
            manualReading = manual,
            previewOnly = preview,
        )

        fun process(
            input: String,
            options: DictToolOptions,
            table: PinyinTable? = pinyin,
            auxTable: AuxCodeTable? = aux,
            eol: String = "\n",
            onDecision: suspend (DictProcessor.DecisionRequest) -> DictProcessor.ReadingChoice = {
                DictProcessor.ReadingChoice.Use(it.candidates.first())
            },
        ): Pair<String, DictProcessReport> = runBlocking {
            val writer = StringWriter()
            val report = DictProcessor(options, table, auxTable).process(
                reader = BufferedReader(StringReader(input)),
                writer = writer,
                eol = eol,
                onDecision = onDecision,
            )
            writer.toString() to report
        }

        val header = "---\nname: dict\nversion: \"LTS\"\nsort: by_weight\n...\n"

        "keeps the header and generates toned codes" {
            val (output, report) = process(header + "用户\n", options())
            output shouldBe header + "用户\tyòng hù\t1\n"
            report.generatedCodeCount shouldBe 1
            report.entryCount shouldBe 1
        }

        "keeps existing codes and weights when overwrite is disabled" {
            val (output, report) = process("${header}用户\tyòng hù\t1000\n", options())
            output shouldBe "${header}用户\tyòng hù\t1000\n"
            report.keptCodeCount shouldBe 1
            report.generatedCodeCount shouldBe 0
        }

        "regenerates codes when overwrite is enabled" {
            val (output, _) = process("${header}用户\tyǒng hù\t1000\n", options(overwrite = true))
            output shouldBe "${header}用户\tyòng hù\t1000\n"
        }

        "recognises two column weight lines" {
            val (output, _) = process("${header}用户\t500\n", options())
            output shouldBe "${header}用户\tyòng hù\t500\n"
        }

        "preserves trailing columns" {
            val (output, _) = process("${header}用户\tyòng hù\t1\tstem\n", options())
            output shouldBe "${header}用户\tyòng hù\t1\tstem\n"
        }

        "ignores configured symbols when aligning" {
            val (output, _) = process("$header“测试”\n", options(ignore = setOf('“', '”')))
            output shouldBe "$header“测试”\tcè shì\t1\n"
        }

        "comments out entries containing unmapped characters" {
            val (output, report) = process("${header}A股\n", options())
            output shouldBe "$header#A股\n"
            report.commentedCount shouldBe 1
            (
                report.commentedEntries.single().reason as DictProcessReport.Reason.UnmappedCharacter
                ).char shouldBe 'A'
        }

        "comments out entries whose code does not match the character count" {
            val (output, report) = process("${header}用户\tyòng\t1\n", options())
            output shouldBe "$header#用户\tyòng\t1\n"
            report.commentedEntries.single().reason shouldBe
                DictProcessReport.Reason.CodeMismatch(syllableCount = 1, characterCount = 2)
        }

        "passes through comments and blank lines" {
            val (output, report) = process("$header# 用户\n\n用户\t\t1\n", options())
            output shouldBe "$header# 用户\n\n用户\tyòng hù\t1\n"
            report.entryCount shouldBe 1
        }

        "appends auxiliary codes, keeping every code of a multi-code character" {
            val (output, report) = process(
                "${header}用户\tyòng hù\t1\n",
                options(addAux = true),
            )
            output shouldBe "${header}用户\tyòng;ab hù;cd,ef\t1\n"
            report.missingAux shouldBe emptyList()
        }

        "adds only the separator for characters without auxiliary codes" {
            val (output, report) = process(
                "${header}测试\tcè shì\t1\n",
                options(addAux = true),
            )
            output shouldBe "${header}测试\tcè; shì;\t1\n"
            report.missingAux.map { it.char } shouldContainExactly listOf('测', '试')
        }

        "is idempotent when adding auxiliary codes twice" {
            val firstOptions = options(addAux = true)
            val (first, _) = process("${header}用户\tyòng hù\t1\n", firstOptions)
            val (second, _) = process(first, firstOptions)
            second shouldBe first
        }

        "adds auxiliary codes without regenerating existing codes" {
            val (output, report) = process(
                "${header}用户\tyòng hù\t1\n",
                options(addPinyin = false, addAux = true),
            )
            output shouldBe "${header}用户\tyòng;ab hù;cd,ef\t1\n"
            report.generatedCodeCount shouldBe 0
        }

        "aligns auxiliary codes with ignored symbols" {
            val (output, _) = process(
                "$header“测试”\tcè shì\t1\n",
                options(addPinyin = false, addAux = true, ignore = setOf('“', '”')),
            )
            output shouldBe "$header“测试”\tcè; shì;\t1\n"
        }

        "regenerates codes and appends auxiliary codes together" {
            val (output, _) = process(
                "${header}用户\tyǒng hù\t1\n",
                options(overwrite = true, addAux = true),
            )
            output shouldBe "${header}用户\tyòng;ab hù;cd,ef\t1\n"
        }

        "asks for every polyphonic occurrence in manual mode" {
            val requests = mutableListOf<String>()
            val (output, _) = process(
                "${header}行长\n",
                options(manual = true),
            ) { request ->
                requests += "${request.word}:${request.char}"
                DictProcessor.ReadingChoice.Use(request.candidates.last())
            }
            output shouldBe "${header}行长\tháng cháng\t1\n"
            requests shouldContainExactly listOf("行长:行", "行长:长")
        }

        "uses the highest weighted reading automatically" {
            val (output, report) = process("${header}行长\n", options())
            output shouldBe "${header}行长\txíng zhǎng\t1\n"
            report.autoReadings.map { Triple(it.char, it.chosen, it.lineNumber) } shouldContainExactly listOf(
                Triple('行', "xíng", 6L),
                Triple('长', "zhǎng", 6L),
            )
            report.autoReadings.map { it.word } shouldContainExactly listOf("行长", "行长")
            report.autoReadingCount shouldBe 2L
            report.autoReadingsTruncated shouldBe false
        }

        "reports every automatic occurrence on its own line" {
            val (_, report) = process("${header}长长\n长长\n", options())
            report.autoReadings.map { it.lineNumber } shouldContainExactly listOf(6L, 6L, 7L, 7L)
        }

        "limits automatic occurrences to fifty entries" {
            val body = buildString {
                repeat(60) { append("长\n") }
            }
            val (_, report) = process("${header}$body", options())
            report.autoReadings.size shouldBe 50
            report.autoReadingCount shouldBe 60L
            report.autoReadingsTruncated shouldBe true
        }

        "comments out the entry when the user skips it in manual mode" {
            val (output, _) = process("${header}行长\n", options(manual = true)) {
                DictProcessor.ReadingChoice.CommentLine
            }
            output shouldBe "$header#行长\n"
        }

        "marks the report as preview only" {
            val (_, report) = process(header + "用户\n", options(preview = true))
            report.previewOnly shouldBe true
        }

        "rejects a header without a closing marker" {
            val result = runCatching {
                runBlocking {
                    DictProcessor(options(), pinyin, null).process(
                        reader = BufferedReader(StringReader("---\nname: dict\n用户\n")),
                        writer = StringWriter(),
                    )
                }
            }
            (
                result.exceptionOrNull() as DictProcessor.FormatException
                ).reason shouldBe DictProcessor.FormatException.Reason.MISSING_END
        }

        "rejects a file without a header" {
            val result = runCatching {
                runBlocking {
                    DictProcessor(options(), pinyin, null).process(
                        reader = BufferedReader(StringReader("用户\tyòng hù\t1\n")),
                        writer = StringWriter(),
                    )
                }
            }
            (
                result.exceptionOrNull() as DictProcessor.FormatException
                ).reason shouldBe DictProcessor.FormatException.Reason.MISSING_START
        }

        "allows comments before the header" {
            val (output, _) = process("# leading\n${header}用户\n", options())
            output shouldBe "# leading\n${header}用户\tyòng hù\t1\n"
        }

        "preserves a UTF-8 BOM in the header" {
            val (output, _) = process("\uFEFF${header}用户\n", options())
            output shouldBe "\uFEFF${header}用户\tyòng hù\t1\n"
        }

        "keeps CRLF line endings when requested" {
            val crlf = header.replace("\n", "\r\n")
            val (output, _) = process("${crlf}用户\r\n", options(), eol = "\r\n")
            output shouldBe "${crlf}用户\tyòng hù\t1\r\n"
        }
    })
