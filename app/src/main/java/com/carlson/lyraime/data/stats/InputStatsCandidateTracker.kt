/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import com.carlson.lyraime.core.CandidateProto

/**
 * Remembers the latest candidate menu so the committed text can be associated
 * with its Rime candidate type. Only transient metadata is kept in memory.
 */
object InputStatsCandidateTracker {
    private data class Candidate(
        val text: String,
        val type: String,
    )

    private var candidates: List<Candidate> = emptyList()
    private var highlighted: Int = -1

    fun update(
        items: Array<CandidateProto>,
        highlightedIndex: Int,
    ) {
        candidates = items.map { Candidate(it.text, it.type) }
        highlighted = highlightedIndex
    }

    fun consumeType(commitText: String): String? {
        val selected =
            candidates.getOrNull(highlighted)?.takeIf { it.text == commitText }
                ?: candidates.firstOrNull { it.text == commitText }
        val type = selected?.type?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        clear()
        return type
    }

    fun clear() {
        candidates = emptyList()
        highlighted = -1
    }
}
