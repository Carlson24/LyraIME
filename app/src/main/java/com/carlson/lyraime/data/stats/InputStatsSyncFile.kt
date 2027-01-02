/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import kotlinx.serialization.Serializable

/**
 * Standalone input statistics file exchanged between devices.
 *
 * Every device writes its own snapshot to `sync/<installation id>/input_stats.json`.
 * The file always contains the full snapshot of the writing device, never a delta,
 * so that merging stays idempotent.
 */
@Serializable
data class InputStatsSyncFile(
    val version: Int = CURRENT_VERSION,
    val installationId: String = "",
    val exportedAt: Long = 0L,
    val daily: List<InputStatsBackupDaily> = emptyList(),
    val schemas: List<InputStatsBackupSchema> = emptyList(),
    val keys: List<InputStatsBackupKey> = emptyList(),
    val activeDays: List<String> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION = 4
        const val FILE_NAME = "input_stats.json"
    }
}
