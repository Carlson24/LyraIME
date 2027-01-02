/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.icon

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ReplacementSpan
import android.util.LruCache
import com.mikepenz.iconics.IconicsDrawable
import java.util.Collections
import kotlin.math.roundToInt

sealed interface IconTextPart {
    data class Text(
        val text: String,
    ) : IconTextPart

    data class Icon(
        val name: String,
        val raw: String,
    ) : IconTextPart
}

private const val ICON_PREFIX = "ic@"

fun String.hasIconMarkup(): Boolean = contains("'$ICON_PREFIX") || startsWith(ICON_PREFIX)

fun String.parseIconTextParts(): List<IconTextPart> {
    if (!hasIconMarkup()) return listOf(IconTextPart.Text(this))
    val parts = mutableListOf<IconTextPart>()
    val text = StringBuilder()

    fun flushText() {
        if (text.isNotEmpty()) {
            parts.add(IconTextPart.Text(text.toString()))
            text.clear()
        }
    }

    var i = 0
    while (i < length) {
        if (this[i] == '\'' &&
            i + 1 + ICON_PREFIX.length <= length &&
            substring(i + 1).startsWith(ICON_PREFIX)
        ) {
            val close = indexOf('\'', i + 1)
            if (close > i) {
                val name = substring(i + 1 + ICON_PREFIX.length, close)
                if (name.isNotEmpty()) {
                    flushText()
                    parts.add(IconTextPart.Icon(name, substring(i, close + 1)))
                    i = close + 1
                    continue
                }
            }
        }
        text.append(this[i])
        i++
    }
    flushText()

    if (parts.none { it is IconTextPart.Icon } && startsWith(ICON_PREFIX)) {
        val name = removePrefix(ICON_PREFIX)
        if (name.isNotEmpty()) {
            return listOf(IconTextPart.Icon(name, this))
        }
    }
    return parts
}

object IconicsIconCache {
    private val cache = LruCache<String, IconicsDrawable>(64)
    private val invalid = Collections.synchronizedSet(HashSet<String>())

    fun get(
        context: Context,
        cmdName: String,
    ): IconicsDrawable? = synchronized(this) {
        cache.get(cmdName)?.let { return it }
        if (cmdName in invalid) return null
        val drawable =
            runCatching {
                IconicsDrawable(context.applicationContext, cmdName).apply {
                    respectFontBounds = false
                }
            }.getOrNull()
        if (drawable == null) {
            invalid.add(cmdName)
        } else {
            cache.put(cmdName, drawable)
        }
        drawable
    }
}

class IconSpan(
    val cmdName: String,
    private val drawable: IconicsDrawable,
) : ReplacementSpan() {
    private fun iconSize(paint: Paint): Int = paint.textSize.roundToInt().coerceAtLeast(1)

    fun iconWidth(paint: Paint): Int = iconSize(paint)

    fun drawIcon(
        canvas: Canvas,
        left: Float,
        baselineY: Float,
        paint: Paint,
    ) {
        val size = iconSize(paint)
        val metrics = paint.fontMetrics
        val centerY = baselineY + (metrics.ascent + metrics.descent) / 2f
        drawable.colorFilter = PorterDuffColorFilter(paint.color, PorterDuff.Mode.SRC_IN)
        val leftPx = left.roundToInt()
        val topPx = (centerY - size / 2f).roundToInt()
        drawable.setBounds(leftPx, topPx, leftPx + size, topPx + size)
        drawable.draw(canvas)
    }

    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int {
        val size = iconSize(paint)
        if (fm != null) {
            val metrics = paint.fontMetrics
            val center = ((metrics.ascent + metrics.descent) / 2f).roundToInt()
            val top = center - size / 2
            if (top < fm.ascent) fm.ascent = top
            val bottom = top + size
            if (bottom > fm.descent) fm.descent = bottom
        }
        return size
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        drawIcon(canvas, x, y.toFloat(), paint)
    }
}

fun buildIconText(
    context: Context,
    source: String,
): CharSequence {
    if (!source.hasIconMarkup()) return source
    val parts = source.parseIconTextParts()
    if (parts.none { it is IconTextPart.Icon }) return source
    val builder = SpannableStringBuilder()
    parts.forEach { part ->
        when (part) {
            is IconTextPart.Text -> builder.append(part.text)

            is IconTextPart.Icon -> {
                val cmdName = "cmd_${part.name}"
                val drawable = IconicsIconCache.get(context, cmdName)
                if (drawable == null) {
                    builder.append(part.raw)
                } else {
                    val start = builder.length
                    builder.append(part.raw)
                    builder.setSpan(
                        IconSpan(cmdName, drawable),
                        start,
                        builder.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                    )
                }
            }
        }
    }
    return builder
}
