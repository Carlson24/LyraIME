/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.sidebar

import com.carlson.lyraime.data.theme.model.KeyXlitMapping
import com.carlson.lyraime.data.theme.model.SidebarLayoutConfig
import timber.log.Timber

private val singleInitials = "bpmfdtnlgkhjqxrzcsyw"

private val specialInitials =
    mapOf(
        "zh" to 'v',
        "ch" to 'i',
        "sh" to 'u',
    )

private val zrmFinalMap =
    mapOf(
        "a" to 'a',
        "o" to 'o',
        "e" to 'e',
        "i" to 'i',
        "u" to 'u',
        "v" to 'v',
        "ai" to 'l',
        "ei" to 'z',
        "ao" to 'k',
        "ou" to 'b',
        "an" to 'j',
        "en" to 'f',
        "ang" to 'h',
        "eng" to 'g',
        "ong" to 's',
        "ia" to 'w',
        "ie" to 'x',
        "iao" to 'c',
        "iu" to 'q',
        "ian" to 'm',
        "in" to 'n',
        "iang" to 'd',
        "ing" to 'y',
        "iong" to 's',
        "ua" to 'w',
        "uo" to 'o',
        "uai" to 'y',
        "ui" to 'v',
        "uan" to 'r',
        "un" to 'p',
        "uang" to 'd',
        "ue" to 't',
        "ve" to 't',
        "ueng" to 'g',
    )

private val flypyFinalMap =
    mapOf(
        "a" to 'a',
        "o" to 'o',
        "e" to 'e',
        "i" to 'i',
        "u" to 'u',
        "v" to 'v',
        "ai" to 'd',
        "ei" to 'w',
        "ao" to 'c',
        "ou" to 'z',
        "an" to 'j',
        "en" to 'f',
        "ang" to 'h',
        "eng" to 'g',
        "ong" to 's',
        "ia" to 'x',
        "ie" to 'p',
        "iao" to 'n',
        "iu" to 'q',
        "ian" to 'm',
        "in" to 'b',
        "iang" to 'l',
        "ing" to 'k',
        "iong" to 's',
        "ua" to 'x',
        "uo" to 'o',
        "uai" to 'k',
        "ui" to 'v',
        "uan" to 'r',
        "un" to 'y',
        "uang" to 'l',
        "ue" to 't',
        "ve" to 't',
        "ueng" to 'g',
    )

private val zeroInitialMap =
    mapOf(
        "a" to "aa",
        "ai" to "ai",
        "an" to "an",
        "ao" to "ao",
        "e" to "ee",
        "ei" to "ei",
        "en" to "en",
        "er" to "er",
        "o" to "oo",
        "ou" to "ou",
        "ang" to "ah",
        "eng" to "eg",
    )

private val zrmZeroInitialAlt =
    mapOf(
        "ai" to "al",
        "ao" to "ak",
        "ei" to "ez",
        "ou" to "ob",
    )

private val flypyZeroInitialAlt =
    mapOf(
        "ai" to "ad",
        "ao" to "ac",
        "ei" to "ew",
        "ou" to "oz",
    )

private val specialInitialMap: Map<String, String> = specialInitials.mapValues { it.value.toString() }
private val zrmFinalStringMap: Map<String, String> = zrmFinalMap.mapValues { it.value.toString() }
private val flypyFinalStringMap: Map<String, String> = flypyFinalMap.mapValues { it.value.toString() }
private val identityKeyMap: Map<Char, String> = ('a'..'z').associateWith { it.toString() }

