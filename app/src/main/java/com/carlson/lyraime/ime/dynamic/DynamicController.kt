/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.dynamic

import android.os.Handler
import android.os.Looper
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.core.Rime
import com.carlson.lyraime.core.RimeMessage
import timber.log.Timber

/**
 * Drives the "dynamic keyboard" feature: every key press may push a keyboard
 * onto a stack aligned with the Rime raw input, and the keyboard matching the
 * caret position is shown.
 *
 * The raw input (not the pre-edit text) is used as the authoritative counter,
 * because schemas may rewrite the pre-edit and change its length independently
 * of the number of pressed keys.
 *
 * All state is mutated on the main thread; Rime messages are marshalled there.
 * Keyboard switches requested by this controller are transient and never
 * persisted as the user's preferred keyboard.
 */
class DynamicController(
    private val onSwitchRequest: (keyboard: String, transient: Boolean) -> Unit,
) {
    private val stack = DynamicKeyboardStack()
    private var caretPosition: Int = 0

    var originalKeyboard: String = ".default"

    @Volatile
    var isDynamicMode: Boolean = false
        private set

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var destroyed = false

    val isDestroyed: Boolean
        get() = destroyed

    val isEmpty: Boolean
        get() = stack.isEmpty

    val hasActiveStack: Boolean
        get() = !stack.isEmpty

    private val messageHandler: (RimeMessage<*>) -> Unit = { message ->
        if (isDynamicMode && !destroyed && message is RimeMessage.CommitTextMessage) {
            if (!message.data.text.isNullOrEmpty()) {
                mainHandler.post { onCommit() }
            }
        }
    }

    init {
        Rime.registerRimeMessageHandler(messageHandler)
    }

    /** Applies the configuration of the keyboard that starts a dynamic session. */
    fun configure(
        original: String,
        dynamic: Boolean,
    ) {
        originalKeyboard = original
        isDynamicMode = dynamic
        stack.clear()
        caretPosition = 0
    }

    /**
     * Called when a key carrying a `dynamic` binding is pressed. In dynamic
     * mode the target is pushed onto the stack; otherwise it is a one-shot
     * keyboard switch.
     */
    fun onInput(dynamicTarget: String?) {
        if (destroyed) return
        if (!isDynamicMode) {
            val keyboard = dynamicTarget?.takeIf { it != ".original" } ?: originalKeyboard
            if (BuildConfig.DEBUG) {
                Timber.d("dynamic onInput (direct): target=$dynamicTarget, keyboard=$keyboard")
            }
            onSwitchRequest(keyboard, false)
            return
        }
        // `.original` is a level of its own, so a backspace can step back to the
        // previous dynamic keyboard.
        val keyboard =
            when (dynamicTarget) {
                null -> currentKeyboard()
                ".original" -> originalKeyboard
                else -> dynamicTarget
            }
        val displayIndex = stack.push(keyboard, caretPosition)
        if (BuildConfig.DEBUG) {
            Timber.d("dynamic onInput: target=$dynamicTarget, caret=$caretPosition, keyboard=$keyboard")
        }
        onSwitchRequest(stack.keyboardAt(displayIndex, originalKeyboard), true)
    }

    /** Ends the current dynamic session, returning to the original keyboard. */
    fun clear() {
        if (destroyed || !isDynamicMode || stack.isEmpty) return
        if (BuildConfig.DEBUG) Timber.d("dynamic clear: returning to $originalKeyboard")
        endSession()
    }

    /** Discards the session stack without switching keyboards or ending the session. */
    fun reset() {
        if (BuildConfig.DEBUG && !stack.isEmpty) Timber.d("dynamic reset")
        stack.dropSlots()
    }

    fun destroy() {
        destroyed = true
        Rime.unregisterRimeMessageHandler(messageHandler)
        mainHandler.removeCallbacksAndMessages(null)
        stack.clear()
        caretPosition = 0
        isDynamicMode = false
    }

    /**
     * Reconciles the stack with the raw input length and caret reported by Rime
     * after a key event.
     */
    fun onInputChanged(
        inputLength: Int,
        inputCaret: Int,
        isDelete: Boolean,
    ) {
        if (destroyed) return
        caretPosition = inputCaret.coerceAtLeast(0)
        val hadSlots = !stack.isEmpty
        stack.sync(inputLength, caretPosition, isDelete)
        if (!isDynamicMode) return
        if (stack.isEmpty) {
            if (hadSlots && isDelete) {
                if (BuildConfig.DEBUG) Timber.d("dynamic input: deleted to empty")
                endSession()
            }
            return
        }

        val displayIndex = stack.displayIndexFor(caretPosition)
        onSwitchRequest(stack.keyboardAt(displayIndex, originalKeyboard), true)
        if (BuildConfig.DEBUG) {
            Timber.d("dynamic input: length=$inputLength, caret=$caretPosition, display=$displayIndex")
        }
    }

    /** Moves the caret inside the raw input without changing its length. */
    fun onCaretMoved(caret: Int) {
        if (destroyed) return
        caretPosition = caret.coerceAtLeast(0)
        if (!isDynamicMode || stack.isEmpty) return
        val displayIndex = stack.displayIndexFor(caretPosition)
        onSwitchRequest(stack.keyboardAt(displayIndex, originalKeyboard), true)
    }

    private fun onCommit() {
        if (!isDynamicMode || stack.isEmpty) return
        endSession()
    }

    private fun endSession() {
        stack.clear()
        caretPosition = 0
        isDynamicMode = false
        onSwitchRequest(originalKeyboard, true)
    }

    private fun currentKeyboard(): String = stack.keyboardAt(stack.displayIndexFor(caretPosition), originalKeyboard)
}
