/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface InputStatsDao {
    @Query("SELECT * FROM stats_daily")
    fun observeDailyStats(): Flow<List<InputStatsDailyEntity>>

    @Query("SELECT * FROM schema_usage ORDER BY char_count DESC, last_used_at DESC")
    fun observeSchemaUsage(): Flow<List<InputStatsSchemaEntity>>

    @Query("SELECT * FROM stats_key_daily")
    fun observeKeyUsage(): Flow<List<InputStatsKeyEntity>>

    @Query("SELECT * FROM stats_key_daily")
    suspend fun getAllKeyUsage(): List<InputStatsKeyEntity>

    @Query("SELECT * FROM stats_active_days")
    fun observeActiveDays(): Flow<List<InputStatsActiveDayEntity>>

    @Query("SELECT * FROM stats_active_days")
    suspend fun getAllActiveDays(): List<InputStatsActiveDayEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertActiveDay(entity: InputStatsActiveDayEntity): Long

    @Query("SELECT * FROM stats_daily")
    suspend fun getAllDaily(): List<InputStatsDailyEntity>

    @Query("SELECT * FROM schema_usage")
    suspend fun getAllSchemas(): List<InputStatsSchemaEntity>

    @Query(
        """
        UPDATE stats_daily
        SET entry_count = entry_count + :entryCount,
            char_count = char_count + :charCount,
            active_ms = active_ms + :activeMs,
            timed_chars = timed_chars + :timedChars,
            duration_ms = duration_ms + :durationMs,
            keystroke_count = keystroke_count + :keystrokeCount,
            key_press_count = key_press_count + :keyPressCount,
            key_active_ms = key_active_ms + :keyActiveMs,
            coding_key_count = coding_key_count + :codingKeyCount,
            coding_char_count = coding_char_count + :codingCharCount,
            peak_speed = MAX(peak_speed, :peakSpeed)
        WHERE day = :day
          AND origin = :origin
          AND dimension = :dimension
          AND bucket = :bucket
        """,
    )
    suspend fun updateDaily(
        day: String,
        origin: String,
        dimension: String,
        bucket: Int,
        entryCount: Long,
        charCount: Long,
        activeMs: Long,
        timedChars: Long,
        durationMs: Long,
        keystrokeCount: Long,
        keyPressCount: Long,
        keyActiveMs: Long,
        codingKeyCount: Long,
        codingCharCount: Long,
        peakSpeed: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDaily(entity: InputStatsDailyEntity): Long

    @Query(
        """
        UPDATE schema_usage
        SET schema_name = :schemaName,
            entry_count = entry_count + :entryCount,
            char_count = char_count + :charCount,
            last_used_at = MAX(last_used_at, :lastUsedAt)
        WHERE schema_id = :schemaId
        """,
    )
    suspend fun updateSchema(
        schemaId: String,
        schemaName: String,
        entryCount: Long,
        charCount: Long,
        lastUsedAt: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSchema(entity: InputStatsSchemaEntity): Long

    @Query("DELETE FROM stats_daily")
    suspend fun deleteAllDaily()

    @Query("DELETE FROM schema_usage")
    suspend fun deleteAllSchemas()

    @Query(
        """
        UPDATE stats_key_daily
        SET count = count + :count
        WHERE day = :day AND key_id = :keyId
        """,
    )
    suspend fun updateKeyUsage(
        day: String,
        keyId: String,
        count: Long,
    ): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertKeyUsage(entity: InputStatsKeyEntity): Long

    @Query("DELETE FROM stats_key_daily")
    suspend fun deleteAllKeyUsage()

    @Query("DELETE FROM stats_active_days")
    suspend fun deleteAllActiveDays()
}
