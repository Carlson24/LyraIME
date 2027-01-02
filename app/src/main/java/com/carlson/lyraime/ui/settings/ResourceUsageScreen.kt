/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.carlson.lyraime.R
import com.carlson.lyraime.data.resource.FeatureMappingSnapshot
import com.carlson.lyraime.data.resource.MemoryDetailCategory
import com.carlson.lyraime.data.resource.MemoryOverview
import com.carlson.lyraime.data.resource.MemoryType
import com.carlson.lyraime.data.resource.ProcessMemoryReader
import com.carlson.lyraime.data.resource.ResourceFeature
import com.carlson.lyraime.data.resource.StorageCategory
import com.carlson.lyraime.data.resource.StorageUsageProvider
import com.carlson.lyraime.data.resource.StorageUsageSnapshot
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.SettingsRowDivider
import com.carlson.lyraime.ui.compose.components.settingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ResourceTab(
    @StringRes val titleRes: Int,
) {
    Memory(R.string.resource_tab_memory),
    Storage(R.string.resource_tab_storage),
}

@Composable
fun ResourceUsageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tab by rememberSaveable { mutableStateOf(ResourceTab.Memory) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var overview by remember { mutableStateOf<MemoryOverview?>(null) }
    var overviewError by remember { mutableStateOf(false) }
    var mappings by remember { mutableStateOf<FeatureMappingSnapshot?>(null) }
    var storage by remember { mutableStateOf<StorageUsageSnapshot?>(null) }
    var storageLoading by remember { mutableStateOf(false) }
    var storageError by remember { mutableStateOf(false) }

    LaunchedEffect(tab, refreshTick, lifecycleOwner) {
        if (tab != ResourceTab.Memory) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val cacheStats = ColorManager.bitmapCacheStats()
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        ProcessMemoryReader.readOverview(context.applicationContext, cacheStats)
                    }
                }
                result.onSuccess {
                    overview = it
                    overviewError = false
                }.onFailure {
                    overviewError = true
                }
                delay(2_000)
            }
        }
    }

    LaunchedEffect(tab, refreshTick, lifecycleOwner) {
        if (tab != ResourceTab.Memory) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val snapshot = withContext(Dispatchers.IO) {
                    runCatching {
                        ProcessMemoryReader.scanFeatureMappings(context.applicationContext)
                    }.getOrNull()
                }
                if (snapshot != null) mappings = snapshot
                delay(10_000)
            }
        }
    }

    LaunchedEffect(tab, refreshTick) {
        if (tab != ResourceTab.Storage) return@LaunchedEffect
        storageLoading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { StorageUsageProvider.read(context.applicationContext) }
        }
        result.onSuccess {
            storage = it
            storageError = false
        }.onFailure {
            storageError = true
        }
        storageLoading = false
    }

    val memoryOverviewTitle = stringResource(R.string.resource_memory_overview_title)
    val memoryCompositionTitle = stringResource(R.string.resource_memory_composition_title)
    val memoryTypesTitle = stringResource(R.string.resource_memory_types_title)
    val memoryFeaturesTitle = stringResource(R.string.resource_memory_features_title)
    val memoryDetailsTitle = stringResource(R.string.resource_memory_details_title)
    val storageOverviewTitle = stringResource(R.string.resource_storage_overview_title)
    val storageCategoriesTitle = stringResource(R.string.resource_storage_categories_title)

    SettingsPage(
        title = stringResource(R.string.resource_usage_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = { refreshTick++ }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = stringResource(R.string.resource_refresh),
                )
            }
        },
    ) { padding ->
        SettingsList(padding) {
            item(key = "resource-tabs") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(modifier = Modifier.widthIn(max = 264.dp)) {
                        TabRow(
                            tabs = ResourceTab.entries.map { stringResource(it.titleRes) },
                            selectedTabIndex = tab.ordinal,
                            onTabSelected = { tab = ResourceTab.entries[it] },
                            minWidth = 120.dp,
                            maxWidth = 120.dp,
                            itemSpacing = 8.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            when (tab) {
                ResourceTab.Memory -> memoryContent(
                    overview = overview,
                    overviewError = overviewError,
                    mappings = mappings,
                    overviewTitle = memoryOverviewTitle,
                    compositionTitle = memoryCompositionTitle,
                    typesTitle = memoryTypesTitle,
                    featuresTitle = memoryFeaturesTitle,
                    detailsTitle = memoryDetailsTitle,
                )

                ResourceTab.Storage -> storageContent(
                    storage = storage,
                    loading = storageLoading,
                    error = storageError,
                    overviewTitle = storageOverviewTitle,
                    categoriesTitle = storageCategoriesTitle,
                )
            }
        }
    }
}

private fun LazyListScope.memoryContent(
    overview: MemoryOverview?,
    overviewError: Boolean,
    mappings: FeatureMappingSnapshot?,
    overviewTitle: String,
    compositionTitle: String,
    typesTitle: String,
    featuresTitle: String,
    detailsTitle: String,
) {
    settingsSection(title = overviewTitle, key = "resource-memory-overview") {
        if (overview == null) {
            ResourceHint(
                text = stringResource(
                    if (overviewError) R.string.resource_load_failed else R.string.resource_loading,
                ),
            )
            return@settingsSection
        }
        ResourceRow(
            title = stringResource(R.string.resource_total_pss),
            value = formatByteSize(overview.totalPssBytes),
            emphasize = true,
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_rss),
            value = overview.rssBytes?.let(::formatByteSize) ?: "—",
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_java_heap),
            subtitle = stringResource(R.string.resource_java_heap_summary),
            value = stringResource(
                R.string.resource_ratio,
                formatByteSize(overview.javaUsedBytes),
                formatByteSize(overview.javaMaxBytes),
            ),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_native_heap),
            value = formatByteSize(overview.nativeAllocatedBytes),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_system_memory),
            subtitle = stringResource(R.string.resource_system_memory_summary),
            value = if (overview.systemAvailableBytes != null && overview.systemTotalBytes != null) {
                stringResource(
                    R.string.resource_ratio,
                    formatByteSize(overview.systemAvailableBytes),
                    formatByteSize(overview.systemTotalBytes),
                )
            } else {
                "—"
            },
        )
    }

    settingsSection(title = compositionTitle, key = "resource-memory-composition") {
        if (overview == null) {
            ResourceHint(
                text = stringResource(
                    if (overviewError) R.string.resource_load_failed else R.string.resource_loading,
                ),
            )
            return@settingsSection
        }
        ResourceRow(
            title = stringResource(R.string.resource_private_dirty),
            value = formatByteSize(overview.privateDirtyBytes),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_private_clean),
            value = formatByteSize(overview.privateCleanBytes),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_shared_dirty),
            value = formatByteSize(overview.sharedDirtyBytes),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_shared_clean),
            value = formatByteSize(overview.sharedCleanBytes),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_swap_pss),
            value = formatByteSize(overview.swapPssBytes),
        )
        Text(
            text = stringResource(R.string.resource_memory_composition_note),
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp),
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }

    settingsSection(title = typesTitle, key = "resource-memory-types") {
        val usedTypes = overview?.types.orEmpty().filter { it.pssBytes > 0L }
        if (usedTypes.isEmpty()) {
            ResourceHint(
                text = stringResource(
                    if (overview == null && overviewError) {
                        R.string.resource_load_failed
                    } else {
                        R.string.resource_loading
                    },
                ),
            )
            return@settingsSection
        }
        val totalPss = overview?.totalPssBytes ?: 0L
        usedTypes.forEachIndexed { index, usage ->
            val percent = if (totalPss > 0L) {
                (usage.pssBytes * 100 / totalPss).coerceIn(0L, 100L).toInt()
            } else {
                0
            }
            ResourceRow(
                title = memoryTypeLabel(usage.type),
                value = stringResource(
                    R.string.resource_value_percent,
                    formatByteSize(usage.pssBytes),
                    percent,
                ),
            )
            if (index != usedTypes.lastIndex) {
                SettingsRowDivider()
            }
        }
    }

    settingsSection(title = featuresTitle, key = "resource-memory-features") {
        ResourceRow(
            title = stringResource(R.string.resource_feature_rime),
            subtitle = featureSplitSubtitle(
                mappings,
                MemoryDetailCategory.RIME_LIBRARIES,
                MemoryDetailCategory.RIME_DATA,
                R.string.resource_split_rime,
            ),
            value = featureMappingValue(mappings, ResourceFeature.RIME),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_feature_grammar),
            value = featureMappingValue(mappings, ResourceFeature.GRAMMAR_MODEL),
        )
        SettingsRowDivider()
        val voiceStatus = when {
            overview == null -> stringResource(
                if (overviewError) R.string.resource_load_failed else R.string.resource_loading,
            )

            !overview.voiceLoaded -> stringResource(R.string.resource_voice_not_loaded)

            overview.voiceBackend != null -> stringResource(
                R.string.resource_voice_loaded_backend,
                overview.voiceBackend.name,
            )

            else -> stringResource(R.string.resource_voice_loaded)
        }
        val voiceSplit = featureSplitSubtitle(
            mappings,
            MemoryDetailCategory.VOICE_LIBRARIES,
            MemoryDetailCategory.VOICE_DATA,
            R.string.resource_split_voice,
        )
        ResourceRow(
            title = stringResource(R.string.resource_feature_voice),
            subtitle = if (voiceSplit != null) "$voiceStatus\n$voiceSplit" else voiceStatus,
            value = featureMappingValue(mappings, ResourceFeature.VOICE),
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_feature_theme),
            subtitle = featureSplitSubtitle(
                mappings,
                MemoryDetailCategory.THEME_RESOURCES,
                MemoryDetailCategory.FONTS,
                R.string.resource_split_theme,
            ),
            value = featureMappingValue(mappings, ResourceFeature.THEME_FONTS),
        )
        SettingsRowDivider()
        val cacheSubtitle = when {
            overview == null -> stringResource(
                if (overviewError) R.string.resource_load_failed else R.string.resource_loading,
            )

            overview.themeCacheCount != null -> stringResource(
                R.string.resource_theme_cache_entries,
                overview.themeCacheCount,
            )

            else -> stringResource(R.string.resource_theme_cache_uninitialized)
        }
        ResourceRow(
            title = stringResource(R.string.resource_theme_cache),
            subtitle = cacheSubtitle,
            value = overview?.themeCacheBytes?.let(::formatByteSize) ?: "—",
        )
    }

    settingsSection(title = detailsTitle, key = "resource-memory-details") {
        val snapshot = mappings
        when {
            snapshot == null -> ResourceHint(text = stringResource(R.string.resource_loading))

            !snapshot.available -> ResourceHint(text = stringResource(R.string.resource_system_restricted))

            else -> {
                val details = MemoryDetailCategory.entries.mapNotNull { category ->
                    val bytes = snapshot.detailPssBytes[category] ?: 0L
                    if (bytes > 0L) category to bytes else null
                }
                if (details.isEmpty()) {
                    ResourceHint(text = stringResource(R.string.resource_mapping_empty))
                    return@settingsSection
                }
                details.forEachIndexed { index, (category, bytes) ->
                    ResourceRow(
                        title = memoryDetailLabel(category),
                        value = formatByteSize(bytes),
                    )
                    if (index != details.lastIndex) {
                        SettingsRowDivider()
                    }
                }
                Text(
                    text = stringResource(R.string.resource_memory_detail_note),
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }

    item(key = "resource-memory-note") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.resource_memory_note),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (overview != null) {
                Text(
                    text = stringResource(
                        R.string.resource_memory_updated,
                        formatTime(overview.timestampMs),
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (overviewError && overview != null) {
                Text(
                    text = stringResource(R.string.resource_load_failed),
                    modifier = Modifier.padding(top = 4.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun LazyListScope.storageContent(
    storage: StorageUsageSnapshot?,
    loading: Boolean,
    error: Boolean,
    overviewTitle: String,
    categoriesTitle: String,
) {
    settingsSection(title = overviewTitle, key = "resource-storage-overview") {
        if (storage == null) {
            if (loading) {
                ResourceHint(text = stringResource(R.string.resource_loading))
            } else {
                ResourceHint(
                    text = stringResource(
                        if (error) R.string.resource_load_failed else R.string.resource_loading,
                    ),
                )
            }
            return@settingsSection
        }
        if (loading) {
            LinearProgressIndicator(
                progress = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        ResourceRow(
            title = stringResource(R.string.resource_storage_total),
            value = formatByteSize(storage.totalBytes),
            emphasize = true,
        )
        SettingsRowDivider()
        ResourceRow(
            title = stringResource(R.string.resource_device_storage),
            subtitle = stringResource(R.string.resource_device_storage_summary),
            value = if (storage.deviceTotalBytes > 0L) {
                stringResource(
                    R.string.resource_ratio,
                    formatByteSize(storage.freeBytes),
                    formatByteSize(storage.deviceTotalBytes),
                )
            } else {
                "—"
            },
        )
    }

    settingsSection(title = categoriesTitle, key = "resource-storage-categories") {
        if (storage == null) {
            ResourceHint(
                text = stringResource(
                    if (error) R.string.resource_load_failed else R.string.resource_loading,
                ),
            )
            return@settingsSection
        }
        storage.categories.forEachIndexed { index, usage ->
            ResourceRow(
                title = storageCategoryLabel(usage.category),
                value = formatByteSize(usage.bytes),
            )
            if (index != storage.categories.lastIndex) {
                SettingsRowDivider()
            }
        }
    }

    item(key = "resource-storage-note") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.resource_storage_note),
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (storage != null) {
                Text(
                    text = stringResource(
                        R.string.resource_storage_updated,
                        formatTime(storage.timestampMs),
                    ),
                    modifier = Modifier.padding(top = 4.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                if (storage.skippedCount > 0) {
                    Text(
                        text = stringResource(
                            R.string.resource_storage_skipped,
                            storage.skippedCount,
                        ),
                        modifier = Modifier.padding(top = 4.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.error,
                    )
                }
            }
            if (error && storage != null) {
                Text(
                    text = stringResource(R.string.resource_load_failed),
                    modifier = Modifier.padding(top = 4.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ResourceRow(
    title: String,
    value: String,
    subtitle: String? = null,
    emphasize: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = if (emphasize) 15.sp else 14.sp,
                fontWeight = if (emphasize) FontWeight.Medium else FontWeight.Normal,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = if (emphasize) 20.sp else 14.sp,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Medium,
            color = if (emphasize) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ResourceHint(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        fontSize = 14.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun memoryTypeLabel(type: MemoryType): String = stringResource(
    when (type) {
        MemoryType.JAVA -> R.string.resource_type_java
        MemoryType.NATIVE -> R.string.resource_type_native
        MemoryType.GRAPHICS -> R.string.resource_type_graphics
        MemoryType.CODE -> R.string.resource_type_code
        MemoryType.STACK -> R.string.resource_type_stack
        MemoryType.OTHER -> R.string.resource_type_other
        MemoryType.SYSTEM -> R.string.resource_type_system
    },
)

@Composable
private fun storageCategoryLabel(category: StorageCategory): String = stringResource(
    when (category) {
        StorageCategory.SHARED_DATA -> R.string.resource_storage_shared
        StorageCategory.GRAMMAR_MODELS -> R.string.resource_storage_grammar
        StorageCategory.USER_DATA -> R.string.resource_storage_user
        StorageCategory.VOICE_MODELS -> R.string.resource_storage_voice
        StorageCategory.THEMES_FONTS -> R.string.resource_storage_themes
        StorageCategory.CLIPBOARD -> R.string.resource_storage_clipboard
        StorageCategory.INPUT_STATS -> R.string.resource_storage_stats
        StorageCategory.LOGS -> R.string.resource_storage_logs
        StorageCategory.CACHE -> R.string.resource_storage_cache
        StorageCategory.OTHER -> R.string.resource_storage_other
    },
)

@Composable
private fun memoryDetailLabel(category: MemoryDetailCategory): String = stringResource(
    when (category) {
        MemoryDetailCategory.APP_CODE_AND_RESOURCES -> R.string.resource_detail_app
        MemoryDetailCategory.RIME_LIBRARIES -> R.string.resource_detail_rime_libs
        MemoryDetailCategory.RIME_DATA -> R.string.resource_detail_rime_data
        MemoryDetailCategory.GRAMMAR_MODEL -> R.string.resource_detail_grammar
        MemoryDetailCategory.VOICE_LIBRARIES -> R.string.resource_detail_voice_libs
        MemoryDetailCategory.VOICE_DATA -> R.string.resource_detail_voice_data
        MemoryDetailCategory.THEME_RESOURCES -> R.string.resource_detail_theme
        MemoryDetailCategory.FONTS -> R.string.resource_detail_fonts
        MemoryDetailCategory.SYSTEM_LIBRARIES -> R.string.resource_detail_system
        MemoryDetailCategory.OTHER_MAPPINGS -> R.string.resource_detail_other
        MemoryDetailCategory.ANONYMOUS -> R.string.resource_detail_anonymous
    },
)

@Composable
private fun featureSplitSubtitle(
    snapshot: FeatureMappingSnapshot?,
    left: MemoryDetailCategory,
    right: MemoryDetailCategory,
    @StringRes formatRes: Int,
): String? {
    if (snapshot == null || !snapshot.available) return null
    val leftBytes = snapshot.detailPssBytes[left] ?: 0L
    val rightBytes = snapshot.detailPssBytes[right] ?: 0L
    return stringResource(formatRes, formatByteSize(leftBytes), formatByteSize(rightBytes))
}

@Composable
private fun featureMappingValue(
    snapshot: FeatureMappingSnapshot?,
    feature: ResourceFeature,
): String = when {
    snapshot == null -> stringResource(R.string.resource_loading)

    !snapshot.available -> stringResource(R.string.resource_system_restricted)

    else -> {
        val bytes = snapshot.pssBytes[feature] ?: 0L
        if (bytes > 0L) {
            formatByteSize(bytes)
        } else {
            stringResource(R.string.resource_not_loaded)
        }
    }
}

private fun formatByteSize(bytes: Long): String {
    val value = bytes.coerceAtLeast(0L)
    if (value < 1024L) return "$value B"
    val units = listOf("KB", "MB", "GB", "TB")
    var scaled = value.toDouble()
    var unitIndex = -1
    while (scaled >= 1024.0 && unitIndex < units.lastIndex) {
        scaled /= 1024.0
        unitIndex++
    }
    return if (scaled >= 100.0) {
        String.format(Locale.US, "%.0f %s", scaled, units[unitIndex])
    } else {
        String.format(Locale.US, "%.1f %s", scaled, units[unitIndex])
    }
}

private fun formatTime(millis: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
