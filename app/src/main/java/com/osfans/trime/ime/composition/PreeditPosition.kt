/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ime.composition

import com.osfans.trime.R
import com.osfans.trime.data.prefs.PreferenceDelegateEnum

enum class PreeditPosition(
    override val stringRes: Int,
) : PreferenceDelegateEnum {
    START(R.string.preedit_position_start),
    CENTER(R.string.preedit_position_center),
}
