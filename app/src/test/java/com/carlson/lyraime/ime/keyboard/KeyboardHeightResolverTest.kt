/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class KeyboardHeightResolverTest :
    StringSpec({
        "height is resolved from screen height percentage" {
            KeyboardHeightResolver.computeHeightPx(2000, 32) shouldBe 640
            KeyboardHeightResolver.computeHeightPx(2000, 38) shouldBe 760
        }

        "percent is clamped to supported range" {
            KeyboardHeightResolver.computeHeightPx(2000, 1) shouldBe 200
            KeyboardHeightResolver.computeHeightPx(2000, 100) shouldBe 1600
        }
    })
