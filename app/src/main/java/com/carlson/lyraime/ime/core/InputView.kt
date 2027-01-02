/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.core

import android.annotation.SuppressLint
import android.content.res.Configuration
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.Region
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewOutlineProvider
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.ImageView
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.R
import com.carlson.lyraime.core.CompositionProto
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.bar.InputBarDelegate
import com.carlson.lyraime.ime.broadcast.EnterKeyDisplayDelegate
import com.carlson.lyraime.ime.broadcast.InputBroadcaster
import com.carlson.lyraime.ime.candidates.popup.PopupCandidatesMode
import com.carlson.lyraime.ime.composition.PreeditDelegate
import com.carlson.lyraime.ime.composition.PreeditPosition
import com.carlson.lyraime.ime.composition.SyncInputBox
import com.carlson.lyraime.ime.composition.SyncInputTextFormatter
import com.carlson.lyraime.ime.composition.TargetTextSnapshot
import com.carlson.lyraime.ime.dependency.InputDependencyManager
import com.carlson.lyraime.ime.keyboard.CommonKeyboardActionListener
import com.carlson.lyraime.ime.keyboard.KeyboardHeightResolver
import com.carlson.lyraime.ime.keyboard.KeyboardPrefs.isLandscapeMode
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import com.carlson.lyraime.ime.popup.PopupDelegate
import com.carlson.lyraime.ime.symbol.LiquidWindow
import com.carlson.lyraime.ime.variants.VariantPanelView
import com.carlson.lyraime.ime.window.BoardWindowManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.kodein.di.instance
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.above
import splitties.views.dsl.constraintlayout.below
import splitties.views.dsl.constraintlayout.bottomOfParent
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.centerInParent
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.endOfParent
import splitties.views.dsl.constraintlayout.endToStartOf
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.startOfParent
import splitties.views.dsl.constraintlayout.startToEndOf
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.core.add
import splitties.views.dsl.core.imageView
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.view
import splitties.views.dsl.core.wrapContent
import splitties.views.imageDrawable
import kotlin.math.abs

/**
 * Successor of the old InputRoot
 */
