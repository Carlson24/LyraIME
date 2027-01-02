/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.core

import android.view.KeyCharacterMap
import android.view.KeyEvent

@JvmInline
value class KeyValue(
    val value: Int,
) {
    val keyCode get() = RimeKeyMapping.valToKeyCode(value)

    override fun toString() = "0x" + value.toString(16).padStart(4, '0')

    companion object {
        fun fromKeyEvent(event: KeyEvent): KeyValue {
            val charCode = event.unicodeChar
            // try charCode first, allow upper and lower case characters generating different KeyValue
            if (charCode != 0 && charCode >= 0x20 && charCode != 0x7F &&
                // skip \t, because it's charCode is different from KeyValue
                charCode != '\t'.code &&
                // skip \n, because rime wants \r for return
                charCode != '\n'.code &&
                // skip Android's private-use character
                charCode != KeyCharacterMap.HEX_INPUT.code &&
                charCode != KeyCharacterMap.PICKER_DIALOG_INPUT.code
            ) {
                return KeyValue(charCode)
            }
            return KeyValue(RimeKeyMapping.keyCodeToVal(event.keyCode))
        }
    }
}
