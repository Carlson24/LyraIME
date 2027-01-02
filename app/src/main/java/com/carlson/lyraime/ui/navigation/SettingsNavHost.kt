/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.carlson.lyraime.ui.settings.AboutScreen
import com.carlson.lyraime.ui.settings.AdvancedSettingsScreen
import com.carlson.lyraime.ui.settings.ClipboardBasicSettingsScreen
import com.carlson.lyraime.ui.settings.ClipboardRulesSettingsScreen
import com.carlson.lyraime.ui.settings.ClipboardSettingsScreen
import com.carlson.lyraime.ui.settings.ClipboardSyncSettingsScreen
import com.carlson.lyraime.ui.settings.CustomTaskDetailScreen
import com.carlson.lyraime.ui.settings.CustomTasksSettingsScreen
import com.carlson.lyraime.ui.settings.GeneralSettingsScreen
import com.carlson.lyraime.ui.settings.GitHubScreen
import com.carlson.lyraime.ui.settings.GitSectionScreen
import com.carlson.lyraime.ui.settings.GitSettingsSection
import com.carlson.lyraime.ui.settings.GrammarModelSettingsScreen
import com.carlson.lyraime.ui.settings.HomeScreen
import com.carlson.lyraime.ui.settings.InputAppearanceScreen
import com.carlson.lyraime.ui.settings.InputCandidatesBarStyleScreen
import com.carlson.lyraime.ui.settings.InputCandidatesBehaviorScreen
import com.carlson.lyraime.ui.settings.InputCandidatesScreen
import com.carlson.lyraime.ui.settings.InputCandidatesWindowStyleScreen
import com.carlson.lyraime.ui.settings.InputKeyboardBehaviorScreen
import com.carlson.lyraime.ui.settings.InputKeyboardLayoutScreen
import com.carlson.lyraime.ui.settings.InputKeyboardLiquidScreen
import com.carlson.lyraime.ui.settings.InputKeyboardScreen
import com.carlson.lyraime.ui.settings.InputKeyboardSizeScreen
import com.carlson.lyraime.ui.settings.InputLiquidCategoriesScreen
import com.carlson.lyraime.ui.settings.InputStatsSettingsScreen
import com.carlson.lyraime.ui.settings.InputVoiceGrammarScreen
import com.carlson.lyraime.ui.settings.KeyFeedbackSettingsScreen
import com.carlson.lyraime.ui.settings.LicenseSettingsScreen
import com.carlson.lyraime.ui.settings.PackageListSettingsScreen
import com.carlson.lyraime.ui.settings.PlumSettingsScreen
import com.carlson.lyraime.ui.settings.PreeditSettingsScreen
import com.carlson.lyraime.ui.settings.ProfileSection
import com.carlson.lyraime.ui.settings.ProfileSectionScreen
import com.carlson.lyraime.ui.settings.ProfileSettingsScreen
import com.carlson.lyraime.ui.settings.ResourceUsageScreen
import com.carlson.lyraime.ui.settings.SchemaListSettingsScreen
import com.carlson.lyraime.ui.settings.SyncInputSettingsScreen
import com.carlson.lyraime.ui.settings.ThemeFontsScreen
import com.carlson.lyraime.ui.settings.ToolbarCandidatesEditorScreen
import com.carlson.lyraime.ui.settings.ToolbarPopupEditorScreen
import com.carlson.lyraime.ui.settings.ToolbarPopupTypeScreen
import com.carlson.lyraime.ui.settings.ToolbarSettingsScreen
import com.carlson.lyraime.ui.settings.ToolbarTopEditorScreen
import com.carlson.lyraime.ui.settings.UserDictSettingsScreen
import com.carlson.lyraime.ui.settings.VoiceInputSettingsScreen
import com.carlson.lyraime.ui.settings.dicttool.DictToolSettingsScreen
import com.carlson.lyraime.ui.settings.layouteditor.LayoutEditorScreen
import com.carlson.lyraime.ui.settings.rememberCustomTasksState
import com.carlson.lyraime.ui.settings.themeeditor.ThemeEditorScreen
import com.carlson.lyraime.util.FeatureSupport
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavMotion
import top.yukonga.miuix.kmp.nav.transition.NavSettleSpec
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navDirectionalTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import kotlin.math.roundToInt

/**
 * Critically damped settle: the motion runs long enough to decelerate into place instead of
 * stopping abruptly. `navDirectionalTransition` takes the programmatic curve from the pop branch.
 */
