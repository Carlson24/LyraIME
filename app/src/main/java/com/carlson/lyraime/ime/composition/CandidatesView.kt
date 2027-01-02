/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.composition

import android.annotation.SuppressLint
import android.graphics.RectF
import android.os.Build
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver.OnGlobalLayoutListener
import android.view.ViewTreeObserver.OnPreDrawListener
import android.view.WindowInsets
import androidx.annotation.Keep
import androidx.annotation.Size
import androidx.core.graphics.component1
import androidx.core.graphics.component2
import androidx.core.graphics.component3
import androidx.core.graphics.component4
import com.carlson.lyraime.core.CompositionProto
import com.carlson.lyraime.core.MenuProto
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.candidates.popup.PagedCandidatesUi
import com.carlson.lyraime.ime.candidates.popup.PopupCandidatesLayout
import com.carlson.lyraime.ime.core.BaseInputView
import com.carlson.lyraime.ime.core.TouchEventReceiverWindow
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.above
import splitties.views.dsl.constraintlayout.below
import splitties.views.dsl.constraintlayout.bottomOfParent
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.endOfParent
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.matchConstraints
import splitties.views.dsl.constraintlayout.startOfParent
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.core.add
import splitties.views.dsl.core.withTheme
import splitties.views.dsl.core.wrapContent
import splitties.views.horizontalPadding
import splitties.views.setPaddingDp
import splitties.views.verticalPadding
import kotlin.math.roundToInt

