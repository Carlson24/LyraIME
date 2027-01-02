/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.core

import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ime.candidates.popup.PopupCandidatesMode
import com.carlson.lyraime.ime.composition.CandidatesView
import com.carlson.lyraime.util.isLandscape

class InputDeviceManager(
    private val onChange: (Boolean, Boolean) -> Unit,
) {
    private var inputView: InputView? = null
    private var candidatesView: CandidatesView? = null

    private val candidatesViewMode by AppPrefs.defaultInstance().candidates.mode
    private val disableWindowOnLandscape by AppPrefs.defaultInstance().candidates.disableWindowOnLandscape

    val effectiveWindowMode: PopupCandidatesMode
        get() = if (disableWindowOnLandscape && candidatesView?.context?.resources?.configuration?.isLandscape() == true) PopupCandidatesMode.DISABLED else candidatesViewMode

    private val alwaysShowCandidatesView: Boolean
        get() = effectiveWindowMode == PopupCandidatesMode.ALWAYS_SHOW

    private fun setupInputViewCallback(isVirtual: Boolean) {
        val iv = inputView ?: return
        iv.handleMessages = isVirtual
        iv.visibility = if (isVirtual) View.VISIBLE else View.GONE
    }

    private fun setupCandidatesViewCallback(isVirtual: Boolean) {
        val cv = candidatesView ?: return
        val shouldSetupView = !isVirtual || alwaysShowCandidatesView
        cv.handleMessages = shouldSetupView
        if (!shouldSetupView) {
            cv.visibility = View.GONE
        }
    }

    private fun setupViewCallbacks(isVirtual: Boolean) {
        setupInputViewCallback(isVirtual)
        setupCandidatesViewCallback(isVirtual)
    }

    var useVirtualKeyboard = true
        private set(value) {
            val newUseCandidatesView = !value || alwaysShowCandidatesView
            if (field == value && useCandidatesView == newUseCandidatesView) {
                return
            }
            field = value
            useCandidatesView = newUseCandidatesView
            setupViewCallbacks(value)
            // fire change AFTER updating InputView(s),
            // make the view(s) ready for incoming events during `onChange`
            onChange(value, newUseCandidatesView)
        }

    var useCandidatesView = false

    fun setInputView(inputView: InputView) {
        this.inputView = inputView
        setupInputViewCallback(this.useVirtualKeyboard)
    }

    fun setCandidatesView(candidatesView: CandidatesView) {
        this.candidatesView = candidatesView
        setupCandidatesViewCallback(this.useVirtualKeyboard)
    }

    fun reapplyWindowMode(service: TrimeInputMethodService) {
        val prevAlwaysShow = alwaysShowCandidatesView
        useVirtualKeyboard = useVirtualKeyboard
        if (alwaysShowCandidatesView != prevAlwaysShow) {
            service.postRimeJob { clearComposition() }
        }
    }

    private var startedInputView = false
    private var isNullInputType = true

    /**
     * @return should use virtual keyboard or should use candidates view
     */
    fun evaluateOnStartInputView(
        info: EditorInfo,
        service: TrimeInputMethodService,
    ): BooleanArray {
        startedInputView = true
        isNullInputType = info.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_NULL
        useVirtualKeyboard =
            when (effectiveWindowMode) {
                PopupCandidatesMode.SYSTEM_DEFAULT -> service.superEvaluateInputViewShown()
                PopupCandidatesMode.INPUT_DEVICE -> useVirtualKeyboard
                PopupCandidatesMode.ALWAYS_SHOW -> true
                PopupCandidatesMode.DISABLED -> true
            }
        return booleanArrayOf(useVirtualKeyboard, useCandidatesView)
    }

    /**
     * @return should force show input views
     */
    fun evaluateOnKeyDown(
        e: KeyEvent,
        service: TrimeInputMethodService,
    ): Boolean {
        if (startedInputView) {
            // filter out back/home/volume buttons and combination keys
            if (e.unicodeChar != 0) {
                // evaluate virtual keyboard visibility when pressing physical keyboard while InputView visible
                evaluateOnKeyDownInner(service)
            }
            // no need to force show InputView since it's already visible
            return false
        } else {
            // force show InputView when focusing on text input (likely inputType is not TYPE_NULL)
            // and pressing any digit/letter/punctuation key on physical keyboard
            val showInputView = !isNullInputType && e.unicodeChar != 0
            if (showInputView) {
                evaluateOnKeyDownInner(service)
            }
            return showInputView
        }
    }

    private fun evaluateOnKeyDownInner(service: TrimeInputMethodService) {
        useVirtualKeyboard = when (effectiveWindowMode) {
            PopupCandidatesMode.SYSTEM_DEFAULT -> service.superEvaluateInputViewShown()
            PopupCandidatesMode.INPUT_DEVICE -> false
            PopupCandidatesMode.ALWAYS_SHOW -> false
            PopupCandidatesMode.DISABLED -> true
        }
    }

    fun evaluateOnViewClicked(service: TrimeInputMethodService) {
        if (!startedInputView) return
        useVirtualKeyboard = when (effectiveWindowMode) {
            PopupCandidatesMode.SYSTEM_DEFAULT -> service.superEvaluateInputViewShown()
            else -> true
        }
    }

    fun evaluateOnUpdateEditorToolType(
        toolType: Int,
        service: TrimeInputMethodService,
    ) {
        if (!startedInputView) return
        useVirtualKeyboard = when (effectiveWindowMode) {
            PopupCandidatesMode.SYSTEM_DEFAULT -> service.superEvaluateInputViewShown()

            PopupCandidatesMode.INPUT_DEVICE ->
                // switch to virtual keyboard on touch screen events, otherwise preserve current mode
                if (toolType == MotionEvent.TOOL_TYPE_FINGER || toolType == MotionEvent.TOOL_TYPE_STYLUS) {
                    true
                } else {
                    useVirtualKeyboard
                }

            PopupCandidatesMode.ALWAYS_SHOW -> true

            PopupCandidatesMode.DISABLED -> true
        }
    }

    fun onFinishInputView() {
        startedInputView = false
    }
}
