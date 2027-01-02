/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Configuration for the sidebar pinyin layout.
 *
 * [keys] follows the same `from>to` syntax as `key_xlit`. An empty value or
 * `"keyboard"` derives the physical key mapping from the keyboard's `key_xlit`.
 *
 * A double-pinyin scheme is either a preset name in [scheme] (`full`, `zrm`,
 * `flypy`) or a custom table supplied through [initials], [finals],
 * [zeroInitials] and [zeroInitialAlts].
 */
@Parcelize
data class SidebarLayoutConfig(
    val keys: String = "",
    val scheme: String = "",
    val initials: Map<String, String> = emptyMap(),
    val finals: Map<String, String> = emptyMap(),
    val zeroInitials: Map<String, String> = emptyMap(),
    val zeroInitialAlts: Map<String, String> = emptyMap(),
    val segmentAlias: Boolean = false,
) : Parcelable
