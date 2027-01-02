/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.variants

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.carlson.lyraime.R
import com.carlson.lyraime.core.VariantSession
import com.carlson.lyraime.core.VariantTargetKind
import com.carlson.lyraime.data.theme.FontManager

/**
 * O 模式内的异体字面板。只负责展示一次替换请求和收集选择，
 * 不直接修改 Rime 或输入连接。
 */
class VariantPanelView(
    context: Context,
    private val colors: Colors,
) : LinearLayout(context) {
    data class Colors(
        val background: Int,
        val text: Int,
        val muted: Int,
        val accent: Int,
    )

    var onApply: ((VariantSession, Int) -> Unit)? = null
    var onCancel: (() -> Unit)? = null
    var onSelectTarget: ((Int) -> Unit)? = null

    private var session: VariantSession? = null
    private var selectedCodePoint: Int? = null
    private var busy = false
    private var lastLayoutWidth = 0
    private var baseTypeface: Typeface = FontManager.getTypeface()
    private var boldTypeface: Typeface = Typeface.create(baseTypeface, Typeface.BOLD)

    private val content = LinearLayout(context)

    init {
        orientation = VERTICAL
        content.orientation = VERTICAL
        setBackgroundColor(colors.background)
        isClickable = true
        isFocusable = true
        setPadding(dp(16), dp(12), dp(16), dp(24))
        addView(
            content,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    fun bind(newSession: VariantSession) {
        session = newSession
        selectedCodePoint = null
        busy = false
        render()
    }

    override fun onSizeChanged(
        w: Int,
        h: Int,
        oldw: Int,
        oldh: Int,
    ) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && w != lastLayoutWidth) {
            lastLayoutWidth = w
            if (session != null) {
                post {
                    if (session != null && lastLayoutWidth == w) render()
                }
            }
        }
    }

    fun setBusy(value: Boolean) {
        busy = value
        render()
    }

    fun clear() {
        session = null
        selectedCodePoint = null
        busy = false
        content.removeAllViews()
    }

    private fun render() {
        content.removeAllViews()
        val current = session ?: return
        baseTypeface = FontManager.getTypeface()
        boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        content.addView(
            topBar(current),
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
        content.addView(
            divider(),
            LayoutParams(LayoutParams.MATCH_PARENT, dp(1)).apply {
                topMargin = dp(10)
            },
        )
        content.addView(
            glyphs(current),
            LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            },
        )
        content.addView(
            divider(),
            LayoutParams(LayoutParams.MATCH_PARENT, dp(1)),
        )
        content.addView(
            footer(current),
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            },
        )
    }

    private fun topBar(current: VariantSession): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            header(current),
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT),
        )
        if (current.components.isNotEmpty()) {
            row.addView(
                targetRow(current),
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(12)
                },
            )
        }
        return row
    }

    private fun header(current: VariantSession): View {
        val labelRes =
            if (current.kind == VariantTargetKind.Result) {
                R.string.variant_panel_label_result
            } else {
                R.string.variant_panel_label_component
            }
        return TextView(context).apply {
            text = context.getString(labelRes, glyphOf(current.baseCodePoint))
            setTextColor(colors.text)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = boldTypeface
        }
    }

    private fun targetRow(current: VariantSession): View {
        val scroll =
            HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
            }
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        current.components.forEachIndexed { componentPosition, target ->
            val selected =
                current.kind == VariantTargetKind.Component &&
                    current.targetIndex == target.index
            val chip = TextView(context).apply {
                text = glyphOf(target.codePoint)
                typeface = baseTypeface
                gravity = Gravity.CENTER
                setTextColor(if (selected) colors.background else colors.text)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                minWidth = dp(44)
                minHeight = dp(44)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background =
                    rounded(
                        fill = if (selected) colors.text else Color.TRANSPARENT,
                        stroke = colors.text,
                        radius = dp(10),
                    )
                contentDescription =
                    context.getString(
                        R.string.variant_panel_cd_target_component,
                        componentPosition + 1,
                        glyphOf(target.codePoint),
                    ) + if (selected) context.getString(R.string.variant_panel_cd_current_target) else ""
                isEnabled = !busy
                setOnClickListener {
                    if (!selected && !busy) onSelectTarget?.invoke(target.index)
                }
            }
            row.addView(
                chip,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = dp(8)
                },
            )
        }
        scroll.addView(row)
        return scroll
    }

    private fun glyphs(current: VariantSession): View {
        val scroll =
            ScrollView(context).apply {
                isVerticalScrollBarEnabled = true
                isFillViewport = true
            }
        val container = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        val all = listOf(current.baseCodePoint) + current.variants
        if (current.variants.isEmpty()) {
            container.addView(
                TextView(context).apply {
                    text = context.getString(R.string.variant_panel_empty_title)
                    setTextColor(colors.text)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                    setPadding(dp(4), dp(8), dp(4), dp(4))
                    typeface = baseTypeface
                },
            )
            container.addView(
                TextView(context).apply {
                    text = context.getString(R.string.variant_panel_empty_hint)
                    setTextColor(colors.muted)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(dp(4), 0, dp(4), dp(8))
                    typeface = baseTypeface
                },
            )
        }
        val gridWidth = ((if (width > 0) width else resources.displayMetrics.widthPixels) - paddingLeft - paddingRight)
            .coerceAtLeast(dp(120))
        val columns = (gridWidth / dp(72)).coerceIn(2, 8)
        val cellWidth = (gridWidth / columns).coerceAtLeast(dp(48))
        val grid =
            GridLayout(context).apply {
                columnCount = columns
            }
        val glyphProbe = TextPaint().apply { typeface = baseTypeface }
        all.forEachIndexed { index, cp ->
            val isBase = index == 0
            val glyph = glyphOf(cp)
            val selected = !isBase && selectedCodePoint == cp
            val tile = LinearLayout(context).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))
                minimumHeight = dp(92)
                isEnabled = !busy
                background =
                    rounded(
                        fill = if (selected) withAlpha(colors.accent, 0.16f) else Color.TRANSPARENT,
                        stroke = if (selected) colors.text else withAlpha(colors.muted, 0.25f),
                        radius = dp(12),
                    )
                contentDescription =
                    if (isBase) {
                        context.getString(R.string.variant_panel_cd_current, glyph)
                    } else {
                        context.getString(
                            R.string.variant_panel_cd_related,
                            glyph,
                            index,
                            current.variants.size,
                        ) + if (selected) context.getString(R.string.variant_panel_cd_selected) else ""
                    }
                setOnClickListener {
                    if (busy) return@setOnClickListener
                    if (isBase) {
                        selectedCodePoint = null
                        render()
                    } else {
                        selectedCodePoint = cp
                        render()
                    }
                }
            }
            val hasGlyph = glyphProbe.hasGlyph(glyph)
            val missingGlyph = context.getString(R.string.variant_panel_missing_glyph)
            val glyphView = TextView(context).apply {
                text = if (hasGlyph) glyph else missingGlyph
                typeface = baseTypeface
                gravity = Gravity.CENTER
                includeFontPadding = false
                setTextColor(if (hasGlyph) colors.text else colors.muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (hasGlyph) 40f else 15f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
            val caption = TextView(context).apply {
                text =
                    when {
                        isBase -> context.getString(R.string.variant_panel_current)
                        !hasGlyph -> context.getString(R.string.variant_panel_cd_missing, cp)
                        selected -> context.getString(R.string.variant_panel_selected)
                        else -> context.getString(R.string.variant_panel_related)
                    }
                typeface = baseTypeface
                gravity = Gravity.CENTER
                setTextColor(if (selected) colors.text else colors.muted)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                maxLines = 1
            }
            tile.addView(glyphView)
            tile.addView(caption)
            grid.addView(
                tile,
                GridLayout.LayoutParams().apply {
                    width = cellWidth - dp(8)
                    height = LayoutParams.WRAP_CONTENT
                    setMargins(dp(4), dp(4), dp(4), dp(4))
                },
            )
        }
        container.addView(
            grid,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT),
        )
        scroll.addView(container)
        return scroll
    }

    private fun footer(current: VariantSession): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val cancel = actionButton(context.getString(R.string.variant_panel_cancel), filled = false).apply {
            isEnabled = !busy
            setOnClickListener { if (!busy) onCancel?.invoke() }
        }
        row.addView(
            cancel,
            LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(10) },
        )
        val primaryText = context.getString(applyLabel(current.kind))
        val primaryEnabled = !busy && selectedCodePoint != null
        val primary = actionButton(
            if (busy) context.getString(R.string.variant_panel_processing) else primaryText,
            filled = true,
        ).apply {
            isEnabled = primaryEnabled
            alpha = if (primaryEnabled) 1f else 0.35f
            setOnClickListener {
                val cp = selectedCodePoint
                if (!busy && cp != null) {
                    busy = true
                    onApply?.invoke(current, cp)
                    render()
                }
            }
        }
        row.addView(
            primary,
            LayoutParams(0, dp(48), 2f),
        )
        return row
    }

    private fun divider(): View = View(context).apply {
        setBackgroundColor(withAlpha(colors.muted, 0.25f))
    }

    private fun actionButton(text: String, filled: Boolean): TextView = TextView(context).apply {
        this.text = text
        typeface = boldTypeface
        gravity = Gravity.CENTER
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        setTextColor(if (filled) colors.background else colors.text)
        background =
            rounded(
                fill = if (filled) colors.text else Color.TRANSPARENT,
                stroke = if (filled) colors.text else withAlpha(colors.muted, 0.45f),
                radius = dp(12),
            )
    }

    private fun applyLabel(kind: VariantTargetKind): Int = when (kind) {
        VariantTargetKind.Result -> R.string.variant_panel_apply_result
        VariantTargetKind.Pending -> R.string.variant_panel_apply_component
        VariantTargetKind.Component -> R.string.variant_panel_apply_replace_component
    }

    private fun glyphOf(cp: Int): String = String(Character.toChars(cp))

    private fun rounded(
        fill: Int,
        stroke: Int,
        radius: Int,
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radius.toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun withAlpha(color: Int, alpha: Float): Int = Color.argb((Color.alpha(color) * alpha).toInt(), Color.red(color), Color.green(color), Color.blue(color))

    private fun dp(value: Int): Int = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
