/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.composition

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewOutlineProvider
import com.osfans.trime.core.CompositionProto
import com.osfans.trime.daemon.RimeSession
import com.osfans.trime.daemon.launchOnReady
import com.osfans.trime.data.theme.ColorManager
import com.osfans.trime.data.theme.Theme
import com.osfans.trime.ime.broadcast.InputBroadcastReceiver
import com.osfans.trime.ime.core.TouchEventReceiverWindow
import com.osfans.trime.ime.dependency.InputDependencyManager
import org.kodein.di.instance
import splitties.dimensions.dp
import splitties.views.horizontalPadding

class PreeditDelegate : InputBroadcastReceiver {

    private val context: Context by InputDependencyManager.getInstance().di.instance()
    private val theme: Theme by InputDependencyManager.getInstance().di.instance()
    private val rime: RimeSession by InputDependencyManager.getInstance().di.instance()

    val ui =
        PreeditUi(
            context,
            theme,
            setupPreeditView = {
                background = createPreeditBackground(this, centered = false)
                clipToOutline = true
                outlineProvider = ViewOutlineProvider.BACKGROUND
                horizontalPadding = dp(theme.preedit.horizontalPadding)
            },
            onMoveCursor = { pos -> rime.launchOnReady { it.moveCursorPos(pos) } },
        ).apply {
            root.alpha = theme.preedit.alpha
            root.visibility = View.INVISIBLE
        }

    private val touchEventReceiverWindow = TouchEventReceiverWindow(ui.root)

    private fun createPreeditBackground(
        view: View,
        centered: Boolean,
    ): GradientDrawable {
        val radius = view.dp(theme.preedit.topEndRadius)
        return GradientDrawable().apply {
            cornerRadii = when {
                centered ->
                    floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)

                view.layoutDirection == View.LAYOUT_DIRECTION_RTL ->
                    floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, 0f, 0f)

                else -> floatArrayOf(0f, 0f, radius, radius, 0f, 0f, 0f, 0f)
            }
            setColor(ColorManager.getColor("text_back_color"))
            shape = GradientDrawable.RECTANGLE
        }
    }

    fun setHorizontalAlignment(centered: Boolean) {
        ui.setHorizontalAlignment(centered)
        ui.preedit.background = createPreeditBackground(ui.preedit, centered)
    }

    fun refreshTouchWindow() {
        if (ui.visible) {
            touchEventReceiverWindow.show()
        }
    }

    override fun onCompositionUpdate(data: CompositionProto) {
        ui.update(data)
        ui.root.visibility = if (ui.visible) View.VISIBLE else View.INVISIBLE
        if (data.length > 0) {
            touchEventReceiverWindow.show()
        } else {
            touchEventReceiverWindow.dismiss()
        }
    }
}
