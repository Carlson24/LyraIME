/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.sidebar

import com.carlson.lyraime.data.theme.model.SidebarLayoutConfig
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val T9_XLIT = "abcdefghijklmnopqrstuvwxyz>22233344455566677778889999"
private const val KEY14_XLIT = "qwertyuiopasdfghjklzxcvbnm>qqeettuuooaaddggjjlzzccbbm"
private const val KEY18_XLIT = "qwertyuiopasdfghjklzxcvbnm>qwwrryuiipassffhjjlzxxvbbm"

private val t9Full = SidebarLayout.fromConfig("keyboard", null, T9_XLIT)
private val key14Full = SidebarLayout.fromConfig("keyboard", null, KEY14_XLIT)
private val key18Full = SidebarLayout.fromConfig("keyboard", null, KEY18_XLIT)
private val t9Zrm = SidebarLayout.fromConfig("keyboard_zrm", null, T9_XLIT)
private val t9Flypy = SidebarLayout.fromConfig("keyboard_flypy", null, T9_XLIT)
private val key14Zrm = SidebarLayout.fromConfig("keyboard_zrm", null, KEY14_XLIT)
private val key14Flypy = SidebarLayout.fromConfig("keyboard_flypy", null, KEY14_XLIT)
private val key18Zrm = SidebarLayout.fromConfig("keyboard_zrm", null, KEY18_XLIT)
private val key18Flypy = SidebarLayout.fromConfig("keyboard_flypy", null, KEY18_XLIT)

private val allTestLayouts =
    listOf(
        t9Full,
        key14Full,
        key18Full,
        t9Zrm,
        t9Flypy,
        key14Zrm,
        key14Flypy,
        key18Zrm,
        key18Flypy,
    )

// 双拼方案只定义了标准韵母，allPinyin 中的非常规韵母音节（eh/io/ung/va 等）无法编码。
private val doublePinyinFinals =
    setOf(
        "a", "o", "e", "i", "u", "v",
        "ai", "ei", "ao", "ou", "an", "en", "ang", "eng", "ong",
        "ia", "ie", "iao", "iu", "ian", "in", "iang", "ing", "iong",
        "ua", "uo", "uai", "ui", "uan", "un", "uang", "ue", "ve", "ueng",
    )

private val zeroInitialPinyin =
    setOf("a", "ai", "an", "ao", "e", "ei", "en", "er", "o", "ou", "ang", "eng")

private fun finalOf(pinyin: String): String? {
    if (pinyin in zeroInitialPinyin) return ""
    val initial =
        when {
            pinyin.startsWith("zh") || pinyin.startsWith("ch") || pinyin.startsWith("sh") -> pinyin.take(2)
            else -> pinyin.take(1)
        }
    val rest = pinyin.drop(initial.length)
    if (rest.isEmpty()) return null
    return if (rest == "u" && initial.last() in "jqxy") "v" else rest
}

private fun isDoublePinyinSyllable(pinyin: String): Boolean {
    if (pinyin in zeroInitialPinyin) return true
    val final = finalOf(pinyin) ?: return false
    return final in doublePinyinFinals
}

