/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.carlson.lyraime.core.CandidateProto
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.RuntimeThemeColorSource
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeColorSource
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.ime.core.AutoScaleTextView
import com.carlson.lyraime.ime.icon.buildIconText
import com.carlson.lyraime.ime.keyboard.GestureFrame
import com.carlson.lyraime.util.roundedRippleDrawable
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.bottomOfParent
import splitties.views.dsl.constraintlayout.bottomToTopOf
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.centerVertically
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.endOfParent
import splitties.views.dsl.constraintlayout.endToEndOf
import splitties.views.dsl.constraintlayout.endToStartOf
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.matchConstraints
import splitties.views.dsl.constraintlayout.startOfParent
import splitties.views.dsl.constraintlayout.startToEndOf
import splitties.views.dsl.constraintlayout.startToStartOf
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.constraintlayout.topToBottomOf
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.view
import splitties.views.dsl.core.wrapContent
import splitties.views.gravityCenter
import splitties.views.horizontalPadding

class CandidateItemUi(
    override val ctx: Context,
    private val theme: Theme,
    var contentGravity: Int = Gravity.CENTER,
    private val showLabel: Boolean = true,
    colorSource: ThemeColorSource = RuntimeThemeColorSource,
) : Ui {

    private val textSize = theme.generalStyle.fonts.candidate
    private val commentSize = theme.generalStyle.fonts.comment

    private val font = FontManager.getTypeface()

    private val textColor = colorSource.getColor("candidate_text_color")
    private val commentColor = colorSource.getColor("comment_text_color")
    private val labelColor = colorSource.getColor("label_color")

    private val hlCommentColor = colorSource.getColor("hilited_comment_text_color")
    private val hlTextColor = colorSource.getColor("hilited_candidate_text_color")
    private val hlLabelColor = colorSource.getColor("hilited_label_color")
    private val hlBackColor = colorSource.getColor("hilited_candidate_back_color")

    private val candidateStyle = CandidateStyleResolver.resolve(theme)
    private val commentPosition = candidateStyle.commentPosition
    private val commentVerticalBias = candidateStyle.commentVerticalBias
    private val candidateTextVerticalBias = candidateStyle.textVerticalBias

    /**
     * the maximum width the item content is allowed to occupy, set by the hosting adapter.
     * only used to cap the item growth in OVERLAY + label mode, where a comment much
     * longer than the text would otherwise push the item out of the candidate bar
     */
    var maxContentWidth: Int = Int.MAX_VALUE

    private val text =
        view(::AutoScaleTextView) {
            id = View.generateViewId()
            this.textSize = this@CandidateItemUi.textSize
            typeface = font
            isSingleLine = true
            gravity = gravityCenter
            scaleMode = AutoScaleTextView.Mode.Proportional
        }

    private val comment =
        view(::AutoScaleTextView) {
            id = View.generateViewId()
            this.textSize = commentSize
            typeface = font
            isSingleLine = true
            gravity = gravityCenter
            scaleMode = AutoScaleTextView.Mode.Proportional
        }

    private val label =
        view(::AutoScaleTextView) {
            id = View.generateViewId()
            this.textSize = this@CandidateItemUi.theme.generalStyle.fonts.candidateLabel
            typeface = font
            isSingleLine = true
            gravity = gravityCenter
            scaleMode = AutoScaleTextView.Mode.Proportional
            visibility = if (showLabel) View.VISIBLE else View.GONE
        }

    private val content = constraintLayout {
        // allow the comment to extend beyond the text bounds in OVERLAY mode
        clipChildren = false
        horizontalPadding = dp(candidateStyle.padding)
        when (commentPosition) {
            GeneralStyle.CommentPosition.RIGHT -> {
                add(
                    label,
                    lParams(wrapContent, wrapContent) {
                        centerVertically()
                        startOfParent()
                        endToStartOf(text)
                        horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_PACKED
                    },
                )
                add(
                    text,
                    lParams(wrapContent, wrapContent) {
                        centerVertically()
                        startToEndOf(label, ctx.dp(1))
                        endToStartOf(comment)
                        constrainedWidth = true
                        horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_PACKED
                    },
                )
                add(
                    comment,
                    lParams(wrapContent, wrapContent) {
                        startToEndOf(text, ctx.dp(1))
                        endOfParent()
                        centerVertically()
                        horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_PACKED
                    },
                )
            }

            GeneralStyle.CommentPosition.TOP -> {
                add(
                    comment,
                    lParams(wrapContent, matchConstraints) {
                        matchConstraintPercentHeight = 0.4f
                        topOfParent()
                        centerHorizontally()
                        bottomToTopOf(label)
                    },
                )
                add(
                    label,
                    lParams(wrapContent, wrapContent) {
                        bottomOfParent()
                        topToBottomOf(comment)
                        centerVertically()
                        startOfParent()
                        endToStartOf(text)
                        horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_PACKED
                    },
                )
                add(
                    text,
                    lParams(wrapContent, wrapContent) {
                        bottomOfParent()
                        topToBottomOf(comment)
                        centerVertically()
                        startToEndOf(label, ctx.dp(1))
                        endOfParent()
                        horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_PACKED
                    },
                )
            }

            GeneralStyle.CommentPosition.OVERLAY -> {
                add(
                    label,
                    lParams(wrapContent, wrapContent) {
                        if (showLabel) {
                            startOfParent()
                        }
                        topOfParent()
                        bottomOfParent()
                        verticalBias = candidateTextVerticalBias
                    },
                )
                add(
                    text,
                    lParams(wrapContent, wrapContent) {
                        if (showLabel) {
                            startToEndOf(label, ctx.dp(1))
                            // default bias 0.5 would center text in the available space,
                            // creating a gap between label and text
                            horizontalBias = 0f
                        } else {
                            centerHorizontally()
                        }
                        endOfParent()
                        constrainedWidth = true
                        topOfParent()
                        bottomOfParent()
                        verticalBias = candidateTextVerticalBias
                    },
                )
                add(
                    comment,
                    lParams(wrapContent, wrapContent) {
                        if (showLabel) {
                            startToStartOf(text)
                            endToEndOf(text)
                        } else {
                            centerHorizontally()
                            endOfParent()
                            constrainedWidth = true
                        }
                        topOfParent()
                        bottomOfParent()
                        verticalBias = commentVerticalBias
                    },
                )
            }
        }
    }

    override val root = view(::GestureFrame) {
        foreground = null
        // allow the comment to extend beyond the content bounds in OVERLAY mode
        clipChildren = false
        clipToPadding = false
        /*
         * candidate long press feedback is handled by `showCandidateActionMenu`
         */
        add(
            content,
            lParams(wrapContent, dp(candidateStyle.viewHeight)) {
                gravity = contentGravity
            },
        )
    }

    @SuppressLint("UseKtx")
    fun update(
        item: CandidateProto,
        highlighted: Boolean,
    ) {
        val tColor = if (highlighted) hlTextColor else textColor
        val cColor = if (highlighted) hlCommentColor else commentColor
        val lColor = if (highlighted) hlLabelColor else labelColor
        val cornerRadius = ctx.dp(candidateStyle.itemCornerRadius)
        val contentColor = if (highlighted) hlBackColor else Color.TRANSPARENT

        content.background = roundedRippleDrawable(hlBackColor, cornerRadius, contentColor)

        if (showLabel) {
            label.text = item.label
            label.setTextColor(lColor)
        }

        text.text = buildIconText(ctx, item.text)
        text.setTextColor(tColor)

        val commentText = item.comment
        comment.text = commentText
        comment.setTextColor(cColor)
        comment.isVisible = commentText.isNotEmpty()

        // reset state possibly left over from a recycled binding
        comment.translationX = 0f
        // ConstraintLayout only respects its own setMinWidth, View.minimumWidth has no effect
        content.setMinWidth(0)
        if (comment.layoutParams.width != ConstraintLayout.LayoutParams.WRAP_CONTENT) {
            comment.updateLayoutParams<ConstraintLayout.LayoutParams> {
                width = ConstraintLayout.LayoutParams.WRAP_CONTENT
            }
        }

        if (commentPosition == GeneralStyle.CommentPosition.OVERLAY &&
            showLabel &&
            commentText.isNotEmpty()
        ) {
            val paddingH = content.paddingStart
            // geometry model matching the OVERLAY constraints above:
            // label starts at paddingStart, text follows label with a 1dp margin
            // and stays left-aligned (bias = 0), comment centers relative to text
            val textLeft = paddingH + label.measureContentWidth() + ctx.dp(1)
            // text is end-constrained and auto-scaled: when it overflows the bar,
            // the comment must center on the laid-out width, not the unscaled content width
            val textWidth =
                minOf(
                    text.measureContentWidth(),
                    (maxContentWidth - paddingH - textLeft).coerceAtLeast(0),
                )
            val commentWidth = comment.measureContentWidth()
            val commentLeft = textLeft + (textWidth - commentWidth) / 2
            // the desired left edge of the comment, clamped so that
            // it does not cross the start padding of content
            val desiredLeft = maxOf(paddingH, commentLeft)
            // grow the item to the end side so that a comment much longer than
            // the text is fully contained instead of being clipped by ancestors
            val naturalWidth = textLeft + textWidth + paddingH
            val unboundedWidth = maxOf(naturalWidth, desiredLeft + commentWidth + paddingH)
            // cap the growth so the item never extends beyond the candidate bar
            val cappedWidth = minOf(unboundedWidth, maxContentWidth)
            val effectiveWidth = if (unboundedWidth > maxContentWidth) {
                // not enough room: shrink the comment proportionally via
                // AutoScaleTextView instead of growing the item out of the bar
                (cappedWidth - paddingH - desiredLeft).coerceAtLeast(0).also { w ->
                    if (comment.layoutParams.width != w) {
                        comment.updateLayoutParams<ConstraintLayout.LayoutParams> {
                            width = w
                        }
                    }
                }
            } else {
                commentWidth
            }
            // the solver centers the comment on the text with effectiveWidth,
            // translationX compensates the difference to the desired position
            val effectiveLeft = textLeft + (textWidth - effectiveWidth) / 2
            comment.translationX = (desiredLeft - effectiveLeft).toFloat()
            content.setMinWidth(cappedWidth)
        }
    }
}
