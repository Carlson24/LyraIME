/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.main.clipsearch

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith

class SearchSnippetTest :
    StringSpec({
        "highlights every case-insensitive match" {
            val snippet = buildSearchSnippet("Foo foo bar FOO", "foo")
            snippet.text shouldBe "Foo foo bar FOO"
            snippet.highlights shouldBe listOf(0 until 3, 4 until 7, 12 until 15)
        }

        "centers the excerpt around a match near the end" {
            val text = "a".repeat(500) + "needle" + "b".repeat(500)
            val snippet = buildSearchSnippet(text, "needle")
            snippet.text shouldStartWith "…"
            snippet.text shouldEndWith "…"
            snippet.text shouldContain "needle"
            val range = snippet.highlights.single()
            snippet.text.substring(range.first, range.last + 1) shouldBe "needle"
        }

        "masks sensitive text and skips highlights" {
            val snippet = buildSearchSnippet("secret", "sec", masked = true)
            snippet.text shouldBe "••••••"
            snippet.highlights.shouldBeEmpty()
        }

        "truncates long text when nothing matches" {
            val snippet = buildSearchSnippet("x".repeat(400), "zzz")
            snippet.text shouldEndWith "…"
            snippet.highlights.shouldBeEmpty()
        }

        "returns the head of the text for an empty query" {
            val snippet = buildSearchSnippet("hello world", "  ")
            snippet.text shouldBe "hello world"
            snippet.highlights.shouldBeEmpty()
        }

        "finds matches that span line breaks" {
            val snippet = buildSearchSnippet("first line\nsecond line", "line\nsecond")
            snippet.text shouldBe "first line\nsecond line"
            snippet.highlights shouldBe listOf(6 until 17)
        }

        "highlights every regular expression match" {
            val snippet = buildSearchSnippet(
                "2024-01-02 and 2025-12-31",
                Regex("\\d{4}-\\d{2}-\\d{2}"),
            )
            snippet.text shouldBe "2024-01-02 and 2025-12-31"
            snippet.highlights shouldBe listOf(0 until 10, 15 until 25)
        }

        "regular expressions can be case-insensitive" {
            val snippet = buildSearchSnippet(
                "Foo foo FOO",
                Regex("foo", RegexOption.IGNORE_CASE),
            )
            snippet.highlights shouldBe listOf(0 until 3, 4 until 7, 8 until 11)
        }

        "zero-width regular expression matches are not highlighted" {
            val snippet = buildSearchSnippet("abc", Regex("^"))
            snippet.text shouldBe "abc"
            snippet.highlights.shouldBeEmpty()
        }

        "centers the excerpt around a regular expression match" {
            val text = "a".repeat(500) + "2024-01-02" + "b".repeat(500)
            val snippet = buildSearchSnippet(text, Regex("\\d{4}-\\d{2}-\\d{2}"))
            snippet.text shouldStartWith "…"
            snippet.text shouldEndWith "…"
            snippet.text shouldContain "2024-01-02"
            val range = snippet.highlights.single()
            snippet.text.substring(range.first, range.last + 1) shouldBe "2024-01-02"
        }
    })
