/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import java.io.BufferedReader
import java.io.StringReader

class ProcSmapsTest :
    StringSpec({
        "classifies feature and detail mappings and sums resident PSS" {
            val featureRoots = mapOf(
                ResourceFeature.RIME to listOf("/shared", "/user"),
                ResourceFeature.GRAMMAR_MODEL to listOf("/shared/model.gram"),
                ResourceFeature.VOICE to listOf("/voice"),
                ResourceFeature.THEME_FONTS to listOf("/themes", "/fonts"),
            )
            val featureClassifier = FeaturePathClassifier(featureRoots)
            val detailClassifier = MemoryDetailClassifier(
                featureRoots = featureRoots,
                themeRoots = listOf("/themes"),
                fontRoots = listOf("/fonts"),
            )
            val sample = """
                7f000000-7f001000 r-xp 00000000 fd:01 1000 /data/app/pkg/lib/arm64/librime_jni.so
                Size:                 4 kB
                Pss:                100 kB

                7f001000-7f002000 r--p 00000000 fd:01 1001 /shared/luna_pinyin.table.bin
                Size:                 4 kB
                Pss:                 20 kB

                7f001800-7f002800 r--p 00000000 fd:01 1005 /shared/model.gram
                Size:                64 kB
                Pss:                 60 kB

                7f002000-7f003000 rw-p 00000000 00:00 0
                Pss:                999 kB

                7f003000-7f004000 r-xp 00000000 fd:01 1002 /data/app/pkg/lib/arm64/libQnnHtp.so
                Pss:                 30 kB

                7f004000-7f005000 r-xp 00000000 fd:01 1003 /voice/100ms/libencoder.so (deleted)
                Pss:                 40 kB

                7f005000-7f006000 r--p 00000000 fd:01 1004 /fonts/custom font.ttf
                Pss:                 50 kB

                7f006000-7f007000 r--p 00000000 fd:01 1006 /themes/night.jsonnet
                Pss:                 10 kB

                7f007000-7f008000 r-xp 00000000 fd:01 1007 /system/lib64/libc.so
                Pss:                 70 kB

                7f008000-7f009000 r--p 00000000 fd:01 1008 /data/app/pkg/base.apk
                Pss:                 80 kB

                7f009000-7f00a000 r--p 00000000 fd:01 1009 /data/misc/cache.bin
                Pss:                  5 kB
            """.trimIndent()

            val result = SmapsParser(featureClassifier::classify, detailClassifier::classify)
                .parse(BufferedReader(StringReader(sample)))

            result.featurePssBytes[ResourceFeature.RIME] shouldBe 120L * 1024L
            result.featurePssBytes[ResourceFeature.GRAMMAR_MODEL] shouldBe 60L * 1024L
            result.featurePssBytes[ResourceFeature.VOICE] shouldBe 70L * 1024L
            result.featurePssBytes[ResourceFeature.THEME_FONTS] shouldBe 60L * 1024L

            result.detailPssBytes[MemoryDetailCategory.APP_CODE_AND_RESOURCES] shouldBe 80L * 1024L
            result.detailPssBytes[MemoryDetailCategory.RIME_LIBRARIES] shouldBe 100L * 1024L
            result.detailPssBytes[MemoryDetailCategory.RIME_DATA] shouldBe 20L * 1024L
            result.detailPssBytes[MemoryDetailCategory.GRAMMAR_MODEL] shouldBe 60L * 1024L
            result.detailPssBytes[MemoryDetailCategory.VOICE_LIBRARIES] shouldBe 30L * 1024L
            result.detailPssBytes[MemoryDetailCategory.VOICE_DATA] shouldBe 40L * 1024L
            result.detailPssBytes[MemoryDetailCategory.THEME_RESOURCES] shouldBe 10L * 1024L
            result.detailPssBytes[MemoryDetailCategory.FONTS] shouldBe 50L * 1024L
            result.detailPssBytes[MemoryDetailCategory.SYSTEM_LIBRARIES] shouldBe 70L * 1024L
            result.detailPssBytes[MemoryDetailCategory.OTHER_MAPPINGS] shouldBe 5L * 1024L
            result.detailPssBytes[MemoryDetailCategory.ANONYMOUS] shouldBe 999L * 1024L
        }

        "does not classify paths that only share a prefix with a root" {
            val classifier = FeaturePathClassifier(
                mapOf(ResourceFeature.RIME to listOf("/shared")),
            )

            classifier.classify("/shared-extra/file.bin") shouldBe null
            classifier.classify("/shared/file.bin") shouldBe ResourceFeature.RIME
        }
    })
