/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.themeeditor

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import com.carlson.lyraime.R
import com.carlson.lyraime.core.CandidateProto
import com.carlson.lyraime.core.CompositionProto
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeColorSource
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.data.theme.model.ToolBar
import com.carlson.lyraime.ime.bar.ui.ButtonsBarUi
import com.carlson.lyraime.ime.bar.ui.ToolButton
import com.carlson.lyraime.ime.candidates.CandidateItemUi
import com.carlson.lyraime.ime.composition.PreeditPosition
import com.carlson.lyraime.ime.composition.PreeditUi
import splitties.dimensions.dp
import splitties.views.horizontalPadding

enum class PreviewTopBarMode {
    TOOLBAR,
    CANDIDATES,
}

internal class PreviewToolbarView(
    context: Context,
    private val theme: Theme,
    private val colorSource: ThemeColorSource,
) : FrameLayout(context) {
    private val themedHeightDp =
        CandidateStyleResolver.resolve(theme).let { it.viewHeight + it.commentHeight }

    private fun toolButton(
        config: ToolBar.Button?,
        @DrawableRes icon: Int = 0,
    ): ToolButton = if (config != null) {
        ToolButton(context, config, colorSource)
    } else {
        ToolButton(context, icon, colorSource)
    }

    init {
        val style = CandidateStyleResolver.resolve(theme)
        background =
            colorSource.getDecorDrawable(
                "candidate_background",
                "candidate_border_color",
                context.dp(style.border),
                context.dp(style.borderRound),
            )
        val toolBar = ToolbarConfigResolver.resolveToolBar(theme)
        val buttonsUi = ButtonsBarUi(context, theme, null, colorSource)

        val leftButton = toolButton(
            toolBar.primaryButton,
            R.drawable.ic_baseline_more_horiz_24,
        )
        val leftSize = buttonsUi.getButtonSize(toolBar.primaryButton)

        val firstButton = buttonsUi.firstButton
        val rightButton =
            if (firstButton != null && toolBar.buttons.isNotEmpty()) {
                firstButton
            } else {
                toolButton(null, R.drawable.ic_baseline_arrow_drop_down_24)
            }
        val rightSize = buttonsUi.getButtonSize(toolBar.buttons.firstOrNull())

        val row =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(
                    leftButton,
                    LinearLayout.LayoutParams(leftSize.first, leftSize.second),
                )
                addView(
                    buttonsUi.root,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f),
                )
                addView(
                    rightButton,
                    LinearLayout.LayoutParams(rightSize.first, rightSize.second),
                )
            }
        addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, context.dp(themedHeightDp), Gravity.TOP),
        )
        // Preview chrome is visual only; never forward input actions.
        isClickable = false
        isFocusable = false
        row.isClickable = false
        row.isFocusable = false
    }
}

internal class PreviewCandidateView(
    context: Context,
    private val theme: Theme,
    private val colorSource: ThemeColorSource,
) : FrameLayout(context) {
    init {
        val style = CandidateStyleResolver.resolve(theme)
        val themedHeightDp = style.viewHeight + style.commentHeight
        background =
            colorSource.getDecorDrawable(
                "candidate_background",
                "candidate_border_color",
                context.dp(style.border),
                context.dp(style.borderRound),
            )
        val samples =
            listOf(
                CandidateProto(text = "你好", comment = "ni hao", label = "1."),
                CandidateProto(text = "你", comment = "ni", label = "2."),
                CandidateProto(text = "拟", comment = "ni", label = "3."),
                CandidateProto(text = "尼", comment = "", label = "4."),
            )
        val row =
            LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
        samples.forEachIndexed { index, candidate ->
            if (index > 0) {
                val separatorWidth = context.dp(style.spacing.toInt().coerceAtLeast(1))
                val separator =
                    View(context).apply {
                        setBackgroundColor(colorSource.getColor("candidate_separator_color"))
                    }
                row.addView(
                    separator,
                    LinearLayout.LayoutParams(separatorWidth, LinearLayout.LayoutParams.MATCH_PARENT),
                )
            }
            val itemUi =
                CandidateItemUi(
                    context,
                    theme,
                    Gravity.CENTER,
                    style.showLabel,
                    colorSource,
                )
            itemUi.root.isClickable = false
            itemUi.root.isFocusable = false
            itemUi.update(candidate, index == 0)
            row.addView(
                itemUi.root,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f),
            )
        }
        val expandButton =
            ToolButton(
                context,
                R.drawable.ic_baseline_expand_more_24,
                colorSource,
            )
        row.addView(
            expandButton,
            LinearLayout.LayoutParams(
                context.dp(40),
                LinearLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        addView(
            row,
            LayoutParams(LayoutParams.MATCH_PARENT, context.dp(themedHeightDp), Gravity.TOP),
        )
        isClickable = false
        isFocusable = false
        row.isClickable = false
        row.isFocusable = false
    }
}

internal fun createPreviewTopBarView(
    context: Context,
    theme: Theme,
    colorSource: ThemeColorSource,
    mode: PreviewTopBarMode,
): View = when (mode) {
    PreviewTopBarMode.TOOLBAR -> PreviewToolbarView(context, theme, colorSource)
    PreviewTopBarMode.CANDIDATES -> PreviewCandidateView(context, theme, colorSource)
}

internal fun createPreviewPreeditUi(
    context: Context,
    colorSource: ThemeColorSource,
): PreeditUi {
    val prefs = AppPrefs.defaultInstance().preedit
    val centered = prefs.preeditPosition.getValue() == PreeditPosition.CENTER
    val ui =
        PreeditUi(
            context,
            prefs.fontSize.getValue().toFloat(),
            setupPreeditView = {
                background = createPreviewPreeditBackground(context, this, colorSource, centered)
                clipToOutline = true
                outlineProvider = ViewOutlineProvider.BACKGROUND
                horizontalPadding = context.dp(prefs.horizontalPadding.getValue().coerceAtLeast(0))
            },
            colorSource = colorSource,
        )
    ui.root.alpha = (prefs.alpha.getValue().coerceIn(0, 100) / 100f)
    ui.setHorizontalAlignment(centered)
    val sample = "ni hao"
    ui.update(
        CompositionProto(
            length = sample.length,
            cursorPos = sample.length,
            selStart = 3,
            selEnd = sample.length,
            preedit = sample,
        ),
    )
    ui.root.visibility = View.VISIBLE
    return ui
}

private fun createPreviewPreeditBackground(
    context: Context,
    view: View,
    colorSource: ThemeColorSource,
    centered: Boolean,
): GradientDrawable {
    val prefs = AppPrefs.defaultInstance().preedit
    val radius = context.dp(prefs.topEndRadius.getValue().coerceAtLeast(0).toFloat()).toFloat()
    return GradientDrawable().apply {
        cornerRadii = when {
            centered -> floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)

            view.layoutDirection == View.LAYOUT_DIRECTION_RTL ->
                floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, 0f, 0f)

            else -> floatArrayOf(0f, 0f, radius, radius, 0f, 0f, 0f, 0f)
        }
        setColor(colorSource.getColor("text_back_color"))
        shape = GradientDrawable.RECTANGLE
    }
}
