/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import com.carlson.lyraime.data.theme.model.TextKeyboard
import kotlin.math.abs

/**
 * Computes the largest uniform scale (at most 1) that keeps a key's rich text blocks inside the
 * key bounds without overlapping each other.
 *
 * Each block's dimensions are measured at scale 1. Font size, icon size, offsets and text block
 * sizes all scale linearly with the returned factor, while the key anchors (top, center, bottom)
 * stay fixed to the key bounds.
 */
internal object KeyTextFit {
    data class Block(
        val maxLineWidth: Float,
        val height: Float,
        val verticalAlign: TextKeyboard.VerticalAlign,
        val offsetX: Float,
        val offsetY: Float,
    )

    const val MIN_SCALE = 0.35f

    fun requiredScale(
        width: Int,
        height: Int,
        paddingLeft: Int,
        paddingRight: Int,
        paddingTop: Int,
        paddingBottom: Int,
        blocks: List<Block>,
    ): Float {
        if (width <= 0 || height <= 0) return 1f
        val visible = blocks.filter { it.height > 0f || it.maxLineWidth > 0f }
        if (visible.isEmpty()) return 1f

        val availableWidth = width.toFloat()
        val top = paddingTop.toFloat()
        val bottom = (height - paddingBottom).toFloat()
        if (bottom <= top) return MIN_SCALE
        val middle = (top + bottom) / 2f
        val edgeSlack = maxOf(4f, minOf(width, height) * 0.04f)

        fun boundsOf(
            block: Block,
            scale: Float,
        ): Pair<Float, Float> {
            val blockHeight = block.height * scale
            val offsetY = block.offsetY * scale
            return when (block.verticalAlign) {
                TextKeyboard.VerticalAlign.TOP -> {
                    val blockTop = top + offsetY
                    blockTop to blockTop + blockHeight
                }

                TextKeyboard.VerticalAlign.BOTTOM -> {
                    val blockBottom = bottom + offsetY
                    blockBottom - blockHeight to blockBottom
                }

                else -> {
                    val center = middle + offsetY
                    center - blockHeight / 2f to center + blockHeight / 2f
                }
            }
        }

        fun fits(scale: Float): Boolean {
            val topBlocks = ArrayList<Pair<Float, Float>>()
            val bottomBlocks = ArrayList<Pair<Float, Float>>()
            for (block in visible) {
                val neededWidth = (block.maxLineWidth + abs(block.offsetX)) * scale
                if (neededWidth > availableWidth + edgeSlack) return false

                val (blockTop, blockBottom) = boundsOf(block, scale)
                if (blockTop < -edgeSlack || blockBottom > height + edgeSlack) return false
                when (block.verticalAlign) {
                    TextKeyboard.VerticalAlign.TOP -> topBlocks.add(blockTop to blockBottom)
                    TextKeyboard.VerticalAlign.BOTTOM -> bottomBlocks.add(blockTop to blockBottom)
                    else -> Unit
                }
            }

            // Center labels and top/bottom hints may intentionally overlap. Only the top and
            // bottom blocks are required to stay disjoint so dense hint layers do not collide.
            for (topBlock in topBlocks) {
                for (bottomBlock in bottomBlocks) {
                    if (topBlock.second > bottomBlock.first + 0.5f) return false
                }
            }
            return true
        }

        if (fits(1f)) return 1f
        if (!fits(MIN_SCALE)) return MIN_SCALE

        var low = MIN_SCALE
        var high = 1f
        repeat(12) {
            val mid = (low + high) / 2f
            if (fits(mid)) low = mid else high = mid
        }
        return low
    }
}
