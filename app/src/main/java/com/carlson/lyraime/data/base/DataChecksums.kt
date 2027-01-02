/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.base

import kotlinx.serialization.Serializable

@Serializable
data class DataChecksums(
    val sha256: String,
    val files: Map<String, String>,
)
