/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.bench.BenchActivity
import com.carlson.lyraime.ui.compose.components.HomePage
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import com.carlson.lyraime.ui.navigation.SettingsRoute
import com.carlson.lyraime.ui.texteditor.FileBrowserActivity
import com.carlson.lyraime.util.AppUtils
import com.carlson.lyraime.util.FeatureSupport
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Log1
import top.yukonga.miuix.kmp.icon.symbol.MemoryFunction
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class HomeTab(
    @StringRes val labelRes: Int,
    val symbol: VariableSymbol,
) {
    Config(R.string.settings_section_config, MiuixIcons.Symbol.Tune),
    Input(R.string.settings_section_input, MiuixIcons.Symbol.Keyboard),
    Tools(R.string.settings_section_tools, MiuixIcons.Symbol.Tasks),
    Settings(R.string.settings_tab_settings, MiuixIcons.Symbol.Settings),
}

@Composable
fun HomeScreen(
    onNavigate: (SettingsRoute) -> Unit,
    onDeploy: () -> Unit,
    onTestInput: () -> Unit,
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { HomeTab.entries.size })
    val coroutineScope = rememberCoroutineScope()
    val stateHolder = rememberSaveableStateHolder()
    val iconVectors = remember {
        HomeTab.entries.associateWith { it.symbol.toImageVector() }
    }
    val selectedTab = HomeTab.entries[pagerState.targetPage]
    val isAtConfig = pagerState.currentPage == HomeTab.Config.ordinal &&
        pagerState.targetPage == HomeTab.Config.ordinal

    BackHandler(enabled = !isAtConfig) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(HomeTab.Config.ordinal)
        }
    }

    HomePage(
        title = stringResource(R.string.trime_app_name),
        subtitle = stringResource(R.string.trime_app_slogan),
        actions = {
            IconButton(onClick = onDeploy) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = stringResource(R.string.deploy),
                )
            }
            IconButton(onClick = onTestInput) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Keyboard),
                    contentDescription = stringResource(R.string.test_input),
                )
            }
        },
        bottomBar = {
            SettingsTabBar(
                selected = selectedTab,
                icons = iconVectors,
                onSelect = { target ->
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(target.ordinal)
                    }
                },
            )
        },
    ) { padding, scrollBehavior ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val tab = HomeTab.entries[page]
            stateHolder.SaveableStateProvider(tab.name) {
                SettingsList(padding, scrollBehavior = scrollBehavior) {
                    homeTabContent(tab, context, onNavigate)
                }
            }
        }
    }
}