class PinyinScheme private constructor(
    val name: String,
    val initials: Map<String, String>,
    val finals: Map<String, String>?,
    val zeroInitials: Map<String, String>,
    val zeroInitialAlts: Map<String, String>,
) {
    val isFull: Boolean
        get() = finals == null

    internal fun cacheKey(): String = buildString {
        append(name)
        append('|').append(sortedMapKey(initials))
        append('|').append(finals?.let(::sortedMapKey) ?: "full")
        append('|').append(sortedMapKey(zeroInitials))
        append('|').append(sortedMapKey(zeroInitialAlts))
    }

    companion object {
        val FULL = PinyinScheme("full", emptyMap(), null, emptyMap(), emptyMap())
        val ZRM =
            PinyinScheme(
                "zrm",
                specialInitialMap,
                zrmFinalStringMap,
                zeroInitialMap,
                zrmZeroInitialAlt,
            )
        val FLYPY =
            PinyinScheme(
                "flypy",
                specialInitialMap,
                flypyFinalStringMap,
                zeroInitialMap,
                flypyZeroInitialAlt,
            )

        fun fromName(name: String?): PinyinScheme? = when (name?.trim()?.lowercase()) {
            "full" -> FULL
            "zrm" -> ZRM
            "flypy" -> FLYPY
            else -> null
        }

        internal fun custom(
            initials: Map<String, String>,
            finals: Map<String, String>,
            zeroInitials: Map<String, String>,
            zeroInitialAlts: Map<String, String>,
        ): PinyinScheme? {
            val normalizedFinals =
                finals.mapNotNull { (final, key) ->
                    if (final.isNotEmpty() && key.length == 1) final to key else null
                }.toMap()
            if (normalizedFinals.isEmpty()) return null
            val normalizedInitials =
                initials.mapNotNull { (initial, key) ->
                    if (initial.isNotEmpty() && key.length == 1) initial to key else null
                }.toMap().ifEmpty { specialInitialMap }
            val normalizedZeroInitials = zeroInitials.filter { (pinyin, code) -> pinyin.isNotEmpty() && code.isNotEmpty() }
            val normalizedZeroInitialAlts =
                zeroInitialAlts.filter { (pinyin, code) -> pinyin.isNotEmpty() && code.isNotEmpty() }
            return PinyinScheme(
                "custom",
                normalizedInitials,
                normalizedFinals,
                normalizedZeroInitials.ifEmpty { zeroInitialMap },
                normalizedZeroInitialAlts,
            )
        }

        private fun sortedMapKey(map: Map<String, String>): String = map.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }
    }
}

