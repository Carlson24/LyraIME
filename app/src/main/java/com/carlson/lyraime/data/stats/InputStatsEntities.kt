/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "stats_daily",
    primaryKeys = ["day", "origin", "dimension", "bucket"],
)
data class InputStatsDailyEntity(
    @ColumnInfo(name = "day")
    val day: String,
    @ColumnInfo(name = "origin")
    val origin: String,
    @ColumnInfo(name = "dimension")
    val dimension: String,
    @ColumnInfo(name = "bucket")
    val bucket: Int,
    @ColumnInfo(name = "entry_count")
    val entryCount: Long,
    @ColumnInfo(name = "char_count")
    val charCount: Long,
    @ColumnInfo(name = "active_ms", defaultValue = "0")
    val activeMs: Long = 0,
    @ColumnInfo(name = "timed_chars", defaultValue = "0")
    val timedChars: Long = 0,
    @ColumnInfo(name = "duration_ms", defaultValue = "0")
    val durationMs: Long = 0,
    @ColumnInfo(name = "keystroke_count", defaultValue = "0")
    val keystrokeCount: Long = 0,
    @ColumnInfo(name = "key_press_count", defaultValue = "0")
    val keyPressCount: Long = 0,
    @ColumnInfo(name = "key_active_ms", defaultValue = "0")
    val keyActiveMs: Long = 0,
    @ColumnInfo(name = "coding_key_count", defaultValue = "0")
    val codingKeyCount: Long = 0,
    @ColumnInfo(name = "coding_char_count", defaultValue = "0")
    val codingCharCount: Long = 0,
    @ColumnInfo(name = "peak_speed", defaultValue = "0")
    val peakSpeedCharsPerMinute: Long = 0,
)

@Entity(
    tableName = "stats_key_daily",
    primaryKeys = ["day", "key_id"],
)
data class InputStatsKeyEntity(
    @ColumnInfo(name = "day")
    val day: String,
    @ColumnInfo(name = "key_id")
    val keyId: String,
    @ColumnInfo(name = "count")
    val count: Long,
)

@Entity(tableName = "stats_active_days")
data class InputStatsActiveDayEntity(
    @PrimaryKey
    @ColumnInfo(name = "day")
    val day: String,
)

@Entity(tableName = "schema_usage")
data class InputStatsSchemaEntity(
    @PrimaryKey
    @ColumnInfo(name = "schema_id")
    val schemaId: String,
    @ColumnInfo(name = "schema_name")
    val schemaName: String,
    @ColumnInfo(name = "entry_count")
    val entryCount: Long,
    @ColumnInfo(name = "char_count")
    val charCount: Long,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,
)
