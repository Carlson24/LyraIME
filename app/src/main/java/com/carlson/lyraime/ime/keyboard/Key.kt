/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.graphics.drawable.Drawable
import android.view.KeyEvent
import androidx.annotation.ColorInt
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.ResolvedKeyColors
import com.carlson.lyraime.data.theme.RuntimeThemeColorSource
import com.carlson.lyraime.data.theme.ThemeColorSource
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.util.ResettableLazy
import splitties.bitflags.hasFlag

/** [鍵盤][Keyboard]中的各個按鍵，包含單擊、長按、滑動等多種[事件][KeyAction]  */
class Key(
    private val parent: Keyboard,
    initialConfig: TextKeyboard.TextKey? = null,
    private val colorSource: ThemeColorSource = RuntimeThemeColorSource,
) {
    private var selfConfig: TextKeyboard.TextKey? = initialConfig

    var index: Int = -1

    val configuredStyle: String
        get() = selfConfig?.style.orEmpty()

    val configuredClick: ActionValue?
        get() = selfConfig?.actions?.click

    private fun resolveColors(config: TextKeyboard.TextKey?): ResolvedKeyColors = runCatching {
        colorSource.resolveKeyStyle(
            config?.style.orEmpty(),
            config?.actions?.click,
        )
    }.getOrElse { colorSource.resolveKeyStyle("default") }

    private var resolvedKeyColors: ResolvedKeyColors = resolveColors(initialConfig)

    var keyActions: Map<KeyBehavior, KeyAction> =
        buildMap {
            selfConfig?.actions?.toBehaviorMap()?.forEach { (behavior, value) ->
                put(behavior, KeyActionManager.getAction(value))
            }
        }
        private set
    var edgeFlags = 0
    private var sendBindings: Boolean

    var isPressed = false
        private set
    var isOn = false
        private set

    var x = 0
    var y = 0

    var width = 0
    var height = 0
    var gap = 0
    var row = 0
    var column = 0
    var layoutColumn = 0

    var extraWidthLeft = 0
    var extraWidthRight = 0

    var label = selfConfig?.label ?: emptyList()
        private set
    var asciiLabel = selfConfig?.asciiLabel ?: emptyList()
        private set
    var labelSymbol = selfConfig?.labelSymbol ?: emptyList()
        private set
    var hint: List<TextKeyboard.LabelSegment> = selfConfig?.hint ?: emptyList()
        private set
    var dynamicTarget: String? = selfConfig?.dynamic?.takeIf { it.isNotEmpty() }
        private set
    var popup: List<ActionValue> = selfConfig?.popup ?: emptyList()
        private set

    var keyTextSize: Float = selfConfig?.fonts?.key ?: 0f
        private set
    var symbolTextSize: Float = selfConfig?.fonts?.symbol ?: 0f
        private set
    var hintTextSize: Float = selfConfig?.fonts?.hint ?: 0f
        private set
    var roundCorner: Float? = selfConfig?.roundCorner?.all?.takeIf { it >= 0 }
        private set
    var roundedCornerTopLeft: Float? = selfConfig?.roundCorner?.topLeft
        private set
    var roundedCornerTopRight: Float? = selfConfig?.roundCorner?.topRight
        private set
    var roundedCornerBottomLeft: Float? = selfConfig?.roundCorner?.bottomLeft
        private set
    var roundedCornerBottomRight: Float? = selfConfig?.roundCorner?.bottomRight
        private set
    var keyBorder: Int? = selfConfig?.border?.width?.takeIf { it >= 0 }
        private set
    var keyBorderColor: String? = selfConfig?.border?.color?.takeIf { it.isNotEmpty() }
        private set
    var keyShadowRadius: Float? = selfConfig?.shadow?.radius?.takeIf { it >= 0f }
        private set
    var keyShadowDirection: List<String>? = selfConfig?.shadow?.direction
        private set
    var keyTextOffsetX = 0f
        get() = field + keyOffsetX
    var keyTextOffsetY = 0f
        get() = field + keyOffsetY
    var keySymbolOffsetX = 0f
        get() = field + keyOffsetX
    var keySymbolOffsetY = 0f
        get() = field + keyOffsetY
    var keyHintOffsetX = 0f
        get() = field + keyOffsetX
    var keyHintOffsetY = 0f
        get() = field + keyOffsetY
    var keyPressOffsetX = 0f
    var keyPressOffsetY = 0f

    // get color from key customization or fall back to the resolved key style role
    private fun getColor(
        src: TextKeyboard.TextKey.() -> String,
        fallback: String,
    ): Int = selfConfig?.let {
        runCatching { colorSource.getColor(src(it)) }.getOrNull()
    } ?: colorSource.getColor(fallback)

    // get color from common color schemes or just fallback to default color
    private fun getColor(
        key: String,
        @ColorInt default: Int,
    ): Int = runCatching { colorSource.getColor(key) }.getOrDefault(default)

    private fun getDrawable(
        src: TextKeyboard.TextKey.() -> String,
        fallback: String,
    ) = selfConfig?.let {
        if (src(it).isEmpty()) null else runCatching { colorSource.getDrawable(src(it)) }.getOrNull()
    } ?: colorSource.getDrawable(fallback)

    private val keyBackgroundDelegate = ResettableLazy { getDrawable({ keyBackColor }, resolvedKeyColors.back) }
    private val keyBackground: Drawable? by keyBackgroundDelegate
    private val offKeyBackgroundDelegate = ResettableLazy { colorSource.getDrawable(resolvedKeyColors.offBack) }
    private val offKeyBackground: Drawable? by offKeyBackgroundDelegate
    private val onKeyBackgroundDelegate = ResettableLazy { colorSource.getDrawable(resolvedKeyColors.onBack) }
    private val onKeyBackground: Drawable? by onKeyBackgroundDelegate

    private val keyTextColorDelegate = ResettableLazy { getColor({ keyTextColor }, resolvedKeyColors.text) }
    private val keyTextColor: Int by keyTextColorDelegate
    private val offKeyTextColorDelegate = ResettableLazy { getColor(resolvedKeyColors.offText, keyTextColor) }
    private val offKeyTextColor: Int by offKeyTextColorDelegate
    private val onKeyTextColorDelegate = ResettableLazy { getColor(resolvedKeyColors.onText, keyTextColor) }
    private val onKeyTextColor: Int by onKeyTextColorDelegate
    private val keySymbolColorDelegate = ResettableLazy { getColor({ keySymbolColor }, resolvedKeyColors.symbol) }
    private val keySymbolColor: Int by keySymbolColorDelegate
    private val offKeySymbolColorDelegate = ResettableLazy { getColor(resolvedKeyColors.offSymbol, keySymbolColor) }
    private val offKeySymbolColor: Int by offKeySymbolColorDelegate
    private val onKeySymbolColorDelegate = ResettableLazy { getColor(resolvedKeyColors.onSymbol, keySymbolColor) }
    private val onKeySymbolColor: Int by onKeySymbolColorDelegate
    private val hlKeyBackgroundDelegate = ResettableLazy { getDrawable({ hlKeyBackColor }, resolvedKeyColors.pressedBack) }
    private val hlKeyBackground: Drawable? by hlKeyBackgroundDelegate
    private val hlOffKeyBackgroundDelegate = ResettableLazy { colorSource.getDrawable("hilited_off_key_back_color") }
    private val hlOffKeyBackground: Drawable? by hlOffKeyBackgroundDelegate
    private val hlOnKeyBackgroundDelegate = ResettableLazy { colorSource.getDrawable("hilited_on_key_back_color") }
    private val hlOnKeyBackground: Drawable? by hlOnKeyBackgroundDelegate
    private val hlKeyTextColorDelegate = ResettableLazy { getColor({ hlKeyTextColor }, resolvedKeyColors.pressedText) }
    private val hlKeyTextColor: Int by hlKeyTextColorDelegate
    private val hlOffKeyTextColorDelegate = ResettableLazy { getColor("hilited_off_key_text_color", hlKeyTextColor) }
    private val hlOffKeyTextColor: Int by hlOffKeyTextColorDelegate
    private val hlOnKeyTextColorDelegate = ResettableLazy { getColor("hilited_on_key_text_color", hlKeyTextColor) }
    private val hlOnKeyTextColor: Int by hlOnKeyTextColorDelegate
    private val hlKeySymbolColorDelegate = ResettableLazy { getColor({ hlKeySymbolColor }, resolvedKeyColors.pressedSymbol) }
    private val hlKeySymbolColor: Int by hlKeySymbolColorDelegate
    private val hlOffKeySymbolColorDelegate = ResettableLazy { getColor("hilited_off_key_symbol_color", hlKeySymbolColor) }
    private val hlOffKeySymbolColor: Int by hlOffKeySymbolColorDelegate
    private val hlOnKeySymbolColorDelegate = ResettableLazy { getColor("hilited_on_key_symbol_color", hlKeySymbolColor) }
    private val hlOnKeySymbolColor: Int by hlOnKeySymbolColorDelegate

    private val keyBorderColorDelegate = ResettableLazy {
        val perKey = keyBorderColor
        if (perKey != null) {
            runCatching { colorSource.getColor(perKey) }.getOrDefault(
                getColor(resolvedKeyColors.border, colorSource.getColor("key_border_color")),
            )
        } else {
            getColor(resolvedKeyColors.border, colorSource.getColor("key_border_color"))
        }
    }
    val keyBorderColorValue: Int by keyBorderColorDelegate

    fun invalidateColors() {
        resolvedKeyColors = resolveColors(selfConfig)
        keyBackgroundDelegate.invalidate()
        offKeyBackgroundDelegate.invalidate()
        onKeyBackgroundDelegate.invalidate()
        keyTextColorDelegate.invalidate()
        offKeyTextColorDelegate.invalidate()
        onKeyTextColorDelegate.invalidate()
        keySymbolColorDelegate.invalidate()
        offKeySymbolColorDelegate.invalidate()
        onKeySymbolColorDelegate.invalidate()
        hlKeyBackgroundDelegate.invalidate()
        hlOffKeyBackgroundDelegate.invalidate()
        hlOnKeyBackgroundDelegate.invalidate()
        hlKeyTextColorDelegate.invalidate()
        hlOffKeyTextColorDelegate.invalidate()
        hlOnKeyTextColorDelegate.invalidate()
        hlKeySymbolColorDelegate.invalidate()
        hlOffKeySymbolColorDelegate.invalidate()
        hlOnKeySymbolColorDelegate.invalidate()
        keyBorderColorDelegate.invalidate()
    }

    fun firstNonZero(a: Float, b: Float, c: Float): Float = if (a != 0f) {
        a
    } else if (b != 0f) {
        b
    } else {
        c
    }

    fun needsRefresh(newConfig: TextKeyboard.TextKey): Boolean = selfConfig != newConfig

    fun refreshFromConfig(
        newConfig: TextKeyboard.TextKey,
        keyboardConfig: TextKeyboard,
        themeGeneralStyle: GeneralStyle,
    ) {
        selfConfig = newConfig
        resolvedKeyColors = resolveColors(newConfig)
        label = newConfig.label
        asciiLabel = newConfig.asciiLabel
        labelSymbol = newConfig.labelSymbol
        hint = newConfig.hint
        dynamicTarget = newConfig.dynamic.takeIf { it.isNotEmpty() }
        popup = newConfig.popup
        keyTextSize = newConfig.fonts.key
        symbolTextSize = newConfig.fonts.symbol
        hintTextSize = newConfig.fonts.hint
        roundCorner = newConfig.roundCorner.all.takeIf { it >= 0f }
        roundedCornerTopLeft = newConfig.roundCorner.topLeft
        roundedCornerTopRight = newConfig.roundCorner.topRight
        roundedCornerBottomLeft = newConfig.roundCorner.bottomLeft
        roundedCornerBottomRight = newConfig.roundCorner.bottomRight
        keyBorder = newConfig.border.width.takeIf { it >= 0 }
        keyBorderColor = newConfig.border.color.takeIf { it.isNotEmpty() }
        keyShadowRadius = newConfig.shadow.radius.takeIf { it >= 0f }
        keyShadowDirection = newConfig.shadow.direction
        keyActions = buildMap {
            newConfig.actions.toBehaviorMap().forEach { (behavior, value) ->
                put(behavior, KeyActionManager.getAction(value))
            }
        }
        val behaviorKeys = newConfig.actions.toBehaviorMap().keys
        val hasStateDependentBehavior = behaviorKeys.any { it < KeyBehavior.COMBO }
        sendBindings = newConfig.sendBindings || hasStateDependentBehavior

        keyTextOffsetX = firstNonZero(newConfig.offset.text.x, keyboardConfig.offset.text.x, themeGeneralStyle.offset.text.x)
        keyTextOffsetY = firstNonZero(newConfig.offset.text.y, keyboardConfig.offset.text.y, themeGeneralStyle.offset.text.y)
        keySymbolOffsetX = firstNonZero(newConfig.offset.symbol.x, keyboardConfig.offset.symbol.x, themeGeneralStyle.offset.symbol.x)
        keySymbolOffsetY = firstNonZero(newConfig.offset.symbol.y, keyboardConfig.offset.symbol.y, themeGeneralStyle.offset.symbol.y)
        keyHintOffsetX = firstNonZero(newConfig.offset.hint.x, keyboardConfig.offset.hint.x, themeGeneralStyle.offset.hint.x)
        keyHintOffsetY = firstNonZero(newConfig.offset.hint.y, keyboardConfig.offset.hint.y, themeGeneralStyle.offset.hint.y)
        keyPressOffsetX = firstNonZero(newConfig.offset.press.x, keyboardConfig.offset.press.x, themeGeneralStyle.offset.press.x)
        keyPressOffsetY = firstNonZero(newConfig.offset.press.y, keyboardConfig.offset.press.y, themeGeneralStyle.offset.press.y)

        invalidateColors()
    }

    init {
        val config = selfConfig
        if (config != null) {
            val hasStateDependentBehavior = config.actions.toBehaviorMap().keys.any { it < KeyBehavior.COMBO }
            if (hasStateDependentBehavior) parent.appearanceStateKeys.add(this)
            sendBindings = config.sendBindings || hasStateDependentBehavior
        } else {
            sendBindings = true
        }
        parent.setModifierKey(this.code, this)
    }

    fun setOn(on: Boolean): Boolean {
        isOn = if (on && isOn) false else on
        return isOn
    }

    private val keyOffsetX: Float
        get() = if (isPressed) keyPressOffsetX else 0f
    private val keyOffsetY: Float
        get() = if (isPressed) keyPressOffsetY else 0f

    /**
     * Informs the key that it has been pressed, in case it needs to change its appearance or state.
     *
     * @see .onReleased
     */
    fun onPressed() {
        isPressed = true
    }

    /**
     * Changes the pressed state of the key. If it is a sticky key, it will also change the toggled
     * state of the key if the finger was release inside.
     *
     * @see .onPressed
     */
    fun onReleased() {
        isPressed = false
        if (click?.isSticky == true) isOn = !isOn
    }

    /**
     * Detects if a point falls inside this key.
     *
     * @param x the x-coordinate of the point
     * @param y the y-coordinate of the point
     * @return whether or not the point falls inside the key. If the key is attached to an edge, it
     * will assume that all points between the key and the edge are considered to be inside the
     * key.
     */
    fun isInside(
        x: Int,
        y: Int,
    ): Boolean {
        val leftEdge = edgeFlags and Keyboard.EDGE_LEFT > 0
        val rightEdge = edgeFlags and Keyboard.EDGE_RIGHT > 0
        val topEdge = edgeFlags and Keyboard.EDGE_TOP > 0
        val bottomEdge = edgeFlags and Keyboard.EDGE_BOTTOM > 0
        return (
            (x >= this.x || (leftEdge && x <= this.x + width)) &&
                (x < this.x + width || (rightEdge && x >= this.x)) &&
                (y >= this.y || (topEdge && y <= this.y + height)) &&
                (y < this.y + height || (bottomEdge && y >= this.y))
            )
    }

    /**
     * Returns the square of the distance between the center of the key and the given point.
     *
     * @param x the x-coordinate of the point
     * @param y the y-coordinate of the point
     * @return the square of the distance of the point from the center of the key
     */
    fun squaredDistanceFrom(
        x: Int,
        y: Int,
    ): Int {
        val xDist = this.x + width / 2 - x
        val yDist = this.y + height / 2 - y
        return xDist * xDist + yDist * yDist
    }

    val isShift: Boolean
        get() = this.code == KeyEvent.KEYCODE_SHIFT_LEFT || this.code == KeyEvent.KEYCODE_SHIFT_RIGHT

    /**
     * @param behavior 同文按键模式（点击/长按/滑动）
     * @return
     */
    fun sendBindings(behavior: KeyBehavior): Boolean = keyActions[behavior]?.takeIf { behavior != KeyBehavior.CLICK } != null || checkKeyAction(sendBindings) != null

    private val keyAction: KeyAction?
        get() = checkKeyAction() ?: click

    val click: KeyAction?
        get() = keyActions[KeyBehavior.CLICK]
    val longClick: KeyAction?
        get() = keyActions[KeyBehavior.LONG_CLICK]

    fun hasAction(behavior: KeyBehavior): Boolean = keyActions[behavior] != null

    fun getAction(behavior: KeyBehavior): KeyAction? = keyActions[behavior]?.takeIf { behavior != KeyBehavior.CLICK } ?: checkKeyAction(sendBindings) ?: click

    private fun checkKeyAction(): KeyAction? {
        val asciiMode = RimeDaemon.isAsciiMode
        val paging = RimeDaemon.isPaging
        val hasMenu = RimeDaemon.hasMenu
        val composing = RimeDaemon.isComposing
        return keyActions[KeyBehavior.ASCII].takeIf { asciiMode }
            ?: keyActions[KeyBehavior.PAGING]?.takeIf { paging }
            ?: keyActions[KeyBehavior.HAS_MENU]?.takeIf { hasMenu }
            ?: keyActions[KeyBehavior.COMPOSING]?.takeIf { composing }
    }

    private fun checkKeyAction(sendBindings: Boolean): KeyAction? = checkKeyAction().takeIf { sendBindings }

    val code: Int
        get() = click?.code ?: KeyEvent.KEYCODE_UNKNOWN

    fun getCode(behavior: KeyBehavior): Int = getAction(behavior)?.code ?: KeyEvent.KEYCODE_UNKNOWN

    fun getLabel(): String = getLabelSegments().joinToString("") { it.text }

    fun getLabelSegments(): List<TextKeyboard.LabelSegment> {
        // 1) Double-click on-state labels
        if (isOn && hasAction(KeyBehavior.DOUBLE_CLICK)) {
            return keyActions[KeyBehavior.DOUBLE_CLICK]!!.getLabelSegments(parent)
        }

        // 2) "enter_labels" special label — always shown regardless of mode
        if (checkKeyAction() == null && label.firstOrNull()?.text == "enter_labels") {
            return listOf(label.first())
        }

        // 3) Layout-level label. In ASCII mode only the layout ascii_label overrides;
        //    otherwise fall through so the action label (ascii_label / states / keycode
        //    display label) is used.
        if (checkKeyAction() == null) {
            val isAscii = RimeDaemon.isAsciiMode
            if (isAscii) {
                if (asciiLabel.any { it.text.isNotEmpty() }) return asciiLabel
            } else if (label.any { it.text.isNotEmpty() }) {
                return label
            }
        }

        // 4) Action label
        val actionSegments = keyAction?.getLabelSegments(parent) ?: emptyList()
        val actionText = actionSegments.joinToString("") { it.text }

        // 5) Merge layout label styling with the resolved action text, so styled placeholder
        //    keys like `key { label = { text = "", color = "red" }, actions = { click = "Space" } }` keep working
        val layoutLabel = label
        if (layoutLabel.isNotEmpty()) {
            return when {
                layoutLabel.any { it.text.isNotEmpty() } ->
                    if (actionText.isNotEmpty() && layoutLabel.none { it.text == actionText }) {
                        listOf(layoutLabel.first().copy(text = actionText))
                    } else {
                        layoutLabel
                    }

                actionText.isNotEmpty() -> layoutLabel.map { if (it.text.isEmpty()) it.copy(text = actionText) else it }

                else -> emptyList()
            }
        }
        return actionSegments
    }

    fun getPreviewText(behavior: KeyBehavior): String = when (behavior) {
        KeyBehavior.CLICK -> keyAction?.getPreview(parent) ?: ""
        else -> getAction(behavior)?.getPreview(parent) ?: ""
    }

    val symbolLabel: List<TextKeyboard.LabelSegment>
        get() = labelSymbol.ifEmpty {
            val segments = longClick?.getLabelSegments(parent)
                ?: keyActions[KeyBehavior.DOUBLE_CLICK]?.getLabelSegments(parent)
                ?: emptyList()
            segments.takeIf { list -> list.any { it.text.isNotEmpty() } } ?: emptyList()
        }

    private val appearanceType: Int
        get() {
            return when {
                (click?.isModifierKey == true && parent.modifier.hasFlag(click!!.modifierKeyOnMask)) || isOn -> 2
                click?.isSticky == true || click?.isFunctional == true -> 1
                else -> 0
            }
        }

    fun getBackgroundDrawable(): Drawable? = when (appearanceType) {
        2 -> if (isPressed) hlOnKeyBackground else onKeyBackground

        1 -> {
            if (isPressed) {
                hlOffKeyBackground ?: hlKeyBackground
            } else {
                selfConfig?.keyBackColor.takeIf { !it.isNullOrEmpty() }?.let { keyBackground }
                    ?: (offKeyBackground ?: keyBackground)
            }
        }

        else -> if (isPressed) hlKeyBackground else keyBackground
    }

    fun getTextColor(): Int = when (appearanceType) {
        2 -> if (isPressed) hlOnKeyTextColor else onKeyTextColor
        1 -> if (isPressed) hlOffKeyTextColor else getColor(selfConfig?.keyTextColor ?: "", offKeyTextColor)
        else -> if (isPressed) hlKeyTextColor else keyTextColor
    }

    fun getSymbolColor(): Int = when (appearanceType) {
        2 -> if (isPressed) hlOnKeySymbolColor else onKeySymbolColor
        1 -> if (isPressed) hlOffKeySymbolColor else offKeySymbolColor
        else -> if (isPressed) hlKeySymbolColor else keySymbolColor
    }
}

