/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.core

import android.annotation.SuppressLint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.PopupWindow
import timber.log.Timber

class TouchEventReceiverWindow(
    private val contentView: View,
) {
    private val ctx = contentView.context

    private val window =
        PopupWindow(
            object : View(ctx) {
                @SuppressLint("ClickableViewAccessibility")
                override fun onTouchEvent(event: MotionEvent): Boolean = contentView.dispatchTouchEvent(event)
            },
        ).apply {
            // disable animation
            animationStyle = 0
        }

    private var isWindowShowing = false

    private val cachedLocation = intArrayOf(0, 0)

    fun showAt(
        x: Int,
        y: Int,
        w: Int,
        h: Int,
    ) {
        isWindowShowing = true
        try {
            if (window.isShowing) {
                window.update(x, y, w, h)
            } else {
                window.width = w
                window.height = h
                window.showAtLocation(contentView, Gravity.TOP or Gravity.START, x, y)
            }
        } catch (e: Exception) {
            Timber.w(e, "TouchEventReceiverWindow.showAt failed")
            isWindowShowing = false
        }
    }

    fun show() {
        try {
            val (x, y) = cachedLocation.also { contentView.getLocationInWindow(it) }
            val width = contentView.width
            val height = contentView.height
            showAt(x, y, width, height)
        } catch (e: Exception) {
            Timber.w(e, "TouchEventReceiverWindow.show failed")
        }
    }

    fun dismiss() {
        if (isWindowShowing) {
            isWindowShowing = false
            window.dismiss()
        }
    }
}
