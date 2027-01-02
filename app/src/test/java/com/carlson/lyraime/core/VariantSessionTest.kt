/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.core

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class VariantSessionTest :
    StringSpec({
        "parses a result request with component targets" {
            val session = parseVariantSession("7|1|20146|-1|0:26408,2:20182|26410,26412")

            session shouldNotBe null
            session!!.requestId shouldBe 7L
            session.kind shouldBe VariantTargetKind.Result
            session.baseCodePoint shouldBe 20146
            session.targetIndex shouldBe -1
            session.components shouldBe
                listOf(
                    VariantComponentTarget(0, 26408),
                    VariantComponentTarget(2, 20182),
                )
            session.variants shouldBe listOf(26410, 26412)
        }

        "parses a component request with an empty relation list" {
            val session = parseVariantSession("9|3|26408|1|1:26408|")

            session shouldNotBe null
            session!!.kind shouldBe VariantTargetKind.Component
            session.targetIndex shouldBe 1
            session.variants shouldBe emptyList()
        }

        "rejects malformed or incomplete payloads" {
            parseVariantSession("") shouldBe null
            parseVariantSession("1|2|26408") shouldBe null
            parseVariantSession("1|9|26408||") shouldBe null
            parseVariantSession("x|2|26408||") shouldBe null
        }
    })
