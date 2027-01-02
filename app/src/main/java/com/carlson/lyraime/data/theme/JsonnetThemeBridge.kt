/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

object JsonnetThemeBridge {
    init {
        System.loadLibrary("jsonnet_theme_jni")
    }

    @JvmStatic
    external fun nativeInit(themesDir: String, layoutsDir: String, stdlibSource: String)

    @JvmStatic
    external fun nativeEvalFile(path: String): String

    @JvmStatic
    external fun nativeEvalSource(source: ByteArray, filename: String): String

    @JvmStatic
    external fun nativeDestroy()
}