private fun LazyListScope.homeTabContent(
    tab: HomeTab,
    context: Context,
    onNavigate: (SettingsRoute) -> Unit,
) {
    when (tab) {
        HomeTab.Config -> {
            settingsSection(key = "config") {
                val activePackageId by AppPrefs.defaultInstance().profile.activePackageId.rememberPreferenceValue()
                val activePackageName = SchemaPackageManager.getPackageDisplayName(activePackageId)
                HomeRow(
                    title = stringResource(R.string.packages_title),
                    summary = stringResource(R.string.package_in_use_summary, activePackageName),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Folder), null) },
                    onClick = { onNavigate(SettingsRoute.PackageList) },
                )
                HomeRow(
                    title = stringResource(R.string.user_dictionary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Book), null) },
                    onClick = { onNavigate(SettingsRoute.UserDict) },
                )
                HomeRow(
                    title = stringResource(R.string.profile_and_synchronization),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.AccountsSync), null) },
                    onClick = { onNavigate(SettingsRoute.Profile) },
                )
                HomeRow(
                    title = stringResource(R.string.real_time_logs),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Log1), null) },
                    onClick = { AppUtils.launchLogActivity(context) },
                )
            }
        }

        HomeTab.Input -> {
            settingsSection(key = "input") {
                HomeRow(
                    title = stringResource(R.string.input_keyboard_layout),
                    summary = stringResource(R.string.input_keyboard_layout_summary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Keyboard), null) },
                    onClick = { onNavigate(SettingsRoute.InputKeyboard) },
                )
                HomeRow(
                    title = stringResource(R.string.input_appearance),
                    summary = stringResource(R.string.input_appearance_summary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Theme), null) },
                    onClick = { onNavigate(SettingsRoute.InputAppearance) },
                )
                HomeRow(
                    title = stringResource(R.string.input_candidates_preedit),
                    summary = stringResource(R.string.input_candidates_preedit_summary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.ListView), null) },
                    onClick = { onNavigate(SettingsRoute.InputCandidates) },
                )
                HomeRow(
                    title = stringResource(R.string.input_voice_grammar),
                    summary = stringResource(R.string.input_voice_grammar_summary),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Mic), null) },
                    onClick = { onNavigate(SettingsRoute.InputVoiceGrammar) },
                )
            }
        }

        HomeTab.Tools -> {
            settingsSection(key = "tools") {
                HomeRow(
                    title = stringResource(R.string.input_statistics),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.DigitalStatistics), null) },
                    onClick = { onNavigate(SettingsRoute.InputStats) },
                )
                HomeRow(
                    title = stringResource(R.string.text_editor_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.File), null) },
                    onClick = {
                        context.startActivity(Intent(context, FileBrowserActivity::class.java))
                    },
                )
                if (FeatureSupport.gitAndPlum) {
                    HomeRow(
                        title = stringResource(R.string.git_title),
                        icon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_baseline_git_branch_24),
                                contentDescription = null,
                            )
                        },
                        onClick = { onNavigate(SettingsRoute.Git) },
                    )
                }
                HomeRow(
                    title = stringResource(R.string.custom_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Download), null) },
                    onClick = { onNavigate(SettingsRoute.CustomTasks) },
                )
                HomeRow(
                    title = stringResource(R.string.dict_tool_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Translate), null) },
                    onClick = { onNavigate(SettingsRoute.DictTool) },
                )
                HomeRow(
                    title = stringResource(R.string.bench_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.DigitalStatistics), null) },
                    onClick = { BenchActivity.launch(context) },
                )
            }
        }

        HomeTab.Settings -> {
            settingsSection(key = "settings") {
                HomeRow(
                    title = stringResource(R.string.general),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Settings), null) },
                    onClick = { onNavigate(SettingsRoute.General) },
                )
                HomeRow(
                    title = stringResource(R.string.clipboard),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Copy), null) },
                    onClick = { onNavigate(SettingsRoute.Clipboard) },
                )
                HomeRow(
                    title = stringResource(R.string.advanced),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Tune), null) },
                    onClick = { onNavigate(SettingsRoute.Advanced) },
                )
                HomeRow(
                    title = stringResource(R.string.resource_usage_title),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.MemoryFunction), null) },
                    onClick = { onNavigate(SettingsRoute.ResourceUsage) },
                )
                HomeRow(
                    title = stringResource(R.string.about),
                    icon = { Icon(rememberSymbolPainter(MiuixIcons.Symbol.Info), null) },
                    onClick = { onNavigate(SettingsRoute.About) },
                )
            }
        }
    }
}

@Composable
private fun HomeRow(
    title: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    summary: String? = null,
) {
    ArrowPreference(
        title = title,
        summary = summary,
        startAction = {
            Box(modifier = Modifier.padding(end = 16.dp)) {
                icon()
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun SettingsTabBar(
    selected: HomeTab,
    icons: Map<HomeTab, ImageVector>,
    onSelect: (HomeTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
    ) {
        FloatingNavigationBar(
            color = MiuixTheme.colorScheme.surfaceContainer,
            cornerRadius = 26.dp,
            showDivider = true,
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                HomeTab.entries.forEach { item ->
                    TabItem(
                        label = stringResource(item.labelRes),
                        icon = icons.getValue(item),
                        selected = item == selected,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colorScheme = MiuixTheme.colorScheme
    val contentColor = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary
    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            )
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Image(
                imageVector = icon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(contentColor),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = contentColor,
        )
    }
}