class SidebarLayout(
    val keyName: String,
    val scheme: PinyinScheme,
    private val keyMap: Map<Char, String>,
    val useSegmentAlias: Boolean = false,
) {
    private val letterToKey: Map<Char, Char> =
        buildMap {
            for ((key, letters) in keyMap) {
                for (c in letters) {
                    putIfAbsent(c, key)
                }
            }
        }

    val keyArray: CharArray by lazy {
        CharArray(128) { idx -> idx.toChar() }.also { arr ->
            for ((key, letters) in keyMap) {
                for (c in letters) {
                    if (c.code < arr.size) arr[c.code] = key
                }
            }
        }
    }

    val pinyinMap: Map<String, List<String>> by lazy {
        buildMap<String, MutableList<String>> {
            for (pinyin in SidebarPinYin.allPinyin) {
                for (code in SidebarPinYin.keyCodesOf(pinyin, this@SidebarLayout)) {
                    val mapped = code.map { physicalKeyOf(it) }.joinToString("")
                    getOrPut(mapped) { mutableListOf() }.add(pinyin)
                }
            }
        }
    }

    fun isPinyinKeyChar(c: Char): Boolean = c in keyMap

    internal fun normalizeInputChar(c: Char): Char = if (c in keyMap) c else letterToKey[c] ?: c

    internal fun physicalKeyOf(c: Char): Char = letterToKey[c] ?: c

    fun physicalCodeOf(pinyin: String): String? = SidebarPinYin.keyCodeOf(pinyin, this)?.let { code ->
        code.map { physicalKeyOf(it) }.joinToString("")
    }

    fun codeMatchingPhysical(pinyin: String, physical: String): String? = SidebarPinYin.keyCodesOf(pinyin, this).firstOrNull { code ->
        code.map { physicalKeyOf(it) }.joinToString("") == physical
    }

    companion object {
        private val customLayouts =
            object : LinkedHashMap<String, SidebarLayout>(8, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SidebarLayout>): Boolean = size > 32
            }

        fun fromKey(name: String?): SidebarLayout = fromConfig(name, null, null)

        fun fromConfig(
            layoutKey: String?,
            config: SidebarLayoutConfig?,
            keyXlit: String?,
        ): SidebarLayout {
            if (config != null) return resolveConfig(config, keyXlit)
            val name = layoutKey.orEmpty().trim().lowercase()
            val scheme =
                when (name) {
                    "keyboard_zrm" -> PinyinScheme.ZRM

                    "keyboard_flypy" -> PinyinScheme.FLYPY

                    "keyboard" -> PinyinScheme.FULL

                    else -> {
                        if (name.isNotEmpty()) {
                            Timber.w("Unknown sidebar layout '$name', falling back to keyboard")
                        }
                        PinyinScheme.FULL
                    }
                }
            val keyMap = keyMapFromXlit(keyXlit) ?: identityKeyMap
            val cacheKey = "keyboard|$keyXlit|${scheme.cacheKey()}"
            return cachedLayout(cacheKey, "keyboard", scheme, keyMap, useSegmentAlias = false)
        }

        private fun resolveConfig(
            config: SidebarLayoutConfig,
            keyXlit: String?,
        ): SidebarLayout {
            val keysSpec = config.keys.trim()
            val keyMap =
                when {
                    keysSpec.isEmpty() || keysSpec.equals("keyboard", ignoreCase = true) -> {
                        keyMapFromXlit(keyXlit) ?: identityKeyMap
                    }

                    else -> {
                        keyMapFromXlit(keysSpec) ?: run {
                            Timber.w("Invalid sidebar_layout.keys, falling back to 26-key mapping")
                            identityKeyMap
                        }
                    }
                }
            val scheme = resolveScheme(config)
            val cacheKey =
                "custom|$keysSpec|$keyXlit|${scheme.cacheKey()}|${config.segmentAlias}"
            return cachedLayout(cacheKey, "custom", scheme, keyMap, config.segmentAlias)
        }

        private fun resolveScheme(config: SidebarLayoutConfig): PinyinScheme {
            val presetName = config.scheme.trim()
            if (config.finals.isNotEmpty()) {
                PinyinScheme.custom(
                    initials = config.initials,
                    finals = config.finals,
                    zeroInitials = config.zeroInitials,
                    zeroInitialAlts = config.zeroInitialAlts,
                )?.let { return it }
                Timber.w("Invalid custom sidebar pinyin scheme, falling back to full pinyin")
            }
            if (presetName.isNotEmpty()) {
                PinyinScheme.fromName(presetName)?.let { return it }
                Timber.w("Unknown sidebar pinyin scheme '$presetName', falling back to full pinyin")
            }
            return PinyinScheme.FULL
        }

        private fun cachedLayout(
            cacheKey: String,
            keyName: String,
            scheme: PinyinScheme,
            keyMap: Map<Char, String>,
            useSegmentAlias: Boolean,
        ): SidebarLayout {
            customLayouts[cacheKey]?.let { return it }
            val layout = SidebarLayout(keyName, scheme, keyMap, useSegmentAlias)
            customLayouts[cacheKey] = layout
            return layout
        }

        private fun keyMapFromXlit(formula: String?): Map<Char, String>? {
            if (formula.isNullOrBlank()) return null
            val mapping = KeyXlitMapping.parse(formula.trim()) ?: return null
            val grouped = LinkedHashMap<Char, StringBuilder>()
            for (i in mapping.from.indices) {
                val logical = mapping.from[i]
                val physical = mapping.to[i]
                val letters = grouped.getOrPut(physical) { StringBuilder() }
                if (letters.indexOf(logical.toString()) < 0) {
                    letters.append(logical)
                }
            }
            return grouped.mapValues { it.value.toString() }
        }
    }
}