private val SettleMotion = NavMotion(
    programmatic = NavSettleSpec.Spring(dampingRatio = 1f, stiffness = 200f),
)

/**
 * Forward navigation: the entering page slides in from the trailing edge at full width while the
 * covered page parallaxes a quarter width toward the leading edge.
 */
private val PushTransition: NavTransition = navGraphicsTransition(
    opaqueDepth = 1f,
    motion = SettleMotion,
) { scope ->
    val width = scope.layoutSize.width.toFloat()
    val depth = scope.relativeDepth
    val rtl = scope.layoutDirection == LayoutDirection.Rtl
    if (depth <= 0f) {
        val progress = (-depth).coerceIn(0f, 1f)
        translationX = ((if (rtl) -1f else 1f) * progress * width).roundToInt().toFloat()
    } else {
        val progress = depth.coerceIn(0f, 1f)
        translationX = (if (rtl) 1f else -1f) * progress * width * 0.25f
        alpha = 1f - 0.1f * progress
    }
}

/**
 * Back navigation: the leaving page fades out while drifting a short distance toward the trailing
 * edge, and the revealed page stays still and fully opaque so the return reads as a soft dissolve
 * instead of the full-width slide used when entering.
 */
private val PopTransition: NavTransition = navGraphicsTransition(
    opaqueDepth = 1f,
    motion = SettleMotion,
) { scope ->
    val width = scope.layoutSize.width.toFloat()
    val depth = scope.relativeDepth
    val rtl = scope.layoutDirection == LayoutDirection.Rtl
    if (depth <= 0f) {
        val progress = (-depth).coerceIn(0f, 1f)
        translationX = (if (rtl) -1f else 1f) * progress * width * 0.30f
        alpha = 1f - progress
        scaleX = 1f - 0.02f * progress
        scaleY = 1f - 0.02f * progress
    }
}

@Composable
private fun UnsupportedFeatureRedirect(onBack: () -> Unit) {
    LaunchedEffect(Unit) { onBack() }
}

