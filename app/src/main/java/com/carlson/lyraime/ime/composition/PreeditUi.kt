/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.composition

import android.content.Context
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.text.buildSpannedString
import com.carlson.lyraime.core.CompositionProto
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.RuntimeThemeColorSource
import com.carlson.lyraime.data.theme.ThemeColorSource
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.view

open class PreeditUi(
    final override val ctx: Context,
    fontSize: Float,
    private val setupPreeditView: (TextView.() -> Unit)? = null,
    private val onMoveCursor: ((Int) -> Unit)? = null,
    colorSource: ThemeColorSource = RuntimeThemeColorSource,
) : Ui {
    private val textColor = colorSource.getColor("text_color")
    private val highlightTextColor = colorSource.getColor("hilited_text_color")

    val preedit =
        view(::PreeditTextView) {
            setTextColor(textColor)
            textSize = fontSize.coerceAtLeast(1f)
            typeface = FontManager.getTypeface()
            setupPreeditView?.invoke(this)
            onMoveCursor = this@PreeditUi.onMoveCursor
        }

    override val root =
        object : LinearLayout(ctx) {
            override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false

            init {
                orientation = HORIZONTAL
                add(preedit, lParams())
            }
        }

    var visible = false
        private set

    fun setHorizontalAlignment(centered: Boolean) {
        root.gravity = if (centered) {
            Gravity.TOP or Gravity.CENTER_HORIZONTAL
        } else {
            Gravity.TOP or Gravity.START
        }
    }

    fun setFontSize(fontSize: Float) {
        preedit.textSize = fontSize.coerceAtLeast(1f)
    }

    private fun updateTextView(
        str: CharSequence,
        visible: Boolean,
    ) = preedit.run {
        text = str
        visibility = if (visible) View.VISIBLE else View.GONE
    }

    fun update(composition: CompositionProto) {
        val preeditText = composition.preedit.orEmpty()
        val hasPreedit = composition.length > 0 && preeditText.isNotEmpty()
        visible = hasPreedit
        if (!hasPreedit) {
            updateTextView("", false)
            return
        }
        val selStart = preeditText.alignToCodePointBoundary(composition.selStart)
        val selEnd = preeditText.alignToCodePointBoundary(composition.selEnd).coerceAtLeast(selStart)
        val string = buildSpannedString {
            append(preeditText)
            if (selEnd > selStart) {
                setSpan(ForegroundColorSpan(highlightTextColor), selStart, selEnd, Spanned.SPAN_INCLUSIVE_EXCLUSIVE)
            }
        }
        val cursorPos = preeditText.alignToCodePointBoundary(composition.cursorPos)
        val stringWithCursor =
            if (cursorPos == 0 || cursorPos == string.length) {
                string
            } else {
                buildSpannedString {
                    append(string, 0, cursorPos)
                    append(string, cursorPos, string.length)
                }
            }
        updateTextView(stringWithCursor, true)
    }
}

/**
 * Clamps [offset] into this sequence and moves it back to the start of a
 * surrogate pair when it falls between the high and the low surrogate.
 *
 * A style span boundary inside a surrogate pair makes Android lay out each half
 * as a separate run, so both halves render as missing glyphs. That is what made
 * supplementary-plane Han characters (e.g. U+26B99) look like mojibake in the
 * preedit.
 */
internal fun CharSequence.alignToCodePointBoundary(offset: Int): Int {
    val index = offset.coerceIn(0, length)
    if (index == 0 || index == length) return index
    return if (Character.isLowSurrogate(this[index]) &&
        Character.isHighSurrogate(this[index - 1])
    ) {
        index - 1
    } else {
        index
    }
}
