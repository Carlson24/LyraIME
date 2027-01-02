/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [DatabaseBean::class, ClipboardSyncEntity::class], version = 6)
abstract class Database : RoomDatabase() {
    abstract fun databaseDao(): DatabaseDao
    abstract fun clipboardSyncDao(): ClipboardSyncDao
}
