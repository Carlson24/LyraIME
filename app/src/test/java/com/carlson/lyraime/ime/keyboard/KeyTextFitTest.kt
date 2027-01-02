/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyTextFitTest :
    StringSpec({
        fun block(
            width: Float,
            height: Float,
            align: TextKeyboard.VerticalAlign = TextKeyboard.VerticalAlign.CENTER,
            offsetX: Float = 0f,
            offsetY: Float = 0f,
        ) = KeyTextFit.Block(width, height, align, offsetX, offsetY)

        fun scale(
            blocks: List<KeyTextFit.Block>,
            width: Int = 120,
            height: Int = 160,
            padding: Int = 0,
        ) = KeyTextFit.requiredScale(
            width = width,
            height = height,
            paddingLeft = padding,
            paddingRight = padding,
            paddingTop = padding,
            paddingBottom = padding,
            blocks = blocks,
        )

        "keeps full scale when content already fits" {
            scale(
                listOf(
                    block(60f, 60f),
                    block(40f, 20f, TextKeyboard.VerticalAlign.TOP),
                    block(80f, 20f, TextKeyboard.VerticalAlign.BOTTOM),
                ),
            ) shouldBe 1f
        }

        "shrinks content that overflows horizontally" {
            val result = scale(listOf(block(180f, 40f)), width = 90, height = 160)
            (result < 1f) shouldBe true
            val scaledWidth = result * 180f
            (scaledWidth in 93f..95f) shouldBe true
        }

        "keeps full scale when center label overlaps layered symbol and hint" {
            val result =
                scale(
                    listOf(
                        block(50f, 65f, TextKeyboard.VerticalAlign.CENTER),
                        block(30f, 36f, TextKeyboard.VerticalAlign.TOP, offsetY = 3f),
                        block(30f, 31f, TextKeyboard.VerticalAlign.BOTTOM, offsetY = -9f),
                    ),
                    width = 117,
                    height = 98,
                    padding = 2,
                )
            result shouldBe 1f
        }

        "ignores tiny negative offset near the key edge" {
            val result =
                scale(
                    listOf(block(40f, 63f, TextKeyboard.VerticalAlign.TOP, offsetY = -3f)),
                    width = 117,
                    height = 164,
                    padding = 1,
                )
            result shouldBe 1f
        }

        "shrinks top label and bottom hint when they collide" {
            val result =
                scale(
                    listOf(
                        block(60f, 63f, TextKeyboard.VerticalAlign.TOP, offsetY = -3f),
                        block(81f, 96f, TextKeyboard.VerticalAlign.BOTTOM, offsetY = -6f),
                    ),
                    width = 117,
                    height = 151,
                    padding = 1,
                )
            (result < 1f) shouldBe true
            val labelBottom = 1f - 3f * result + 63f * result
            val hintBottom = 150f - 6f * result
            val hintTop = hintBottom - 96f * result
            (labelBottom <= hintTop + 0.5f) shouldBe true
        }

        "shrinks blocks that extend outside key bounds" {
            val result =
                scale(
                    listOf(block(60f, 20f, TextKeyboard.VerticalAlign.BOTTOM, offsetY = 30f)),
                    width = 120,
                    height = 100,
                    padding = 4,
                )
            (result < 1f) shouldBe true
        }

        "returns the minimum scale for extremely dense content" {
            scale(listOf(block(500f, 500f)), width = 40, height = 40) shouldBe KeyTextFit.MIN_SCALE
        }
    })
