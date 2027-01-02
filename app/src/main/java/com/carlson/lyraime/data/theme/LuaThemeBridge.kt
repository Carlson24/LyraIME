/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

object LuaThemeBridge {
    init {
        System.loadLibrary("lua_theme_jni")
    }

    @JvmStatic
    external fun nativeInit(themesDir: String, userThemesDir: String, stdlibSource: String, schemaSource: String)

    @JvmStatic
    external fun nativeLoadTheme(path: String): String

    @JvmStatic
    external fun nativeLoadThemeFromBytes(source: ByteArray, chunkName: String): String

    @JvmStatic
    external fun nativeLoadLayoutPackage(path: String): String

    @JvmStatic
    external fun nativeLoadLayoutPackageFromBytes(source: ByteArray, chunkName: String): String

    @JvmStatic
    external fun nativeLoadKeyList(path: String): String

    @JvmStatic
    external fun nativeLoadKeyListFromBytes(source: ByteArray, chunkName: String): String

    @JvmStatic
    external fun nativeLoadLiquidKeyboards(path: String): String

    @JvmStatic
    external fun nativeLoadLiquidKeyboardsFromBytes(source: ByteArray, chunkName: String): String

    @JvmStatic
    external fun nativeLoadSoundEffect(path: String): String

    @JvmStatic
    external fun nativeParseYaml(path: String, keyPath: String): String

    @JvmStatic
    external fun nativeDestroy()
}
