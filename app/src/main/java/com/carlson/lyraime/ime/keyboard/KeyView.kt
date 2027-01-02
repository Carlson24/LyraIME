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
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.LruCache
import android.view.KeyEvent
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.popup.PopupAction
import com.carlson.lyraime.ime.popup.PopupDelegate
import com.carlson.lyraime.link.AsrkbVoiceHoldSessionController
import com.carlson.lyraime.util.sp
import com.mikepenz.iconics.IconicsDrawable
import com.mikepenz.iconics.utils.sizePx
import splitties.dimensions.dp
import timber.log.Timber

@SuppressLint("ClickableViewAccessibility", "ViewConstructor")
class KeyView(
    context: Context,
    private val key: Key,
    private val keyboard: Keyboard,
    private val keyboardView: KeyboardView,
    private val keyboardActionListener: KeyboardActionListener,
) : GestureFrame(context) {

    private val service: TrimeInputMethodService
        get() = keyboardView.service ?: error("KeyView service is unavailable in preview")

    private val popup: PopupDelegate
        get() = keyboardView.popup ?: error("KeyView popup is unavailable in preview")

    private val schemaDisplayName: String
        get() = RimeDaemon.getFirstSessionOrNull()?.run {
            statusCached.schemaName.ifEmpty {
                schemaCached.schemaId.takeIf { it.isNotEmpty() && it != ".default" } ?: ""
            }
        } ?: ""

    private val asrkbAidlVoiceInputEnabled: Boolean
        get() = AppPrefs.defaultInstance().voiceInput.asrkbAidlVoiceInputEnabled.getValue()

    private val deletedTextBuffer = ArrayDeque<String>()

    private var keyPressed = false
    override fun isPressed(): Boolean = keyPressed

    private val asrkbVoiceHoldController by lazy {
        AsrkbVoiceHoldSessionController(
            service = service,
            showOverlay = { keyboardView.showVoiceOverlay() },
            startWave = { keyboardView.startVoiceOverlayWave() },
            updateAmplitude = { amplitude -> keyboardView.updateVoiceOverlayAmplitude(amplitude) },
            hideOverlay = { keyboardView.hideVoiceOverlay() },
            useAidl = { asrkbAidlVoiceInputEnabled },
        )
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val richTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
    }
    private val fitPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var cachedTextBoldTypeface: Typeface? = null
    private var cachedTextBoldBase: Typeface? = null
    private var cachedSymbolBoldTypeface: Typeface? = null
    private var cachedSymbolBoldBase: Typeface? = null
    private var cachedRichTextBoldTypeface: Typeface? = null
    private var cachedRichTextBoldBase: Typeface? = null

    private val iconCache = object : LruCache<String, IconicsDrawable>(4) {}

    private val cachedLocation = intArrayOf(0, 0)
    private val cachedBounds = Rect()
    private var boundsValid = false

    val bounds: Rect
        get() = cachedBounds.also {
            if (!boundsValid) updateBounds()
        }

    fun updateBounds() {
        val (x, y) = cachedLocation.also { getLocationInWindow(it) }
        cachedBounds.set(x + key.extraWidthLeft, y, x + width - key.extraWidthRight, y + height)
        boundsValid = true
    }

    init {
        setWillNotDraw(false)
        isRepeatable = key.click?.isRepeatable ?: false
        isSlideCursor = key.click?.isSlideCursor ?: false
        isSlideDelete = key.click?.isSlideDelete ?: false
        hasLongPress = key.hasAction(KeyBehavior.LONG_CLICK)
        hasDouble = key.hasAction(KeyBehavior.DOUBLE_CLICK)
        hasPopup = key.popup.isNotEmpty()

        onPress = {
            if (keyboard.firstPressedKeyIndex == -1) keyboard.firstPressedKeyIndex = id
            setPressedState(true)
            key.getCode(KeyBehavior.CLICK).let { keyboardActionListener.onPress(it) }
            showPopupPreview()
        }

        onRelease = { behavior, isFromLongPress, repeatContinuation ->
            Timber.d(
                "KeyView release: label=${key.getLabel()}, behavior=$behavior, " +
                    "fromLongPress=$isFromLongPress, repeatContinuation=$repeatContinuation",
            )
            if (isFromLongPress && isVoiceLongPressAction(key.getAction(KeyBehavior.LONG_CLICK))) {
                asrkbVoiceHoldController.stopIfStarted()
                setPressedState(false)
                dismissPopupPreview()
                if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
            } else if (isFromLongPress) {
                if (hasPopup) {
                    val triggerAction = PopupAction.TriggerAction(id)
                    popup.listener.onPopupAction(triggerAction)
                    triggerAction.outAction?.let { action ->
                        keyboardActionListener.onAction(KeyAction(action))
                        dismissPopupPreview()
                    }
                    setPressedState(false)
                } else if (isRepeatable) {
                    if (!keyboardActionListener.shouldContinueRepeat()) {
                        cancelRepeat()
                    } else {
                        key.getAction(KeyBehavior.CLICK)?.let { processKeyAction(it, KeyBehavior.CLICK, repeatContinuation) }
                    }
                }
            } else {
                when (behavior) {
                    KeyBehavior.CLICK -> {
                        val pressedIdx = keyboard.firstPressedKeyIndex
                        val actionBehavior = if (pressedIdx != -1 && pressedIdx != id) KeyBehavior.COMBO else behavior
                        key.getAction(actionBehavior)?.let { processKeyAction(it, actionBehavior, repeatContinuation) }
                    }

                    KeyBehavior.DOUBLE_CLICK,
                    KeyBehavior.SWIPE_UP, KeyBehavior.SWIPE_DOWN, KeyBehavior.SWIPE_LEFT, KeyBehavior.SWIPE_RIGHT,
                    ->
                        key.getAction(behavior)?.let { processKeyAction(it, behavior, repeatContinuation) }

                    else -> {}
                }

                setPressedState(false)
                dismissPopupPreview()
            }
            if (keyboard.firstPressedKeyIndex == id) keyboard.firstPressedKeyIndex = -1
        }

        onSwipe = { direction ->
            setPressedState(true)
            showPopupPreview(direction)
        }

        onSlide = { delta, _, _ ->
            if (isSlideCursor) {
                when {
                    delta > 0 -> keyboardActionListener.onAction(KeyAction("Right"))
                    delta < 0 -> keyboardActionListener.onAction(KeyAction("Left"))
                }
            } else if (isSlideDelete) {
                val ic = service.currentInputConnection
                when {
                    delta < 0 -> {
                        val beforeText = ic.getTextBeforeCursor(1, 0) ?: ""
                        if (beforeText.isNotEmpty()) {
                            deletedTextBuffer.addFirst(beforeText.toString())
                            ic.deleteSurroundingText(1, 0)
                        }
                    }

                    delta > 0 -> {
                        if (deletedTextBuffer.isNotEmpty()) {
                            ic.commitText(deletedTextBuffer.removeFirst(), 1)
                        }
                    }
                }
            }
        }

        onLongClick = {
            val longPressAction = key.getAction(KeyBehavior.LONG_CLICK)
            if (isVoiceLongPressAction(longPressAction)) {
                asrkbVoiceHoldController.start()
            } else if (key.popup.isNotEmpty()) {
                dismissPopupPreview()
                showPopupKeyboard()
            } else if (hasLongPress) {
                longPressAction?.let {
                    processKeyAction(it, KeyBehavior.LONG_CLICK)
                    setPressedState(false)
                    dismissPopupPreview()
                }
            }
        }

        onMove = { x, y, isLongPress ->
            if (isLongPress && hasPopup) {
                popup.listener.onPopupAction(PopupAction.ChangeFocusAction(id, x, y))
            }
        }

        onCancel = {
            deletedTextBuffer.clear()
            asrkbVoiceHoldController.stopIfStarted()
            setPressedState(false)
            dismissPopupPreview()
        }
    }

    fun setPressedState(pressed: Boolean) {
        if (keyPressed != pressed) {
            keyPressed = pressed
            if (pressed) {
                key.onPressed()
            } else {
                key.onReleased()
            }
            setLayerType(LAYER_TYPE_HARDWARE, null)
            invalidate()
        }
    }

    private fun isVoiceLongPressAction(action: KeyAction?): Boolean = action?.code == KeyEvent.KEYCODE_VOICE_ASSIST

    private fun processKeyAction(
        action: KeyAction,
        behavior: KeyBehavior,
        repeatContinuation: Boolean = false,
    ) {
        Timber.d(
            "processKeyAction: label=${key.getLabel()}, code=${action.code}, " +
                "type=$behavior, repeatContinuation=$repeatContinuation",
        )

        if (action.isModifierKey) {
            keyboard.clickModifierKey(
                action.isShiftLock xor (behavior == KeyBehavior.LONG_CLICK),
                action.modifierKeyOnMask,
            )
            keyboardView.invalidateAllKeys()
            return
        }

        keyboardActionListener.onAction(action, key, behavior, repeatContinuation)

        val isArrowKey = when (action.code) {
            in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT -> true
            KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END -> true
            else -> false
        }

        // 方向键不重置修饰键状态，以保持 Shift 锁定
        if (!isArrowKey && keyboard.refreshModifier()) {
            keyboardView.invalidateAllKeys()
        }
    }

    private fun showPopupKeyboard() {
        val popupKeys = key.popup
        if (popupKeys.isEmpty()) return

        popup.listener.onPopupAction(
            PopupAction.ShowKeyboardAction(id, popupKeys, bounds),
        )
    }

    private fun showPopupPreview(behavior: KeyBehavior = KeyBehavior.CLICK) {
        if (!keyboardView.popupOnKeyPress) return
        key.getPreviewText(behavior).takeIf { it.isNotEmpty() }?.let { previewText ->
            val context = if (previewText.isIconFont) {
                previewText
            } else {
                String(Character.toChars(previewText.codePointAt(0)))
            }
            popup.listener.onPopupAction(PopupAction.PreviewAction(id, context, bounds))
        }
    }

    private fun dismissPopupPreview() {
        popup.listener.onPopupAction(
            PopupAction.DismissAction(id),
        )
    }

    private val textScale: Float
        get() = keyboardView.textFitScale

    private fun scaledSp(value: Float): Float = sp(value) * textScale

    private fun resolveLabelSegments(): List<TextKeyboard.LabelSegment> = key.getLabelSegments()
        .let { segs ->
            if (segs.firstOrNull()?.text == "enter_labels") {
                listOf(segs.first().copy(text = keyboardView.labelEnter))
            } else {
                segs
            }
        }
        .map { seg -> if (seg.text == SCHEMA_NAME) seg.copy(text = schemaDisplayName) else seg }

    private fun baseLabelTextSize(segments: List<TextKeyboard.LabelSegment>): Float {
        val plainText = segments.joinToString("") { it.text }
        return sp(
            key.keyTextSize.takeIf { it > 0 }
                ?: if (plainText.length > 1) keyboardView.keyLongTextSize else keyboardView.keyTextSize,
        )
    }

    private fun baseSymbolTextSize(isTop: Boolean): Float = sp(
        if (isTop) {
            key.symbolTextSize.takeIf { it > 0f } ?: keyboardView.symbolTextSize
        } else {
            key.hintTextSize.takeIf { it > 0f } ?: keyboardView.hintTextSize
        },
    )

    private fun measureFitBlock(
        segments: List<TextKeyboard.LabelSegment>,
        baseTextSize: Float,
        verticalAlign: TextKeyboard.VerticalAlign,
        offsetX: Float,
        offsetY: Float,
    ): KeyTextFit.Block? {
        if (segments.isEmpty() || segments.all { it.text.isEmpty() }) return null

        val explicitAlignments = segments.filter { it.text.isNotEmpty() }
            .mapNotNull { it.valign }
            .distinct()
        val effectiveAlign = explicitAlignments.singleOrNull() ?: verticalAlign

        val baseTypeface = FontManager.getTypeface()
        val boldTypeface by lazy { Typeface.create(baseTypeface, Typeface.BOLD) }
        fitPaint.typeface = baseTypeface
        fitPaint.textSize = baseTextSize
        val fontMetrics = fitPaint.fontMetrics
        val baseLineHeight = fontMetrics.descent - fontMetrics.ascent

        val lines = segmentsToRichTextLines(segments)
        var maxLineWidth = 0f
        var totalHeight = 0f
        for (line in lines) {
            totalHeight += baseLineHeight * line.maxScale
            var lineWidth = 0f
            for (segment in line.segments) {
                if (segment.text.startsWith("ic@")) {
                    lineWidth += baseTextSize
                } else {
                    val segmentScale = segment.scale ?: 1f
                    fitPaint.textSize = baseTextSize * segmentScale
                    fitPaint.typeface = if (segment.bold) boldTypeface else baseTypeface
                    lineWidth += fitPaint.measureText(segment.text)
                }
            }
            if (lineWidth > maxLineWidth) maxLineWidth = lineWidth
        }
        return KeyTextFit.Block(
            maxLineWidth = maxLineWidth,
            height = totalHeight,
            verticalAlign = effectiveAlign,
            offsetX = sp(offsetX),
            offsetY = sp(offsetY),
        )
    }

    internal fun requiredTextScale(): Float {
        val width = measuredWidth
        val height = measuredHeight
        if (width <= 0 || height <= 0) return 1f
        val blocks = ArrayList<KeyTextFit.Block>(3)

        val labelSegments = resolveLabelSegments()
        if (labelSegments.isNotEmpty()) {
            measureFitBlock(
                labelSegments,
                baseLabelTextSize(labelSegments),
                TextKeyboard.VerticalAlign.CENTER,
                key.keyTextOffsetX,
                key.keyTextOffsetY,
            )?.let { blocks.add(it) }
        }
        if (keyboardView.showKeySymbols && key.symbolLabel.isNotEmpty()) {
            measureFitBlock(
                key.symbolLabel,
                baseSymbolTextSize(isTop = true),
                TextKeyboard.VerticalAlign.TOP,
                key.keySymbolOffsetX,
                key.keySymbolOffsetY,
            )?.let { blocks.add(it) }
        }
        if (keyboardView.showKeyHints && key.hint.isNotEmpty()) {
            measureFitBlock(
                key.hint,
                baseSymbolTextSize(isTop = false),
                TextKeyboard.VerticalAlign.BOTTOM,
                key.keyHintOffsetX,
                key.keyHintOffsetY,
            )?.let { blocks.add(it) }
        }
        return KeyTextFit.requiredScale(
            width = width,
            height = height,
            paddingLeft = paddingLeft,
            paddingRight = paddingRight,
            paddingTop = paddingTop,
            paddingBottom = paddingBottom,
            blocks = blocks,
        )
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val totalWidth = key.width + key.extraWidthLeft + key.extraWidthRight
        val desiredWidth = totalWidth + paddingLeft + paddingRight
        val desiredHeight = key.height + paddingTop + paddingBottom

        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec),
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        boundsValid = false
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        drawBackground(canvas, key)

        val labelSegments = resolveLabelSegments()

        if (labelSegments.isNotEmpty()) {
            drawLabelSegments(canvas, labelSegments)
        }

        if (key.symbolLabel.isNotEmpty()) {
            drawSymbolSegments(canvas, key.symbolLabel, TextKeyboard.VerticalAlign.TOP)
        }

        if (key.hint.isNotEmpty()) {
            drawSymbolSegments(canvas, key.hint, TextKeyboard.VerticalAlign.BOTTOM)
        }
    }

    private fun drawSymbolSegments(canvas: Canvas, segments: List<TextKeyboard.LabelSegment>, defaultVerticalAlign: TextKeyboard.VerticalAlign) {
        if (defaultVerticalAlign == TextKeyboard.VerticalAlign.TOP && !keyboardView.showKeySymbols) return
        if (defaultVerticalAlign == TextKeyboard.VerticalAlign.BOTTOM && !keyboardView.showKeyHints) return

        val isTop = defaultVerticalAlign == TextKeyboard.VerticalAlign.TOP
        val textColor = key.getSymbolColor()
        val textSize = baseSymbolTextSize(isTop) * textScale
        val iconSize = textSize.toInt()
        val offsetX = if (isTop) key.keySymbolOffsetX else key.keyHintOffsetX
        val offsetY = if (isTop) key.keySymbolOffsetY else key.keyHintOffsetY

        drawSegmentsImpl(canvas, segments, textSize, iconSize, textColor, offsetX, offsetY, defaultVerticalAlign, symbolPaint)
    }

    private fun drawLabelSegments(canvas: Canvas, segments: List<TextKeyboard.LabelSegment>) {
        val textColor = key.getTextColor()
        val textSize = baseLabelTextSize(segments) * textScale
        val iconSize = textSize.toInt()

        drawSegmentsImpl(
            canvas, segments, textSize, iconSize, textColor,
            key.keyTextOffsetX, key.keyTextOffsetY, TextKeyboard.VerticalAlign.CENTER, textPaint,
        )
    }

    private fun drawSegmentsImpl(
        canvas: Canvas,
        segments: List<TextKeyboard.LabelSegment>,
        textSize: Float,
        iconSize: Int,
        textColor: Int,
        offsetX: Float,
        offsetY: Float,
        defaultVerticalAlign: TextKeyboard.VerticalAlign,
        paint: Paint,
    ) {
        if (segments.isEmpty()) return

        val richTextLines = segmentsToRichTextLines(segments)

        paint.apply {
            color = textColor
            this.textSize = textSize
            typeface = FontManager.getTypeface()
            clearShadowLayer()
        }

        val positionMode = when (defaultVerticalAlign) {
            TextKeyboard.VerticalAlign.TOP -> PositionMode.TOP
            TextKeyboard.VerticalAlign.BOTTOM -> PositionMode.BOTTOM
            TextKeyboard.VerticalAlign.JUSTIFY -> PositionMode.CENTER
            else -> PositionMode.CENTER
        }

        val vRoundCornerInset = (
            (key.roundCorner ?: keyboard.roundCorner)
                .takeIf { it > 0f }?.let { dp(it) } ?: 0f
            ) * 1 / 2f

        val (centerX, linePositions) = calculateTextPosition(
            richTextLines,
            offsetX,
            offsetY,
            positionMode,
            paint.fontMetrics,
            vRoundCornerInset,
            isDynamic = true,
        )

        drawRichText(canvas, richTextLines, centerX, linePositions, paint, offsetX, offsetY, defaultVerticalAlign, vRoundCornerInset, textSize, iconSize, textColor)
    }

    private fun segmentsToRichTextLines(segments: List<TextKeyboard.LabelSegment>): List<RichTextLine> {
        val lines = mutableListOf<RichTextLine>()
        var currentSegs = mutableListOf<StyledSegment>()

        fun buildLine(): RichTextLine {
            val maxScale = currentSegs.maxOfOrNull { it.scale ?: 1.0f } ?: 1.0f
            val text = currentSegs.joinToString("") { it.text }
            return RichTextLine(text, currentSegs.toList(), maxScale)
        }

        for (seg in segments) {
            val parts = seg.text.split("\n")
            for (i in parts.indices) {
                if (i > 0) {
                    lines.add(buildLine())
                    currentSegs = mutableListOf()
                }
                if (parts[i].isEmpty()) continue
                currentSegs.add(
                    StyledSegment(
                        text = parts[i],
                        colorKey = seg.color,
                        scale = seg.scale,
                        bold = seg.bold,
                        horizontalAlign = seg.align ?: TextKeyboard.Align.CENTER,
                        verticalAlign = seg.valign,
                    ),
                )
            }
        }
        lines.add(buildLine())
        return lines.ifEmpty { listOf(RichTextLine("", emptyList())) }
    }

    /**
     * 在绘制时解析颜色标识符，支持深色/浅色模式动态切换。
     * 优先作为主题色键通过 ColorManager 查找，回退为直接解析颜色值。
     */
    private fun resolveColor(
        spec: String,
        fallback: Int,
    ): Int = try {
        keyboardView.colorSource.getColor(spec)
    } catch (_: Exception) {
        try {
            Color.parseColor(if (spec.startsWith("#")) spec else "#$spec")
        } catch (_: Exception) {
            fallback
        }
    }

    private fun drawBackground(canvas: Canvas, k: Key) {
        val bg = k.getBackgroundDrawable() ?: return

        val uniform = k.roundCorner ?: keyboard.roundCorner
        fun r(value: Float?): Float = (value ?: uniform).takeIf { it > 0f } ?: 0f
        val tl = r(k.roundedCornerTopLeft)
        val tr = r(k.roundedCornerTopRight)
        val bl = r(k.roundedCornerBottomLeft)
        val br = r(k.roundedCornerBottomRight)

        val bounds = Rect(
            paddingLeft,
            paddingTop,
            width - paddingRight,
            height - paddingBottom,
        )

        drawKeyShadow(canvas, k, bounds, tl, tr, bl, br, uniform)

        if (bg is GradientDrawable) {
            if (tl == tr && tl == bl && tl == br && tl == uniform) {
                uniform.takeIf { it > 0f }?.let { bg.cornerRadius = dp(it) }
            } else {
                bg.cornerRadii = floatArrayOf(
                    dp(tl),
                    dp(tl),
                    dp(tr),
                    dp(tr),
                    dp(br),
                    dp(br),
                    dp(bl),
                    dp(bl),
                )
            }
            (k.keyBorder ?: keyboard.keyBorder).takeIf { it > 0 }?.let { bg.setStroke(dp(it), k.keyBorderColorValue) }
        }

        bg.bounds = bounds
        bg.draw(canvas)
    }

    private fun drawKeyShadow(
        canvas: Canvas,
        k: Key,
        bounds: Rect,
        tl: Float,
        tr: Float,
        bl: Float,
        br: Float,
        uniform: Float,
    ) {
        val radius = k.keyShadowRadius ?: keyboard.keyShadowRadius
        if (radius <= 0f) return
        val dir = k.keyShadowDirection ?: keyboard.keyShadowDirection ?: return
        if (dir.isEmpty()) return

        val color = keyboardView.colorSource.getColor("key_shadow_color")
        val shadowDp = dp(radius)
        val (dx, dy) = Keyboard.shadowDirectionToOffset(dir, shadowDp)

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).also {
            it.setShadowLayer(shadowDp, dx, dy, color)
            it.color = Color.argb(1, 0, 0, 0)
        }

        val shadowRect = RectF(bounds)

        if (tl == tr && tl == bl && tl == br && tl == uniform && uniform > 0f) {
            canvas.drawRoundRect(shadowRect, dp(uniform), dp(uniform), shadowPaint)
        } else {
            val radii = floatArrayOf(dp(tl), dp(tl), dp(tr), dp(tr), dp(br), dp(br), dp(bl), dp(bl))
            val path = Path().apply { addRoundRect(shadowRect, radii, Path.Direction.CW) }
            canvas.drawPath(path, shadowPaint)
        }
    }

    private fun calculateTextPosition(
        lines: List<RichTextLine>,
        offsetX: Float,
        offsetY: Float,
        mode: PositionMode,
        fontMetrics: Paint.FontMetrics,
        vRoundCornerInset: Float = 0f,
        isDynamic: Boolean = false,
    ): Pair<Float, List<Pair<Float, Float>>> {
        val baseLineHeight = fontMetrics.descent - fontMetrics.ascent

        val linePositions = mutableListOf<Pair<Float, Float>>()

        when (mode) {
            PositionMode.TOP -> {
                var currentY = paddingTop - fontMetrics.top + scaledSp(offsetY)
                lines.forEach { line ->
                    val height = baseLineHeight * line.maxScale
                    linePositions.add(Pair(currentY, height))
                    currentY += height
                }
            }

            PositionMode.BOTTOM -> {
                var currentY = height - paddingBottom - fontMetrics.bottom + scaledSp(offsetY)
                for (i in lines.indices.reversed()) {
                    val line = lines[i]
                    val lineHeight = baseLineHeight * line.maxScale
                    linePositions.add(Pair(currentY, lineHeight))
                    currentY -= lineHeight
                }
                linePositions.reverse()
            }

            PositionMode.CENTER -> {
                lines.map { baseLineHeight * it.maxScale }.sum().let { totalHeight ->
                    val centerY = (height - paddingTop - paddingBottom) / 2f + paddingTop
                    val adjustmentY = -(fontMetrics.ascent + fontMetrics.descent) / 2f
                    var currentY = centerY + adjustmentY + scaledSp(offsetY)
                    currentY -= (totalHeight - baseLineHeight) / 2

                    lines.forEach { line ->
                        val scale = line.maxScale
                        val height = baseLineHeight * scale
                        val lineY = currentY + (height - baseLineHeight) / 2
                        linePositions.add(Pair(lineY, height))
                        currentY += height
                    }
                }
            }
        }

        val centerX = (width - paddingLeft - paddingRight) / 2f + paddingLeft + scaledSp(offsetX)

        return Pair(centerX, linePositions)
    }

    private fun drawRichText(
        canvas: Canvas,
        lines: List<RichTextLine>,
        x: Float,
        linePositions: List<Pair<Float, Float>>,
        paint: Paint,
        offsetX: Float,
        offsetY: Float,
        defaultVerticalAlign: TextKeyboard.VerticalAlign,
        vRoundCornerInset: Float,
        baseTextSize: Float,
        iconSize: Int,
        textColor: Int,
    ) {
        paint.textAlign = Paint.Align.CENTER

        lines.forEachIndexed { index, line ->
            val (lineY, _) = linePositions[index]
            drawRichTextLine(canvas, line, x, lineY, paint, offsetX, offsetY, defaultVerticalAlign, vRoundCornerInset, baseTextSize, iconSize, textColor)
        }
    }

    private fun String.isCjkPunctuation(): Boolean {
        if (length != 1) return false
        val c = this[0]
        return c in '\u3000'..'\u303F' ||
            c in '\uFF00'..'\uFF0F' ||
            c in '\uFF1A'..'\uFF1F' ||
            c == '\u00B7'
    }

    private fun visualCenterCorrect(paint: Paint, text: String): Float {
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        val glyphCenter = paint.measureText(text) / 2f
        val visualCenter = bounds.width() / 2f + bounds.left.toFloat()
        return glyphCenter - visualCenter
    }

    private fun drawRichTextLine(
        canvas: Canvas,
        line: RichTextLine,
        x: Float,
        y: Float,
        basePaint: Paint,
        offsetX: Float,
        offsetY: Float,
        defaultVerticalAlign: TextKeyboard.VerticalAlign,
        vRoundCornerInset: Float,
        baseTextSize: Float,
        iconSize: Int,
        textColor: Int,
    ) {
        if (line.segments.isEmpty()) {
            basePaint.textAlign = Paint.Align.CENTER
            val displayText = line.text
            val cx = if (displayText.isCjkPunctuation()) {
                x + visualCenterCorrect(basePaint, displayText)
            } else {
                x
            }
            canvas.drawText(displayText, cx, y, basePaint)
            return
        }

        val fontMetrics = basePaint.fontMetrics
        val baseAscent = fontMetrics.ascent
        val baseDescent = fontMetrics.descent
        val baseTypeface = basePaint.typeface ?: Typeface.DEFAULT
        val boldTypeface = when (basePaint) {
            textPaint -> {
                if (cachedTextBoldBase !== baseTypeface) {
                    cachedTextBoldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
                    cachedTextBoldBase = baseTypeface
                }
                cachedTextBoldTypeface ?: Typeface.create(baseTypeface, Typeface.BOLD)
            }

            symbolPaint -> {
                if (cachedSymbolBoldBase !== baseTypeface) {
                    cachedSymbolBoldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)
                    cachedSymbolBoldBase = baseTypeface
                }
                cachedSymbolBoldTypeface ?: Typeface.create(baseTypeface, Typeface.BOLD)
            }

            else -> Typeface.create(baseTypeface, Typeface.BOLD)
        }

        val leftGroup = mutableListOf<StyledSegment>()
        val centerGroup = mutableListOf<StyledSegment>()
        val rightGroup = mutableListOf<StyledSegment>()
        val justifyGroup = mutableListOf<StyledSegment>()
        for (seg in line.segments) {
            when (seg.horizontalAlign) {
                TextKeyboard.Align.LEFT -> leftGroup.add(seg)
                TextKeyboard.Align.RIGHT -> rightGroup.add(seg)
                TextKeyboard.Align.JUSTIFY -> justifyGroup.add(seg)
                else -> centerGroup.add(seg)
            }
        }

        fun isIcon(seg: StyledSegment): Boolean = seg.text.startsWith("ic@")

        fun measureSegments(group: List<StyledSegment>): Float = group.sumOf { seg ->
            if (isIcon(seg)) {
                iconSize.toDouble()
            } else {
                val sz = seg.scale?.let { baseTextSize * it } ?: baseTextSize
                richTextPaint.textSize = sz
                richTextPaint.typeface = if (seg.bold) boldTypeface else baseTypeface
                richTextPaint.measureText(seg.text).toDouble()
            }
        }.toFloat()

        val leftWidth = measureSegments(leftGroup)
        val centerWidth = measureSegments(centerGroup)
        val rightWidth = measureSegments(rightGroup)

        val paddedLeft = paddingLeft.toFloat() + scaledSp(offsetX) + vRoundCornerInset
        val paddedRight = (width - paddingRight).toFloat() + scaledSp(offsetX) - vRoundCornerInset

        val leftStart = paddedLeft
        val rightStart = paddedRight - rightWidth
        val centerCjkCorrect = if (centerGroup.size == 1) {
            val displayText = centerGroup[0].text
            if (displayText.isCjkPunctuation()) visualCenterCorrect(basePaint, displayText) else 0f
        } else {
            0f
        }
        val centerStart = paddedLeft + (paddedRight - paddedLeft - centerWidth) / 2f + centerCjkCorrect

        fun drawGroup(group: List<StyledSegment>, startX: Float, gap: Float = 0f) {
            var currentX = startX
            val justifyCount = group.count {
                (it.verticalAlign ?: defaultVerticalAlign) == TextKeyboard.VerticalAlign.JUSTIFY
            }
            var justifyIndex = 0
            group.forEach { seg ->
                val effectiveValign = seg.verticalAlign ?: defaultVerticalAlign

                if (isIcon(seg)) {
                    val cmdName = seg.text.replace("ic@", "cmd_")
                    val halfIcon = iconSize / 2f
                    val centerY = when (effectiveValign) {
                        TextKeyboard.VerticalAlign.TOP -> paddingTop + vRoundCornerInset + iconSize / 2f + scaledSp(offsetY)

                        TextKeyboard.VerticalAlign.BOTTOM -> height - paddingBottom - vRoundCornerInset - iconSize / 2f + scaledSp(offsetY)

                        TextKeyboard.VerticalAlign.JUSTIFY -> {
                            val top = paddingTop + vRoundCornerInset
                            val bottom = height - paddingBottom - vRoundCornerInset
                            val available = (bottom - top).coerceAtLeast(0f)
                            val portion = available / justifyCount
                            top + portion * justifyIndex + portion / 2f + scaledSp(offsetY)
                        }

                        TextKeyboard.VerticalAlign.CENTER ->
                            (height - paddingTop - paddingBottom) / 2f + paddingTop + scaledSp(offsetY)
                    }
                    if (effectiveValign == TextKeyboard.VerticalAlign.JUSTIFY) justifyIndex++
                    drawIconAt(canvas, cmdName, iconSize, textColor, currentX + halfIcon, centerY)
                    currentX += iconSize + gap
                } else {
                    richTextPaint.color = basePaint.color
                    richTextPaint.textSize = baseTextSize
                    richTextPaint.typeface = basePaint.typeface
                    richTextPaint.textAlign = Paint.Align.LEFT

                    seg.colorKey?.let { richTextPaint.color = resolveColor(it, basePaint.color) }

                    val scale = seg.scale ?: 1f
                    richTextPaint.textSize = baseTextSize * scale
                    val sa = baseAscent * scale
                    val sd = baseDescent * scale

                    val adjustedY = when (seg.verticalAlign) {
                        null -> when (defaultVerticalAlign) {
                            TextKeyboard.VerticalAlign.TOP -> y + vRoundCornerInset + fontMetrics.top - sa

                            TextKeyboard.VerticalAlign.BOTTOM -> y - vRoundCornerInset + fontMetrics.bottom - sd

                            TextKeyboard.VerticalAlign.JUSTIFY -> {
                                val top = paddingTop + vRoundCornerInset
                                val bottom = height - paddingBottom - vRoundCornerInset
                                val available = (bottom - top).coerceAtLeast(0f)
                                val portion = available / justifyCount
                                val segHeight = sd - sa
                                val centerY = top + portion * justifyIndex + (portion - segHeight) / 2f
                                centerY - (sa + sd) / 2f + scaledSp(offsetY)
                            }

                            else -> y + (baseAscent + baseDescent - sa - sd) / 2
                        }

                        TextKeyboard.VerticalAlign.TOP -> paddingTop + vRoundCornerInset - sa + scaledSp(offsetY)

                        TextKeyboard.VerticalAlign.BOTTOM -> height - paddingBottom - vRoundCornerInset - sd + scaledSp(offsetY)

                        TextKeyboard.VerticalAlign.JUSTIFY -> {
                            val top = paddingTop + vRoundCornerInset
                            val bottom = height - paddingBottom - vRoundCornerInset
                            val available = (bottom - top).coerceAtLeast(0f)
                            val portion = available / justifyCount
                            val segHeight = sd - sa
                            val centerY = top + portion * justifyIndex + (portion - segHeight) / 2f
                            centerY - (sa + sd) / 2f + scaledSp(offsetY)
                        }

                        TextKeyboard.VerticalAlign.CENTER ->
                            (height - paddingTop - paddingBottom) / 2f + paddingTop - (sa + sd) / 2f + scaledSp(offsetY)
                    }

                    if (seg.verticalAlign == TextKeyboard.VerticalAlign.JUSTIFY ||
                        (seg.verticalAlign == null && defaultVerticalAlign == TextKeyboard.VerticalAlign.JUSTIFY)
                    ) {
                        justifyIndex++
                    }

                    if (seg.bold) {
                        richTextPaint.typeface = boldTypeface
                    }

                    canvas.drawText(seg.text, currentX, adjustedY, richTextPaint)
                    currentX += richTextPaint.measureText(seg.text) + gap
                }
            }
        }

        val spareStart = paddedLeft + leftWidth
        val spareEnd = paddedRight - rightWidth
        if (justifyGroup.isNotEmpty()) {
            val available = spareEnd - spareStart
            val portion = available / justifyGroup.size
            justifyGroup.forEachIndexed { i, seg ->
                val segWidth = if (isIcon(seg)) {
                    iconSize.toFloat()
                } else {
                    val sz = seg.scale?.let { baseTextSize * it } ?: baseTextSize
                    richTextPaint.textSize = sz
                    richTextPaint.typeface = if (seg.bold) boldTypeface else baseTypeface
                    richTextPaint.measureText(seg.text)
                }
                val segStartX = spareStart + portion * i + (portion - segWidth) / 2f
                drawGroup(listOf(seg), segStartX)
            }
        }

        drawGroup(leftGroup, leftStart)
        drawGroup(centerGroup, centerStart)
        drawGroup(rightGroup, rightStart)
    }

    private fun drawIconAt(
        canvas: Canvas,
        cmdName: String,
        size: Int,
        color: Int,
        centerX: Float,
        centerY: Float,
    ) {
        val halfSize = size / 2

        val icon = iconCache[cmdName] ?: IconicsDrawable(context, cmdName).apply {
            respectFontBounds = false
            sizePx = size
            iconOffsetYPx = 2
        }.also { iconCache.put(cmdName, it) }

        icon.colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)

        icon.setBounds(
            (centerX - halfSize).toInt(),
            (centerY - halfSize).toInt(),
            (centerX + halfSize).toInt(),
            (centerY + halfSize).toInt(),
        )
        icon.draw(canvas)
    }
}

private const val SCHEMA_NAME = "schema_name"

/**
 * 样式分段：存储一段文本及其样式。
 * colorKey 存储原始颜色标识符（主题键名或十六进制值），在绘制时解析以支持深色/浅色模式切换。
 */
private data class StyledSegment(
    val text: String,
    val colorKey: String?,
    val scale: Float?,
    val bold: Boolean,
    val horizontalAlign: com.carlson.lyraime.data.theme.model.TextKeyboard.Align = com.carlson.lyraime.data.theme.model.TextKeyboard.Align.CENTER,
    val verticalAlign: com.carlson.lyraime.data.theme.model.TextKeyboard.VerticalAlign? = null,
)

private data class RichTextLine(
    val text: String,
    val segments: List<StyledSegment>,
    val maxScale: Float = 1.0f,
)

private enum class PositionMode { TOP, CENTER, BOTTOM }
