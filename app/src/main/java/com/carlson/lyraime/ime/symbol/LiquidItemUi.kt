/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.symbol

import android.content.Context
import android.graphics.drawable.ColorDrawable
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.core.AutoScaleTextView
import com.carlson.lyraime.ime.keyboard.GestureFrame
import com.carlson.lyraime.util.roundedRippleDrawable
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.centerInParent
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.view
import splitties.views.dsl.core.wrapContent
import splitties.views.setPaddingDp

class LiquidItemUi(
    override val ctx: Context,
    private val theme: Theme,
) : Ui {
    private val hlRippleColor =
        runCatching { ColorManager.getColor("hilited_key_back_color") }
            .getOrElse { ColorManager.getColor("hilited_candidate_back_color") }
    private val cornerRadius = ctx.dp(theme.generalStyle.cornerRadius)

    val mainText = view(::AutoScaleTextView) {
        isClickable = false
        isFocusable = false
        background = null
        textSize = theme.generalStyle.fonts.key
        typeface = FontManager.getTypeface()
        setPaddingDp(8, 4, 8, 4)
        setTextColor(ColorManager.getColor("key_text_color"))
    }

    override val root = view(::GestureFrame) {
        val content = constraintLayout {
            add(
                mainText,
                lParams(wrapContent, wrapContent) {
                    centerInParent()
                },
            )
        }
        add(content, lParams(matchParent, matchParent))
    }

    fun setActive(active: Boolean) {
        root.background = if (active) {
            roundedRippleDrawable(hlRippleColor, cornerRadius, hlRippleColor)
        } else {
            ColorDrawable(android.graphics.Color.TRANSPARENT)
        }
    }
}