private const val ICON_PREFIX = "ic@"

val String.isIconFont: Boolean
    get() = startsWith(ICON_PREFIX) || contains("'$ICON_PREFIX")

fun String.toIconName(): String = replace(ICON_PREFIX, "cmd_")

enum class HorizontalAlign { LEFT, CENTER, RIGHT }

sealed class LabelSegment {
    abstract val align: HorizontalAlign
    data class Icon(val cmdName: String, override val align: HorizontalAlign = HorizontalAlign.CENTER) : LabelSegment()
    data class Text(val content: String, override val align: HorizontalAlign = HorizontalAlign.CENTER) : LabelSegment()
}

fun String.parseLabelSegments(): List<LabelSegment> {
    val segments = mutableListOf<LabelSegment>()
    val sb = StringBuilder()
    var i = 0

    while (i < length) {
        if (this[i] == '\'' && i + ICON_PREFIX.length + 1 < length &&
            this.substring(i + 1).startsWith(ICON_PREFIX)
        ) {
            val closeIdx = this.indexOf('\'', i + 1)
            if (closeIdx > i) {
                if (sb.isNotEmpty()) {
                    segments.add(LabelSegment.Text(sb.toString()))
                    sb.clear()
                }
                val iconName = this.substring(i + 1 + ICON_PREFIX.length, closeIdx)
                segments.add(LabelSegment.Icon("cmd_$iconName"))
                i = closeIdx + 1
                continue
            }
        }
        sb.append(this[i])
        i++
    }
    if (sb.isNotEmpty()) {
        val text = sb.toString()
        if (segments.isEmpty() && text.startsWith(ICON_PREFIX)) {
            segments.add(LabelSegment.Icon(text.toIconName()))
        } else {
            segments.add(LabelSegment.Text(text))
        }
    }
    if (segments.isEmpty()) {
        return if (startsWith(ICON_PREFIX)) {
            listOf(LabelSegment.Icon(toIconName()))
        } else {
            listOf(LabelSegment.Text(this))
        }
    }
    return segments
}