@SuppressLint("ViewConstructor")
class CandidatesView(
    service: TrimeInputMethodService,
    rime: RimeSession,
    theme: Theme,
) : BaseInputView(service, rime, theme) {
    private val ctx = context.withTheme(android.R.style.Theme_DeviceDefault_Settings)

    private val preeditPrefs = AppPrefs.defaultInstance().preedit
    private val candidatesPrefs = AppPrefs.defaultInstance().candidates
    private val layout by candidatesPrefs.layout
    private val position by candidatesPrefs.position
    private val reverseVertical by candidatesPrefs.reverseVertical

    private val isVerticalReversed = reverseVertical && layout == PopupCandidatesLayout.VERTICAL

    private var menu = MenuProto()
    private var composition = CompositionProto()

    private val anchorPosition = RectF()
    private val parentSize = floatArrayOf(0f, 0f)

    private var shouldUpdatePosition = false

    /**
     * layout update may or may not cause [CandidatesView]'s size [onSizeChanged],
     * in either case, we should reposition it
     */
    private val layoutListener =
        OnGlobalLayoutListener {
            shouldUpdatePosition = true
        }

    /**
     * [CandidatesView]'s position is calculated based on it's size,
     * so we need to recalculate the position after layout,
     * and before any actual drawing to avoid flicker
     */
    private val preDrawListener =
        OnPreDrawListener {
            if (shouldUpdatePosition) {
                updatePosition()
            }
            true
        }

    private val preeditUi =
        PreeditUi(
            ctx,
            preeditPrefs.fontSize.getValue().toFloat(),
            setupPreeditView = { setPaddingDp(3, 1, 3, 1) },
            onMoveCursor = { pos -> rime.launchOnReady { it.moveCursorPos(pos) } },
        )

    @Keep
    private val preeditFontSizeListener =
        PreferenceDelegate.OnChangeListener<Int> { _, _ ->
            preeditUi.setFontSize(preeditPrefs.fontSize.getValue().toFloat())
            preeditUi.root.requestLayout()
        }

    private val candidatesUi =
        PagedCandidatesUi(
            ctx,
            theme,
            onCandidateClick = { index -> rime.launchOnReady { it.selectCandidate(index, global = false) } },
            onCandidateAction = { index, text, type, view ->
                rime.launchOnReady { it.highlightCandidate(index, global = false) }
                showCandidateActionMenu(index, text, view, global = false, type = type)
            },
            onPrevPage = { rime.launchOnReady { it.changeCandidatePage(true) } },
            onNextPage = { rime.launchOnReady { it.changeCandidatePage(false) } },
        )

    private val touchEventReceiverWindow = TouchEventReceiverWindow(this)

    private var bottomInsets = 0

    override fun handleRimeMessage(it: RimeMessage<*>) {
        when (it) {
            is RimeMessage.CompositionMessage -> {
                composition = it.data
                preeditUi.update(composition)
                preeditUi.root.visibility = if (preeditUi.visible) VISIBLE else GONE
            }

            is RimeMessage.CandidateMenuMessage -> {
                menu = it.data
                updateUi()
            }

            else -> {}
        }
    }

    private fun evaluateVisibility(): Boolean = !composition.preedit.isNullOrEmpty() ||
        menu.candidates.isNotEmpty()

    private fun updateUi() {
        preeditUi.update(composition)
        preeditUi.root.visibility = if (preeditUi.visible) VISIBLE else GONE
        // if CandidatesView can be shown, rime engine is ready most of the time,
        // so it should be safety to get option immediately
        val isHorizontalLayout = rime.run {
            getRuntimeOption("_linear") || getRuntimeOption("_horizontal")
        }
        candidatesUi.update(menu, isHorizontalLayout, layout, isVerticalReversed)
        if (evaluateVisibility()) {
            visibility = VISIBLE
        } else {
            // RecyclerView won't update its items when ancestor view is GONE
            visibility = INVISIBLE
            touchEventReceiverWindow.dismiss()
        }
    }

    private fun updatePosition() {
        if (visibility != VISIBLE) return
        val (parentWidth, parentHeight) = parentSize
        if (parentWidth <= 0 || parentHeight <= 0) {
            translationX = 0f
            translationY = 0f
            return
        }
        val (horizontal, top, _, bottom) = anchorPosition
        val w = width
        val h = height
        val selfWidth = w.toFloat()
        val selfHeight = h.toFloat()
        val spacingDp = dp(SPACING)

        val x: Float
        val y: Float
        val minX = spacingDp
        val minY = spacingDp
        val maxX = parentWidth - selfWidth - spacingDp
        val maxY = (if (bottom + selfHeight > parentHeight) top else parentHeight) - selfHeight - spacingDp
        when (position) {
            PopupPosition.TOP_RIGHT -> {
                x = maxX
                y = minY
            }

            PopupPosition.TOP_LEFT -> {
                x = minX
                y = minY
            }

            PopupPosition.BOTTOM_RIGHT -> {
                x = maxX
                y = maxY
            }

            PopupPosition.BOTTOM_LEFT -> {
                x = minX
                y = maxY
            }

            PopupPosition.FOLLOW -> {
                x =
                    if (layoutDirection == LAYOUT_DIRECTION_RTL) {
                        val rtlOffset = parentWidth - horizontal
                        if (rtlOffset + selfWidth > parentWidth) selfWidth - parentWidth else -rtlOffset
                    } else {
                        if (horizontal + selfWidth > parentWidth) parentWidth - selfWidth else horizontal
                    }
                val bottomLimit = parentHeight - bottomInsets - spacingDp
                y = if (bottom + selfHeight > bottomLimit) top - selfHeight - spacingDp else bottom + spacingDp
            }
        }
        translationX = x
        translationY = y
        // update touchEventReceiverWindow's position after CandidatesView's
        touchEventReceiverWindow.showAt(x.roundToInt(), y.roundToInt(), w, h)
        shouldUpdatePosition = false
    }

    fun updateCursorAnchor(
        anchorPosition: RectF,
        @Size(2) parent: FloatArray,
    ) {
        this.anchorPosition.set(anchorPosition)
        val (parentWidth, parentHeight) = parent
        parentSize[0] = parentWidth
        parentSize[1] = parentHeight
        updatePosition()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // cap the window's width so that long preedit/candidates
        // can never push the window beyond the screen edge
        val parentWidth = parentSize[0].takeIf { it > 0f }
            ?: resources.displayMetrics.widthPixels.toFloat()
        val maxWidth = (parentWidth - 2 * dp(SPACING)).roundToInt().coerceAtLeast(0)
        val cappedWidthMeasureSpec =
            MeasureSpec.makeMeasureSpec(
                minOf(MeasureSpec.getSize(widthMeasureSpec), maxWidth),
                MeasureSpec.AT_MOST,
            )
        super.onMeasure(cappedWidthMeasureSpec, heightMeasureSpec)
    }

    init {
        visibility = INVISIBLE

        minWidth = dp(candidatesPrefs.windowMinWidth.getValue())
        verticalPadding = dp(candidatesPrefs.windowPaddingVertical.getValue())
        horizontalPadding = dp(candidatesPrefs.windowPaddingHorizontal.getValue())
        alpha = candidatesPrefs.windowAlpha.getValue().coerceIn(0, 100) / 100f
        background =
            ColorManager.getDecorDrawable(
                colorKey = "text_back_color",
                borderColorKey = "candidate_border_color",
                borderPx = dp(candidatesPrefs.windowBorder.getValue()),
                cornerRadius = dp(candidatesPrefs.windowCornerRadius.getValue().toFloat()),
            )
        clipToOutline = true
        outlineProvider = ViewOutlineProvider.BACKGROUND
        elevation = dp(candidatesPrefs.windowShadow.getValue().toFloat())
        if (isVerticalReversed) {
            add(
                preeditUi.root,
                lParams(wrapContent, wrapContent) {
                    bottomOfParent()
                    startOfParent()
                    endOfParent()
                    // let long preedit wrap within the window instead of widening it
                    constrainedWidth = true
                    // keep left-aligned when preedit is narrower than the window
                    horizontalBias = 0f
                },
            )
            add(
                candidatesUi.root,
                lParams(matchConstraints, wrapContent) {
                    matchConstraintMinWidth = wrapContent
                    above(preeditUi.root)
                    centerHorizontally()
                    topOfParent()
                },
            )
        } else {
            add(
                preeditUi.root,
                lParams(wrapContent, wrapContent) {
                    topOfParent()
                    startOfParent()
                    endOfParent()
                    // let long preedit wrap within the window instead of widening it
                    constrainedWidth = true
                    // keep left-aligned when preedit is narrower than the window
                    horizontalBias = 0f
                },
            )
            add(
                candidatesUi.root,
                lParams(matchConstraints, wrapContent) {
                    matchConstraintMinWidth = wrapContent
                    below(preeditUi.root)
                    centerHorizontally()
                    bottomOfParent()
                },
            )
        }

        isFocusable = false
        layoutParams = ViewGroup.LayoutParams(wrapContent, wrapContent)
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            bottomInsets = getNavBarBottomInset(insets)
        }
        return insets
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        viewTreeObserver.addOnPreDrawListener(preDrawListener)
        preeditPrefs.fontSize.registerOnChangeListener(preeditFontSizeListener)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
        preeditPrefs.fontSize.unregisterOnChangeListener(preeditFontSizeListener)
        touchEventReceiverWindow.dismiss()
        super.onDetachedFromWindow()
    }

    companion object {
        /**
         * Minimum spacing in density-independent pixels (dp) between the candidate window
         * and the screen edges.
         */
        internal const val SPACING = 5f
    }
}
