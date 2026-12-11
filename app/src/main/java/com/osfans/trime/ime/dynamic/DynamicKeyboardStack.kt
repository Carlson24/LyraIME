// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ime.dynamic

/**
 * Tracks the keyboard bound to each key press of a dynamic keyboard session.
 *
 * Every slot represents the pre-edit range produced by one input key. Slots are
 * kept sorted by their range, so the currently visible keyboard is the slot
 * whose range ends right after the caret.
 *
 * A key press is inserted provisionally with a length of one character and is
 * reconciled with the authoritative pre-edit length reported by Rime later.
 *
 * This class is deliberately free of Android dependencies so it can be unit
 * tested. Callers are expected to mutate it from a single thread.
 */
class DynamicKeyboardStack {
    data class Slot(
        val keyboard: String,
        var start: Int,
        var end: Int,
    )

    private val slots = mutableListOf<Slot>()
    private var lastLength = 0
    private var pendingIndex = -1

    val isEmpty: Boolean
        get() = slots.isEmpty()

    val size: Int
        get() = slots.size

    fun clear(baselineLength: Int = 0) {
        slots.clear()
        lastLength = baselineLength
        pendingIndex = -1
    }

    /**
     * Inserts a provisional slot for the key that was just pressed at [caret]
     * and returns its 1-based display index (0 means the original keyboard).
     */
    fun push(keyboard: String, caret: Int): Int {
        insertGap(caret)
        val at = indexForCaret(caret)
        slots.add(at, Slot(keyboard, caret, caret + 1))
        pendingIndex = at
        return at + 1
    }

    /**
     * Reconciles the stack with the authoritative pre-edit length and caret
     * reported by Rime.
     */
    fun sync(length: Int, caret: Int) {
        if (slots.isEmpty()) {
            lastLength = length
            pendingIndex = -1
            return
        }

        val delta = length - lastLength
        when {
            delta > 0 -> grow(delta)

            delta == 0 -> dropPending()

            else -> {
                dropPending()
                removeRange(caret, -delta)
            }
        }

        pendingIndex = -1
        lastLength = length
        slots.removeAll { it.end <= it.start }
        compact()
    }

    /** 0 means the original keyboard, N means [slots]`[N - 1]`. */
    fun displayIndexFor(caret: Int): Int = indexForCaret(caret)

    fun keyboardAt(
        displayIndex: Int,
        original: String,
    ): String {
        if (displayIndex <= 0 || displayIndex > slots.size) return original
        return slots[displayIndex - 1].keyboard
    }

    private fun grow(delta: Int) {
        val extra = delta - 1
        if (extra <= 0) return
        val from = pendingIndex.takeIf { it in slots.indices } ?: slots.lastIndex
        if (from < 0) return
        slots[from].end += extra
        for (i in from + 1 until slots.size) {
            slots[i].start += extra
            slots[i].end += extra
        }
    }

    private fun dropPending() {
        if (pendingIndex !in slots.indices) return
        slots.removeAt(pendingIndex)
        for (i in pendingIndex until slots.size) {
            slots[i].start -= 1
            slots[i].end -= 1
        }
    }

    /** Number of slots that start before [caret]; i.e. the slot covering the caret. */
    private fun indexForCaret(caret: Int): Int {
        var index = 0
        for (slot in slots) {
            if (slot.start < caret) index++ else break
        }
        return index
    }

    /** Makes room for a one-character insertion at [caret], splitting a slot if needed. */
    private fun insertGap(caret: Int) {
        val index = indexForCaret(caret)
        val containing = slots.getOrNull(index - 1)
        if (containing != null && containing.start < caret && caret < containing.end) {
            val right = Slot(containing.keyboard, caret + 1, containing.end + 1)
            containing.end = caret
            slots.add(index, right)
            for (i in index + 1 until slots.size) {
                slots[i].start += 1
                slots[i].end += 1
            }
        } else {
            for (i in index until slots.size) {
                if (slots[i].start >= caret) {
                    slots[i].start += 1
                    slots[i].end += 1
                }
            }
        }
    }

    /** Removes the pre-edit range `[from, from + count)`. */
    private fun removeRange(
        from: Int,
        count: Int,
    ) {
        val to = from + count
        val iterator = slots.iterator()
        while (iterator.hasNext()) {
            val slot = iterator.next()
            when {
                slot.end <= from -> Unit

                slot.start >= to -> {
                    slot.start -= count
                    slot.end -= count
                }

                slot.start >= from && slot.end <= to -> iterator.remove()

                slot.start < from && slot.end > to -> slot.end -= count

                slot.start < from -> slot.end = from

                else -> {
                    slot.end -= count
                    slot.start = from
                }
            }
        }
        slots.removeAll { it.end <= it.start }
    }

    /** Merges adjacent slots that share the same keyboard. */
    private fun compact() {
        var i = 0
        while (i < slots.size - 1) {
            val current = slots[i]
            val next = slots[i + 1]
            if (current.keyboard == next.keyboard && current.end == next.start) {
                current.end = next.end
                slots.removeAt(i + 1)
            } else {
                i++
            }
        }
    }
}
