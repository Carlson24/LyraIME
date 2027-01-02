/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.command

import com.carlson.lyraime.core.CandidateProto
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class CandidateCommandParserTest :
    StringSpec({
        "parses ime.run candidate" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"[日志]\", \"ime.run(com.carlson.lyraime/.ui.main.LogActivity)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "[日志]",
                    command = CandidateCommand.Run("com.carlson.lyraime/.ui.main.LogActivity"),
                )
        }

        "preserves icon markup in display text" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"['ic@file-document-outline'日志]\", \"ime.run(com.carlson.lyraime/.ui.main.LogActivity)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "['ic@file-document-outline'日志]",
                    command = CandidateCommand.Run("com.carlson.lyraime/.ui.main.LogActivity"),
                )
        }

        "parses ime.send candidate" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"[撤销]\", \"ime.send(Control+z)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "[撤销]",
                    command = CandidateCommand.Send("Control+z"),
                )
        }

        "parses ime.toggle candidate" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"[中英]\", \"ime.toggle(ascii_mode)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "[中英]",
                    command = CandidateCommand.Toggle("ascii_mode"),
                )
        }

        "preserves date pattern without rewriting case or parentheses" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"date\", \"type.date(YYYY年MM月DD日 (E))\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "date",
                    command = CandidateCommand.Date("YYYY年MM月DD日 (E)"),
                )
        }

        "resolves date candidate display text using the typed date pattern" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"date[yyyy年MM月dd日]\", \"type.date(yyyy年MM月dd日)\")",
                )!!
            var formattedPattern = ""
            val display =
                parsed.resolveDisplayText { pattern ->
                    formattedPattern = pattern
                    "2026年12月30日"
                }
            formattedPattern shouldBe "yyyy年MM月dd日"
            display shouldBe "2026年12月30日"
        }

        "preserves icon markup and surrounding text around a date marker" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"['ic@calendar' 日期: date[yyyy-MM-dd]]\", \"type.date(yyyy-MM-dd)\")",
                )!!
            parsed.resolveDisplayText { "2026-12-31" } shouldBe
                "['ic@calendar' 日期: 2026-12-31]"
        }

        "replaces every complete date marker in display text" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"date[yyyy] - date[yyyy]\", \"type.date(yyyy)\")",
                )!!
            parsed.resolveDisplayText { "2026" } shouldBe "2026 - 2026"
        }

        "requires a complete date marker in the display text" {
            listOf(
                "date",
                "date[yyyy年MM月dd日",
                "date[]",
                "date][yyyy",
                "yyyy年MM月dd日",
            ).forEach { label ->
                label.hasCompleteDateMarker() shouldBe false
                val parsed =
                    CandidateCommandParser.parse(
                        "\$CMD(\"$label\", \"type.date(yyyy年MM月dd日)\")",
                    )!!
                parsed.resolveDisplayText { error("formatter should not be called") } shouldBe label
            }

            listOf(
                "date[yyyy年MM月dd日]",
                "日期 date[yyyy-MM-dd]",
                "prefix date[yyyy] suffix",
            ).forEach { label ->
                label.hasCompleteDateMarker() shouldBe true
            }
        }

        "keeps display text for non-date commands" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"[日志]\", \"ime.run(com.carlson.lyraime/.ui.main.LogActivity)\")",
                )!!
            parsed.resolveDisplayText { error("formatter should not be called") } shouldBe "[日志]"
        }

        "falls back to original display text when date formatting fails" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"date[invalid]\", \"type.date(invalid)\")",
                )!!
            parsed.resolveDisplayText { error("bad pattern") } shouldBe "date[invalid]"
        }

        "decodes type.text escapes in the outer command string" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"文本\", \"type.text(Hello\\nWorld)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "文本",
                    command = CandidateCommand.Text("Hello\nWorld"),
                )
        }

        "decodes tab, backslash, and unicode escapes in type.text" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"esc\", \"type.text(a\\tb\\\\c\\u4F60)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "esc",
                    command = CandidateCommand.Text("a\tb\\c你"),
                )
        }

        "keeps unknown and incomplete escapes unchanged in type.text" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"u\", \"type.text(a\\qb\\u12)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "u",
                    command = CandidateCommand.Text("a\\qb\\u12"),
                )
        }

        "decodes escapes in the display label" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"a\\\"b\", \"ime.toggle(ascii_mode)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "a\"b",
                    command = CandidateCommand.Toggle("ascii_mode"),
                )
        }

        "keeps unknown commands as recognized candidates" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"label\", \"foo.bar(x)\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "label",
                    command = CandidateCommand.Unknown("foo.bar", "x"),
                )
        }

        "keeps type.text argument raw including quotes, whitespace, and parentheses" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"label\", \"type.text( \\\"plain\\\" (x) )\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "label",
                    command = CandidateCommand.Text(" \"plain\" (x) "),
                )
        }

        "parses empty type.text argument" {
            val parsed =
                CandidateCommandParser.parse(
                    "\$CMD(\"label\", \"type.text()\")",
                )
            parsed shouldBe
                CommandCandidate(
                    displayText = "label",
                    command = CandidateCommand.Text(""),
                )
        }

        "leaves malformed candidates untouched" {
            val malformed =
                listOf(
                    "plain text",
                    "\$CMD(\"label\", \"ime.run(x)\"",
                    "\$CMD(\"unterminated, \"ime.run(x)\")",
                    "\$CMD(\"label\", \"ime.run(x)\") trailing",
                )
            malformed.forEach { text ->
                CandidateCommandParser.parse(text) shouldBe null
                CandidateCommandParser.displayText(text) shouldBe text
                CandidateCommandParser.isCommandCandidate(text) shouldBe false
            }
        }

        "replaces only the display text of command candidates" {
            val command =
                CandidateProto(
                    text = "\$CMD(\"[日志]\", \"ime.run(com.carlson.lyraime/.ui.main.LogActivity)\")",
                    comment = "cmd",
                    type = "js",
                    label = "1",
                )
            command.withCommandDisplayText() shouldBe
                command.copy(text = "[日志]")

            val plain = CandidateProto(text = "普通候选", comment = "", type = "", label = "1")
            plain.withCommandDisplayText() shouldBe plain
        }

        "replaces date candidate display text with formatted date" {
            val command =
                CandidateProto(
                    text = "\$CMD(\"date[yyyy年MM月dd日]\", \"type.date(yyyy年MM月dd日)\")",
                    comment = "",
                    type = "js",
                    label = "1",
                )
            command.withCommandDisplayText { "2026年12月30日" } shouldBe
                command.copy(text = "2026年12月30日")

            val iconCommand =
                CandidateProto(
                    text = "\$CMD(\"['ic@calendar'date[yyyy年MM月dd日]]\", \"type.date(yyyy年MM月dd日)\")",
                    comment = "",
                    type = "js",
                    label = "1",
                )
            iconCommand.withCommandDisplayText { "2026年12月30日" } shouldBe
                iconCommand.copy(text = "['ic@calendar'2026年12月30日]")
        }
    })
