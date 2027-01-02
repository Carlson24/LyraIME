/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

/**
 * Counts Han characters and classifies a committed text by its Han character count.
 *
 * Buckets: 1 = single character, 2 = two characters, 3 = three characters,
 * 4 = four characters, 5 = more than four characters.
 */
object InputStatsClassifier {
    const val LONG_BUCKET = 5
    const val SENTENCE_BUCKET = 6
    const val MAX_BUCKET = SENTENCE_BUCKET
    const val SENTENCE_CANDIDATE_TYPE = "sentence"

    data class Sample(
        val bucket: Int,
        val hanCount: Int,
    )

    fun classify(
        text: String,
        candidateType: String? = null,
    ): Sample? {
        val hanCount = countHan(text)
        if (hanCount <= 0) return null
        val bucket =
            when {
                hanCount > 4 && candidateType.equals(SENTENCE_CANDIDATE_TYPE, ignoreCase = true) ->
                    SENTENCE_BUCKET

                else -> hanCount.coerceAtMost(LONG_BUCKET)
            }
        return Sample(
            bucket = bucket,
            hanCount = hanCount,
        )
    }

    fun countHan(text: String): Int {
        var count = 0
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                count++
            }
            index += Character.charCount(codePoint)
        }
        return count
    }
}
