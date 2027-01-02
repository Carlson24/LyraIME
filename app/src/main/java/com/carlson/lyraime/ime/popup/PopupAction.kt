/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.popup

import android.graphics.Rect
import com.carlson.lyraime.data.theme.model.ActionValue

sealed class PopupAction {

    abstract val viewId: Int

    data class PreviewAction(
        override val viewId: Int,
        val content: String,
        val bounds: Rect,
    ) : PopupAction()

    data class PreviewUpdateAction(
        override val viewId: Int,
        val content: String,
    ) : PopupAction()

    data class DismissAction(
        override val viewId: Int,
    ) : PopupAction()

    data class ShowKeyboardAction(
        override val viewId: Int,
        val keys: List<ActionValue>,
        val bounds: Rect,
    ) : PopupAction()

    data class ChangeFocusAction(
        override val viewId: Int,
        val x: Float,
        val y: Float,
        var outResult: Boolean = false,
    ) : PopupAction()

    data class TriggerAction(
        override val viewId: Int,
        var outAction: ActionValue? = null,
    ) : PopupAction()
}
