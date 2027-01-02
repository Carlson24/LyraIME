/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import kotlinx.serialization.Serializable

@Serializable
data class InputStatsBackupData(
    val daily: List<InputStatsBackupDaily> = emptyList(),
    val schemas: List<InputStatsBackupSchema> = emptyList(),
    val keys: List<InputStatsBackupKey> = emptyList(),
    val activeDays: List<String> = emptyList(),
)

@Serializable
data class InputStatsBackupDaily(
    val day: String,
    val origin: String,
    val dimension: String,
    val bucket: Int,
    val entryCount: Long,
    val charCount: Long,
    val activeMs: Long = 0,
    val timedChars: Long = 0,
    val durationMs: Long = 0,
    val keystrokeCount: Long = 0,
    val keyPressCount: Long = 0,
    val keyActiveMs: Long = 0,
    val codingKeyCount: Long = 0,
    val codingCharCount: Long = 0,
    val peakSpeedCharsPerMinute: Long = 0,
)

@Serializable
data class InputStatsBackupSchema(
    val schemaId: String,
    val schemaName: String,
    val entryCount: Long,
    val charCount: Long,
    val lastUsedAt: Long,
)

@Serializable
data class InputStatsBackupKey(
    val day: String,
    val keyId: String,
    val count: Long,
)
