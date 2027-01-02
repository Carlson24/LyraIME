/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.main.clipsearch

import com.carlson.lyraime.data.db.DatabaseBean

data class SearchSnippet(
    val text: String,
    val highlights: List<IntRange>,
)

private const val SNIPPET_MAX_CHARS = 180
private const val SNIPPET_LEAD_CHARS = 60
private const val ELLIPSIS = "…"

private data class SnippetWindow(
    val start: Int,
    val end: Int,
)

/**
 * Builds a short excerpt for search results and the ranges that should be highlighted.
 *
 * The excerpt is centered around the first match so that matches near the end of a long
 * entry are still visible. [masked] entries are rendered as bullets and never highlighted.
 */
fun buildSearchSnippet(
    rawText: String,
    rawQuery: String,
    masked: Boolean = false,
): SearchSnippet {
    val text = normalize(rawText)
    if (masked) return maskedSnippet(text)
    if (text.isEmpty()) return SearchSnippet("", emptyList())

    val query = rawQuery.trim()
    if (query.isEmpty()) return excerpt(text, headWindow(text), emptyList())

    val first = text.indexOf(query, ignoreCase = true)
    if (first < 0) return excerpt(text, headWindow(text), emptyList())

    val window = snippetWindow(text, first, first + query.length)
    val body = text.substring(window.start, window.end)
    return excerpt(text, window, collectLiteralRanges(body, query))
}

/**
 * Builds a short excerpt for a regular expression search and the ranges that should be
 * highlighted. Matches are taken from [pattern] as-is; compile it with
 * [RegexOption.IGNORE_CASE] if the search should be case-insensitive.
 */
fun buildSearchSnippet(
    rawText: String,
    pattern: Regex,
    masked: Boolean = false,
): SearchSnippet {
    val text = normalize(rawText)
    if (masked) return maskedSnippet(text)
    if (text.isEmpty()) return SearchSnippet("", emptyList())

    val first = pattern.find(text)
    val window = if (first == null) {
        headWindow(text)
    } else {
        snippetWindow(text, first.range.first, first.range.last + 1)
    }
    val ranges = pattern.findAll(text)
        .takeWhile { it.range.first < window.end }
        .mapNotNull { match ->
            val start = maxOf(match.range.first, window.start)
            val end = minOf(match.range.last + 1, window.end)
            if (end > start) (start - window.start) until (end - window.start) else null
        }
        .toList()
    return excerpt(text, window, ranges)
}

private fun normalize(text: String): String = text.replace("\r\n", "\n").replace('\r', '\n')

private fun headWindow(text: String) = SnippetWindow(0, minOf(text.length, SNIPPET_MAX_CHARS))

private fun maskedSnippet(text: String): SearchSnippet {
    val length = minOf(text.length, SNIPPET_MAX_CHARS)
    val suffix = if (text.length > length) ELLIPSIS else ""
    return SearchSnippet(
        text = DatabaseBean.BULLET.repeat(length) + suffix,
        highlights = emptyList(),
    )
}

private fun snippetWindow(
    text: String,
    matchStart: Int,
    matchEnd: Int,
): SnippetWindow {
    val latestStart = (text.length - SNIPPET_MAX_CHARS).coerceAtLeast(0)
    val start = fitStart(
        text,
        (matchStart - SNIPPET_LEAD_CHARS).coerceAtMost(latestStart).coerceAtLeast(0),
    )
    val end = fitEnd(text, minOf(text.length, maxOf(start + SNIPPET_MAX_CHARS, matchEnd)))
    return SnippetWindow(start, end)
}

private fun excerpt(
    text: String,
    window: SnippetWindow,
    ranges: List<IntRange>,
): SearchSnippet {
    val prefix = if (window.start > 0) ELLIPSIS else ""
    val suffix = if (window.end < text.length) ELLIPSIS else ""
    val raw = text.substring(window.start, window.end)
    val leadingTrim = raw.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) raw.length else it }
    val trailingTrim = raw.indexOfLast { !it.isWhitespace() }.let { if (it < 0) 0 else it + 1 }
    val body = if (trailingTrim > leadingTrim) raw.substring(leadingTrim, trailingTrim) else ""
    val offset = prefix.length - leadingTrim
    val bodyStart = prefix.length
    val bodyEnd = prefix.length + body.length
    val adjusted = ranges.mapNotNull { range ->
        val start = (range.first + offset).coerceAtLeast(bodyStart)
        val end = (range.last + 1 + offset).coerceAtMost(bodyEnd)
        if (end > start) start until end else null
    }
    return SearchSnippet(prefix + body + suffix, adjusted)
}

private fun collectLiteralRanges(
    body: String,
    query: String,
): List<IntRange> {
    val ranges = mutableListOf<IntRange>()
    var index = body.indexOf(query, ignoreCase = true)
    while (index >= 0) {
        ranges.add(index until index + query.length)
        index = body.indexOf(query, index + query.length, ignoreCase = true)
    }
    return ranges
}

private fun fitStart(
    text: String,
    index: Int,
): Int {
    var result = index.coerceIn(0, text.length)
    while (result in 1 until text.length && text[result].isLowSurrogate()) {
        result--
    }
    return result
}

private fun fitEnd(
    text: String,
    index: Int,
): Int {
    var result = index.coerceIn(0, text.length)
    while (result in 1 until text.length && text[result].isLowSurrogate()) {
        result--
    }
    return result
}
