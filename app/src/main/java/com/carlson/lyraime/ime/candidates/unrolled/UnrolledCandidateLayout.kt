/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates.unrolled

import android.annotation.SuppressLint
import android.content.Context
import androidx.constraintlayout.widget.ConstraintLayout
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.ime.candidates.unrolled.nav.CandidatesToolView
import splitties.dimensions.dp
import splitties.views.dsl.constraintlayout.endOfParent
import splitties.views.dsl.constraintlayout.endToStartOf
import splitties.views.dsl.constraintlayout.lParams
import splitties.views.dsl.constraintlayout.startOfParent
import splitties.views.dsl.constraintlayout.topOfParent
import splitties.views.dsl.core.add
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.recyclerview.recyclerView

@SuppressLint("ViewConstructor")
class UnrolledCandidateLayout(
    context: Context,
    theme: Theme,
) : ConstraintLayout(context) {
    val recyclerView =
        recyclerView {
            isVerticalScrollBarEnabled = false
            clipChildren = false
            clipToPadding = false
        }

    private val candidatesTool = ToolbarConfigResolver.resolveCandidatesTool(theme)

    val navBar: CandidatesToolView? =
        if (candidatesTool != null && candidatesTool.buttons.isNotEmpty()) {
            CandidatesToolView(context, theme)
        } else {
            null
        }

    init {
        id = R.id.unrolled_candidate_view
        clipChildren = false
        val candidateStyle = CandidateStyleResolver.resolve(theme)
        background =
            ColorManager.getDecorDrawable(
                "candidate_background",
                "candidate_border_color",
                dp(candidateStyle.border),
                dp(candidateStyle.borderRound),
            )

        if (navBar != null) {
            val navWidth = dp(candidatesTool?.navWidth ?: 44)
            add(
                navBar,
                lParams(navWidth, matchParent) {
                    endOfParent()
                    topOfParent()
                },
            )
            add(
                recyclerView,
                lParams(matchParent, matchParent) {
                    startOfParent()
                    endToStartOf(navBar)
                    topOfParent()
                },
            )
        } else {
            add(
                recyclerView,
                lParams(matchParent, matchParent) {
                    startOfParent()
                    endOfParent()
                    topOfParent()
                },
            )
        }
    }

    fun resetPosition() {
        recyclerView.scrollToPosition(0)
    }
}
