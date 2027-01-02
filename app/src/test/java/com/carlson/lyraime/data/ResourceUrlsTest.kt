/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class ResourceUrlsTest :
    StringSpec({
        fun asset(
            name: String,
            size: Long = 1L,
        ) = ResourceUrls.GitHubAssetCache.AssetInfo(
            name = name,
            downloadUrl = "https://example.com/$name",
            sha256 = "abc",
            size = size,
        )

        "selects the newest QNN runtime asset for a variant" {
            val assets =
                listOf(
                    asset("lyraime-qnn-v81-2.53.40.261203.zip"),
                    asset("lyraime-qnn-v81-2.51.0.260929.zip"),
                    asset("lyraime-qnn-v81-2.100.0.1.zip"),
                    asset("lyraime-qnn-v79-9.0.0.zip"),
                    asset("lyraime-qnn-v81-not-a-version.zip"),
                    asset("lyraime-qnn-v81-2.53.40.261203.zip.sha256"),
                    asset("SHA256SUMS"),
                )
            ResourceUrls.selectQnnLibAsset("v81", assets)?.name shouldBe "lyraime-qnn-v81-2.100.0.1.zip"
        }

        "returns null when no QNN runtime asset exists for a variant" {
            val assets = listOf(asset("lyraime-qnn-v79-2.53.40.261203.zip"))
            ResourceUrls.selectQnnLibAsset("v81", assets) shouldBe null
            ResourceUrls.selectQnnLibAsset("v81", emptyList()) shouldBe null
        }

        "does not confuse variant prefixes" {
            val assets =
                listOf(
                    asset("lyraime-qnn-v8-1.0.0.zip"),
                    asset("lyraime-qnn-v81-2.0.0.zip"),
                )
            ResourceUrls.selectQnnLibAsset("v8", assets)?.name shouldBe "lyraime-qnn-v8-1.0.0.zip"
            ResourceUrls.selectQnnLibAsset("v81", assets) shouldNotBe null
        }
    })
