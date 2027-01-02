/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.symbol

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.keyboard.GestureFrame
import com.chad.library.adapter4.BaseQuickAdapter
import splitties.dimensions.dp
import splitties.views.dsl.core.Ui
import splitties.views.dsl.core.add
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.textView
import splitties.views.dsl.core.view
import splitties.views.dsl.recyclerview.recyclerView
import splitties.views.gravityCenter
import splitties.views.horizontalPadding
import splitties.views.recyclerview.verticalLayoutManager

class LiquidTabsUi(
    override val ctx: Context,
    val theme: Theme,
) : Ui {
    inner class TabUi : Ui {
        override val ctx = this@LiquidTabsUi.ctx
        private val textColor = ColorManager.getColor("key_text_color")
        private val hlTextColor = ColorManager.getColor("hilited_key_text_color")
        private val hlRippleColor: Int =
            runCatching { ColorManager.getColor("hilited_key_back_color") }
                .getOrElse {
                    runCatching { ColorManager.getColor("hilited_candidate_back_color") }
                        .getOrDefault(Color.TRANSPARENT)
                }
        private val cornerRadius = ctx.dp(theme.generalStyle.cornerRadius)

        val text =
            textView {
                textSize =
                    if (theme.generalStyle.fonts.liquidTabs > 0f) {
                        theme.generalStyle.fonts.liquidTabs
                    } else {
                        theme.generalStyle.fonts.candidate
                    }
                typeface = FontManager.getTypeface()
                setTextColor(textColor)
            }

        override val root =
            view(::GestureFrame) {
                add(
                    text,
                    lParams {
                        gravity = gravityCenter
                        horizontalPadding = dp(CandidateStyleResolver.resolve(theme).padding)
                    },
                )
            }

        fun setText(str: String) {
            text.text = str
        }

        fun setActive(active: Boolean) {
            text.setTextColor(if (active) hlTextColor else textColor)
            root.setPadding(0, 0, 0, 0)
            root.background = if (active) {
                ColorManager.getDecorDrawable(
                    "hilited_key_back_color",
                    cornerRadius = cornerRadius,
                ) ?: GradientDrawable().apply {
                    setColor(hlRippleColor)
                    cornerRadius = cornerRadius
                }
            } else {
                null
            }
        }
    }

    private var onTabClick: ((Int) -> Unit)? = null

    private class TabUiHolder(
        val ui: TabUi,
    ) : RecyclerView.ViewHolder(ui.root)

    private val adapter by lazy {
        object : BaseQuickAdapter<LiquidData.Tag, TabUiHolder>() {
            private var selected = -1

            override fun onCreateViewHolder(
                context: Context,
                parent: ViewGroup,
                viewType: Int,
            ) = TabUiHolder(TabUi())

            override fun onBindViewHolder(
                holder: TabUiHolder,
                position: Int,
                item: LiquidData.Tag?,
            ) {
                holder.ui.apply {
                    setText(item!!.label)
                    setActive(position == selected)
                    root.run {
                        val horizontal = ctx.dp(2)
                        layoutParams = RecyclerView.LayoutParams(matchParent, ctx.dp(35)).apply {
                            setMargins(horizontal, 0, horizontal, 0)
                        }
                    }
                }
            }

            override fun submitList(list: List<LiquidData.Tag>?, commitCallback: Runnable?) {
                selected = -1
                super.submitList(list, commitCallback)
            }

            fun activateTab(position: Int) {
                if (position == selected) return
                notifyItemChanged(selected)
                selected = position
                notifyItemChanged(position)
            }
        }.apply {
            setOnItemClickListener { _, _, position ->
                onTabClick?.invoke(position)
            }
        }
    }

    override val root =
        recyclerView {
            layoutManager = verticalLayoutManager()
            adapter = this@LiquidTabsUi.adapter
            itemAnimator = null
            isVerticalScrollBarEnabled = false
        }

    fun setTags(tags: List<LiquidData.Tag>) {
        adapter.submitList(tags)
    }

    fun activateTab(index: Int) {
        adapter.activateTab(index)
    }

    fun setOnTabClickListener(listener: ((Int) -> Unit)? = null) {
        onTabClick = listener
    }
}
