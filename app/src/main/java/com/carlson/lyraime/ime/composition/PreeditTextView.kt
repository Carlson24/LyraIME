/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.composition

import android.annotation.SuppressLint
import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.TextView

@SuppressLint("AppCompatCustomView")
class PreeditTextView
@JvmOverloads
constructor(
    context: Context,
    attributeSet: AttributeSet? = null,
) : TextView(context, attributeSet) {
    var onMoveCursor: ((Int) -> Unit)? = null
    private var lastTapOffset = -1
    private var newCursorPos = -1

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val textString = text.toString()
                lastTapOffset = textString.alignToCodePointBoundary(getOffsetForPosition(x, y))
                val bytes = textString.substring(0, lastTapOffset).toByteArray(Charsets.UTF_8)
                newCursorPos = bytes.size
                return true
            }

            MotionEvent.ACTION_UP -> {
                onMoveCursor?.invoke(newCursorPos)
                lastTapOffset = -1
                newCursorPos = -1
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                lastTapOffset = -1
                newCursorPos = -1
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