object SidebarPinYin {
    val allPinyin =
        setOf(
            "a", "ai", "an", "ang", "ao",
            "b", "ba", "bai", "ban", "bang", "bao", "bei", "ben", "beng", "bi",
            "bian", "biang", "biao", "bie", "bin", "bing", "bo", "bu",
            "c", "ca", "cai", "can", "cang", "cao", "ce", "cen", "ceng", "cha",
            "chai", "chan", "chang", "chao", "che", "chen", "cheng", "chi", "chong", "chou",
            "chu", "chua", "chuai", "chuan", "chuang", "chui", "chun", "chuo", "ci", "cian",
            "ciang", "ciao", "cie", "cii", "cin", "cing", "ciu", "cong", "cou", "cu",
            "cuan", "cui", "cun", "cuo", "cv", "cvan", "cve", "cvn",
            "d", "da", "dai", "dan", "dang", "dao", "de", "dei", "den", "deng",
            "di", "dia", "dian", "diao", "die", "ding", "diu", "dong", "dou", "du",
            "duan", "dui", "dun", "duo",
            "e", "ei", "en", "eng", "er",
            "f", "fa", "fan", "fang", "fei", "fen", "feng", "fiao", "fo", "fou",
            "fu",
            "g", "ga", "gai", "gan", "gang", "gao", "ge", "gei", "gen", "geng",
            "gong", "gou", "gu", "gua", "guai", "guan", "guang", "gui", "gun", "guo",
            "h", "ha", "hai", "han", "hang", "hao", "he", "hei", "hen", "heng",
            "hong", "hou", "hu", "hua", "huai", "huan", "huang", "hui", "hun", "huo",
            "i",
            "j", "ji", "jia", "jian", "jiang", "jiao", "jie", "jin", "jing", "jiong",
            "jiu", "ju", "juan", "jue", "jun",
            "k", "ka", "kai", "kan", "kang", "kao", "ke", "kei", "ken", "keng",
            "kong", "kou", "ku", "kua", "kuai", "kuan", "kuang", "kui", "kun", "kuo",
            "l", "la", "lai", "lan", "lang", "lao", "le", "lei", "leng", "li",
            "lia", "lian", "liang", "liao", "lie", "lin", "ling", "liu", "lo", "long",
            "lou", "lu", "luan", "lun", "luo", "lv", "lve",
            "m", "ma", "mai", "man", "mang", "mao", "me", "mei", "men", "meng",
            "mi", "mian", "miao", "mie", "min", "ming", "miu", "mo", "mou", "mu",
            "n", "na", "nai", "nan", "nang", "nao", "ne", "nei", "nen", "neng",
            "ni", "nian", "niang", "niao", "nie", "nin", "ning", "niu", "nong", "nou",
            "nu", "nuan", "nun", "nuo", "nv", "nve",
            "o", "ou",
            "p", "pa", "pai", "pan", "pang", "pao", "pei", "pen", "peng", "pi",
            "pian", "piao", "pie", "pin", "ping", "po", "pou", "pu",
            "q", "qi", "qia", "qian", "qiang", "qiao", "qie", "qin", "qing", "qiong",
            "qiu", "qu", "quan", "que", "qun",
            "r", "ran", "rang", "rao", "re", "ren", "reng", "ri", "rong", "rou",
            "ru", "rua", "ruan", "rui", "run", "ruo",
            "s", "sa", "sai", "san", "sang", "sao", "se", "sen", "seng", "sha",
            "shai", "shan", "shang", "shao", "she", "shei", "shen", "sheng", "shi", "shou",
            "shu", "shua", "shuai", "shuan", "shuang", "shui", "shun", "shuo", "si", "sian",
            "siang", "siao", "sie", "sii", "sin", "sing", "siu", "song", "sou", "su",
            "suan", "sui", "sun", "suo", "sv", "svan", "sve", "svn",
            "t", "ta", "tai", "tan", "tang", "tao", "te", "tei", "teng", "ti",
            "tian", "tiao", "tie", "ting", "tong", "tou", "tu", "tuan", "tui", "tun",
            "tuo",
            "u",
            "v",
            "w", "wa", "wai", "wan", "wang", "wei", "wen", "weng", "wo", "wu",
            "x", "xi", "xia", "xian", "xiang", "xiao", "xie", "xin", "xing", "xiong",
            "xiu", "xu", "xuan", "xue", "xun",
            "y", "ya", "yan", "yang", "yao", "ye", "yi", "yin", "ying", "yo",
            "yong", "you", "yu", "yuan", "yue", "yun",
            "z", "za", "zai", "zan", "zang", "zao", "ze", "zei", "zen", "zeng",
            "zha", "zhai", "zhan", "zhang", "zhao", "zhe", "zhei", "zhen", "zheng", "zhi",
            "zhong", "zhou", "zhu", "zhua", "zhuai", "zhuan", "zhuang", "zhui", "zhun", "zhuo",
            "zi", "zian", "ziang", "ziao", "zie", "zii", "zin", "zing", "ziu", "zong",
            "zou", "zu", "zuan", "zui", "zun", "zuo", "zv", "zvan", "zve", "zvn",
        )