class SidebarPinYinTest :
    StringSpec({

        "layouts only use keyboard presets and derive keys from key_xlit" {
            t9Full.scheme shouldBe PinyinScheme.FULL
            t9Zrm.scheme shouldBe PinyinScheme.ZRM
            t9Flypy.scheme shouldBe PinyinScheme.FLYPY

            val legacyT9 = SidebarLayout.fromConfig("t9", null, KEY14_XLIT)
            legacyT9.scheme shouldBe PinyinScheme.FULL
            legacyT9.physicalCodeOf("han") shouldBe "gab"

            val legacy14Zrm = SidebarLayout.fromConfig("14_zrm", null, KEY14_XLIT)
            legacy14Zrm.scheme shouldBe PinyinScheme.FULL
            legacy14Zrm.physicalCodeOf("han") shouldBe "gab"

            SidebarLayout.fromConfig(null, null, T9_XLIT).physicalCodeOf("han") shouldBe "426"
            SidebarLayout.fromConfig("unknown", null, T9_XLIT).physicalCodeOf("han") shouldBe "426"
        }

        "segment alias is disabled unless explicitly configured" {
            t9Full.useSegmentAlias shouldBe false
            t9Zrm.useSegmentAlias shouldBe false
            val aliasLayout =
                SidebarLayout.fromConfig(
                    null,
                    SidebarLayoutConfig(keys = T9_XLIT, segmentAlias = true),
                    null,
                )
            aliasLayout.useSegmentAlias shouldBe true
        }

        "t9 layout maps letters to digit keys" {
            t9Full.keyArray['a'.code] shouldBe '2'
            t9Full.keyArray['h'.code] shouldBe '4'
            t9Full.keyArray['s'.code] shouldBe '7'
            t9Full.keyArray['z'.code] shouldBe '9'
        }

        "key14 layout maps letters to keys" {
            key14Full.keyArray['w'.code] shouldBe 'q'
            key14Full.keyArray['n'.code] shouldBe 'b'
            key14Full.keyArray['i'.code] shouldBe 'u'
        }

        "key18 layout maps letters to keys" {
            key18Full.keyArray['e'.code] shouldBe 'w'
            key18Full.keyArray['o'.code] shouldBe 'i'
            key18Full.keyArray['n'.code] shouldBe 'b'
        }

        "t9 full pinyin expands digit sequence" {
            val candidates = SidebarPinYin.possibleCombinations("2", t9Full)
            candidates shouldContain "a"
            candidates shouldContain "b"
            candidates shouldContain "c"

            val twoKeys = SidebarPinYin.possibleCombinations("26", t9Full)
            twoKeys shouldContain "an"
            twoKeys shouldContain "bo"
        }

        "key14 full pinyin expands letter sequence" {
            val candidates = SidebarPinYin.possibleCombinations("gab", key14Full)
            candidates shouldContain "han"

            val li = SidebarPinYin.possibleCombinations("lu", key14Full)
            li shouldContain "li"
        }

        "key18 full pinyin expands letter sequence" {
            val candidates = SidebarPinYin.possibleCombinations("hab", key18Full)
            candidates shouldContain "han"
        }

        "t9_zrm double pinyin" {
            val liu = SidebarPinYin.possibleCombinations("57", t9Zrm)
            liu shouldContain "liu"

            val zhan = SidebarPinYin.possibleCombinations("85", t9Zrm)
            zhan shouldContain "zhan"

            val an = SidebarPinYin.possibleCombinations("26", t9Zrm)
            an shouldContain "an"
        }

        "t9_flypy double pinyin" {
            val liu = SidebarPinYin.possibleCombinations("57", t9Flypy)
            liu shouldContain "liu"

            val shuang = SidebarPinYin.possibleCombinations("85", t9Flypy)
            shuang shouldContain "shuang"
        }

        "key14_zrm double pinyin" {
            val shuang = SidebarPinYin.possibleCombinations("ud", key14Zrm)
            shuang shouldContain "shuang"
        }

        "key14_flypy double pinyin" {
            val yue = SidebarPinYin.possibleCombinations("yt", key14Flypy)
            yue shouldContain "yue"
        }

        "key18_zrm double pinyin" {
            val zhuan = SidebarPinYin.possibleCombinations("vr", key18Zrm)
            zhuan shouldContain "zhuan"
        }

        "key18_flypy double pinyin" {
            val xiong = SidebarPinYin.possibleCombinations("xs", key18Flypy)
            xiong shouldContain "xiong"

            val er = SidebarPinYin.possibleCombinations("er", key18Flypy)
            er shouldContain "er"
        }

        "physical code of pinyin matches the sequence used to select it" {
            t9Full.physicalCodeOf("han") shouldBe "426"
            key14Full.physicalCodeOf("han") shouldBe "gab"
            key18Full.physicalCodeOf("han") shouldBe "hab"
            t9Zrm.physicalCodeOf("liu") shouldBe "57"
            t9Zrm.physicalCodeOf("a") shouldBe "22"
            key14Flypy.physicalCodeOf("yue") shouldBe "tt"
            key18Flypy.physicalCodeOf("shuang") shouldBe "ul"
        }

        "every pinyin syllable maps to a key code in each layout" {
            val singleLetters = SidebarPinYin.allPinyin.filter { it.length == 1 }.toSet()
            for (layout in allTestLayouts) {
                val expected =
                    if (layout.scheme.isFull) {
                        SidebarPinYin.allPinyin
                    } else {
                        SidebarPinYin.allPinyin.filterTo(mutableSetOf()) { isDoublePinyinSyllable(it) } +
                            singleLetters
                    }
                val covered = layout.pinyinMap.values.flatten().toSet()
                covered shouldBe expected
            }
        }

        "double pinyin layouts map single-letter abbreviations" {
            val singleLetters = SidebarPinYin.allPinyin.filter { it.length == 1 }
            for (layout in allTestLayouts.filter { it.scheme != PinyinScheme.FULL }) {
                for (pinyin in singleLetters) {
                    layout.physicalCodeOf(pinyin) shouldNotBe null
                }
            }
        }

        "double pinyin single-key input shows single-letter abbreviations" {
            val flypyKey2 = SidebarPinYin.possibleCombinations("2", t9Flypy)
            flypyKey2 shouldContain "b"
            flypyKey2 shouldContain "c"
            flypyKey2 shouldNotContain "a"

            val key18B = SidebarPinYin.possibleCombinations("b", key18Flypy)
            key18B shouldContain "b"
            key18B shouldContain "n"
        }

        "keyboard layout derives from key_xlit" {
            val layout = SidebarLayout.fromConfig("keyboard", null, KEY14_XLIT)
            layout.isPinyinKeyChar('g') shouldBe true
            layout.isPinyinKeyChar('2') shouldBe false
            layout.physicalCodeOf("han") shouldBe "gab"
            SidebarPinYin.possibleCombinations("gab", layout) shouldContain "han"

            val emptyXlit = SidebarLayout.fromConfig("keyboard", null, "")
            emptyXlit.physicalCodeOf("han") shouldBe "han"
            SidebarPinYin.possibleCombinations("han", emptyXlit) shouldContain "han"
        }

        "keyboard layout supports preset scheme suffix" {
            val layout = SidebarLayout.fromConfig("keyboard_flypy", null, KEY14_XLIT)
            layout.physicalCodeOf("yue") shouldBe "tt"
            SidebarPinYin.possibleCombinations("tt", layout) shouldContain "yue"
        }

        "custom key mapping formula supports arbitrary layout" {
            val keys = "abcdefghijklmnopqrstuvwxyz>12345678912345678912345678"
            val layout = SidebarLayout.fromConfig(null, SidebarLayoutConfig(keys = keys), null)
            layout.isPinyinKeyChar('1') shouldBe true
            layout.isPinyinKeyChar('a') shouldBe false
            layout.physicalCodeOf("han") shouldBe "815"
            SidebarPinYin.possibleCombinations("815", layout) shouldContain "han"
        }

        "custom double pinyin scheme matches built-in zrm" {
            val zrm = PinyinScheme.ZRM
            val config =
                SidebarLayoutConfig(
                    keys = T9_XLIT,
                    initials = zrm.initials,
                    finals = zrm.finals.orEmpty(),
                    zeroInitials = zrm.zeroInitials,
                    zeroInitialAlts = zrm.zeroInitialAlts,
                )
            val layout = SidebarLayout.fromConfig(null, config, null)
            layout.physicalCodeOf("liu") shouldBe "57"
            layout.physicalCodeOf("zhan") shouldBe "85"
            layout.physicalCodeOf("a") shouldBe "22"
            layout.pinyinMap shouldBe t9Zrm.pinyinMap
        }

        "jqxy followed by u is always encoded as v" {
            t9Flypy.physicalCodeOf("ju") shouldBe "58"
            t9Flypy.physicalCodeOf("qu") shouldBe "78"
            t9Flypy.physicalCodeOf("xu") shouldBe "98"
            t9Flypy.physicalCodeOf("yu") shouldBe "98"
            SidebarPinYin.possibleCombinations("58", t9Flypy) shouldContain "ju"
        }

        "invalid custom scheme falls back to full pinyin" {
            val layout =
                SidebarLayout.fromConfig(
                    null,
                    SidebarLayoutConfig(keys = T9_XLIT, scheme = "full"),
                    null,
                )
            layout.scheme shouldBe PinyinScheme.FULL
            layout.physicalCodeOf("han") shouldBe "426"
        }
    })
