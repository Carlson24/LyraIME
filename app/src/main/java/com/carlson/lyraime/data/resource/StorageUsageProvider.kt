/*
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import android.content.Context
import android.os.StatFs
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.clipboard.ClipboardFileManager
import com.carlson.lyraime.data.db.ClipboardHelper
import com.carlson.lyraime.data.grammar.GrammarModel
import com.carlson.lyraime.data.grammar.GrammarModelManager
import com.carlson.lyraime.data.stats.InputStatsDatabase
import com.carlson.lyraime.link.VoiceModelManager
import java.io.File

object StorageUsageProvider {
    fun read(context: Context): StorageUsageSnapshot {
        val app = context.applicationContext
        val scanRoots = buildList {
            add(File(app.applicationInfo.dataDir))
            runCatching { app.createDeviceProtectedStorageContext().dataDir }
                .getOrNull()
                ?.let(::add)
            app.getExternalFilesDir(null)?.let(::add)
            app.externalCacheDir?.let(::add)
        }

        val result = StorageUsageScanner(scanRoots, buildRules(app)).scan()
        val statFs = runCatching { StatFs(app.filesDir.absolutePath) }.getOrNull()
        return StorageUsageSnapshot(
            totalBytes = result.totalBytes,
            categories = StorageCategory.entries.map { category ->
                StorageCategoryUsage(category, result.categoryBytes[category] ?: 0L)
            },
            freeBytes = statFs?.availableBytes?.coerceAtLeast(0L) ?: 0L,
            deviceTotalBytes = statFs?.totalBytes?.coerceAtLeast(0L) ?: 0L,
            skippedCount = result.skippedCount,
            timestampMs = System.currentTimeMillis(),
        )
    }

    private fun buildRules(context: Context): List<StoragePathRule> {
        val rules = mutableListOf<StoragePathRule>()
        fun dir(category: StorageCategory, file: File) {
            rules += StoragePathRule(category, file.absolutePath, exact = false)
        }

        fun file(category: StorageCategory, file: File) {
            rules += StoragePathRule(category, file.absolutePath, exact = true)
        }

        fun database(category: StorageCategory, name: String) {
            val dbFile = context.getDatabasePath(name)
            val parent = dbFile.parentFile ?: return
            listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
                file(category, File(parent, name + suffix))
            }
        }

        dir(StorageCategory.SHARED_DATA, DataManager.sharedDataDir)
        dir(StorageCategory.SHARED_DATA, File(context.filesDir, "plum"))
        GrammarModel.entries.forEach { model ->
            file(StorageCategory.GRAMMAR_MODELS, GrammarModelManager.localFile(model))
        }
        dir(StorageCategory.USER_DATA, DataManager.userDataBaseDir)
        dir(StorageCategory.USER_DATA, DataManager.defaultDataDir)
        VoiceModelManager.storageRoots().forEach { dir(StorageCategory.VOICE_MODELS, it) }
        dir(StorageCategory.VOICE_MODELS, DataManager.voiceDataDir)
        dir(StorageCategory.THEMES_FONTS, DataManager.themesDir)
        dir(StorageCategory.THEMES_FONTS, DataManager.layoutsDir)
        dir(StorageCategory.THEMES_FONTS, DataManager.fontsDir)
        database(StorageCategory.CLIPBOARD, ClipboardHelper.DATABASE_NAME)
        dir(StorageCategory.CLIPBOARD, File(context.filesDir, ClipboardFileManager.FOLDER_NAME))
        database(StorageCategory.INPUT_STATS, InputStatsDatabase.DATABASE_NAME)
        dir(StorageCategory.LOGS, DataManager.logsDir)
        dir(StorageCategory.CACHE, context.cacheDir)
        context.externalCacheDir?.let { dir(StorageCategory.CACHE, it) }
        context.codeCacheDir?.let { dir(StorageCategory.CACHE, it) }
        return rules
    }
}
