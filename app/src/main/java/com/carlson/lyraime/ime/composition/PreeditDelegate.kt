/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.composition

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewOutlineProvider
import com.carlson.lyraime.core.CompositionProto
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.ime.broadcast.InputBroadcastReceiver
import com.carlson.lyraime.ime.core.TouchEventReceiverWindow
import com.carlson.lyraime.ime.dependency.InputDependencyManager
import org.kodein.di.instance
import splitties.dimensions.dp
import splitties.views.horizontalPadding

class PreeditDelegate : InputBroadcastReceiver {

    private val context: Context by InputDependencyManager.getInstance().di.instance()
    private val rime: RimeSession by InputDependencyManager.getInstance().di.instance()
    private val preeditPrefs = AppPrefs.defaultInstance().preedit
    private var centered = false

    val ui =
        PreeditUi(
            context,
            preeditPrefs.fontSize.getValue().toFloat(),
            setupPreeditView = {
                background = createPreeditBackground(this, centered = false)
                clipToOutline = true
                outlineProvider = ViewOutlineProvider.BACKGROUND
                horizontalPadding = dp(preeditPrefs.horizontalPadding.getValue().coerceAtLeast(0))
            },
            onMoveCursor = { pos -> rime.launchOnReady { it.moveCursorPos(pos) } },
        ).apply {
            root.alpha = alphaFraction()
            root.visibility = View.INVISIBLE
        }

    private val touchEventReceiverWindow = TouchEventReceiverWindow(ui.root)

    private fun alphaFraction(): Float = (preeditPrefs.alpha.getValue().coerceIn(0, 100) / 100f)

    private fun createPreeditBackground(
        view: View,
        centered: Boolean,
    ): GradientDrawable {
        val radius = view.dp(preeditPrefs.topEndRadius.getValue().coerceAtLeast(0).toFloat())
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
        this.centered = centered
        ui.setHorizontalAlignment(centered)
        ui.preedit.background = createPreeditBackground(ui.preedit, centered)
    }

    fun applyStyle() {
        ui.preedit.horizontalPadding = context.dp(preeditPrefs.horizontalPadding.getValue().coerceAtLeast(0))
        ui.setFontSize(preeditPrefs.fontSize.getValue().toFloat())
        ui.root.alpha = alphaFraction()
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
