/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import kotlinx.serialization.Serializable

/** 按键行为枚举  */
@Serializable
enum class KeyBehavior {
    // 长按按键展开列表时，正上方为长按对应按键，排序如上，不展示combo及之前的按键，展示extra
    COMPOSING,
    HAS_MENU,
    PAGING,
    COMBO,
    ASCII,
    CLICK,
    DOUBLE_CLICK,
    SWIPE_UP,
    LONG_CLICK,
    SWIPE_DOWN,
    SWIPE_LEFT,
    SWIPE_RIGHT,
    EXTRA,
}