@Composable
fun SettingsNavHost(
    nav: NavController,
    onExit: () -> Unit,
    onDeploy: () -> Unit,
    onTestInput: () -> Unit,
) {
    val swipeDismiss = if (LocalLayoutDirection.current == LayoutDirection.Ltr) {
        NavSwipeDirection.LeftToRight
    } else {
        NavSwipeDirection.RightToLeft
    }
    val cornerRadius = rememberNavSystemCornerRadius()
    val customTasksState = rememberCustomTasksState()
    val effects = remember(cornerRadius) {
        NavDisplayEffects(
            enableCornerClip = true,
            cornerClipRadius = cornerRadius,
            dimAmount = 0f,
        )
    }

    NavDisplay(
        navController = nav,
        onBack = {
            if (!nav.pop()) onExit()
        },
        transition = navDirectionalTransition(
            push = PushTransition,
            pop = PopTransition,
        ),
        effects = effects,
    ) {
        entry<SettingsRoute.Main> {
            HomeScreen(
                onNavigate = { nav.push(it) },
                onDeploy = onDeploy,
                onTestInput = onTestInput,
            )
        }
        entry<SettingsRoute.General>(swipeDismiss = swipeDismiss) {
            GeneralSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputKeyboard>(swipeDismiss = swipeDismiss) {
            InputKeyboardScreen(
                onBack = { nav.pop() },
                onOpenLayout = { nav.push(SettingsRoute.InputKeyboardLayout) },
                onOpenBehavior = { nav.push(SettingsRoute.InputKeyboardBehavior) },
                onOpenSize = { nav.push(SettingsRoute.InputKeyboardSize) },
                onOpenLiquid = { nav.push(SettingsRoute.InputKeyboardLiquid) },
                onOpenKeyFeedback = { nav.push(SettingsRoute.KeyFeedback) },
            )
        }
        entry<SettingsRoute.InputKeyboardLayout>(swipeDismiss = swipeDismiss) {
            InputKeyboardLayoutScreen(
                onBack = { nav.pop() },
                onOpenLayoutEditor = { nav.push(SettingsRoute.LayoutEditor) },
            )
        }
        entry<SettingsRoute.LayoutEditor>(swipeDismiss = NavSwipeDirection.None) {
            LayoutEditorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputKeyboardBehavior>(swipeDismiss = swipeDismiss) {
            InputKeyboardBehaviorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputKeyboardSize>(swipeDismiss = swipeDismiss) {
            InputKeyboardSizeScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputKeyboardLiquid>(swipeDismiss = swipeDismiss) {
            InputKeyboardLiquidScreen(
                onBack = { nav.pop() },
                onOpenCategories = { nav.push(SettingsRoute.InputKeyboardLiquidCategories) },
            )
        }
        entry<SettingsRoute.InputKeyboardLiquidCategories>(swipeDismiss = swipeDismiss) {
            InputLiquidCategoriesScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputAppearance>(swipeDismiss = swipeDismiss) {
            InputAppearanceScreen(
                onBack = { nav.pop() },
                onOpenThemeFonts = { nav.push(SettingsRoute.ThemeFonts) },
                onOpenThemeEditor = { nav.push(SettingsRoute.ThemeEditor) },
            )
        }
        entry<SettingsRoute.InputCandidates>(swipeDismiss = swipeDismiss) {
            InputCandidatesScreen(
                onBack = { nav.pop() },
                onOpenBehavior = { nav.push(SettingsRoute.InputCandidatesBehavior) },
                onOpenWindowStyle = { nav.push(SettingsRoute.InputCandidatesWindowStyle) },
                onOpenBarStyle = { nav.push(SettingsRoute.InputCandidatesBarStyle) },
                onOpenToolbar = { nav.push(SettingsRoute.Toolbar) },
                onOpenPreedit = { nav.push(SettingsRoute.Preedit) },
                onOpenSyncInput = { nav.push(SettingsRoute.SyncInput) },
            )
        }
        entry<SettingsRoute.InputCandidatesBehavior>(swipeDismiss = swipeDismiss) {
            InputCandidatesBehaviorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputCandidatesWindowStyle>(swipeDismiss = swipeDismiss) {
            InputCandidatesWindowStyleScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputCandidatesBarStyle>(swipeDismiss = swipeDismiss) {
            InputCandidatesBarStyleScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputVoiceGrammar>(swipeDismiss = swipeDismiss) {
            InputVoiceGrammarScreen(
                onBack = { nav.pop() },
                onOpenVoiceInput = { nav.push(SettingsRoute.VoiceInput) },
                onOpenGrammarModel = { nav.push(SettingsRoute.GrammarModel) },
            )
        }
        entry<SettingsRoute.Toolbar>(swipeDismiss = swipeDismiss) {
            ToolbarSettingsScreen(
                onBack = { nav.pop() },
                onOpenTopToolbar = { nav.push(SettingsRoute.ToolbarTop) },
                onOpenCandidatesToolbar = { nav.push(SettingsRoute.ToolbarCandidates) },
                onOpenCandidatesPopup = { nav.push(SettingsRoute.ToolbarPopup) },
            )
        }
        entry<SettingsRoute.ToolbarTop>(swipeDismiss = swipeDismiss) {
            ToolbarTopEditorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ToolbarCandidates>(swipeDismiss = swipeDismiss) {
            ToolbarCandidatesEditorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ToolbarPopup>(swipeDismiss = swipeDismiss) {
            ToolbarPopupEditorScreen(
                onBack = { nav.pop() },
                onOpenType = { type -> nav.push(SettingsRoute.ToolbarPopupType(type)) },
            )
        }
        entry<SettingsRoute.ToolbarPopupType>(swipeDismiss = swipeDismiss) { route ->
            ToolbarPopupTypeScreen(
                type = route.type,
                onBack = { nav.pop() },
            )
        }
        entry<SettingsRoute.KeyFeedback>(swipeDismiss = swipeDismiss) {
            KeyFeedbackSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ThemeFonts>(swipeDismiss = swipeDismiss) {
            ThemeFontsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ThemeEditor>(swipeDismiss = swipeDismiss) {
            ThemeEditorScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Preedit>(swipeDismiss = swipeDismiss) {
            PreeditSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.SyncInput>(swipeDismiss = swipeDismiss) {
            SyncInputSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Clipboard>(swipeDismiss = swipeDismiss) {
            ClipboardSettingsScreen(
                onBack = { nav.pop() },
                onOpenBasic = { nav.push(SettingsRoute.ClipboardBasic) },
                onOpenRules = { nav.push(SettingsRoute.ClipboardRules) },
                onOpenSync = { nav.push(SettingsRoute.ClipboardSync) },
            )
        }
        entry<SettingsRoute.ClipboardBasic>(swipeDismiss = swipeDismiss) {
            ClipboardBasicSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ClipboardRules>(swipeDismiss = swipeDismiss) {
            ClipboardRulesSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ClipboardSync>(swipeDismiss = swipeDismiss) {
            ClipboardSyncSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Advanced>(swipeDismiss = swipeDismiss) {
            AdvancedSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.ResourceUsage>(swipeDismiss = swipeDismiss) {
            ResourceUsageScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.About>(swipeDismiss = swipeDismiss) {
            AboutScreen(
                onBack = { nav.pop() },
                onOpenLicense = { nav.push(SettingsRoute.License) },
            )
        }
        entry<SettingsRoute.VoiceInput>(swipeDismiss = swipeDismiss) {
            VoiceInputSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.GrammarModel>(swipeDismiss = swipeDismiss) {
            GrammarModelSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Profile>(swipeDismiss = swipeDismiss) {
            ProfileSettingsScreen(
                onBack = { nav.pop() },
                onOpenSync = { nav.push(SettingsRoute.ProfileSync) },
                onOpenBackup = { nav.push(SettingsRoute.ProfileBackup) },
                onOpenMaintenance = { nav.push(SettingsRoute.ProfileMaintenance) },
            )
        }
        entry<SettingsRoute.ProfileSync>(swipeDismiss = swipeDismiss) {
            ProfileSectionScreen(section = ProfileSection.SYNC, onBack = { nav.pop() })
        }
        entry<SettingsRoute.ProfileBackup>(swipeDismiss = swipeDismiss) {
            ProfileSectionScreen(section = ProfileSection.BACKUP, onBack = { nav.pop() })
        }
        entry<SettingsRoute.ProfileMaintenance>(swipeDismiss = swipeDismiss) {
            ProfileSectionScreen(section = ProfileSection.MAINTENANCE, onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputStats>(swipeDismiss = swipeDismiss) {
            InputStatsSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.PackageList>(swipeDismiss = swipeDismiss) {
            PackageListSettingsScreen(
                onBack = { nav.pop() },
                onOpenPlum = {
                    if (FeatureSupport.gitAndPlum) nav.push(SettingsRoute.Plum)
                },
            )
        }
        entry<SettingsRoute.Plum>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                PlumSettingsScreen(onBack = { nav.pop() })
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.SchemaList>(swipeDismiss = swipeDismiss) {
            SchemaListSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.UserDict>(swipeDismiss = swipeDismiss) {
            UserDictSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Git>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                GitHubScreen(
                    onBack = { nav.pop() },
                    onOpenRepo = { nav.push(SettingsRoute.GitRepo) },
                    onOpenHistory = { nav.push(SettingsRoute.GitHistory) },
                    onOpenCredentials = { nav.push(SettingsRoute.GitCredentials) },
                    onOpenAdvanced = { nav.push(SettingsRoute.GitAdvanced) },
                )
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.GitRepo>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                GitSectionScreen(section = GitSettingsSection.REPO, onBack = { nav.pop() })
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.GitHistory>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                GitSectionScreen(section = GitSettingsSection.HISTORY, onBack = { nav.pop() })
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.GitCredentials>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                GitSectionScreen(section = GitSettingsSection.CREDENTIALS, onBack = { nav.pop() })
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.GitAdvanced>(swipeDismiss = swipeDismiss) {
            if (FeatureSupport.gitAndPlum) {
                GitSectionScreen(section = GitSettingsSection.ADVANCED, onBack = { nav.pop() })
            } else {
                UnsupportedFeatureRedirect(onBack = { nav.pop() })
            }
        }
        entry<SettingsRoute.CustomTasks>(swipeDismiss = swipeDismiss) {
            CustomTasksSettingsScreen(
                onBack = { nav.pop() },
                onOpenTask = { id -> nav.push(SettingsRoute.CustomTaskDetail(id)) },
                state = customTasksState,
            )
        }
        entry<SettingsRoute.CustomTaskDetail>(swipeDismiss = swipeDismiss) { route ->
            CustomTaskDetailScreen(
                taskId = route.taskId,
                onBack = { nav.pop() },
                state = customTasksState,
            )
        }
        entry<SettingsRoute.DictTool>(swipeDismiss = swipeDismiss) {
            DictToolSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.License>(swipeDismiss = swipeDismiss) {
            LicenseSettingsScreen(onBack = { nav.pop() })
        }
    }
}
