/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import androidx.core.view.children
import androidx.transition.Slide
import androidx.transition.TransitionManager
import androidx.transition.TransitionSet
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.RuntimeThemeColorSource
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeColorSource
import com.carlson.lyraime.ime.broadcast.EnterKeyDisplayDelegate
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.popup.PopupDelegate
import com.carlson.lyraime.ime.sidebar.SidebarInputController
import com.carlson.lyraime.ime.sidebar.SidebarView
import com.carlson.lyraime.ime.voice.WaveformView
import com.carlson.lyraime.link.AsrkbSpeechClient
import com.carlson.lyraime.link.SherpaSpeechClient
import com.carlson.lyraime.link.VoiceOverlayUiBridge
import splitties.dimensions.dp
import timber.log.Timber
import androidx.core.graphics.ColorUtils as AndroidColorUtils

enum class PreviewLongPressBehavior {
    IGNORE,
    MENU,
    DRAG,
    NONE,
}

// TODO: move layout calculation responsibilities from Keyboard to KeyboardView using ConstraintLayout
@SuppressLint("ViewConstructor")
class KeyboardView(
    context: Context,
    private val theme: Theme,
    private val keyboard: Keyboard,
    val popup: PopupDelegate?,
    val service: TrimeInputMethodService?,
    private val keyboardActionListener: KeyboardActionListener,
    private val enterKeyDisplay: EnterKeyDisplayDelegate?,
    private val sidebarController: SidebarInputController? = null,
    private val autoFitTextEnabled: Boolean = false,
    val colorSource: ThemeColorSource = RuntimeThemeColorSource,
    private val previewMode: Boolean = false,
    private val previewEnterLabel: String? = null,
    private val previewLongPressBehavior: PreviewLongPressBehavior = PreviewLongPressBehavior.IGNORE,
    private val onPreviewKeyClick: ((Key) -> Unit)? = null,
    private val onPreviewKeyLongClick: ((Key) -> Unit)? = null,
    private val onPreviewKeyDragStart: ((Key, Float, Float) -> Boolean)? = null,
    private val onPreviewKeyDrag: ((Float, Float) -> Unit)? = null,
    private val onPreviewKeyDragEnd: ((Float, Float) -> Unit)? = null,
    private val onPreviewKeyDragCancel: (() -> Unit)? = null,
) : FrameLayout(context) {

    private val keys get() = keyboard.keys
    private val previewTouchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var previewDownKey: Key? = null
    private var previewDownX = 0f
    private var previewDownY = 0f
    private var previewLongPressed = false
    private var previewDragging = false
    private val previewLongPressRunnable =
        Runnable {
            if (previewDragging) return@Runnable
            val key = previewDownKey ?: return@Runnable
            when (previewLongPressBehavior) {
                PreviewLongPressBehavior.IGNORE -> Unit

                PreviewLongPressBehavior.MENU -> {
                    previewLongPressed = true
                    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    onPreviewKeyLongClick?.invoke(key)
                }

                PreviewLongPressBehavior.DRAG -> {
                    previewLongPressed = true
                    startPreviewDrag(key, previewDownX, previewDownY)
                }

                PreviewLongPressBehavior.NONE -> {
                    previewLongPressed = true
                }
            }
        }

    private fun startPreviewDrag(
        key: Key,
        x: Float,
        y: Float,
    ): Boolean {
        val started = onPreviewKeyDragStart?.invoke(key, x, y) == true
        if (started) {
            previewDragging = true
            onPreviewKeyDrag?.invoke(x, y)
        }
        return started
    }

    internal val labelEnter: String
        get() = enterKeyDisplay?.keyLabel ?: previewEnterLabel ?: EnterKeyDisplayDelegate.DEFAULT_LABEL
    internal val keyTextSize = theme.generalStyle.fonts.key
    internal val keyLongTextSize = theme.generalStyle.fonts.keyLong.takeIf { it > 0 } ?: keyTextSize
    internal val symbolTextSize = theme.generalStyle.fonts.symbol.takeIf { it > 0 } ?: keyTextSize
    internal val hintTextSize = theme.generalStyle.fonts.hint.takeIf { it > 0 } ?: keyTextSize
    internal val popupOnKeyPress by AppPrefs.defaultInstance().keyboard.popupOnKeyPress

    var showKeySymbols = true
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
                invalidate()
            }
        }
    var showKeyHints = true
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
                invalidate()
            }
        }

    /** Uniform text scale calculated from the densest visible key content on this keyboard. */
    internal var textFitScale = 1f
        private set

    private var voiceOverlay: FrameLayout? = null
    private var voiceWave: WaveformView? = null

    private var sidebar: SidebarView? = null

    init {
        setWillNotDraw(false)
        clipChildren = false
        buildKeyViews()
        if (keyboard.isSidebarMode && sidebarController != null) {
            createSidebar()
        }
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    private fun createSidebar() {
        val controller = sidebarController ?: return
        createSidebarWithController(controller)
    }

    fun getSidebarController(): SidebarInputController? = sidebarController

    fun updateSidebarController(controller: SidebarInputController?) {
        sidebar?.let { removeView(it) }
        sidebar = null
        if (controller != null && keyboard.isSidebarMode) {
            createSidebarWithController(controller)
        }
    }

    fun repositionSidebar(availableWidth: Int) {
        val view = sidebar ?: return
        val width = (keyboard.minWidth * keyboard.sidebarWidth).toInt()
        val isRight = keyboard.sidebarPosition == "right"
        val x = if (isRight) {
            (availableWidth - width).coerceAtLeast(0).toFloat()
        } else {
            0f
        }
        view.translationX = x
    }

    private fun createSidebarWithController(controller: SidebarInputController) {
        val sidebarWidth = (keyboard.minWidth * keyboard.sidebarWidth).toInt()
        val sidebarHeight = keyboard.getSidebarHeight()
        val isRight = keyboard.sidebarPosition == "right"

        sidebar = SidebarView(context, theme, keyboard).apply {
            layoutParams = LayoutParams(sidebarWidth, sidebarHeight)
            val x = if (isRight) {
                (keyboard.minWidth - sidebarWidth).toFloat()
            } else {
                0f
            }
            translationX = x
            translationY = 0f

            onItemSelected = { token ->
                controller.onSelectToken(token)
            }
            onSymbolSelected = { symbol ->
                service?.postKeyJob {
                    commitComposition(appendText = symbol)
                }
            }
        }

        controller.onCandidatesChanged = { tokens ->
            sidebar?.post {
                sidebar?.updateItems(tokens)
            }
        }

        addView(sidebar)
    }

    private fun buildKeyViews() {
        removeAllViews()

        keys.forEachIndexed { index, key ->
            val keyView = createKeyView(index, key)
            addView(keyView)
        }
    }

    private fun createKeyView(index: Int, key: Key): KeyView = KeyView(
        context,
        key = key,
        keyboard = keyboard,
        keyboardView = this,
        keyboardActionListener = keyboardActionListener,
    ).apply {
        id = index
        isEnabled = !previewMode

        val shadowRadius = key.keyShadowRadius ?: keyboard.keyShadowRadius
        var sLeft = 0
        var sTop = 0
        var sRight = 0
        var sBottom = 0
        if (shadowRadius > 0f) {
            val dir = key.keyShadowDirection ?: keyboard.keyShadowDirection
            if (!dir.isNullOrEmpty()) {
                val shadowDp = dp(shadowRadius)
                val (dx, dy) = Keyboard.shadowDirectionToOffset(dir, shadowDp)
                if (key.edgeFlags and Keyboard.EDGE_LEFT != 0) {
                    sLeft = (shadowDp - dx).coerceAtLeast(0f).toInt()
                }
                if (key.edgeFlags and Keyboard.EDGE_TOP != 0) {
                    sTop = (shadowDp - dy).coerceAtLeast(0f).toInt()
                }
                if (key.edgeFlags and Keyboard.EDGE_RIGHT != 0) {
                    sRight = (shadowDp + dx).coerceAtLeast(0f).toInt()
                }
                if (key.edgeFlags and Keyboard.EDGE_BOTTOM != 0) {
                    sBottom = (shadowDp + dy).coerceAtLeast(0f).toInt()
                }
            }
        }

        val totalWidth = key.width + key.extraWidthLeft + key.extraWidthRight
        layoutParams = LayoutParams(totalWidth + sLeft + sRight, key.height + sTop + sBottom)

        translationX = (key.x - key.extraWidthLeft - sLeft).toFloat()
        translationY = (key.y - sTop).toFloat()

        setPadding(
            (keyboard.horizontalGap * keyboard.horizontalGapScale / 2f).toInt() + key.extraWidthLeft + sLeft,
            if (key.edgeFlags and Keyboard.EDGE_TOP != 0) {
                maxOf(keyboard.keyboardPaddingTop, keyboard.verticalGap / 2) + sTop
            } else {
                keyboard.verticalGap / 2
            },
            (keyboard.horizontalGap * keyboard.horizontalGapScale / 2f).toInt() + key.extraWidthRight + sRight,
            if (key.edgeFlags and Keyboard.EDGE_BOTTOM == 0) keyboard.verticalGap / 2 else sBottom,
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val fullWidth = keyboard.minWidth + paddingLeft + paddingRight

        val measuredWidth =
            minOf(MeasureSpec.getSize(widthMeasureSpec), fullWidth)

        measureChildren(widthMeasureSpec, heightMeasureSpec)
        updateTextFitScale()
        setMeasuredDimension(measuredWidth, keyboard.height + paddingTop + paddingBottom + bottomShadowExtent)
    }

    private fun updateTextFitScale() {
        var scale = 1f
        if (autoFitTextEnabled) {
            children.forEach { child ->
                if (child is KeyView) {
                    scale = minOf(scale, child.requiredTextScale())
                }
            }
        }
        if (kotlin.math.abs(scale - textFitScale) > 0.0005f) {
            textFitScale = scale
            children.forEach { it.invalidate() }
            invalidate()
        }
    }

    val bottomShadowExtent: Int
        get() {
            var maxBottom = 0
            for (key in keyboard.keys) {
                if (key.edgeFlags and Keyboard.EDGE_BOTTOM == 0) continue
                val r = key.keyShadowRadius ?: keyboard.keyShadowRadius
                if (r <= 0f) continue
                val dir = key.keyShadowDirection ?: keyboard.keyShadowDirection ?: continue
                if (dir.isEmpty()) continue
                val shadowDp = dp(r)
                val (_, dy) = Keyboard.shadowDirectionToOffset(dir, shadowDp)
                val extent = (shadowDp + dy).coerceAtLeast(0f).toInt()
                if (extent > maxBottom) maxBottom = extent
            }
            return maxBottom
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
    }

    fun invalidateAllKeyColors() {
        keyboard.invalidateAllKeyColors()
        invalidateAllKeys()
    }

    fun invalidateAllKeys() {
        children.forEach { it.invalidate() }
    }

    fun invalidateKeysByIndices(indices: Set<Int>) {
        for (idx in indices) {
            getChildAt(idx)?.invalidate()
        }
    }

    fun invalidateKeyByIndex(index: Int) {
        getChildAt(index)?.invalidate()
    }

    val isCapsOn: Boolean
        get() = keyboard.mShiftKey?.isOn == true

    fun onDetach() {
        hideVoiceOverlay()
        VoiceOverlayUiBridge.clear()
        if (AsrkbSpeechClient.isHolding()) {
            AsrkbSpeechClient.stopHoldSession()
        } else if (SherpaSpeechClient.isHolding()) {
            SherpaSpeechClient.stopHoldSession()
        }
        popup?.dismissAll()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!previewMode) return super.dispatchTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                removeCallbacks(previewLongPressRunnable)
                previewDownX = ev.x
                previewDownY = ev.y
                previewLongPressed = false
                previewDragging = false
                val key = previewKeyAt(ev.x, ev.y)
                previewDownKey = key
                val shouldTrackLongPress = when (previewLongPressBehavior) {
                    PreviewLongPressBehavior.IGNORE -> false

                    PreviewLongPressBehavior.MENU -> onPreviewKeyLongClick != null

                    PreviewLongPressBehavior.DRAG,
                    PreviewLongPressBehavior.NONE,
                    -> onPreviewKeyDragStart != null
                }
                if (key != null && shouldTrackLongPress) {
                    postDelayed(previewLongPressRunnable, ViewConfiguration.getLongPressTimeout().toLong())
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (previewDragging) {
                    onPreviewKeyDrag?.invoke(ev.x, ev.y)
                } else if (previewDownKey != null && !previewLongPressed) {
                    val dx = (ev.x - previewDownX).toDouble()
                    val dy = (ev.y - previewDownY).toDouble()
                    if (dx * dx + dy * dy > previewTouchSlop.toDouble() * previewTouchSlop) {
                        removeCallbacks(previewLongPressRunnable)
                        val key = previewDownKey
                        if (key == null || !startPreviewDrag(key, ev.x, ev.y)) {
                            previewDownKey = null
                        }
                    }
                }
            }

            MotionEvent.ACTION_UP -> {
                removeCallbacks(previewLongPressRunnable)
                if (previewDragging) {
                    onPreviewKeyDragEnd?.invoke(ev.x, ev.y)
                } else if (!previewLongPressed) {
                    previewKeyAt(ev.x, ev.y)?.let { onPreviewKeyClick?.invoke(it) }
                }
                previewDownKey = null
                previewLongPressed = false
                previewDragging = false
            }

            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(previewLongPressRunnable)
                if (previewDragging) {
                    onPreviewKeyDragCancel?.invoke()
                }
                previewDownKey = null
                previewLongPressed = false
                previewDragging = false
            }
        }
        return true
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(previewLongPressRunnable)
        super.onDetachedFromWindow()
    }

    private fun previewKeyAt(
        x: Float,
        y: Float,
    ): Key? = keys.firstOrNull { key ->
        x >= key.x - key.extraWidthLeft &&
            x <= key.x + key.width + key.extraWidthRight &&
            y >= key.y &&
            y <= key.y + key.height
    }

    internal fun showVoiceOverlay() {
        if (voiceOverlay != null) return

        val bgColor = runCatching { colorSource.getColor("keyboard_back_color") }.getOrElse { Color.BLACK }
        val overlay =
            FrameLayout(context).apply {
                layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
                isClickable = false
                isFocusable = false
                importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
                alpha = 0.75f

                runCatching {
                    colorSource.getDecorDrawable("keyboard_background")?.also { background = it }
                }.onFailure { Timber.d(it, "Resolve keyboard_background drawable failed") }
                if (background == null) setBackgroundColor(bgColor)
            }

        val candidateColors =
            listOf(
                "key_text_color",
                "hilited_key_text_color",
                "candidate_text_color",
                "hilited_candidate_text_color",
            ).mapNotNull { key ->
                runCatching { colorSource.getColor(key) }.getOrNull()
            }
        val lineColor =
            candidateColors.firstOrNull { AndroidColorUtils.calculateContrast(it, bgColor) >= 2.5 }
                ?: candidateColors.firstOrNull()
                ?: Color.WHITE

        val wave =
            WaveformView(context, animationStyle = AppPrefs.defaultInstance().voiceInput.voiceAnimationStyle.getValue()).apply {
                setWaveformColor(lineColor)
                visibility = INVISIBLE
            }
        overlay.addView(wave, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val transition =
            TransitionSet().apply {
                addTransition(Slide(Gravity.BOTTOM).apply { addTarget(overlay) })
                duration = 100
            }
        runCatching { TransitionManager.beginDelayedTransition(this, transition) }
            .onFailure { Timber.d(it, "Begin voice overlay transition failed") }

        addView(overlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        voiceOverlay = overlay
        voiceWave = wave
    }

    internal fun hideVoiceOverlay() {
        val overlay = voiceOverlay ?: return
        runCatching { voiceWave?.stop() }.onFailure { Timber.w(it, "Stop WaveformView failed") }
        val transition =
            TransitionSet().apply {
                addTransition(Slide(Gravity.BOTTOM).apply { addTarget(overlay) })
                duration = 100
            }
        runCatching { TransitionManager.beginDelayedTransition(this, transition) }
            .onFailure { Timber.d(it, "Begin voice overlay transition failed") }
        runCatching { removeView(overlay) }.onFailure { Timber.w(it, "Remove voice overlay failed") }
        voiceOverlay = null
        voiceWave = null
    }

    internal fun startVoiceOverlayWave() {
        val wave = voiceWave ?: return
        wave.visibility = VISIBLE
        wave.start()
    }

    internal fun updateVoiceOverlayAmplitude(amplitude: Float) {
        voiceWave?.updateAmplitude(amplitude)
    }
}
