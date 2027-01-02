/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.view.KeyEvent
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.ime.keyboard.KeyAction

object KeyActionManager {
    private val actionCache = mutableMapOf<ActionValue, KeyAction>()

    fun getAction(token: String) = getAction(ActionValue.Direct(token))

    fun getAction(action: ActionValue): KeyAction = actionCache[action]
        ?: KeyAction(action).also {
            // 空格的 label 需要根据方案动态显示，所以不加入缓存
            if (it.code != KeyEvent.KEYCODE_SPACE) {
                actionCache[action] = it
            }
        }

    fun resetCache() = actionCache.clear()
}
