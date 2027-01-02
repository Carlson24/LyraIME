/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class SegmentedTextEditingTest :
    StringSpec({
        fun segment(
            text: String,
            bold: Boolean = false,
            color: String? = null,
            align: TextKeyboard.Align? = null,
        ) = TextKeyboard.LabelSegment(text = text, bold = bold, color = color, align = align)

        val kHint =
            listOf(
                segment("日\n", color = "teal"),
                segment("月", color = "overlay2", align = TextKeyboard.Align.JUSTIFY),
                segment("目\n", color = "overlay2", align = TextKeyboard.Align.JUSTIFY),
                segment("", bold = true, color = "red", align = TextKeyboard.Align.JUSTIFY),
                segment("u?o", color = "blue", align = TextKeyboard.Align.JUSTIFY),
            )

        "concatenates segments without adding extra line breaks" {
            labelText(kHint) shouldBe "日\n月目\nu?o"
            labelText(listOf(segment("a"), segment("b"))) shouldBe "ab"
        }

        "unchanged multiline hint round-trips exactly" {
            val text = labelText(kHint)
            updateLabelSegments(kHint, text) shouldBe kHint
        }

        "editing text in a styled segment keeps its metadata" {
            val updated = updateLabelSegments(kHint, "日\n月目\nu?a")
            updated shouldBe
                listOf(
                    segment("日\n", color = "teal"),
                    segment("月", color = "overlay2", align = TextKeyboard.Align.JUSTIFY),
                    segment("目\n", color = "overlay2", align = TextKeyboard.Align.JUSTIFY),
                    segment("", bold = true, color = "red", align = TextKeyboard.Align.JUSTIFY),
                    segment("u?a", color = "blue", align = TextKeyboard.Align.JUSTIFY),
                )
        }

        "inserting a new line keeps styles from the end of the edited line" {
            val updated = updateLabelSegments(kHint, "日\n月目\nu?o\n新")
            updated shouldBe
                kHint.dropLast(1) + segment("u?o\n新", color = "blue", align = TextKeyboard.Align.JUSTIFY)
        }

        "adding a new line at the end appends a line break to the previous segment" {
            val updated = updateLabelSegments(kHint, "日\n月目\nu?o\n")
            labelText(updated) shouldBe "日\n月目\nu?o\n"
            updated.dropLast(1) shouldBe kHint.dropLast(1)
            updated.last() shouldBe segment("u?o\n", color = "blue", align = TextKeyboard.Align.JUSTIFY)
        }

        "removing a line merges remaining styles" {
            val updated = updateLabelSegments(kHint, "日\n月目\nu?o")
            labelText(updated) shouldBe "日\n月目\nu?o"
            val joined = updateLabelSegments(kHint, "日月目\nu?o")
            labelText(joined) shouldBe "日月目\nu?o"
            joined.first().color shouldBe "teal"
            joined[1].color shouldBe "overlay2"
            joined[1].align shouldBe TextKeyboard.Align.JUSTIFY
            joined.last().color shouldBe "blue"
        }

        "new lines use default style when old text is empty" {
            val updated = updateLabelSegments(emptyList(), "a\nb")
            updated shouldBe listOf(TextKeyboard.LabelSegment(text = "a\nb"))
        }

        "normalizes CRLF and CR line breaks" {
            normalizeLineBreaks("a\r\nb\rc") shouldBe "a\nb\nc"
            updateLabelSegments(kHint, "日\r\n月目\r\nu?o") shouldBe kHint
        }

        "clearing text keeps a single empty segment only when previously present" {
            updateLabelSegments(emptyList(), "") shouldBe emptyList()
            updateLabelSegments(kHint, "") shouldBe listOf(segment("", color = "teal"))
        }

        "resolves enter_labels placeholder while preserving its style" {
            val placeholder = listOf(TextKeyboard.LabelSegment(text = "enter_labels", color = "blue"))
            resolveLabelPlaceholders(placeholder, enterLabel = "Enter", schemaName = "") shouldBe
                listOf(TextKeyboard.LabelSegment(text = "Enter", color = "blue"))
            resolveLabelPlaceholders(
                placeholder,
                enterLabel = "ic@keyboard_return",
                schemaName = "",
            ) shouldBe listOf(TextKeyboard.LabelSegment(text = "ic@keyboard_return", color = "blue"))
        }

        "resolves schema_name placeholders in all segments" {
            val segments =
                listOf(
                    TextKeyboard.LabelSegment(text = "schema_name", bold = true),
                    TextKeyboard.LabelSegment(text = "-"),
                    TextKeyboard.LabelSegment(text = "schema_name"),
                )
            resolveLabelPlaceholders(segments, enterLabel = "Enter", schemaName = "小鹤音形") shouldBe
                listOf(
                    TextKeyboard.LabelSegment(text = "小鹤音形", bold = true),
                    TextKeyboard.LabelSegment(text = "-"),
                    TextKeyboard.LabelSegment(text = "小鹤音形"),
                )
            resolveLabelPlaceholders(
                listOf(TextKeyboard.LabelSegment(text = "schema_name")),
                enterLabel = "Enter",
                schemaName = "",
            ) shouldBe listOf(TextKeyboard.LabelSegment(text = "schema_name"))
        }

        "unchanged resolved display keeps the original placeholder" {
            val placeholder = listOf(TextKeyboard.LabelSegment(text = "enter_labels"))
            updateLabelFromDisplay(placeholder, "Enter", "Enter") shouldBe placeholder
            updateLabelFromDisplay(placeholder, "Enter", "Send") shouldBe
                listOf(TextKeyboard.LabelSegment(text = "Send"))
        }
    })
