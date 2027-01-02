/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.broadcast

import android.view.inputmethod.EditorInfo
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.dependency.InputDependencyManager
import org.kodein.di.instance
import splitties.bitflags.hasFlag

class EnterKeyDisplayDelegate {
    private val broadcaster: InputBroadcaster by InputDependencyManager.getInstance().di.instance()
    private val theme: Theme by InputDependencyManager.getInstance().di.instance()

    companion object {
        const val DEFAULT_LABEL = "Enter"
    }

    enum class Mode {
        ACTION_LABEL_NEVER,
        ACTION_LABEL_ONLY,
        ACTION_LABEL_PREFERRED,
        CUSTOM_PREFERRED,
    }

    private val enterLabelMode by AppPrefs.defaultInstance().keyboard.enterLabelMode

    val mode: Mode
        get() = when (enterLabelMode) {
            AppPrefs.Keyboard.EnterLabelMode.ACTION_LABEL_NEVER -> Mode.ACTION_LABEL_NEVER
            AppPrefs.Keyboard.EnterLabelMode.ACTION_LABEL_ONLY -> Mode.ACTION_LABEL_ONLY
            AppPrefs.Keyboard.EnterLabelMode.ACTION_LABEL_PREFERRED -> Mode.ACTION_LABEL_PREFERRED
            AppPrefs.Keyboard.EnterLabelMode.CUSTOM_PREFERRED -> Mode.CUSTOM_PREFERRED
        }

    var keyLabel: String = DEFAULT_LABEL
        private set

    private var actionLabel: String = DEFAULT_LABEL

    private fun enterLabelFromEditorInfo(info: EditorInfo): String {
        val labels = theme.generalStyle.enterLabel
        if (info.imeOptions.hasFlag(EditorInfo.IME_FLAG_NO_ENTER_ACTION)) {
            return labels.default
        }
        return when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_DONE -> labels.done
            EditorInfo.IME_ACTION_GO -> labels.go
            EditorInfo.IME_ACTION_NEXT -> labels.next
            EditorInfo.IME_ACTION_PREVIOUS -> labels.pre
            EditorInfo.IME_ACTION_SEARCH -> labels.search
            EditorInfo.IME_ACTION_SEND -> labels.send
            else -> labels.default
        }
    }

    /**
     * Label for the sync input box enter button, or null when the theme did not
     * configure `enter_labels` and the default enter icon should be shown.
     */
    fun syncInputButtonLabel(info: EditorInfo): String? {
        if (!theme.generalStyle.hasConfiguredEnterLabels) return null
        return enterLabelFromEditorInfo(info).takeIf { it.isNotEmpty() }
    }

    private fun labelFromEditorInfo(info: EditorInfo): String {
        if (info.imeOptions.hasFlag(EditorInfo.IME_FLAG_NO_ENTER_ACTION)) {
            return theme.generalStyle.enterLabel.default
        } else {
            val action = info.imeOptions and EditorInfo.IME_MASK_ACTION
            val actionLabel = info.actionLabel
            when (mode) {
                Mode.ACTION_LABEL_ONLY -> {
                    return actionLabel.toString()
                }

                Mode.ACTION_LABEL_PREFERRED -> {
                    return if (!actionLabel.isNullOrEmpty()) {
                        actionLabel.toString()
                    } else {
                        theme.generalStyle.enterLabel.default
                    }
                }

                Mode.CUSTOM_PREFERRED,
                Mode.ACTION_LABEL_NEVER,
                -> {
                    return when (action) {
                        EditorInfo.IME_ACTION_DONE -> theme.generalStyle.enterLabel.done

                        EditorInfo.IME_ACTION_GO -> theme.generalStyle.enterLabel.go

                        EditorInfo.IME_ACTION_NEXT -> theme.generalStyle.enterLabel.next

                        EditorInfo.IME_ACTION_PREVIOUS -> theme.generalStyle.enterLabel.pre

                        EditorInfo.IME_ACTION_SEARCH -> theme.generalStyle.enterLabel.search

                        EditorInfo.IME_ACTION_SEND -> theme.generalStyle.enterLabel.send

                        else -> {
                            if (mode == Mode.ACTION_LABEL_NEVER) {
                                theme.generalStyle.enterLabel.default
                            } else {
                                if (!actionLabel.isNullOrEmpty()) {
                                    actionLabel.toString()
                                } else {
                                    theme.generalStyle.enterLabel.default
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fun updateLabelOnEditorInfo(info: EditorInfo) {
        actionLabel = labelFromEditorInfo(info)
        if (keyLabel == actionLabel) return
        keyLabel = actionLabel
        broadcaster.onEnterKeyLabelUpdate(keyLabel)
    }
}
