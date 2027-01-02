/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.candidates

import androidx.recyclerview.widget.RecyclerView

class CandidateViewHolder(
    val ui: CandidateItemUi,
) : RecyclerView.ViewHolder(ui.root) {
    var idx = -1
    var text = ""
    var comment = ""
    var type = ""
}
