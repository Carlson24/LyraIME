/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

object InputStats {
    const val ORIGIN_RIME = "rime"
    const val ORIGIN_VOICE_BUILTIN = "voice_builtin"
    const val ORIGIN_VOICE_AIDL = "voice_aidl"

    const val UNKNOWN_SCHEMA_ID = "unknown"

    /** Reserved day marker for aggregated statistics older than the detailed window. */
    const val ARCHIVE_DAY = "archive"
}

enum class InputStatsVoiceSource(
    val origin: String,
) {
    BUILTIN(InputStats.ORIGIN_VOICE_BUILTIN),
    AIDL(InputStats.ORIGIN_VOICE_AIDL),
}