@SuppressLint("ViewConstructor")
class InputView(
    service: TrimeInputMethodService,
    rime: RimeSession,
    theme: Theme,
) : BaseInputView(service, rime, theme) {
    private val keyboardBackground =
        imageView {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
    private val placeholderListener = OnClickListener { }

    private val leftPaddingSpace =
        view(::View) {
            isFocusable = false
            setOnClickListener(placeholderListener)
        }

    private val rightPaddingSpace =
        view(::View) {
            isFocusable = false
            setOnClickListener(placeholderListener)
        }

    private val bottomPaddingSpace =
        view(::View) {
            isFocusable = false
            setOnClickListener(placeholderListener)
        }

    private val updateWindowViewHeightJob: Job

    private val inputDepMgr = InputDependencyManager.initialize(this, themedContext, theme, service, rime)
    private val di = inputDepMgr.di
    private val broadcaster: InputBroadcaster by di.instance()
    private val popup: PopupDelegate by di.instance()
    private val enterKeyDisplay: EnterKeyDisplayDelegate by di.instance()
    private val preedit: PreeditDelegate by di.instance()
    private val windowManager: BoardWindowManager by di.instance()
    private val inputBar: InputBarDelegate by di.instance()
    private val keyboardWindow: KeyboardWindow by di.instance()
    private val liquidWindow: LiquidWindow by di.instance()
    private val commonKeyboardActionListener: CommonKeyboardActionListener by di.instance()

    private val syncInputBox by lazy {
        SyncInputBox(context).apply {
            visibility = View.GONE
            onMoveCursor = { offset -> service.setTargetSelection(offset, offset) }
            onSelectRange = { start, end -> service.setTargetSelection(start, end) }
            onAction = { action ->
                if (action.isNotEmpty()) {
                    commonKeyboardActionListener.listener.onAction(
                        KeyActionManager.getAction(action),
                    )
                }
            }
            onHideKeyboard = { service.requestHideSelf(0) }
        }
    }

    private val inlinePreeditMode by AppPrefs.defaultInstance().general.inlinePreeditMode
    private val appPrefs = AppPrefs.defaultInstance()
    private val floatingSyncInput by appPrefs.syncInput.floatingSyncInput
    private val preeditPosition by appPrefs.preedit.preeditPosition
    private val effectiveWindowMode get() = service.inputDeviceManager.effectiveWindowMode
    private val candidatesMode by AppPrefs.defaultInstance().candidates.mode

    @Keep
    private val floatingSyncInputListener =
        PreferenceDelegate.OnChangeListener<Boolean> { _, enabled ->
            if (!enabled) {
                hideSyncInputBox()
            } else if (isEffectiveFloating) {
                service.scheduleFloatingSyncInputUpdate(0L)
            }
        }

    @Keep
    private val preeditPositionListener =
        PreferenceDelegate.OnChangeListener<PreeditPosition> { _, _ ->
            applyPreeditAlignment()
            preedit.ui.root.requestLayout()
            preedit.ui.root.post { preedit.refreshTouchWindow() }
        }

    @Keep
    private val preeditStyleListener =
        PreferenceDelegate.OnChangeListener<Int> { _, _ ->
            preedit.applyStyle()
            preedit.ui.root.requestLayout()
            preedit.ui.root.post { preedit.refreshTouchWindow() }
        }

    @Keep
    private val syncInputStyleListener =
        PreferenceDelegate.OnChangeListener<Int> { _, _ ->
            syncInputBox.applyStyle()
            syncInputBox.requestLayout()
        }

    private val keyboardSidePadding = appPrefs.keyboard.keyboardSidePadding.getValue()
    private val keyboardSidePaddingLandscape = appPrefs.keyboard.keyboardSidePaddingLandscape.getValue()
    private val keyboardBottomPadding = appPrefs.keyboard.keyboardBottomPadding.getValue()

    private val keyboardSidePaddingPx: Int
        get() {
            val value =
                if (context.isLandscapeMode()) keyboardSidePaddingLandscape else keyboardSidePadding
            return dp(value)
        }

    private val keyboardBottomPaddingPx: Int
        get() = dp(keyboardBottomPadding)

    private var lastAppearanceState = Triple(false, false, false)

    private var lastNavBarBottomInsetPx = 0

    private fun broadcastKeyAppearanceUpdate() {
        val composing = rime.run { statusCached.isComposing }
        val hasMenu = rime.run { hasMenu }
        val paging = rime.run { paging }
        val current = Triple(composing, hasMenu, paging)
        if (current != lastAppearanceState) {
            lastAppearanceState = current
            broadcaster.onKeyAppearanceUpdate(current.first, current.second, current.third)
        }
    }

    var isFloating = false
        private set

    private val isLandscapeOrientation: Boolean
        get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private val isEffectiveFloating: Boolean
        get() = isFloating

    var isOneHanded = false
        private set

    private var oneHandOnRight = true

    private var oneHandResizeStartWidth = 0
    private var lastOneHandTouchX = 0f
    private var oneHandDragging = false
    private var lastOneHandGapRefreshAt = 0L
    private val oneHandGapRefreshIntervalMs = 80L
    private val oneHandTouchSlop by lazy { ViewConfiguration.get(context).scaledTouchSlop }

    private val internalPrefs = appPrefs.internal

    private var oneHandOnRightPortrait by internalPrefs.oneHandOnRightPortrait
    private var oneHandOnRightLandscape by internalPrefs.oneHandOnRightLandscape
    private var oneHandWidthPx by internalPrefs.oneHandWidthPx

    private var floatingWidthPx by internalPrefs.floatingKeyboardWidth
    private var floatingHeightPx by internalPrefs.floatingKeyboardHeight
    private var floatingXPortrait by internalPrefs.floatingKeyboardXPortrait
    private var floatingYPortrait by internalPrefs.floatingKeyboardYPortrait
    private var floatingXLandscape by internalPrefs.floatingKeyboardXLandscape
    private var floatingYLandscape by internalPrefs.floatingKeyboardYLandscape

    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private var floatingResizeStartWidth = 0
    private var floatingResizeStartHeight = 0
    private var floatingResizeStartTranslationX = 0f
    private var floatingVerticalResizing = false
    private var lastResizeTouchX = 0f
    private var lastResizeTouchY = 0f

    private val minFloatingWidthPx: Int
        get() = dp(180).coerceAtMost(resources.displayMetrics.widthPixels)

    private val maxFloatingWidthPx: Int
        get() = resources.displayMetrics.widthPixels.coerceAtLeast(minFloatingWidthPx)

    private val minFloatingHeightPx: Int
        get() = dp(100).coerceAtMost(resources.displayMetrics.heightPixels)

    private val maxFloatingHeightPx: Int
        get() = (resources.displayMetrics.heightPixels - dp(80)).coerceAtLeast(minFloatingHeightPx)

    private val floatingCornerRadiusPx: Int
        get() = dp(10)

    private val keyboardOutlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            val width = view.width
            val height = view.height
            if (width <= 0 || height <= 0) return
            val radius = if (isEffectiveFloating) floatingCornerRadiusPx.toFloat() else 0f
            outline.setRoundRect(0, 0, width, height, radius)
        }
    }

    private fun resolveFloatingWidth(): Int {
        val stored = floatingWidthPx.takeIf { it > 0 } ?: run {
            val default = (resources.displayMetrics.widthPixels * 0.8).toInt()
            floatingWidthPx = default.coerceIn(minFloatingWidthPx, maxFloatingWidthPx)
            floatingWidthPx
        }
        floatingWidthPx = stored.coerceIn(minFloatingWidthPx, maxFloatingWidthPx)
        return floatingWidthPx
    }

    private fun currentShadowExtentPx(): Int = keyboardWindow.currentKeyboardView?.bottomShadowExtent ?: 0

    private val defaultKeyboardHeightPx: Int
        get() = KeyboardHeightResolver.resolvePx(context) + currentShadowExtentPx()

    private fun resolveFloatingHeight(): Int {
        val stored = floatingHeightPx.takeIf { it > 0 } ?: run {
            floatingHeightPx = defaultKeyboardHeightPx.coerceIn(minFloatingHeightPx, maxFloatingHeightPx)
            floatingHeightPx
        }
        floatingHeightPx = stored.coerceIn(minFloatingHeightPx, maxFloatingHeightPx)
        return floatingHeightPx
    }

    private fun getStoredFloatingPosition(): Pair<Int, Int> = if (isLandscapeOrientation) {
        floatingXLandscape to floatingYLandscape
    } else {
        floatingXPortrait to floatingYPortrait
    }

    private fun saveFloatingPosition(x: Int, y: Int) {
        if (isLandscapeOrientation) {
            floatingXLandscape = x
            floatingYLandscape = y
        } else {
            floatingXPortrait = x
            floatingYPortrait = y
        }
    }

    val keyboardView: ConstraintLayout

    private fun handleColor(): Int {
        val base = ContextCompat.getColor(context, R.color.lavender)
        return (base and 0x00FFFFFF) or (0xA0 shl 24)
    }

    private fun createHandleDrawable(
        radius: Float? = null,
        color: Int = handleColor(),
        shape: Int = GradientDrawable.OVAL,
    ): GradientDrawable {
        val r = radius ?: dp(3).toFloat()
        return GradientDrawable().apply {
            this.shape = shape
            setSize(dp(6), dp(6))
            cornerRadius = r
            setColor(color)
        }
    }

    private val floatingLeftHandle =
        view(::View) {
            visibility = View.GONE
            setOnTouchListener { v, event ->
                if (!isFloating) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        floatingResizeStartWidth = resolveFloatingWidth()
                        floatingResizeStartTranslationX = keyboardView.translationX
                        lastResizeTouchX = event.rawX
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val delta = (event.rawX - lastResizeTouchX).toInt()
                        val newWidth =
                            (floatingResizeStartWidth - delta).coerceIn(minFloatingWidthPx, maxFloatingWidthPx)
                        floatingWidthPx = newWidth
                        keyboardView.translationX =
                            (floatingResizeStartTranslationX + floatingResizeStartWidth) - newWidth
                        updateFloatingOverlayTranslation()
                        applyFloatingWidth()
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        saveFloatingPosition(
                            keyboardView.translationX.toInt(),
                            keyboardView.translationY.toInt(),
                        )
                        true
                    }

                    else -> false
                }
            }
        }

    private val floatingRightHandle =
        view(::View) {
            visibility = View.GONE
            // TODO: Sidebar text disappears when resizing width in floating mode,
            //  because KeyboardWindow.refreshKeyboards() is triggered on every layout change.
            setOnTouchListener { v, event ->
                if (!isFloating) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        floatingResizeStartWidth = resolveFloatingWidth()
                        lastResizeTouchX = event.rawX
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val delta = (event.rawX - lastResizeTouchX).toInt()
                        floatingWidthPx =
                            (floatingResizeStartWidth + delta).coerceIn(minFloatingWidthPx, maxFloatingWidthPx)
                        applyFloatingWidth()
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        saveFloatingPosition(
                            keyboardView.translationX.toInt(),
                            keyboardView.translationY.toInt(),
                        )
                        true
                    }

                    else -> false
                }
            }
        }

    private val floatingBottomHandle =
        view(::View) {
            visibility = View.GONE
            setOnTouchListener { v, event ->
                if (!isEffectiveFloating) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        floatingResizeStartHeight = resolveFloatingHeight()
                        lastResizeTouchY = event.rawY
                        floatingVerticalResizing = true
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val delta = (event.rawY - lastResizeTouchY).toInt()
                        floatingHeightPx =
                            (floatingResizeStartHeight + delta).coerceIn(minFloatingHeightPx, maxFloatingHeightPx)
                        applyFloatingHeightPreview()
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        if (floatingVerticalResizing) {
                            floatingVerticalResizing = false
                            applyFloatingHeight()
                        }
                        saveFloatingPosition(
                            keyboardView.translationX.toInt(),
                            keyboardView.translationY.toInt(),
                        )
                        true
                    }

                    else -> false
                }
            }
        }

    private val adjustableHandle =
        view(::View) {
            visibility = View.GONE
            setOnTouchListener { v, event ->
                v.parent?.requestDisallowInterceptTouchEvent(true)
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastTouchX = event.rawX
                        lastTouchY = event.rawY
                        v.isPressed = true
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - lastTouchX
                        val dy = event.rawY - lastTouchY
                        keyboardView.translationX += dx
                        keyboardView.translationY += dy
                        clampFloatingPosition()
                        updateFloatingOverlayTranslation()
                        updateHandlePosition()
                        lastTouchX = event.rawX
                        lastTouchY = event.rawY
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        saveFloatingPosition(
                            keyboardView.translationX.toInt(),
                            keyboardView.translationY.toInt(),
                        )
                        true
                    }

                    else -> false
                }
            }
        }

    private val oneHandHandle =
        view(::View) {
            visibility = View.GONE
            setOnClickListener {
                if (!isDockedOneHandMode) return@setOnClickListener
                switchOneHandSide()
            }
            setOnTouchListener { v, event ->
                if (!isDockedOneHandMode) return@setOnTouchListener false
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        oneHandResizeStartWidth = resolveOneHandWidth()
                        lastOneHandTouchX = event.rawX
                        oneHandDragging = false
                        lastOneHandGapRefreshAt = 0L
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val delta = event.rawX - lastOneHandTouchX
                        if (!oneHandDragging && abs(delta) > oneHandTouchSlop) {
                            oneHandDragging = true
                        }
                        if (oneHandDragging) {
                            val target = if (oneHandOnRight) {
                                oneHandResizeStartWidth - delta.toInt()
                            } else {
                                oneHandResizeStartWidth + delta.toInt()
                            }
                            oneHandWidthPx = target.coerceIn(minOneHandWidthPx, maxOneHandWidthPx)
                            applyOneHandWidth()
                            updateOneHandGapScale()
                        }
                        true
                    }

                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                        v.isPressed = false
                        if (!oneHandDragging && event.actionMasked == MotionEvent.ACTION_UP) {
                            v.performClick()
                        } else if (oneHandDragging) {
                            updateOneHandGapScale(force = true)
                        }
                        oneHandDragging = false
                        true
                    }

                    else -> false
                }
            }
        }

    private val isDockedOneHandMode: Boolean
        get() = isOneHanded && !isFloating

    private val minOneHandWidthPx: Int
        get() = dp(180).coerceAtMost(resources.displayMetrics.widthPixels)

    private val maxOneHandWidthPx: Int
        get() = resources.displayMetrics.widthPixels.coerceAtLeast(minOneHandWidthPx)

    private fun resolveOneHandWidth(): Int {
        val stored = oneHandWidthPx.takeIf { it > 0 } ?: run {
            val default = (resources.displayMetrics.widthPixels * 0.8f).toInt()
            oneHandWidthPx = default.coerceIn(minOneHandWidthPx, maxOneHandWidthPx)
            oneHandWidthPx
        }
        oneHandWidthPx = stored.coerceIn(minOneHandWidthPx, maxOneHandWidthPx)
        return oneHandWidthPx
    }

    private fun getStoredOneHandSide(): Boolean = if (isLandscapeOrientation) {
        oneHandOnRightLandscape
    } else {
        oneHandOnRightPortrait
    }

    private fun saveOneHandSide(onRight: Boolean) {
        if (isLandscapeOrientation) {
            oneHandOnRightLandscape = onRight
        } else {
            oneHandOnRightPortrait = onRight
        }
    }

    private fun switchOneHandSide() {
        oneHandOnRight = !oneHandOnRight
        saveOneHandSide(oneHandOnRight)
        if (!isDockedOneHandMode) return
        updateKeyboardSize()
        syncOneHandHandleUi(bringToFront = true)
        requestLayout()
    }

    private fun applyOneHandWidth() {
        if (!isDockedOneHandMode) return
        updateKeyboardSize()
        updateOneHandHandlePosition()
        requestLayout()
    }

    private fun updateOneHandGapScale(force: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastOneHandGapRefreshAt < oneHandGapRefreshIntervalMs) {
            return
        }
        lastOneHandGapRefreshAt = now
        if (!isDockedOneHandMode) {
            keyboardWindow.setHorizontalGapScale(1f)
            return
        }
        val containerWidth = keyboardView.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val scale = resolveOneHandWidth().toFloat() / containerWidth.toFloat()
        keyboardWindow.setHorizontalGapScale(scale)
    }

    private fun updateOneHandHandleAppearance() {
        val color = handleColor()
        val background = createHandleDrawable(dp(10).toFloat(), color, GradientDrawable.RECTANGLE)
        val iconRes = if (oneHandOnRight) {
            R.drawable.ic_baseline_keyboard_arrow_left_24
        } else {
            R.drawable.ic_baseline_keyboard_arrow_right_24
        }
        val icon = ContextCompat.getDrawable(context, iconRes)?.mutate()
        if (icon == null) {
            oneHandHandle.background = background
            return
        }
        icon.setTint(color)
        val inset = dp(4)
        val drawable = LayerDrawable(arrayOf(background, icon)).apply {
            setLayerInset(1, inset, inset, inset, inset)
        }
        oneHandHandle.background = drawable
    }

    private fun updateOneHandHandlePosition() {
        val safeGap = dp(6)
        oneHandHandle.updateLayoutParams<LayoutParams> {
            topToTop = windowManager.view.id
            bottomToBottom = windowManager.view.id
            if (oneHandOnRight) {
                startToStart = ConstraintLayout.LayoutParams.UNSET
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                startToEnd = ConstraintLayout.LayoutParams.UNSET
                endToStartOf(windowManager.view)
                marginStart = 0
                marginEnd = safeGap
            } else {
                startToStart = ConstraintLayout.LayoutParams.UNSET
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                endToStart = ConstraintLayout.LayoutParams.UNSET
                startToEndOf(windowManager.view)
                marginStart = safeGap
                marginEnd = 0
            }
        }
    }

    private fun updateOneHandHandleVisibility() {
        oneHandHandle.visibility = if (isOneHanded && !isFloating) View.VISIBLE else View.GONE
    }

    private fun syncOneHandHandleUi(bringToFront: Boolean = false) {
        updateOneHandHandleAppearance()
        updateOneHandHandlePosition()
        updateOneHandHandleVisibility()
        if (bringToFront) {
            oneHandHandle.bringToFront()
        }
    }

    init {
        // MUST call before any operation
        inputDepMgr.start()

        isOneHanded = rime.run { getRuntimeOption("_one_hand_mode") }
        oneHandOnRight = getStoredOneHandSide()

        isFloating = rime.run { getRuntimeOption("_floating_keyboard") }

        windowManager.cacheResidentWindow(keyboardWindow, createView = true)
        windowManager.cacheResidentWindow(liquidWindow)
        // show KeyboardWindow by default
        windowManager.attachWindow(KeyboardWindow)

        keyboardBackground.imageDrawable = ColorManager.getDrawable("keyboard_background")

        keyboardView =
            constraintLayout {
                id = View.generateViewId()
                isMotionEventSplittingEnabled = true
                add(
                    keyboardBackground,
                    lParams(matchParent, matchParent) {
                        startOfParent()
                        endOfParent()
                        topOfParent()
                        bottomOfParent()
                    },
                )
                add(
                    inputBar.view,
                    lParams(matchParent, dp(inputBar.themedHeight)) {
                        topOfParent()
                        centerHorizontally()
                    },
                )
                add(
                    leftPaddingSpace,
                    lParams {
                        below(inputBar.view)
                        startOfParent()
                        bottomOfParent()
                    },
                )
                add(
                    rightPaddingSpace,
                    lParams {
                        below(inputBar.view)
                        endOfParent()
                        bottomOfParent()
                    },
                )
                add(
                    windowManager.view,
                    lParams {
                        below(inputBar.view)
                        above(bottomPaddingSpace)
                    },
                )
                add(
                    bottomPaddingSpace,
                    lParams {
                        startToEndOf(leftPaddingSpace)
                        endToStartOf(rightPaddingSpace)
                        bottomOfParent()
                    },
                )
                add(
                    oneHandHandle,
                    lParams(dp(16), dp(44)) {
                        topToTop = windowManager.view.id
                        bottomToBottom = windowManager.view.id
                        startToEndOf(windowManager.view)
                    },
                )
            }

        updateKeyboardSize()

        preedit.ui.root.id = View.generateViewId()
        syncInputBox.id = View.generateViewId()
        add(
            syncInputBox,
            lParams(wrapContent, wrapContent) {
                startOfParent()
                above(keyboardView)
            },
        )

        add(
            preedit.ui.root,
            lParams(wrapContent, wrapContent) {
                startOfParent()
                above(syncInputBox)
            },
        )

        add(
            keyboardView,
            lParams(matchParent, wrapContent) {
                centerHorizontally()
                bottomOfParent()
            },
        )

        keyboardView.clipToOutline = true
        keyboardView.outlineProvider = keyboardOutlineProvider

        add(
            floatingLeftHandle,
            lParams(dp(10), dp(10)) {
                startOfParent()
                topOfParent()
            },
        )
        add(
            floatingRightHandle,
            lParams(dp(10), dp(10)) {
                startOfParent()
                topOfParent()
            },
        )
        add(
            floatingBottomHandle,
            lParams(dp(10), dp(10)) {
                startOfParent()
                topOfParent()
            },
        )
        add(
            adjustableHandle,
            lParams(dp(24), dp(24)) {
                startOfParent()
                topOfParent()
            },
        )
        updateFloatingHandlesVisibility()

        add(
            popup.root,
            lParams(matchParent, matchParent) {
                centerInParent()
            },
        )

        inputBar.view.setOnTouchListener { v, event ->
            if (!isFloating) return@setOnTouchListener false
            v.parent?.requestDisallowInterceptTouchEvent(true)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastTouchX
                    val dy = event.rawY - lastTouchY
                    keyboardView.translationX += dx
                    keyboardView.translationY += dy
                    clampFloatingPosition()
                    updateFloatingOverlayTranslation()
                    updateHandlePosition()
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    saveFloatingPosition(
                        keyboardView.translationX.toInt(),
                        keyboardView.translationY.toInt(),
                    )
                    true
                }

                else -> false
            }
        }

        appPrefs.syncInput.floatingSyncInput.registerOnChangeListener(floatingSyncInputListener)
        appPrefs.preedit.preeditPosition.registerOnChangeListener(preeditPositionListener)
        appPrefs.preedit.horizontalPadding.registerOnChangeListener(preeditStyleListener)
        appPrefs.preedit.topEndRadius.registerOnChangeListener(preeditStyleListener)
        appPrefs.preedit.alpha.registerOnChangeListener(preeditStyleListener)
        appPrefs.preedit.fontSize.registerOnChangeListener(preeditStyleListener)
        appPrefs.syncInput.fontSize.registerOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.alpha.registerOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.cornerRadius.registerOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.horizontalPadding.registerOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.verticalPadding.registerOnChangeListener(syncInputStyleListener)
        applyFloatingLayout()

        updateWindowViewHeightJob =
            service.lifecycleScope.launch {
                // The flow is emitted on every keyboard (view) attach, so the size and scale are
                // also re-applied when the view instance changes while the height stays the same.
                keyboardWindow.currentKeyboardHeight.collect {
                    applyKeyboardWindowMetrics()
                }
            }
    }

    private fun updateKeyboardSize() {
        if (isEffectiveFloating) {
            val marginPx = dp(2)
            val bottomPx = dp(2)
            bottomPaddingSpace.visibility = View.VISIBLE
            bottomPaddingSpace.updateLayoutParams {
                height = bottomPx
            }
            leftPaddingSpace.visibility = View.VISIBLE
            leftPaddingSpace.updateLayoutParams {
                width = marginPx
            }
            rightPaddingSpace.visibility = View.VISIBLE
            rightPaddingSpace.updateLayoutParams {
                width = marginPx
            }
            windowManager.view.updateLayoutParams<LayoutParams> {
                startToStart = ConstraintLayout.LayoutParams.UNSET
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                startToEndOf(leftPaddingSpace)
                endToStartOf(rightPaddingSpace)
            }
            inputBar.view.setPadding(marginPx, 0, marginPx, 0)
            return
        }

        bottomPaddingSpace.visibility = View.VISIBLE
        bottomPaddingSpace.updateLayoutParams {
            height = keyboardBottomPaddingPx
        }

        if (isDockedOneHandMode) {
            val containerWidth = keyboardView.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            val oneHandWidth = resolveOneHandWidth().coerceAtMost(containerWidth)
            val remaining = (containerWidth - oneHandWidth).coerceAtLeast(0)

            leftPaddingSpace.visibility = View.VISIBLE
            rightPaddingSpace.visibility = View.VISIBLE
            if (oneHandOnRight) {
                leftPaddingSpace.updateLayoutParams {
                    width = remaining
                }
                rightPaddingSpace.updateLayoutParams {
                    width = 0
                }
            } else {
                leftPaddingSpace.updateLayoutParams {
                    width = 0
                }
                rightPaddingSpace.updateLayoutParams {
                    width = remaining
                }
            }

            windowManager.view.updateLayoutParams<LayoutParams> {
                startToStart = ConstraintLayout.LayoutParams.UNSET
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                startToEndOf(leftPaddingSpace)
                endToStartOf(rightPaddingSpace)
            }
            inputBar.view.setPadding(
                if (oneHandOnRight) remaining else 0,
                0,
                if (oneHandOnRight) 0 else remaining,
                0,
            )
            syncOneHandHandleUi()
            updateHandlePosition()
            updateOneHandGapScale()
            return
        }

        val sidePadding = keyboardSidePaddingPx
        if (sidePadding == 0) {
            leftPaddingSpace.visibility = View.GONE
            rightPaddingSpace.visibility = View.GONE
            windowManager.view.updateLayoutParams<LayoutParams> {
                startToEnd = ConstraintLayout.LayoutParams.UNSET
                endToStart = ConstraintLayout.LayoutParams.UNSET
                startOfParent()
                endOfParent()
            }
        } else {
            leftPaddingSpace.visibility = View.VISIBLE
            rightPaddingSpace.visibility = View.VISIBLE
            leftPaddingSpace.updateLayoutParams {
                width = sidePadding
            }
            rightPaddingSpace.updateLayoutParams {
                width = sidePadding
            }
            windowManager.view.updateLayoutParams<LayoutParams> {
                startToStart = ConstraintLayout.LayoutParams.UNSET
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                startToEndOf(leftPaddingSpace)
                endToStartOf(rightPaddingSpace)
            }
        }
        inputBar.view.setPadding(sidePadding, 0, sidePadding, 0)
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        lastNavBarBottomInsetPx = getNavBarBottomInset(insets)
        applyBottomPaddingMargin()
        return insets
    }

    private fun applyBottomPaddingMargin() {
        bottomPaddingSpace.updateLayoutParams<LayoutParams> {
            bottomMargin = if (isEffectiveFloating) 0 else lastNavBarBottomInsetPx
        }
    }

    fun startInput(
        info: EditorInfo,
        restarting: Boolean = false,
    ) {
        updateEnterKeyLabel(info)
        broadcaster.onStartInput(info)
        if (!restarting) {
            windowManager.attachWindow(KeyboardWindow)
        }
    }

    fun updateEnterKeyLabel(info: EditorInfo) {
        enterKeyDisplay.updateLabelOnEditorInfo(info)
        syncInputBox.updateEnterLabel(enterKeyDisplay.syncInputButtonLabel(info))
    }

    fun updateInputBarVisibility() {
        inputBar.updateVisibility()
    }

    fun updateSyncInputBox(snapshot: TargetTextSnapshot?) {
        if (!isEffectiveFloating || !floatingSyncInput || snapshot == null || snapshot.text.isEmpty()) {
            hideSyncInputBox()
            return
        }
        val display = SyncInputTextFormatter.format(snapshot)
        if (display.text.isEmpty()) {
            hideSyncInputBox()
            return
        }
        syncInputBox.update(display)
        if (syncInputBox.visibility != View.VISIBLE) {
            syncInputBox.updateButtonStyle()
        }
        syncInputBox.visibility = View.VISIBLE
        syncInputBox.translationX = keyboardView.translationX
        syncInputBox.translationY = keyboardView.translationY
        requestApplyInsets()
        syncInputBox.post { this@InputView.requestApplyInsets() }
    }

    fun hideSyncInputBox() {
        if (syncInputBox.visibility == View.VISIBLE) {
            syncInputBox.visibility = View.GONE
            syncInputBox.clear()
            requestApplyInsets()
        }
    }

    fun reloadColors() {
        keyboardBackground.imageDrawable = ColorManager.getDrawable("keyboard_background")
        keyboardWindow.invalidateAllCachedKeyColors()
    }

    private var variantPanel: VariantPanelView? = null
    private var activeVariantRequest: Long? = null
    private var variantPanelBusy = false

    override fun onVariantActionRequested() {
        openVariantPanel(-1)
    }

    private fun openVariantPanel(componentIndex: Int) {
        if (variantPanelBusy) return
        variantPanelBusy = true
        service.lifecycleScope.launch {
            val previous = activeVariantRequest
            activeVariantRequest = null
            val info =
                try {
                    rime.runOnReady {
                        if (previous != null) cancelVariantSession(previous)
                        beginVariantSession(componentIndex)
                    }
                } finally {
                    variantPanelBusy = false
                }
            if (info == null) {
                dismissVariantPanel()
                return@launch
            }
            showVariantPanel(info)
        }
    }

    private fun switchVariantTarget(componentIndex: Int) {
        val previous = activeVariantRequest ?: return
        if (variantPanelBusy) return
        variantPanelBusy = true
        variantPanel?.setBusy(true)
        service.lifecycleScope.launch {
            val info =
                try {
                    rime.runOnReady {
                        cancelVariantSession(previous)
                        beginVariantSession(componentIndex)
                    }
                } finally {
                    variantPanelBusy = false
                }
            if (info == null) {
                activeVariantRequest = null
                hideVariantPanel()
                return@launch
            }
            showVariantPanel(info)
        }
    }

    private fun showVariantPanel(info: com.carlson.lyraime.core.VariantSession) {
        activeVariantRequest = info.requestId
        val panel = variantPanel ?: createVariantPanel().also {
            variantPanel = it
            keyboardView.addView(
                it,
                ConstraintLayout.LayoutParams(0, 0).apply {
                    topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                    bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
                    startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                    endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                },
            )
        }
        panel.clear()
        panel.bind(info)
        panel.visibility = View.VISIBLE
        panel.bringToFront()
    }

    private fun createVariantPanel(): VariantPanelView {
        val panel =
            VariantPanelView(
                context,
                VariantPanelView.Colors(
                    background = ColorManager.getColor("keyboard_back_color"),
                    text = ColorManager.getColor("candidate_text_color"),
                    muted = ColorManager.getColor("comment_text_color"),
                    accent = ColorManager.getColor("hilited_candidate_text_color"),
                ),
            )
        panel.onCancel = { closeVariantPanel(cancel = true) }
        panel.onApply = { session, cp ->
            val id = activeVariantRequest
            if (id != null && id == session.requestId && !variantPanelBusy) {
                variantPanelBusy = true
                panel.setBusy(true)
                service.lifecycleScope.launch {
                    val ok =
                        try {
                            rime.runOnReady { applyVariantSession(id, cp) }
                        } finally {
                            variantPanelBusy = false
                        }
                    if (ok) {
                        activeVariantRequest = null
                        hideVariantPanel()
                    } else {
                        panel.setBusy(false)
                    }
                }
            }
        }
        panel.onSelectTarget = { index -> switchVariantTarget(index) }
        return panel
    }

    private fun hideVariantPanel() {
        variantPanel?.clear()
        variantPanel?.visibility = View.GONE
    }

    private fun closeVariantPanel(cancel: Boolean) {
        val id = activeVariantRequest
        activeVariantRequest = null
        hideVariantPanel()
        if (cancel && id != null) {
            service.lifecycleScope.launch {
                rime.runOnReady { cancelVariantSession(id) }
            }
        }
    }

    fun dismissVariantPanel() {
        if (activeVariantRequest != null || variantPanel?.visibility == View.VISIBLE) {
            closeVariantPanel(cancel = true)
        }
    }

    fun handleVariantPanelKey(event: KeyEvent): Boolean {
        val open = activeVariantRequest != null || variantPanel?.visibility == View.VISIBLE
        if (!open) return false
        if (event.action == KeyEvent.ACTION_UP && event.keyCode == KeyEvent.KEYCODE_BACK) {
            closeVariantPanel(cancel = true)
        }
        return true
    }

    override fun handleRimeMessage(it: RimeMessage<*>) {
        when (it) {
            is RimeMessage.SchemaMessage -> {
                broadcaster.onRimeSchemaUpdated(it.data)

                windowManager.attachWindow(KeyboardWindow)
            }

            is RimeMessage.OptionMessage -> {
                broadcaster.onRimeOptionUpdated(it.data)

                if (it.data.option == "_liquid_keyboard") {
                    ContextCompat.getMainExecutor(service).execute {
                        windowManager.attachWindow(LiquidWindow)
                        liquidWindow.setDataByIndex(0)
                    }
                }

                if (it.data.option == "_one_hand_mode") {
                    toggleOneHandMode()
                }

                if (it.data.option == "_floating_keyboard") {
                    val floating = rime.run { getRuntimeOption("_floating_keyboard") }
                    if (floating != isFloating) {
                        isFloating = floating
                        if (floating && isOneHanded) {
                            isOneHanded = false
                        }
                        popup.dismissAll()
                        applyFloatingLayout()
                    }
                    keyboardWindow.currentKeyboardView?.invalidateAllKeys()
                }

                if (syncInputBox.visibility == View.VISIBLE) {
                    syncInputBox.updateButtonStyle()
                }
            }

            is RimeMessage.CompositionMessage -> {
                val data = if (effectiveWindowMode == PopupCandidatesMode.ALWAYS_SHOW) {
                    CompositionProto()
                } else {
                    it.data
                }
                broadcaster.onCompositionUpdate(data)
            }

            is RimeMessage.CandidateMenuMessage -> {
                broadcaster.onCandidateMenuUpdate(it.data)
            }

            is RimeMessage.CandidateListMessage -> {
                val data = if (effectiveWindowMode == PopupCandidatesMode.ALWAYS_SHOW) {
                    RimeMessage.CandidateListMessage.Data()
                } else {
                    it.data
                }
                broadcaster.onCandidateListUpdate(data)
            }

            else -> {}
        }
        broadcastKeyAppearanceUpdate()
    }

    fun updateSelection(
        start: Int,
        end: Int,
    ) {
        broadcaster.onSelectionUpdate(start, end)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun handleInlineSuggestions(response: InlineSuggestionsResponse): Boolean = inputBar.handleInlineSuggestions(response)

    fun stopVoiceRecognition() {
        inputBar.stopAsrkbVoiceFromToolbar()
    }

    fun toggleOneHandMode() {
        popup.dismissAll()
        if (isFloating) {
            saveFloatingPosition(
                keyboardView.translationX.toInt(),
                keyboardView.translationY.toInt(),
            )
            isFloating = false
            applyDockedLayout()
        }
        isOneHanded = !isOneHanded
        if (isOneHanded) {
            resolveOneHandWidth()
        }
        updateFloatingHandlesVisibility()
        updateOneHandHandleVisibility()
        updateKeyboardSize()
        updateOneHandGapScale(force = true)
        requestLayout()
    }

    fun refreshForConfigurationChange() {
        keyboardWindow.onConfigurationChanged()
        if (isEffectiveFloating) {
            applyFloatingLayout()
        } else {
            applyDockedLayout()
            updateKeyboardSize()
        }
        requestLayout()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Layout params are only available once the view is attached, so the input view size and
        // the keyboard metrics applied during construction are (re)established here.
        applyInputViewHeight()
        applyKeyboardWindowMetrics()
    }

    override fun onDetachedFromWindow() {
        ViewCompat.setOnApplyWindowInsetsListener(this, null)
        appPrefs.syncInput.floatingSyncInput.unregisterOnChangeListener(floatingSyncInputListener)
        appPrefs.preedit.preeditPosition.unregisterOnChangeListener(preeditPositionListener)
        appPrefs.preedit.horizontalPadding.unregisterOnChangeListener(preeditStyleListener)
        appPrefs.preedit.topEndRadius.unregisterOnChangeListener(preeditStyleListener)
        appPrefs.preedit.alpha.unregisterOnChangeListener(preeditStyleListener)
        appPrefs.preedit.fontSize.unregisterOnChangeListener(preeditStyleListener)
        appPrefs.syncInput.fontSize.unregisterOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.alpha.unregisterOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.cornerRadius.unregisterOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.horizontalPadding.unregisterOnChangeListener(syncInputStyleListener)
        appPrefs.syncInput.verticalPadding.unregisterOnChangeListener(syncInputStyleListener)
        // cancel the notification job and clear all broadcast receivers,
        // implies that InputView should not be attached again after detached.
        updateWindowViewHeightJob.cancel()
        popup.root.removeAllViews()
        inputBar.stopAsrkbVoiceFromToolbar()
        inputDepMgr.stop()
        super.onDetachedFromWindow()
    }

    private fun updateFloatingOverlayTranslation() {
        preedit.ui.root.translationX = keyboardView.translationX
        preedit.ui.root.translationY = keyboardView.translationY
        syncInputBox.translationX = keyboardView.translationX
        syncInputBox.translationY = keyboardView.translationY
    }

    private fun applyFloatingLayout() {
        val params = keyboardView.layoutParams as ConstraintLayout.LayoutParams
        if (isEffectiveFloating) {
            params.width = resolveFloatingWidth()
            params.bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            params.topToTop = ConstraintLayout.LayoutParams.PARENT_ID
            params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            params.endToEnd = ConstraintLayout.LayoutParams.UNSET
            keyboardView.layoutParams = params

            applyInputViewHeight()

            applyFloatingHeight()

            applyBottomPaddingMargin()

            val (storedX, storedY) = getStoredFloatingPosition()
            if (storedX != -1 && storedY != -1) {
                keyboardView.translationX = storedX.toFloat()
                keyboardView.translationY = storedY.toFloat()
            } else if (keyboardView.translationX == 0f && keyboardView.translationY == 0f) {
                keyboardView.translationX = (resources.displayMetrics.widthPixels * 0.1).toFloat()
                keyboardView.translationY = (resources.displayMetrics.heightPixels * 0.6).toFloat()
            }

            updateHandlePosition()
            keyboardView.post {
                clampFloatingPosition()
                updateHandlePosition()
            }

            preedit.ui.root.updateLayoutParams<ConstraintLayout.LayoutParams> {
                width = 0
                startToStart = keyboardView.id
                endToEnd = keyboardView.id
                bottomToTop = syncInputBox.id
                topToBottom = ConstraintLayout.LayoutParams.UNSET
                topToTop = ConstraintLayout.LayoutParams.UNSET
                bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            }
            syncInputBox.updateLayoutParams<ConstraintLayout.LayoutParams> {
                width = 0
                startToStart = keyboardView.id
                endToEnd = keyboardView.id
                bottomToTop = keyboardView.id
                topToBottom = ConstraintLayout.LayoutParams.UNSET
                topToTop = ConstraintLayout.LayoutParams.UNSET
                bottomToBottom = ConstraintLayout.LayoutParams.UNSET
            }
            updateFloatingOverlayTranslation()
            applyPreeditAlignment()
        } else {
            applyDockedLayout()
        }
        updateKeyboardSize()
        if (!isEffectiveFloating) {
            requestApplyInsets()
        }
        updateHandlePosition()
        updateFloatingHandlesVisibility()
        updateOneHandHandleVisibility()
        keyboardView.invalidateOutline()
        requestLayout()
        if (isEffectiveFloating) {
            service.scheduleFloatingSyncInputUpdate(0L)
        } else {
            hideSyncInputBox()
        }
    }

    private fun applyDockedLayout() {
        applyInputViewHeight()

        val params = keyboardView.layoutParams as ConstraintLayout.LayoutParams
        params.matchConstraintMaxWidth = ConstraintLayout.LayoutParams.UNSET
        params.matchConstraintMinWidth = ConstraintLayout.LayoutParams.UNSET
        params.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
        params.topToTop = ConstraintLayout.LayoutParams.UNSET
        params.width = matchParent
        params.startToEnd = ConstraintLayout.LayoutParams.UNSET
        params.endToStart = ConstraintLayout.LayoutParams.UNSET
        params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID
        params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
        keyboardView.layoutParams = params
        keyboardView.translationX = 0f
        keyboardView.translationY = 0f

        preedit.ui.root.updateLayoutParams<ConstraintLayout.LayoutParams> {
            width = wrapContent
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            endToEnd = ConstraintLayout.LayoutParams.UNSET
            bottomToTop = keyboardView.id
            topToBottom = ConstraintLayout.LayoutParams.UNSET
            topToTop = ConstraintLayout.LayoutParams.UNSET
            bottomToBottom = ConstraintLayout.LayoutParams.UNSET
        }
        preedit.ui.root.translationX = 0f
        preedit.ui.root.translationY = 0f
        applyPreeditAlignment()
        syncInputBox.visibility = View.GONE
        syncInputBox.translationX = 0f
        syncInputBox.translationY = 0f

        applyBottomPaddingMargin()
        applyKeyboardWindowMetrics()
    }

    private fun applyPreeditAlignment() {
        val centered = preeditPosition == PreeditPosition.CENTER
        preedit.setHorizontalAlignment(centered)
        if (isEffectiveFloating) return
        preedit.ui.root.updateLayoutParams<ConstraintLayout.LayoutParams> {
            width = wrapContent
            startToStart = ConstraintLayout.LayoutParams.PARENT_ID
            if (centered) {
                endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
                horizontalBias = 0.5f
                constrainedWidth = true
            } else {
                endToEnd = ConstraintLayout.LayoutParams.UNSET
                horizontalBias = 0f
                constrainedWidth = false
            }
        }
    }

    private fun applyInputViewHeight() {
        // The IME window is full-height, so the input view must fill it and let the keyboard
        // container stay bottom-aligned. Setting it to wrap_content puts the keyboard at the top.
        val params = layoutParams ?: return
        if (params.height != matchParent) {
            params.height = matchParent
            requestLayout()
        }
    }

    private fun applyFloatingWidth() {
        keyboardView.updateLayoutParams<ConstraintLayout.LayoutParams> {
            width = resolveFloatingWidth()
        }
        keyboardView.invalidateOutline()
        requestLayout()
        updateHandlePosition()
    }

    private fun applyFloatingHeight() {
        applyKeyboardWindowMetrics()
    }

    /**
     * Live preview while dragging the floating height handle. The real layout is rebuilt on touch
     * up; during the drag a temporary vertical scale keeps the current keys visible without
     * rebuilding every key on each move event.
     */
    private fun applyFloatingHeightPreview() {
        val targetHeight = resolveFloatingHeight()
        if (targetHeight <= 0) return
        windowManager.view.updateLayoutParams {
            if (height != targetHeight) height = targetHeight
        }
        val kv = keyboardWindow.currentKeyboardView ?: return
        val naturalHeight = runCatching {
            KeyboardWindow.currentKeyboard.height + kv.bottomShadowExtent
        }.getOrDefault(0)
        if (naturalHeight > 0) {
            kv.scaleX = 1f
            kv.scaleY = targetHeight.toFloat() / naturalHeight.toFloat()
            kv.pivotY = 0f
        }
        keyboardView.invalidateOutline()
        requestLayout()
        updateHandlePosition()
    }

    /**
     * Applies the keyboard window height for the current mode.
     *
     * Docked mode uses the orientation-based keyboard height and leaves no transform behind.
     * Floating mode lays the keys out at the actual card key-area height instead of stretching
     * the landscape/portrait layout with scaleY. Both must be re-applied whenever the keyboard
     * view changes, otherwise dimensions from the other mode leak into the current keyboard.
     */
    private fun applyKeyboardWindowMetrics() {
        val shadowExtent = currentShadowExtentPx()
        val targetHeight =
            if (isEffectiveFloating) {
                resolveFloatingHeight()
            } else {
                KeyboardHeightResolver.resolvePx(context) + shadowExtent
            }
        if (targetHeight > 0) {
            windowManager.view.updateLayoutParams {
                if (height != targetHeight) height = targetHeight
            }
        }
        val layoutHeight =
            if (isEffectiveFloating) {
                (targetHeight - shadowExtent).coerceAtLeast(1)
            } else {
                null
            }
        keyboardWindow.updateKeyboardLayoutHeight(layoutHeight)
        keyboardWindow.currentKeyboardView?.let { kv ->
            if (kv.scaleX != 1f) kv.scaleX = 1f
            if (kv.scaleY != 1f) kv.scaleY = 1f
            kv.pivotY = 0f
        }
        keyboardView.invalidateOutline()
        requestLayout()
        if (isEffectiveFloating) {
            updateHandlePosition()
        }
    }

    private fun updateFloatingHandlesVisibility() {
        if (isEffectiveFloating) {
            floatingLeftHandle.visibility = View.VISIBLE
            floatingRightHandle.visibility = View.VISIBLE
            floatingBottomHandle.visibility = View.VISIBLE
            adjustableHandle.visibility = View.VISIBLE
        } else {
            floatingLeftHandle.visibility = View.GONE
            floatingRightHandle.visibility = View.GONE
            floatingBottomHandle.visibility = View.GONE
            adjustableHandle.visibility = View.GONE
        }
    }

    private fun updateHandlePosition() {
        if (!isFloating) return

        val kX = keyboardView.translationX
        val kY = keyboardView.translationY
        val kWidth = resolveFloatingWidth()
        val kHeight = if (keyboardView.height > 0) {
            keyboardView.height
        } else {
            resolveFloatingHeight() + dp(inputBar.themedHeight) + dp(2)
        }

        val handleThickness = dp(6)
        val handleLength = dp(48)
        val touchPadding = dp(12)
        val viewThickness = handleThickness + touchPadding * 2
        val viewLength = handleLength + touchPadding * 2

        floatingLeftHandle.translationX = kX - viewThickness / 2
        floatingLeftHandle.translationY = kY + (kHeight - viewLength) / 2
        val leftDrawable = createHandleDrawable(shape = GradientDrawable.RECTANGLE)
        floatingLeftHandle.background = InsetDrawable(
            leftDrawable,
            touchPadding,
            touchPadding,
            touchPadding,
            touchPadding,
        )
        floatingLeftHandle.updateLayoutParams {
            width = viewThickness
            height = viewLength
        }

        floatingRightHandle.translationX = kX + kWidth - viewThickness / 2
        floatingRightHandle.translationY = kY + (kHeight - viewLength) / 2
        val rightDrawable = createHandleDrawable(shape = GradientDrawable.RECTANGLE)
        floatingRightHandle.background = InsetDrawable(
            rightDrawable,
            touchPadding,
            touchPadding,
            touchPadding,
            touchPadding,
        )
        floatingRightHandle.updateLayoutParams {
            width = viewThickness
            height = viewLength
        }

        floatingBottomHandle.translationX = kX + (kWidth - viewLength) / 2
        floatingBottomHandle.translationY = kY + kHeight - viewThickness / 2
        val bottomDrawable = createHandleDrawable(shape = GradientDrawable.RECTANGLE)
        floatingBottomHandle.background = InsetDrawable(
            bottomDrawable,
            touchPadding,
            touchPadding,
            touchPadding,
            touchPadding,
        )
        floatingBottomHandle.updateLayoutParams {
            width = viewLength
            height = viewThickness
        }

        val moveHandleSize = dp(24)
        adjustableHandle.translationX = kX + (kWidth - moveHandleSize) / 2
        adjustableHandle.translationY = kY - moveHandleSize - dp(8)
        val moveBgDrawable = createHandleDrawable(moveHandleSize / 2f)
        val moveIconDrawable = ContextCompat.getDrawable(context, R.drawable.ic_baseline_move_handle_cross_24)?.mutate()
        val finalDrawable = if (moveIconDrawable != null) {
            moveIconDrawable.setTint(handleColor())
            val inset = dp(4)
            val ld = LayerDrawable(arrayOf(moveBgDrawable, moveIconDrawable))
            ld.setLayerInset(1, inset, inset, inset, inset)
            ld
        } else {
            moveBgDrawable
        }
        adjustableHandle.background = finalDrawable
        adjustableHandle.updateLayoutParams {
            width = moveHandleSize
            height = moveHandleSize
        }
    }

    private fun clampFloatingPosition() {
        if (!isEffectiveFloating) return
        val containerWidth = if (width > 0) width else resources.displayMetrics.widthPixels
        val containerHeight = if (height > 0) height else resources.displayMetrics.heightPixels
        val keyboardWidth = if (keyboardView.width > 0) keyboardView.width else resolveFloatingWidth()
        val keyboardHeight = if (keyboardView.height > 0) {
            keyboardView.height
        } else {
            resolveFloatingHeight() + dp(inputBar.themedHeight) + dp(2)
        }

        val maxX = (containerWidth - keyboardWidth).coerceAtLeast(0)
        val maxY = (containerHeight - keyboardHeight).coerceAtLeast(0)
        val clampedX = keyboardView.translationX.coerceIn(0f, maxX.toFloat())
        val clampedY = keyboardView.translationY.coerceIn(0f, maxY.toFloat())

        if (clampedX != keyboardView.translationX || clampedY != keyboardView.translationY) {
            keyboardView.translationX = clampedX
            keyboardView.translationY = clampedY
        }
        updateFloatingOverlayTranslation()
    }

    fun getFloatingKeyboardRegion(outRegion: Region) {
        if (!isEffectiveFloating) return
        val rect = Rect()

        keyboardView.getHitRect(rect)

        if (preedit.ui.root.visibility == View.VISIBLE) {
            val preeditRect = Rect()
            preedit.ui.root.getHitRect(preeditRect)
            rect.union(preeditRect)
        }

        if (syncInputBox.visibility == View.VISIBLE) {
            val syncRect = Rect()
            syncInputBox.getHitRect(syncRect)
            rect.union(syncRect)
        }

        if (floatingRightHandle.visibility == View.VISIBLE) {
            val handleRect = Rect()
            floatingRightHandle.getHitRect(handleRect)
            rect.union(handleRect)
        }

        if (floatingBottomHandle.visibility == View.VISIBLE) {
            val handleRect = Rect()
            floatingBottomHandle.getHitRect(handleRect)
            rect.union(handleRect)
        }

        if (adjustableHandle.visibility == View.VISIBLE) {
            val handleRect = Rect()
            adjustableHandle.getHitRect(handleRect)
            rect.union(handleRect)
        }

        outRegion.set(rect)
    }
}
