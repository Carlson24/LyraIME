/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates.unrolled

import android.view.ViewGroup
import androidx.paging.PagingDataAdapter
import androidx.recyclerview.widget.DiffUtil
import com.carlson.lyraime.core.CandidateProto
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.candidates.CandidateItemUi
import com.carlson.lyraime.ime.candidates.CandidateViewHolder

open class PagingCandidateViewAdapter(
    val theme: Theme,
) : PagingDataAdapter<CandidateProto, CandidateViewHolder>(diffCallback) {
    companion object {
        private val diffCallback =
            object : DiffUtil.ItemCallback<CandidateProto>() {
                override fun areItemsTheSame(
                    oldItem: CandidateProto,
                    newItem: CandidateProto,
                ): Boolean = oldItem === newItem

                override fun areContentsTheSame(
                    oldItem: CandidateProto,
                    newItem: CandidateProto,
                ): Boolean = oldItem == newItem
            }
    }

    var offset: Int = 0
        private set

    var highlightedIndex: Int = -1
        private set

    fun refreshWith(offset: Int, highlightedIndex: Int) {
        this.offset = offset
        this.highlightedIndex = highlightedIndex
        refresh()
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int,
    ): CandidateViewHolder = CandidateViewHolder(CandidateItemUi(parent.context, theme, showLabel = false))

    override fun onBindViewHolder(
        holder: CandidateViewHolder,
        position: Int,
    ) {
        val item = getItem(position) ?: return
        val idx = position + offset
        val highlighted = idx == highlightedIndex
        holder.ui.update(item, highlighted)
        holder.text = item.text
        holder.comment = item.comment
        holder.idx = idx
    }
}
