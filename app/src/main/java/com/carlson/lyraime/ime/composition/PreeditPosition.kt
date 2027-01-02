/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.composition

import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.PreferenceDelegateEnum

enum class PreeditPosition(
    override val stringRes: Int,
) : PreferenceDelegateEnum {
    START(R.string.preedit_position_start),
    CENTER(R.string.preedit_position_center),
}
