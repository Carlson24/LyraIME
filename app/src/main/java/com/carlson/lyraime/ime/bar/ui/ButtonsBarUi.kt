/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.bar.ui

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.core.view.children
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.RuntimeThemeColorSource
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeColorSource
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.ToolBar
import com.carlson.lyraime.data.theme.model.isBlank
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexboxLayout
import com.google.android.flexbox.JustifyContent
import splitties.dimensions.dp
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.view

class ButtonsBarUi(
    override val ctx: Context,
    private val theme: Theme,
    private val onButtonClick: ((ActionValue, Boolean) -> Unit)? = null,
    private val colorSource: ThemeColorSource = RuntimeThemeColorSource,
) : Ui {
    override val root = view(::FlexboxLayout) {
        alignItems = AlignItems.CENTER
        justifyContent = JustifyContent.SPACE_EVENLY
        flexDirection = FlexDirection.ROW_REVERSE
    }

    val firstButton: ToolButton?

    private val defaultButtonSize = CandidateStyleResolver.resolve(theme).let { it.viewHeight + it.commentHeight }

    private fun toolButton(
        buttonConfig: ToolBar.Button?,
        @DrawableRes icon: Int = 0,
    ): ToolButton = if (buttonConfig != null) {
        ToolButton(ctx, buttonConfig, colorSource).apply {
            setOnClickListener { onButtonClick?.invoke(buttonConfig.action, isRepeatContinuation) }
            val longPressAction = buttonConfig.longPressAction
            if (!longPressAction.isBlank) {
                setOnLongClickListener {
                    onButtonClick?.invoke(longPressAction, false)
                    true
                }
            }
        }
    } else {
        ToolButton(ctx, icon, colorSource).apply {
            setOnClickListener { onButtonClick?.invoke(ActionValue.Direct(""), false) }
        }
    }

    init {
        val buttons = ToolbarConfigResolver.resolveToolBar(theme).buttons
        firstButton = buttons.firstOrNull()?.let { toolButton(it) }

        buttons.drop(1).forEach { config ->
            val button = toolButton(config)
            val size = getButtonSize(config)
            val lParams = FlexboxLayout.LayoutParams(size.first, size.second)
            root.addView(button, lParams)
        }
    }

    internal fun getButtonSize(config: ToolBar.Button?, customDefaultSize: Int = defaultButtonSize): Pair<Int, Int> {
        val sizeList = config?.size?.takeIf { it.size == 2 } ?: List(2) { customDefaultSize }
        val (width, height) = sizeList

        val finalWidth = if (width >= 0) ctx.dp(width) else width
        val finalHeight = if (height >= 0) ctx.dp(height) else height

        return finalWidth to finalHeight
    }

    fun updateStyle() {
        root.children.forEach { (it as ToolButton).updateStyle() }
    }
}
