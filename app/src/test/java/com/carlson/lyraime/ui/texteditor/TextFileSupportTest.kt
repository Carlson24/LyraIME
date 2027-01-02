/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.texteditor

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class TextFileSupportTest :
    StringSpec({
        "detects JavaScript scope for common extensions" {
            TextFileSupport.detectScopeName("app.js") shouldBe "source.js"
            TextFileSupport.detectScopeName("module.mjs") shouldBe "source.js"
            TextFileSupport.detectScopeName("script.cjs") shouldBe "source.js"
            TextFileSupport.detectScopeName("APP.JS") shouldBe "source.js"
        }

        "detects Jsonnet scope for common extensions" {
            TextFileSupport.detectScopeName("config.jsonnet") shouldBe "source.jsonnet"
            TextFileSupport.detectScopeName("library.libsonnet") shouldBe "source.jsonnet"
            TextFileSupport.detectScopeName("CONFIG.JSONNET") shouldBe "source.jsonnet"
        }

        "returns null for unsupported extensions" {
            TextFileSupport.detectScopeName("notes.txt") shouldBe null
            TextFileSupport.detectScopeName("README") shouldBe null
        }
    })
