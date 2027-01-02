/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.view.KeyEvent
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.TextKeyboard

/** [按鍵][Key]的各種事件（單擊、長按、滑動等）  */
class KeyAction(
    val actionValue: ActionValue,
) {
    constructor(token: String) : this(ActionValue.Direct(token))

    var code = 0
        private set
    var modifier = 0
        private set
    var command: String = ""
        private set
    var option: String = ""
        private set
    var select: String = ""
        private set
    var toggle: String = ""
        private set
    var commit: String = ""
        private set
    var shiftLock: String = ""
        private set
    var isFunctional = false
        private set
    var isRepeatable = false
        private set
    var isSticky = false
        private set
    var isSlideCursor = false
        private set
    var isSlideDelete = false
        private set
    var sequence: List<ActionValue> = emptyList()
        private set

    val isModifierKey: Boolean
        // Trime把function键消费掉了，因此键盘只处理function键以外的修饰键
        get() = KeyEvent.isModifierKey(this.code) && this.code != KeyEvent.KEYCODE_FUNCTION

    val isShiftLock: Boolean
        get() =
            when (shiftLock) {
                "long" -> false

                // 长按锁定
                "click" -> true

                // 点击锁定
                "ascii_long" -> !(rime?.run { statusCached.isAsciiMode } ?: false)

                // 英文长按锁定，中文点击锁定
                else -> false
            }

    val modifierKeyOnMask: Int
        get() = getModifierKeyOnMask(this.code)

    private var text: String = ""
    private var label: List<TextKeyboard.LabelSegment> = emptyList()
    private var asciiLabel: List<TextKeyboard.LabelSegment> = emptyList()
    private var preview: String? = null
    private var states: List<String> = listOf()
    var popupLabel: String = ""
        private set

    private val rime get() = RimeDaemon.getFirstSessionOrNull()

    private fun isRimeAsciiMode(): Boolean = rime?.run { statusCached.isAsciiMode } ?: false

    // 获取空格键的schemaName，处理初始化时可能为空的情况
    private fun getSpaceKeySchemaName(): String = rime?.run {
        statusCached.schemaName.ifEmpty {
            // 如果schemaName为空，尝试使用schemaId作为显示名称
            schemaCached.schemaId.takeIf { it.isNotEmpty() && it != ".default" } ?: ""
        }
    }?.takeIf { it.isNotEmpty() } ?: "Rime"

    private fun adjustCase(
        str: String,
        keyboard: Keyboard,
    ): String {
        val upper = keyboard.isShifted || (!isRimeAsciiMode() && keyboard.isLabelUppercase)
        return if (str.length == 1 && upper) {
            str.uppercase()
        } else {
            str
        }
    }

    private fun adjustCase(
        segments: List<TextKeyboard.LabelSegment>,
        keyboard: Keyboard,
    ): List<TextKeyboard.LabelSegment> {
        val upper = keyboard.isShifted || (!isRimeAsciiMode() && keyboard.isLabelUppercase)
        return if (upper) {
            segments.map { seg -> if (seg.text.length == 1) seg.copy(text = seg.text.uppercase()) else seg }
        } else {
            segments
        }
    }

    fun getLabel(keyboard: Keyboard): String = getLabelSegments(keyboard).joinToString("") { it.text }

    fun getLabelSegments(keyboard: Keyboard): List<TextKeyboard.LabelSegment> {
        if (states.isNotEmpty() && toggle.isNotEmpty()) {
            val toggled = rime?.run { getRuntimeOption(toggle) } ?: false
            return listOf(TextKeyboard.LabelSegment(text = states[if (toggled) 1 else 0]))
        }
        if (asciiLabel.any { it.text.isNotEmpty() } && isRimeAsciiMode()) {
            return asciiLabel
        }
        // 仅在为空格键且 label 为空时才去查询 schema 名称，先检查键码以减少无谓计算
        val displayLabel = if (code == KeyEvent.KEYCODE_SPACE && label.none { it.text.isNotEmpty() }) {
            listOf(TextKeyboard.LabelSegment(text = getSpaceKeySchemaName()))
        } else {
            label
        }
        return adjustCase(displayLabel, keyboard)
    }

    fun getText(keyboard: Keyboard): String = if (text.isNotEmpty()) {
        adjustCase(text, keyboard)
    } else if (keyboard.isShifted && code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z && modifier == 0) {
        adjustCase(label.joinToString("") { it.text }, keyboard)
    } else {
        text
    }

    fun getPreview(keyboard: Keyboard): String = preview ?: getLabel(keyboard)

    private fun applySpec(spec: ActionSpec) {
        command = spec.command
        option = spec.option
        select = spec.select
        toggle = spec.toggle
        label = spec.label
        asciiLabel = spec.asciiLabel
        popupLabel = spec.popupLabel
        preview = spec.preview
        shiftLock = spec.shiftLock
        commit = spec.commit
        text = spec.text
        sequence = spec.sequence
        isSticky = spec.sticky
        isRepeatable = spec.repeatable
        isFunctional = spec.functional
        isSlideCursor = spec.slideCursor
        isSlideDelete = spec.slideDelete
        states = spec.states

        val (keycode, modifiers) = KeyCode.parse(spec.send)
        if (keycode != 0 || modifiers != 0) {
            code = keycode
            modifier = modifiers
        } else if (spec.command.isNotEmpty()) {
            code = KeyEvent.KEYCODE_FUNCTION
        }
    }

    private fun applyDirect(token: String) {
        val (keycode, modifiers) = KeyCode.parse(token)
        if (keycode != 0 || modifiers != 0) {
            code = keycode
            modifier = modifiers
            label = emptyList()
        } else {
            code = KeyCode.nameToKeyCode(token)
            if (token.isNotEmpty() && !KeyCode.isStandardKey(code)) {
                text = token
                label = listOf(TextKeyboard.LabelSegment(text = token.replace(BRACED_PATTERN, "")))
            } else {
                label = emptyList()
            }
        }
    }

    init {
        when (val value = actionValue) {
            is ActionValue.Direct -> applyDirect(value.token)
            is ActionValue.Spec -> applySpec(value.spec)
        }
        if (label.isEmpty()) {
            label = when (code) {
                KeyEvent.KEYCODE_UNKNOWN, KeyEvent.KEYCODE_SPACE -> emptyList()
                else -> listOf(TextKeyboard.LabelSegment(text = KeyCode.getDisplayLabel(code, modifier)))
            }
        }
    }

    companion object {
        private val BRACED_PATTERN = Regex("""\{[^{}]+\}""")

        fun getModifierKeyOnMask(keycode: Int): Int = when (keycode) {
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> KeyEvent.META_SHIFT_ON
            KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_CTRL_RIGHT -> KeyEvent.META_CTRL_ON
            KeyEvent.KEYCODE_META_LEFT, KeyEvent.KEYCODE_META_RIGHT -> KeyEvent.META_META_ON
            KeyEvent.KEYCODE_ALT_LEFT, KeyEvent.KEYCODE_ALT_RIGHT -> KeyEvent.META_ALT_ON
            KeyEvent.KEYCODE_SYM -> KeyEvent.META_SYM_ON
            else -> 0
        }
    }
}
