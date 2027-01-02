/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.dicttool

import kotlinx.serialization.Serializable

/**
 * One persisted run report entry. The report text lives in `logs/dicts/<reportFile>`.
 */
@Serializable
data class DictReportRecord(
    val id: String,
    val fileName: String,
    val reportFile: String,
    val createdAt: Long,
    val entryCount: Long,
    val commentedCount: Long,
    val previewOnly: Boolean,
)