    internal fun keyCodeOf(pinyin: String, layout: SidebarLayout): String? {
        val scheme = layout.scheme
        return if (scheme.isFull) pinyin else doublePinyinCode(pinyin, scheme)
    }

    internal fun keyCodesOf(pinyin: String, layout: SidebarLayout): List<String> {
        val scheme = layout.scheme
        if (scheme.isFull) return listOf(pinyin)
        val primary = doublePinyinCode(pinyin, scheme) ?: return emptyList()
        val alt = scheme.zeroInitialAlts[pinyin]
        return if (alt != null && alt != primary) listOf(primary, alt) else listOf(primary)
    }

    private fun doublePinyinCode(pinyin: String, scheme: PinyinScheme): String? {
        scheme.zeroInitials[pinyin]?.let { return it }
        if (pinyin.isEmpty()) return null

        // 单字母缩写（b/c/m/n 等）直接使用单键编码；a/o/e 已由 zeroInitials 处理。
        if (pinyin.length == 1) return scheme.initials[pinyin] ?: pinyin

        val multiLetterInitial =
            scheme.initials.keys
                .filter { it.length > 1 }
                .sortedByDescending { it.length }
                .firstOrNull { pinyin.startsWith(it) }
        if (multiLetterInitial != null) {
            val initialKey = scheme.initials[multiLetterInitial] ?: multiLetterInitial
            val rest = pinyin.removePrefix(multiLetterInitial)
            val finalKey = finalKey(rest, multiLetterInitial.last(), scheme) ?: return null
            return "$initialKey$finalKey"
        }

        val initial = pinyin.first()
        if (initial !in singleInitials && initial.toString() !in scheme.initials) return null
        val initialKey = scheme.initials[initial.toString()] ?: initial.toString()
        val rest = pinyin.drop(1)
        val finalKey = finalKey(rest, initial, scheme) ?: return null
        return "$initialKey$finalKey"
    }

    private fun finalKey(rest: String, initial: Char, scheme: PinyinScheme): String? {
        val finalMap = scheme.finals ?: return null
        if (rest == "u" && initial in "jqxy") return finalMap["v"]
        return finalMap[rest]
    }

    private val searchCaches = HashMap<SidebarLayout, LinkedHashMap<String, List<String>>>()

    fun possibleCombinations(sequence: String?, layout: SidebarLayout): List<String> {
        if (sequence.isNullOrBlank()) return emptyList()

        val cache =
            searchCaches.getOrPut(layout) {
                object : LinkedHashMap<String, List<String>>(16, 0.75f, true) {
                    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>): Boolean = size > 32
                }
            }
        cache[sequence]?.let { return it }

        val len = minOf(sequence.length, 6)
        val numChars = CharArray(len)
        for (i in 0 until len) {
            numChars[i] = layout.normalizeInputChar(sequence[i])
        }
        val numString = String(numChars)

        val result = mutableListOf<String>()
        for (length in numString.length downTo 1) {
            layout.pinyinMap[numString.substring(0, length)]?.let { result.addAll(it) }
        }

        cache[sequence] = result
        return result
    }

    internal fun displayPinyin(pinyin: String): String {
        if ('v' !in pinyin) return pinyin
        return when (pinyin.first()) {
            in "jqxy" -> pinyin.replace('v', 'u')
            in "nlzcs" -> pinyin.replace('v', 'ü')
            else -> pinyin
        }
    }
}
