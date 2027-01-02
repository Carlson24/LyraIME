/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.link

/**
 * 语音覆盖层 UI 桥接：
 * - 键盘侧注册回调以更新/关闭覆盖层；
 * - AIDL 客户端在回调线程里调用这些回调以驱动波形动画。
 */
object VoiceOverlayUiBridge {
    @Volatile var onRecordingStarted: (() -> Unit)? = null

    @Volatile var onAmplitude: ((Float) -> Unit)? = null

    @Volatile var onDone: (() -> Unit)? = null

    fun clear() {
        onRecordingStarted = null
        onAmplitude = null
        onDone = null
    }
}
