/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.stats

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        InputStatsDailyEntity::class,
        InputStatsSchemaEntity::class,
        InputStatsKeyEntity::class,
        InputStatsActiveDayEntity::class,
    ],
    version = 6,
)
abstract class InputStatsDatabase : RoomDatabase() {
    abstract fun inputStatsDao(): InputStatsDao

    companion object {
        const val DATABASE_NAME = "input_stats.db"

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN active_ms INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN timed_chars INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN duration_ms INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN key_press_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN key_active_ms INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stats_active_days` (
                        `day` TEXT NOT NULL,
                        PRIMARY KEY(`day`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `stats_active_days` (`day`) SELECT DISTINCT `day` FROM `stats_daily` WHERE `day` != '${InputStats.ARCHIVE_DAY}'",
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO `stats_active_days` (`day`) SELECT DISTINCT `day` FROM `stats_key_daily` WHERE `day` != '${InputStats.ARCHIVE_DAY}'",
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN keystroke_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN coding_key_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN coding_char_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE stats_daily ADD COLUMN peak_speed INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stats_key_daily` (
                        `day` TEXT NOT NULL,
                        `key_id` TEXT NOT NULL,
                        `count` INTEGER NOT NULL,
                        PRIMARY KEY(`day`, `key_id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        @Volatile
        private var instance: InputStatsDatabase? = null

        fun get(context: Context): InputStatsDatabase = instance ?: synchronized(this) {
            instance ?: Room
                .databaseBuilder(context.applicationContext, InputStatsDatabase::class.java, DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration(true)
                .build()
                .also { instance = it }
        }
    }
}
