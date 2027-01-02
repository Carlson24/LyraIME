/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates.unrolled.nav

import android.content.Context
import android.view.View
import android.widget.LinearLayout
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.data.theme.model.ActionValue
import splitties.dimensions.dp
import kotlin.math.max

class CandidatesToolView(
    context: Context,
    theme: Theme,
) : LinearLayout(context) {
    private data class ButtonEntry(
        val button: NavBarButton,
        val action: ActionValue,
    )

    private val buttonEntries = mutableListOf<ButtonEntry>()

    init {
        val navConfig = ToolbarConfigResolver.resolveCandidatesTool(theme)!!
        orientation = HORIZONTAL

        val separatorColorKey = navConfig.separatorColor
            .takeIf { it.isNotEmpty() }
            ?: "candidate_separator_color"
        val separatorColor = ColorManager.getColor(separatorColorKey)
        val spacing = CandidateStyleResolver.resolve(theme).spacing
        val separatorWidth = max(spacing, dp(spacing)).toInt()

        val separatorView = View(context).apply {
            setBackgroundColor(separatorColor)
        }
        addView(separatorView, LayoutParams(separatorWidth, LayoutParams.MATCH_PARENT))

        val buttonsContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            navConfig.buttons.forEach { buttonConfig ->
                val button = NavBarButton(context, buttonConfig) { }
                buttonEntries.add(ButtonEntry(button, buttonConfig.action))
                addView(button, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
            }
        }
        addView(buttonsContainer, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))

        if (navConfig.background.isNotEmpty()) {
            setBackgroundColor(ColorManager.getColor(navConfig.background))
        }
    }

    fun setOnActionClick(listener: (ActionValue, View) -> Unit) {
        buttonEntries.forEach { (button, action) ->
            button.setOnClickListener { listener(action, it) }
        }
    }
}
