/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import com.carlson.lyraime.link.VoiceBackend

enum class MemoryType {
    JAVA,
    NATIVE,
    GRAPHICS,
    CODE,
    STACK,
    OTHER,
    SYSTEM,
}

enum class ResourceFeature {
    RIME,
    GRAMMAR_MODEL,
    VOICE,
    THEME_FONTS,
}

data class MemoryTypeUsage(
    val type: MemoryType,
    val pssBytes: Long,
)

enum class MemoryDetailCategory {
    APP_CODE_AND_RESOURCES,
    RIME_LIBRARIES,
    RIME_DATA,
    GRAMMAR_MODEL,
    VOICE_LIBRARIES,
    VOICE_DATA,
    THEME_RESOURCES,
    FONTS,
    SYSTEM_LIBRARIES,
    OTHER_MAPPINGS,
    ANONYMOUS,
}

data class FeatureMappingSnapshot(
    val available: Boolean,
    val pssBytes: Map<ResourceFeature, Long>,
    val detailPssBytes: Map<MemoryDetailCategory, Long>,
    val timestampMs: Long,
)

data class MemoryOverview(
    val totalPssBytes: Long,
    val rssBytes: Long?,
    val types: List<MemoryTypeUsage>,
    val javaUsedBytes: Long,
    val javaMaxBytes: Long,
    val nativeAllocatedBytes: Long,
    val systemAvailableBytes: Long?,
    val systemTotalBytes: Long?,
    val privateDirtyBytes: Long,
    val privateCleanBytes: Long,
    val sharedDirtyBytes: Long,
    val sharedCleanBytes: Long,
    val swapPssBytes: Long,
    val themeCacheBytes: Long?,
    val themeCacheCount: Int?,
    val voiceLoaded: Boolean,
    val voiceBackend: VoiceBackend?,
    val timestampMs: Long,
)
