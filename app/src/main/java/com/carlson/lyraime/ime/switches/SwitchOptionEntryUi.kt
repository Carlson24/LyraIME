/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.switches

import android.content.Context
import android.icu.text.BreakIterator
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.core.AutoScaleTextView
import com.carlson.lyraime.ime.keyboard.GestureFrame
import splitties.dimensions.dp
import splitties.resources.drawable
import splitties.views.dsl.constraintlayout.above
import splitties.views.dsl.constraintlayout.below
import splitties.views.dsl.constraintlayout.centerHorizontally
import splitties.views.dsl.constraintlayout.centerOn
import splitties.views.dsl.constraintlayout.constraintLayout
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.frameLayout
import splitties.views.dsl.core.imageView
import splitties.views.dsl.core.textView
import splitties.views.dsl.core.view
import splitties.views.dsl.core.wrapContent
import splitties.views.gravityCenter
import splitties.views.imageDrawable

class SwitchOptionEntryUi(
    override val ctx: Context,
    private val theme: Theme,
) : Ui {
    val bkg =
        frameLayout {
            background =
                ColorManager.getDecorDrawable(
                    "key_back_color",
                    "key_border_color",
                    dp(theme.generalStyle.keyBorderWidth),
                    dp(theme.generalStyle.cornerRadius),
                )
        }

    val icon =
        imageView {
            scaleType = ImageView.ScaleType.CENTER_INSIDE
        }

    val textIcon =
        view(::AutoScaleTextView) {
            setTextSize(TypedValue.COMPLEX_UNIT_DIP, 24f)
            typeface = FontManager.getTypeface()
        }

    val label =
        textView {
            textSize = 12f
            gravity = gravityCenter
            setTextColor(ColorManager.getColor("key_text_color"))
            typeface = FontManager.getTypeface()
        }

    override val root =
        object : GestureFrame(ctx) {
            val content =
                constraintLayout {
                    add(
                        bkg,
                        lParams(dp(48), dp(48)) {
                            topOfParent(dp(4))
                            centerHorizontally()
                            above(label)
                        },
                    )
                    add(
                        icon,
                        lParams {
                            centerOn(bkg)
                        },
                    )
                    add(
                        textIcon,
                        lParams(wrapContent, wrapContent) {
                            centerOn(bkg)
                        },
                    )
                    add(
                        label,
                        lParams(wrapContent, wrapContent) {
                            below(bkg, dp(6))
                            centerHorizontally()
                        },
                    )
                }

            init {
                add(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
                layoutParams = ViewGroup.LayoutParams(LayoutParams.MATCH_PARENT, dp(96))
            }
        }

    fun setEntry(entry: SwitchOptionEntry) {
        if (entry.icon != 0) {
            icon.visibility = View.VISIBLE
            textIcon.visibility = View.GONE
            icon.imageDrawable = ctx.drawable(entry.icon)!!.apply {
                setTint(ColorManager.getColor("key_text_color"))
            }
        } else {
            icon.visibility = View.GONE
            textIcon.visibility = View.VISIBLE
            textIcon.text = getFirstCharacter(entry.label)
            textIcon.setTextColor(ColorManager.getColor("key_text_color"))
        }
        label.text = entry.label
    }

    private fun getFirstCharacter(s: String): String {
        if (s.isEmpty()) return ""
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val iterator = BreakIterator.getCharacterInstance()
            iterator.setText(s)
            s.substring(iterator.first(), iterator.next())
        } else {
            s.substring(0, s.offsetByCodePoints(0, 1))
        }
    }
}
