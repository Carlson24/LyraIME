/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.layouteditor

import com.carlson.lyraime.data.theme.model.KeyboardRow
import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class LayoutEditorOperationsTest :
    StringSpec({
        fun key(label: String) = TextKeyboard.TextKey(label = listOf(TextKeyboard.LabelSegment(text = label)))

        fun keyboard(vararg rows: List<TextKeyboard.TextKey>) = TextKeyboard(rows = rows.map { KeyboardRow(keys = it) })

        fun TextKeyboard.labels(): List<List<String>> = rows.map { row -> row.keys.map { key -> key.label.joinToString("") { it.text } } }

        "moves a key within the same row" {
            val kb = keyboard(listOf(key("a"), key("b"), key("c")))
            val result = kb.moveKeyResult(fromRow = 0, fromKey = 0, toRow = 0, insertIndex = 3)
            result?.keyboard?.labels() shouldBe listOf(listOf("b", "c", "a"))
            result?.row shouldBe 0
            result?.key shouldBe 2
        }

        "moves a key upwards within the same row" {
            val kb = keyboard(listOf(key("a"), key("b"), key("c")))
            val result = kb.moveKeyResult(fromRow = 0, fromKey = 2, toRow = 0, insertIndex = 1)
            result?.keyboard?.labels() shouldBe listOf(listOf("a", "c", "b"))
            result?.row shouldBe 0
            result?.key shouldBe 1
        }

        "treats insertion before and after the source as no-op" {
            val kb = keyboard(listOf(key("a"), key("b"), key("c")))
            kb.moveKeyResult(fromRow = 0, fromKey = 1, toRow = 0, insertIndex = 1) shouldBe null
            kb.moveKeyResult(fromRow = 0, fromKey = 1, toRow = 0, insertIndex = 2) shouldBe null
        }

        "moves a key to another row at the beginning, middle and end" {
            val kb =
                keyboard(
                    listOf(key("a"), key("b")),
                    listOf(key("c"), key("d")),
                )
            kb.moveKeyResult(fromRow = 0, fromKey = 0, toRow = 1, insertIndex = 0)
                ?.keyboard?.labels() shouldBe listOf(listOf("b"), listOf("a", "c", "d"))
            kb.moveKeyResult(fromRow = 0, fromKey = 0, toRow = 1, insertIndex = 1)
                ?.keyboard?.labels() shouldBe listOf(listOf("b"), listOf("c", "a", "d"))
            kb.moveKeyResult(fromRow = 0, fromKey = 0, toRow = 1, insertIndex = 2)
                ?.keyboard?.labels() shouldBe listOf(listOf("b"), listOf("c", "d", "a"))
        }

        "moves a key into an empty row" {
            val kb =
                keyboard(
                    listOf(key("a")),
                    emptyList(),
                )
            val result = kb.moveKeyResult(fromRow = 0, fromKey = 0, toRow = 1, insertIndex = 0)
            result?.keyboard?.labels() shouldBe listOf(emptyList(), listOf("a"))
            result?.row shouldBe 1
            result?.key shouldBe 0
        }

        "inserts, duplicates and deletes keys" {
            val kb = keyboard(listOf(key("a"), key("b")))
            kb.insertKeyAt(0, 1).labels() shouldBe listOf(listOf("a", "", "b"))
            kb.duplicateKeyAt(0, 1).labels() shouldBe listOf(listOf("a", "b", "b"))
            kb.deleteKeyAt(0, 0).labels() shouldBe listOf(listOf("b"))
        }

        "inserts, duplicates, moves and deletes rows" {
            val kb =
                keyboard(
                    listOf(key("a")),
                    listOf(key("b")),
                )
            kb.insertRowAt(1).rows.size shouldBe 3
            kb.insertRowAt(1).rows[1].keys.size shouldBe 1
            kb.insertRowAt(1).labels() shouldBe listOf(listOf("a"), listOf(""), listOf("b"))
            kb.duplicateRowAt(0).labels() shouldBe listOf(listOf("a"), listOf("a"), listOf("b"))
            kb.moveRow(0, 1).labels() shouldBe listOf(listOf("b"), listOf("a"))
            kb.deleteRowAt(0).labels() shouldBe listOf(listOf("b"))
        }

        "ignores invalid indices" {
            val kb = keyboard(listOf(key("a")))
            kb.moveKeyResult(0, 5, 0, 0) shouldBe null
            kb.moveKeyResult(0, 0, 5, 0) shouldBe null
            kb.deleteRowAt(4) shouldBe kb
            kb.deleteKeyAt(0, 4) shouldBe kb
        }
    })
