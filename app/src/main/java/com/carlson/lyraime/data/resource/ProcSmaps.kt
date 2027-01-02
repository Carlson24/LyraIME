/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import java.io.BufferedReader
import java.util.Locale

internal class FeaturePathClassifier(
    featureRoots: Map<ResourceFeature, List<String>>,
) {
    private val roots: List<Pair<ResourceFeature, String>> = featureRoots
        .flatMap { (feature, paths) ->
            paths.map { feature to normalizeResourcePath(it) }
        }
        .distinct()
        .sortedByDescending { it.second.length }

    fun classify(rawPath: String): ResourceFeature? {
        val path = rawPath.trim().removeSuffix(" (deleted)")
        if (path.isEmpty()) return null
        val normalized = normalizeResourcePath(path)
        for ((feature, root) in roots) {
            if (normalized == root || normalized.startsWith("$root/")) return feature
        }
        val name = normalized.substringAfterLast('/').lowercase(Locale.ROOT)
        return when {
            name.contains("librime") -> ResourceFeature.RIME

            name.contains("sherpa") ||
                name.contains("onnxruntime") ||
                name.startsWith("libqnn") -> ResourceFeature.VOICE

            else -> null
        }
    }
}

internal class MemoryDetailClassifier(
    featureRoots: Map<ResourceFeature, List<String>>,
    themeRoots: List<String>,
    fontRoots: List<String>,
) {
    private val featureClassifier = FeaturePathClassifier(featureRoots)
    private val rimeRoots = featureRoots[ResourceFeature.RIME].orEmpty().map(::normalizeResourcePath)
    private val voiceRoots = featureRoots[ResourceFeature.VOICE].orEmpty().map(::normalizeResourcePath)
    private val themeRoots = themeRoots.map(::normalizeResourcePath)
    private val fontRoots = fontRoots.map(::normalizeResourcePath)

    fun classify(rawPath: String?): MemoryDetailCategory {
        val path = rawPath?.trim()?.removeSuffix(" (deleted)").orEmpty()
        if (path.isEmpty()) return MemoryDetailCategory.ANONYMOUS
        val normalized = normalizeResourcePath(path)
        val lower = normalized.lowercase(Locale.ROOT)
        if (lower.startsWith("[") ||
            lower.startsWith("/memfd:") ||
            lower.startsWith("/dev/ashmem")
        ) {
            return MemoryDetailCategory.ANONYMOUS
        }

        when (featureClassifier.classify(path)) {
            ResourceFeature.GRAMMAR_MODEL -> return MemoryDetailCategory.GRAMMAR_MODEL

            ResourceFeature.RIME -> return if (matchesAny(normalized, rimeRoots)) {
                MemoryDetailCategory.RIME_DATA
            } else {
                MemoryDetailCategory.RIME_LIBRARIES
            }

            ResourceFeature.VOICE -> return if (matchesAny(normalized, voiceRoots)) {
                MemoryDetailCategory.VOICE_DATA
            } else {
                MemoryDetailCategory.VOICE_LIBRARIES
            }

            ResourceFeature.THEME_FONTS -> return if (matchesAny(normalized, fontRoots)) {
                MemoryDetailCategory.FONTS
            } else if (matchesAny(normalized, themeRoots)) {
                MemoryDetailCategory.THEME_RESOURCES
            } else {
                MemoryDetailCategory.FONTS
            }

            null -> Unit
        }

        return when {
            isUnderAny(normalized, appPathPrefixes) -> MemoryDetailCategory.APP_CODE_AND_RESOURCES
            isUnderAny(normalized, systemPathPrefixes) -> MemoryDetailCategory.SYSTEM_LIBRARIES
            else -> MemoryDetailCategory.OTHER_MAPPINGS
        }
    }

    private fun matchesAny(path: String, roots: List<String>): Boolean = isUnderAny(path, roots)

    private fun isUnderAny(path: String, roots: List<String>): Boolean = roots.any { root ->
        path == root || path.startsWith("$root/")
    }

    private companion object {
        val appPathPrefixes = listOf("/data/app")
        val systemPathPrefixes = listOf(
            "/system",
            "/system_ext",
            "/apex",
            "/vendor",
            "/product",
            "/odm",
        )
    }
}

internal data class SmapsParseResult(
    val featurePssBytes: Map<ResourceFeature, Long>,
    val detailPssBytes: Map<MemoryDetailCategory, Long>,
)

internal class SmapsParser(
    private val featureClassifier: (String) -> ResourceFeature?,
    private val detailClassifier: (String?) -> MemoryDetailCategory,
) {
    fun parse(reader: BufferedReader): SmapsParseResult {
        val featureTotals = mutableMapOf<ResourceFeature, Long>()
        val detailTotals = mutableMapOf<MemoryDetailCategory, Long>()
        var currentFeature: ResourceFeature? = null
        var currentDetail: MemoryDetailCategory? = null
        for (line in reader.lineSequence()) {
            val header = headerRegex.matchEntire(line)
            if (header != null) {
                val path = header.groupValues[1].trim().ifEmpty { null }
                currentFeature = path?.let(featureClassifier)
                currentDetail = detailClassifier(path)
                continue
            }
            val detail = currentDetail ?: continue
            val pss = pssRegex.matchEntire(line.trim()) ?: continue
            val kb = pss.groupValues[1].toLongOrNull()
            if (kb != null) {
                val bytes = kb * 1024L
                detailTotals.merge(detail, bytes, Long::plus)
                currentFeature?.let { featureTotals.merge(it, bytes, Long::plus) }
            }
            currentFeature = null
            currentDetail = null
        }
        return SmapsParseResult(
            featurePssBytes = ResourceFeature.entries.associateWith { featureTotals[it] ?: 0L },
            detailPssBytes = MemoryDetailCategory.entries.associateWith { detailTotals[it] ?: 0L },
        )
    }

    private companion object {
        val headerRegex = Regex(
            """^[0-9a-fA-F]+-[0-9a-fA-F]+\s+\S{4}\s+[0-9a-fA-F]+\s+\S+\s+\d+\s*(.*)$""",
        )
        val pssRegex = Regex("""^Pss:\s+(\d+)\s+kB$""")
    }
}
