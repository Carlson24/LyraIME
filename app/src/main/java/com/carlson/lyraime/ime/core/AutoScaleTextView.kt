/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ime.core

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.Spanned
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.widget.TextView
import androidx.core.graphics.withSave
import com.carlson.lyraime.ime.icon.IconSpan
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@SuppressLint("AppCompatCustomView")
class AutoScaleTextView
@JvmOverloads
constructor(
    context: Context?,
    attributeSet: AttributeSet? = null,
) : TextView(context, attributeSet) {
    enum class Mode {
        /**
         * do not scale or ellipse text, overflow when cannot fit width
         */
        None,

        /**
         * only scale in X axis, makes text looks "condensed" or "slim"
         */
        Horizontal,

        /**
         * scale both in X and Y axis, align center vertically
         */
        Proportional,
    }

    var scaleMode = Mode.None

    private lateinit var text: CharSequence

    private var needsMeasureText = true
    private val fontMetrics = Paint.FontMetrics()
    private val textBounds = Rect()

    private data class IconSegment(
        val start: Int,
        val end: Int,
        val span: IconSpan,
    )

    private var iconSegments: List<IconSegment> = emptyList()

    private var needsCalculateTransform = true
    private var translateY = 0.0f
    private var translateX = 0.0f
    private var textScaleX = 1.0f
    private var textScaleY = 1.0f

    override fun setText(
        charSequence: CharSequence?,
        bufferType: BufferType,
    ) {
        // setText can be called in super constructor
        if (!::text.isInitialized || charSequence == null || !text.contentEquals(charSequence)) {
            needsMeasureText = true
            needsCalculateTransform = true
            text = charSequence ?: ""
            requestLayout()
            invalidate()
        }
    }

    override fun getText(): CharSequence = text

    override fun onMeasure(
        widthMeasureSpec: Int,
        heightMeasureSpec: Int,
    ) {
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)
        val width = measureTextBounds().width() + paddingLeft + paddingRight
        val height =
            ceil(
                max(fontMetrics.bottom - fontMetrics.top, textBounds.height().toFloat()) +
                    paddingTop +
                    paddingBottom,
            ).toInt()
        val maxHeight = if (maxHeight >= 0) maxHeight else Int.MAX_VALUE
        val maxWidth = if (maxWidth >= 0) maxWidth else Int.MAX_VALUE
        setMeasuredDimension(
            measure(widthMode, widthSize, min(max(width, minimumWidth), maxWidth)),
            measure(heightMode, heightSize, min(max(height, minimumHeight), maxHeight)),
        )
    }

    private fun measure(
        specMode: Int,
        specSize: Int,
        calculatedSize: Int,
    ): Int = when (specMode) {
        MeasureSpec.EXACTLY -> specSize
        MeasureSpec.AT_MOST -> min(calculatedSize, specSize)
        else -> calculatedSize
    }

    /**
     * measure the width of the current text content, consistent with [onMeasure]
     */
    fun measureContentWidth(): Int {
        if (!::text.isInitialized) return 0
        return measureTextBounds().width() + paddingLeft + paddingRight
    }

    private fun collectIconSegments(): List<IconSegment> {
        val spanned = text as? Spanned ?: return emptyList()
        val spans = spanned.getSpans(0, spanned.length, IconSpan::class.java)
        if (spans.isEmpty()) return emptyList()
        return spans
            .map { span ->
                IconSegment(
                    start = spanned.getSpanStart(span),
                    end = spanned.getSpanEnd(span),
                    span = span,
                )
            }
            .filter { it.start in 0 until it.end && it.end <= text.length }
            .sortedBy { it.start }
    }

    private fun measureTextBounds(): Rect {
        if (needsMeasureText) {
            val paint = paint
            paint.getFontMetrics(fontMetrics)
            val segments = collectIconSegments()
            iconSegments = segments
            if (segments.isNotEmpty()) {
                var width = 0f
                var last = 0
                var iconTop = Float.POSITIVE_INFINITY
                var iconBottom = Float.NEGATIVE_INFINITY
                val iconSize = paint.textSize
                val centerY = (fontMetrics.ascent + fontMetrics.descent) / 2f
                segments.forEach { segment ->
                    if (segment.start > last) {
                        width += paint.measureText(text, last, segment.start)
                    }
                    width += segment.span.iconWidth(paint)
                    iconTop = minOf(iconTop, centerY - iconSize / 2f)
                    iconBottom = maxOf(iconBottom, centerY + iconSize / 2f)
                    last = segment.end
                }
                if (last < text.length) {
                    width += paint.measureText(text, last, text.length)
                }
                textBounds.set(
                    0,
                    floor(minOf(fontMetrics.top, iconTop)).toInt(),
                    ceil(width).toInt(),
                    ceil(maxOf(fontMetrics.bottom, iconBottom)).toInt(),
                )
            } else {
                val codePointCount = Character.codePointCount(text, 0, text.length)
                if (codePointCount == 1) {
                    // use actual text bounds when there is only one "character",
                    // eg. full-width punctuation
                    CharArray(text.length).also {
                        TextUtils.getChars(text, 0, text.length, it, 0)
                        paint.getTextBounds(it, 0, text.length, textBounds)
                    }
                } else {
                    val inkBounds = Rect()
                    paint.getTextBounds(text, 0, text.length, inkBounds)
                    textBounds.set(
                        // left =
                        0,
                        // top =
                        min(floor(fontMetrics.top).toInt(), inkBounds.top),
                        // right =
                        ceil(paint.measureText(text, 0, text.length)).toInt(),
                        // bottom =
                        max(ceil(fontMetrics.bottom).toInt(), inkBounds.bottom),
                    )
                }
            }
            needsMeasureText = false
        }
        return textBounds
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int,
    ) {
        super.onSizeChanged(w, h, oldw, oldh)
        needsCalculateTransform = true
        needsMeasureText = true
    }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        if (needsCalculateTransform) {
            calculateTransform(right - left, bottom - top)
            needsCalculateTransform = false
        }
    }

    private fun calculateTransform(
        viewWidth: Int,
        viewHeight: Int,
    ) {
        val contentWidth = viewWidth - paddingLeft - paddingRight
        val contentHeight = viewHeight - paddingTop - paddingBottom
        measureTextBounds()
        val textWidth = textBounds.width()
        val textHeight = textBounds.height()

        // Prevent division by zero: if text dimensions are zero
        if (textWidth == 0 || textHeight == 0) {
            textScaleX = 1.0f
            textScaleY = 1.0f
            translateX = 0f
            translateY = 0f
            return
        }

        @SuppressLint("RtlHardcoded")
        val shouldAlignLeft = gravity and Gravity.HORIZONTAL_GRAVITY_MASK == Gravity.LEFT

        if (textWidth > contentWidth || textHeight > contentHeight) {
            when (scaleMode) {
                Mode.None -> {
                    textScaleX = 1.0f
                    textScaleY = 1.0f
                    translateX = calculateTranslateX(contentWidth, textWidth, 1.0f, shouldAlignLeft)
                }

                Mode.Horizontal -> {
                    textScaleX = contentWidth.toFloat() / textWidth.toFloat()
                    textScaleY = 1.0f
                    translateX = calculateTranslateX(contentWidth, textWidth, textScaleX, shouldAlignLeft)
                }

                Mode.Proportional -> {
                    val textXScale = contentWidth.toFloat() / textWidth.toFloat()
                    val textYScale = contentHeight.toFloat() / textHeight.toFloat()
                    val textScale = min(textXScale, textYScale)
                    textScaleX = textScale
                    textScaleY = textScale
                    translateX = calculateTranslateX(contentWidth, textWidth, textScaleX, shouldAlignLeft)
                }
            }
        } else {
            translateX = calculateTranslateX(contentWidth, textWidth, 1.0f, shouldAlignLeft)
            textScaleX = 1.0f
            textScaleY = 1.0f
        }
        val inkHeight = (textBounds.bottom - textBounds.top) * textScaleY
        val inkOffsetY = textBounds.top * textScaleY
        translateY = (contentHeight.toFloat() - inkHeight) / 2.0f - inkOffsetY + paddingTop
    }

    private fun calculateTranslateX(
        contentWidth: Int,
        textWidth: Int,
        scaleX: Float,
        shouldAlignLeft: Boolean,
    ): Float {
        val scaledTextWidth = textWidth * scaleX
        val startX = if (shouldAlignLeft) {
            paddingLeft.toFloat()
        } else {
            paddingLeft.toFloat() + (contentWidth - scaledTextWidth) / 2.0f
        }
        return (startX - textBounds.left) / scaleX
    }

    override fun onDraw(canvas: Canvas) {
        if (needsCalculateTransform) {
            calculateTransform(width, height)
            needsCalculateTransform = false
        }
        val paint = paint
        paint.color = currentTextColor
        canvas.withSave {
            translate(scrollX.toFloat(), scrollY.toFloat())
            scale(textScaleX, textScaleY, 0f, translateY)
            translate(translateX, translateY)
            val segments = iconSegments
            if (segments.isEmpty()) {
                drawText(text, 0, text.length, 0f, 0f, paint)
            } else {
                var x = 0f
                var last = 0
                segments.forEach { segment ->
                    if (segment.start > last) {
                        drawText(text, last, segment.start, x, 0f, paint)
                        x += paint.measureText(text, last, segment.start)
                    }
                    segment.span.drawIcon(this, x, 0f, paint)
                    x += segment.span.iconWidth(paint)
                    last = segment.end
                }
                if (last < text.length) {
                    drawText(text, last, text.length, x, 0f, paint)
                }
            }
        }
    }

    override fun getTextScaleX(): Float = textScaleX

    override fun getBaseline(): Int {
        measureTextBounds()
        val contentHeight = height - paddingTop - paddingBottom
        val inkHeight = (textBounds.bottom - textBounds.top) * textScaleY
        val baseline =
            (contentHeight.toFloat() - inkHeight) / 2f - textBounds.top * textScaleY + paddingTop
        // Prevent NaN or Infinity from causing crash
        return if (baseline.isNaN() || baseline.isInfinite()) {
            super.getBaseline()
        } else {
            baseline.roundToInt()
        }
    }
}
