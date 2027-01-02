/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ColorScheme
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain

class ColorResolverTest :
    StringSpec({
        "resolves palette tokens and color reference chains" {
            val theme = Theme(
                name = "t",
                palettes = mapOf(
                    "latte" to mapOf("base" to "#eff1f5", "text" to "#4c4f69"),
                ),
            )
            val scheme = ColorScheme(
                id = "light",
                palette = "latte",
                colors = mapOf(
                    "back_color" to "base",
                    "text_color" to "text",
                    "candidate_text_color" to "text_color",
                    "key_back_color" to "back_color",
                ),
            )
            val resolver = ColorResolver(theme, scheme)
            resolver.resolveTarget("candidate_text_color") shouldBe "#4c4f69"
            resolver.resolveTarget("key_back_color") shouldBe "#eff1f5"
            resolver.paletteValue("text") shouldBe "#4c4f69"
            resolver.isResolvable("candidate_text_color") shouldBe true
        }

        "builtin per-key roles resolve dynamically through parent styles" {
            val theme = Theme(name = "t")
            val scheme = ColorScheme(
                id = "light",
                colors = mapOf(
                    "back_color" to "#ffffff",
                    "text_color" to "#000000",
                    "key_back_color" to "back_color",
                    "key_text_color" to "text_color",
                ),
            )
            val resolver = ColorResolver(theme, scheme)
            resolver.resolveTarget("q_key_back_color") shouldBe "#ffffff"
            resolver.resolveTarget("q_key_text_color") shouldBe "#000000"
            resolver.resolveTarget("colon_key_back_color") shouldBe "#ffffff"
            // off/on per-key roles are not built in
            BuiltinColorFallbacks.fallbackFor("q_off_key_back_color") shouldBe null
            shouldThrow<IllegalArgumentException> {
                resolver.resolveTarget("q_off_key_back_color")
            }
        }

        "color reference cycles are rejected" {
            val theme = Theme(name = "t")
            val scheme = ColorScheme(
                id = "light",
                colors = mapOf("a" to "b", "b" to "a"),
            )
            val error = shouldThrow<IllegalArgumentException> {
                ColorResolver(theme, scheme).resolveTarget("a")
            }
            error.message.orEmpty() shouldContain "cycle"
        }

        "resolvable accepts literals and image paths but rejects unknown keys" {
            val resolver = ColorResolver(Theme(name = "t"), ColorScheme(id = "light"))
            resolver.isResolvable("#112233") shouldBe true
            resolver.isResolvable("0xff112233") shouldBe true
            resolver.isResolvable("backgrounds/zj.9.png") shouldBe true
            resolver.isResolvable("unknown_color_role") shouldBe false
            resolver.isResolvable("") shouldBe false
        }

        "missing required roles fall back to default literals" {
            val resolver = ColorResolver(Theme(name = "t"), ColorScheme(id = "light"))
            resolver.resolveTarget("text_color") shouldBe "#000000"
            resolver.resolveTarget("back_color") shouldBe "#FFFFFF"
            resolver.isResolvable("text_color") shouldBe true
        }
    })
