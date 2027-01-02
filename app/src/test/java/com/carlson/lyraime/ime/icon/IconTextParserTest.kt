/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.icon

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class IconTextParserTest :
    StringSpec({
        "returns text when no icon markup is present" {
            "普通候选".hasIconMarkup() shouldBe false
            "普通候选".parseIconTextParts() shouldBe listOf(IconTextPart.Text("普通候选"))
        }

        "parses inline icon with surrounding text" {
            val source = "['ic@file-document-outline'日志]"
            source.hasIconMarkup() shouldBe true
            source.parseIconTextParts() shouldBe
                listOf(
                    IconTextPart.Text("["),
                    IconTextPart.Icon(
                        name = "file-document-outline",
                        raw = "'ic@file-document-outline'",
                    ),
                    IconTextPart.Text("日志]"),
                )
        }

        "parses multiple icons mixed with text" {
            val source = "'ic@rotate-left'撤销 'ic@rotate-right'重做"
            source.parseIconTextParts() shouldBe
                listOf(
                    IconTextPart.Icon("rotate-left", "'ic@rotate-left'"),
                    IconTextPart.Text("撤销 "),
                    IconTextPart.Icon("rotate-right", "'ic@rotate-right'"),
                    IconTextPart.Text("重做"),
                )
        }

        "treats bare icon prefix as icon" {
            "ic@rotate-left".parseIconTextParts() shouldBe
                listOf(IconTextPart.Icon("rotate-left", "ic@rotate-left"))
        }

        "keeps malformed and ordinary quotes as text" {
            "['ic@'空]".parseIconTextParts() shouldBe listOf(IconTextPart.Text("['ic@'空]"))
            "['ic@rotate-left]".parseIconTextParts() shouldBe
                listOf(IconTextPart.Text("['ic@rotate-left]"))
            "it's ok".parseIconTextParts() shouldBe listOf(IconTextPart.Text("it's ok"))
            "ic@".parseIconTextParts() shouldBe listOf(IconTextPart.Text("ic@"))
        }
    })
