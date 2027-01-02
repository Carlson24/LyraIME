/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

import android.content.Context

enum class DictToolOutputMode {
    OVERWRITE,
    DIRECTORY,
}

class DictToolPrefs(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var addPinyin: Boolean
        get() = prefs.getBoolean(KEY_ADD_PINYIN, true)
        set(value) = prefs.edit().putBoolean(KEY_ADD_PINYIN, value).apply()

    var addAux: Boolean
        get() = prefs.getBoolean(KEY_ADD_AUX, false)
        set(value) = prefs.edit().putBoolean(KEY_ADD_AUX, value).apply()

    var ignoreSymbols: String
        get() = prefs.getString(KEY_IGNORE_SYMBOLS, DEFAULT_IGNORE_SYMBOLS).orEmpty()
        set(value) = prefs.edit().putString(KEY_IGNORE_SYMBOLS, value).apply()

    var auxSeparator: String
        get() = prefs.getString(KEY_AUX_SEPARATOR, DictToolOptions.DEFAULT_SEPARATOR).orEmpty()
        set(value) = prefs.edit().putString(KEY_AUX_SEPARATOR, value).apply()

    var defaultWeight: String
        get() = prefs.getString(KEY_DEFAULT_WEIGHT, DictToolOptions.DEFAULT_WEIGHT).orEmpty()
        set(value) = prefs.edit().putString(KEY_DEFAULT_WEIGHT, value).apply()

    var overwriteExistingCode: Boolean
        get() = prefs.getBoolean(KEY_OVERWRITE_CODE, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERWRITE_CODE, value).apply()

    var manualReading: Boolean
        get() = prefs.getBoolean(KEY_MANUAL_READING, false)
        set(value) = prefs.edit().putBoolean(KEY_MANUAL_READING, value).apply()

    var previewOnly: Boolean
        get() = prefs.getBoolean(KEY_PREVIEW_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_PREVIEW_ONLY, value).apply()

    var outputMode: DictToolOutputMode
        get() = runCatching {
            DictToolOutputMode.valueOf(prefs.getString(KEY_OUTPUT_MODE, null).orEmpty())
        }.getOrDefault(DictToolOutputMode.OVERWRITE)
        set(value) = prefs.edit().putString(KEY_OUTPUT_MODE, value.name).apply()

    var auxUri: String
        get() = prefs.getString(KEY_AUX_URI, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AUX_URI, value).apply()

    var pinyinSupplementUri: String
        get() = prefs.getString(KEY_PINYIN_SUPPLEMENT_URI, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_PINYIN_SUPPLEMENT_URI, value).apply()

    var outputTreeUri: String
        get() = prefs.getString(KEY_OUTPUT_TREE_URI, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_OUTPUT_TREE_URI, value).apply()

    fun buildOptions(): DictToolOptions = DictToolOptions(
        addPinyin = addPinyin,
        addAux = addAux,
        ignoreChars = DictToolOptions.parseIgnoreChars(ignoreSymbols),
        auxSeparator = DictToolOptions.normalizeSeparator(auxSeparator),
        defaultWeight = DictToolOptions.normalizeWeight(defaultWeight),
        overwriteExistingCode = overwriteExistingCode,
        manualReading = manualReading,
        previewOnly = previewOnly,
    )

    companion object {
        private const val PREF_NAME = "dict_tool_prefs"
        private const val KEY_ADD_PINYIN = "add_pinyin"
        private const val KEY_ADD_AUX = "add_aux"
        private const val KEY_IGNORE_SYMBOLS = "ignore_symbols"
        private const val KEY_AUX_SEPARATOR = "aux_separator"
        private const val KEY_DEFAULT_WEIGHT = "default_weight"
        private const val KEY_OVERWRITE_CODE = "overwrite_code"
        private const val KEY_MANUAL_READING = "manual_reading"
        private const val KEY_PREVIEW_ONLY = "preview_only"
        private const val KEY_OUTPUT_MODE = "output_mode"
        private const val KEY_AUX_URI = "aux_uri"
        private const val KEY_PINYIN_SUPPLEMENT_URI = "pinyin_supplement_uri"
        private const val KEY_OUTPUT_TREE_URI = "output_tree_uri"
        private const val DEFAULT_IGNORE_SYMBOLS = "“”"
    }
}
