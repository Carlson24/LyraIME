/*
 * SPDX-FileCopyrightText: 2026 Rime community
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
    })
