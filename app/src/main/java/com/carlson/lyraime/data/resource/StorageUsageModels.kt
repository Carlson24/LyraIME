/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

enum class StorageCategory {
    SHARED_DATA,
    GRAMMAR_MODELS,
    USER_DATA,
    VOICE_MODELS,
    THEMES_FONTS,
    CLIPBOARD,
    INPUT_STATS,
    LOGS,
    CACHE,
    OTHER,
}

data class StorageCategoryUsage(
    val category: StorageCategory,
    val bytes: Long,
)

data class StorageUsageSnapshot(
    val totalBytes: Long,
    val categories: List<StorageCategoryUsage>,
    val freeBytes: Long,
    val deviceTotalBytes: Long,
    val skippedCount: Int,
    val timestampMs: Long,
)
