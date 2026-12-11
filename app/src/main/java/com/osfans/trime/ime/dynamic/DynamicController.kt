// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ime.dynamic

import android.os.Handler
import android.os.Looper
import com.osfans.trime.BuildConfig
import com.osfans.trime.core.Rime
import com.osfans.trime.core.RimeMessage
import timber.log.Timber

/**
 * Drives the "dynamic keyboard" feature: every key press may push a keyboard
 * onto a stack aligned with the Rime composition, and the keyboard matching the
 * caret position is shown.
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
        compositionLength: Int = 0,
        compositionCaret: Int = 0,
    ) {
        originalKeyboard = original
        isDynamicMode = dynamic
        stack.clear(compositionLength)
        caretPosition = compositionCaret.coerceAtLeast(0)
    }

    /**
     * Called when a key carrying a `dynamic` binding is pressed. In dynamic
     * mode the target is pushed onto the stack; otherwise it is a one-shot
     * keyboard switch.
     */
    fun onInput(dynamicTarget: String?) {
        if (destroyed) return
        val keyboard =
            when (dynamicTarget) {
                null -> if (isDynamicMode) currentKeyboard() else originalKeyboard
                ".original" -> originalKeyboard
                else -> dynamicTarget
            }
        if (isDynamicMode) {
            val displayIndex = stack.push(keyboard, caretPosition)
            if (BuildConfig.DEBUG) {
                Timber.d("dynamic onInput: target=$dynamicTarget, caret=$caretPosition, keyboard=$keyboard")
            }
            onSwitchRequest(stack.keyboardAt(displayIndex, originalKeyboard), true)
        } else {
            if (BuildConfig.DEBUG) {
                Timber.d("dynamic onInput (direct): target=$dynamicTarget, keyboard=$keyboard")
            }
            onSwitchRequest(keyboard, false)
        }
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
        stack.clear()
        caretPosition = 0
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
     * Reconciles the stack with the composition length and caret reported by
     * Rime after a key event.
     */
    fun onCompositionChanged(
        length: Int,
        caret: Int,
    ) {
        if (destroyed) return
        caretPosition = caret.coerceAtLeast(0)
        if (!isDynamicMode) {
            if (stack.isEmpty) stack.sync(length, caretPosition)
            return
        }

        val hadSlots = !stack.isEmpty
        stack.sync(length, caretPosition)
        if (stack.isEmpty) {
            if (hadSlots && length == 0) {
                if (BuildConfig.DEBUG) Timber.d("dynamic composition ended")
                isDynamicMode = false
                caretPosition = 0
                onSwitchRequest(originalKeyboard, true)
            }
            return
        }

        val displayIndex = stack.displayIndexFor(caretPosition)
        onSwitchRequest(stack.keyboardAt(displayIndex, originalKeyboard), true)
        if (BuildConfig.DEBUG) {
            Timber.d("dynamic composition: length=$length, caret=$caretPosition, display=$displayIndex")
        }
    }

    /** Moves the caret inside the composition without changing its length. */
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
