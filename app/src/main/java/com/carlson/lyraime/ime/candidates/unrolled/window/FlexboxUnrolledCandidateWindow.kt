/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates.unrolled.window

import android.view.Gravity
import android.view.ViewGroup
import androidx.transition.Slide
import androidx.transition.Transition
import com.carlson.lyraime.core.KeyModifiers
import com.carlson.lyraime.core.RimeKeyEvent
import com.carlson.lyraime.core.RimeKeyMapping
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.ime.candidates.CandidateViewHolder
import com.carlson.lyraime.ime.candidates.unrolled.PagingCandidateViewAdapter
import com.carlson.lyraime.ime.candidates.unrolled.UnrolledCandidateLayout
import com.carlson.lyraime.ime.candidates.unrolled.decoration.FlexboxHorizontalDecoration
import com.carlson.lyraime.ime.keyboard.InputFeedbackManager
import com.carlson.lyraime.ime.keyboard.KeyCode
import com.carlson.lyraime.ime.window.BoardWindow
import com.google.android.flexbox.AlignItems
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.flexbox.JustifyContent
import splitties.dimensions.dp
import splitties.views.dsl.core.wrapContent

class FlexboxUnrolledCandidateWindow : BaseUnrolledCandidateWindow() {
    override fun exitAnimation(nextWindow: BoardWindow): Transition = Slide().apply {
        slideEdge = Gravity.TOP
    }

    override val adapter by lazy {
        object : PagingCandidateViewAdapter(theme) {
            override fun onCreateViewHolder(
                parent: ViewGroup,
                viewType: Int,
            ): CandidateViewHolder = super.onCreateViewHolder(parent, viewType).apply {
                itemView.apply {
                    minimumWidth = dp(40)
                    val itemHeight = dp(CandidateStyleResolver.resolve(theme).let { it.viewHeight + it.commentHeight })
                    layoutParams =
                        FlexboxLayoutManager
                            .LayoutParams(wrapContent, itemHeight)
                            .apply { flexGrow = 1f }
                }
            }

            override fun onBindViewHolder(
                holder: CandidateViewHolder,
                position: Int,
            ) {
                super.onBindViewHolder(holder, position)
                bindCandidateUiViewHolder(holder)
            }
        }
    }

    override val layoutManager by lazy {
        FlexboxLayoutManager(context).apply {
            justifyContent = JustifyContent.SPACE_AROUND
            alignItems = AlignItems.FLEX_START
        }
    }

    override fun onCreateCandidateLayout(): UnrolledCandidateLayout = UnrolledCandidateLayout(context, theme).apply {
        recyclerView.apply {
            adapter = this@FlexboxUnrolledCandidateWindow.adapter
            layoutManager = this@FlexboxUnrolledCandidateWindow.layoutManager
            addItemDecoration(FlexboxHorizontalDecoration(separatorDrawable))
        }
        navBar?.setOnActionClick { actionValue, view ->
            InputFeedbackManager.keyPressVibrate(view)
            val keyAction = KeyActionManager.getAction(actionValue)
            val rimeKeyVal = RimeKeyMapping
                .keyCodeToVal(keyAction.code)
                .takeIf { it != RimeKeyMapping.RimeKey_VoidSymbol }
                ?: RimeKeyEvent.getKeycodeByName(KeyCode.codeToKeyName(keyAction.code) ?: "VoidSymbol")
            val rimeMods = KeyModifiers.fromMetaState(keyAction.modifier)
            rime.launchOnReady { rimeApi ->
                rimeApi.processKey(rimeKeyVal, rimeMods.modifiers)
            }
        }
    }
}
