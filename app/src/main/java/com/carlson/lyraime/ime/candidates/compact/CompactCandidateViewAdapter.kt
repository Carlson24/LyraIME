/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates.compact

import android.content.Context
import android.view.Gravity
import android.view.ViewGroup
import androidx.core.view.updateLayoutParams
import com.carlson.lyraime.core.CandidateProto
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.candidates.CandidateItemUi
import com.carlson.lyraime.ime.candidates.CandidateViewHolder
import com.chad.library.adapter4.BaseQuickAdapter
import com.google.android.flexbox.FlexboxLayoutManager
import splitties.dimensions.dp
import splitties.views.dsl.core.matchParent
import splitties.views.dsl.core.wrapContent

open class CompactCandidateViewAdapter(
    val theme: Theme,
) : BaseQuickAdapter<CandidateProto, CandidateViewHolder>() {
    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = items.getOrNull(position).hashCode().toLong()

    var total: Int = -1
        private set

    var highlightedIdx: Int = -1
        private set

    var layoutMinWidth: Int = 0
        private set

    var layoutFlexGrow: Float = 0f
        private set

    var layoutMaxWidth: Int = Int.MAX_VALUE
        private set

    var contentGravity: Int = Gravity.CENTER

    fun updateLayoutParams(
        minWidth: Int,
        flexGrow: Float,
        maxWidth: Int = layoutMaxWidth,
    ) {
        layoutMinWidth = minWidth
        layoutFlexGrow = flexGrow
        layoutMaxWidth = maxWidth
    }

    fun updateCandidates(
        data: Array<CandidateProto>,
        total: Int,
        highlightedIndex: Int,
    ) {
        super.submitList(data.toList(), null)
        this.total = total
        this.highlightedIdx = highlightedIndex
    }

    private val showLabel by lazy {
        CandidateStyleResolver.resolve(theme).showLabel
    }

    override fun onCreateViewHolder(
        context: Context,
        parent: ViewGroup,
        viewType: Int,
    ): CandidateViewHolder {
        val ui = CandidateItemUi(context, theme, contentGravity, showLabel)
        ui.root.apply {
            minimumWidth = dp(40)
            layoutParams = FlexboxLayoutManager.LayoutParams(wrapContent, matchParent)
        }
        return CandidateViewHolder(ui)
    }

    override fun onBindViewHolder(
        holder: CandidateViewHolder,
        position: Int,
        item: CandidateProto?,
    ) {
        item ?: return
        val isHighlighted = position == highlightedIdx
        holder.ui.maxContentWidth = layoutMaxWidth
        holder.ui.update(item, isHighlighted)
        holder.text = item.text
        holder.comment = item.comment
        holder.type = item.type
        holder.idx = position // unused
        holder.ui.root.updateLayoutParams<FlexboxLayoutManager.LayoutParams> {
            minWidth = this@CompactCandidateViewAdapter.layoutMinWidth
            flexGrow = this@CompactCandidateViewAdapter.layoutFlexGrow
        }
    }
}
