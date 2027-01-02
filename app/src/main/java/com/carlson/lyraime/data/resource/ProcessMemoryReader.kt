/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.grammar.GrammarModel
import com.carlson.lyraime.data.grammar.GrammarModelManager
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.link.SherpaSpeechClient
import java.io.File
import java.nio.file.Files

object ProcessMemoryReader {
    fun readOverview(
        context: Context,
        themeCache: ColorManager.BitmapCacheStats?,
    ): MemoryOverview {
        val memoryInfo = Debug.MemoryInfo()
        Debug.getMemoryInfo(memoryInfo)

        fun readStat(name: String): Long = (
            runCatching { memoryInfo.getMemoryStat(name) }.getOrNull()?.toLongOrNull() ?: 0L
            ).coerceAtLeast(0L) * 1024L

        val types = listOf(
            MemoryType.JAVA to "summary.java-heap",
            MemoryType.NATIVE to "summary.native-heap",
            MemoryType.GRAPHICS to "summary.graphics",
            MemoryType.CODE to "summary.code",
            MemoryType.STACK to "summary.stack",
            MemoryType.OTHER to "summary.private-other",
            MemoryType.SYSTEM to "summary.system",
        ).map { (type, key) -> MemoryTypeUsage(type, readStat(key)) }

        val totalPss = readStat("summary.total-pss")
            .takeIf { it > 0L }
            ?: (memoryInfo.totalPss.toLong() * 1024L).takeIf { it > 0L }
            ?: types.sumOf { it.pssBytes }

        val runtime = Runtime.getRuntime()
        val javaUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val javaMax = runtime.maxMemory()

        var systemAvailable: Long? = null
        var systemTotal: Long? = null
        val activityManager = context.getSystemService(ActivityManager::class.java)
        if (activityManager != null) {
            val info = ActivityManager.MemoryInfo()
            runCatching { activityManager.getMemoryInfo(info) }.onSuccess {
                systemAvailable = info.availMem
                systemTotal = info.totalMem
            }
        }

        return MemoryOverview(
            totalPssBytes = totalPss,
            rssBytes = readRssBytes(),
            types = types,
            javaUsedBytes = javaUsed,
            javaMaxBytes = javaMax,
            nativeAllocatedBytes = Debug.getNativeHeapAllocatedSize().coerceAtLeast(0L),
            systemAvailableBytes = systemAvailable,
            systemTotalBytes = systemTotal,
            privateDirtyBytes = memoryInfo.totalPrivateDirty.toLong().coerceAtLeast(0L) * 1024L,
            privateCleanBytes = memoryInfo.totalPrivateClean.toLong().coerceAtLeast(0L) * 1024L,
            sharedDirtyBytes = memoryInfo.totalSharedDirty.toLong().coerceAtLeast(0L) * 1024L,
            sharedCleanBytes = memoryInfo.totalSharedClean.toLong().coerceAtLeast(0L) * 1024L,
            swapPssBytes = readStat("summary.total-swap"),
            themeCacheBytes = themeCache?.bytes,
            themeCacheCount = themeCache?.entryCount,
            voiceLoaded = SherpaSpeechClient.isEngineLoaded(),
            voiceBackend = SherpaSpeechClient.activeBackend(),
            timestampMs = System.currentTimeMillis(),
        )
    }

    fun scanFeatureMappings(context: Context): FeatureMappingSnapshot {
        val smapsPath = File("/proc/self/smaps").toPath()
        if (!Files.isReadable(smapsPath)) {
            return FeatureMappingSnapshot(
                available = false,
                pssBytes = emptyMap(),
                detailPssBytes = emptyMap(),
                timestampMs = System.currentTimeMillis(),
            )
        }
        return runCatching {
            val roots = buildMappingRoots(context)
            val themeRoots = resourcePathVariants(DataManager.themesDir) + resourcePathVariants(DataManager.layoutsDir)
            val fontRoots = resourcePathVariants(DataManager.fontsDir)
            val featureClassifier = FeaturePathClassifier(roots)
            val detailClassifier = MemoryDetailClassifier(roots, themeRoots, fontRoots)
            Files.newBufferedReader(smapsPath).use { reader ->
                SmapsParser(featureClassifier::classify, detailClassifier::classify).parse(reader)
            }
        }.fold(
            onSuccess = { result ->
                FeatureMappingSnapshot(
                    available = true,
                    pssBytes = result.featurePssBytes,
                    detailPssBytes = result.detailPssBytes,
                    timestampMs = System.currentTimeMillis(),
                )
            },
            onFailure = {
                FeatureMappingSnapshot(
                    available = false,
                    pssBytes = emptyMap(),
                    detailPssBytes = emptyMap(),
                    timestampMs = System.currentTimeMillis(),
                )
            },
        )
    }

    private fun buildMappingRoots(context: Context): Map<ResourceFeature, List<String>> {
        val filesDir = context.filesDir
        return mapOf(
            ResourceFeature.RIME to listOf(
                DataManager.sharedDataDir,
                DataManager.userDataBaseDir,
                DataManager.defaultDataDir,
            ).flatMap(::resourcePathVariants),
            ResourceFeature.GRAMMAR_MODEL to GrammarModel.entries
                .map { GrammarModelManager.localFile(it) }
                .flatMap(::resourcePathVariants),
            ResourceFeature.VOICE to listOf(
                File(filesDir, "voice-qnn"),
                File(filesDir, "voice-cpu"),
            ).flatMap(::resourcePathVariants),
            ResourceFeature.THEME_FONTS to listOf(
                DataManager.themesDir,
                DataManager.layoutsDir,
                DataManager.fontsDir,
            ).flatMap(::resourcePathVariants),
        )
    }

    private fun readRssBytes(): Long? = runCatching {
        File("/proc/self/status").bufferedReader().useLines { lines ->
            lines.firstNotNullOfOrNull { line ->
                if (!line.startsWith("VmRSS:")) return@firstNotNullOfOrNull null
                line.removePrefix("VmRSS:")
                    .trim()
                    .substringBefore(' ')
                    .toLongOrNull()
                    ?.times(1024L)
            }
        }
    }.getOrNull()
}
