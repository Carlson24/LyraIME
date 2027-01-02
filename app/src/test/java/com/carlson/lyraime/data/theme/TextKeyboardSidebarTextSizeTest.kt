/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.TextKeyboard
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TextKeyboardSidebarTextSizeTest :
    StringSpec({
        "sidebar_text_size defaults to zero" {
            Theme.json.decodeFromString<TextKeyboard>("{}").sidebarTextSize shouldBe 0f
        }

        "sidebar_text_size is decoded and survives a round trip" {
            val keyboard =
                Theme.json.decodeFromString<TextKeyboard>(
                    """
                    {
                      "sidebar_text_size": 18.0
                    }
                    """.trimIndent(),
                )
            keyboard.sidebarTextSize shouldBe 18f

            val encoded = Theme.json.encodeToString(TextKeyboard.serializer(), keyboard)
            val decoded = Theme.json.decodeFromString<TextKeyboard>(encoded)
            decoded.sidebarTextSize shouldBe 18f
        }
    })
