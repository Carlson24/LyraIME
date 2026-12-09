/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.osfans.trime.ui.settings.AboutScreen
import com.osfans.trime.ui.settings.AdvancedSettingsScreen
import com.osfans.trime.ui.settings.CandidatesSettingsScreen
import com.osfans.trime.ui.settings.ClipboardSettingsScreen
import com.osfans.trime.ui.settings.CustomTasksSettingsScreen
import com.osfans.trime.ui.settings.DeveloperSettingsScreen
import com.osfans.trime.ui.settings.GeneralSettingsScreen
import com.osfans.trime.ui.settings.GitSettingsScreen
import com.osfans.trime.ui.settings.HomeScreen
import com.osfans.trime.ui.settings.InputStatsSettingsScreen
import com.osfans.trime.ui.settings.KeyboardSettingsScreen
import com.osfans.trime.ui.settings.LicenseSettingsScreen
import com.osfans.trime.ui.settings.PackageListSettingsScreen
import com.osfans.trime.ui.settings.ProfileSettingsScreen
import com.osfans.trime.ui.settings.SchemaListSettingsScreen
import com.osfans.trime.ui.settings.ThemeSettingsScreen
import com.osfans.trime.ui.settings.UserDictSettingsScreen
import com.osfans.trime.ui.settings.VoiceInputSettingsScreen
import top.yukonga.miuix.kmp.nav.core.NavController
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions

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

    NavDisplay(
        navController = nav,
        onBack = {
            if (!nav.pop()) onExit()
        },
        transition = NavTransitions.MiuixDefault,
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
        entry<SettingsRoute.Candidates>(swipeDismiss = swipeDismiss) {
            CandidatesSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Keyboard>(swipeDismiss = swipeDismiss) {
            KeyboardSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Theme>(swipeDismiss = swipeDismiss) {
            ThemeSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Clipboard>(swipeDismiss = swipeDismiss) {
            ClipboardSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Advanced>(swipeDismiss = swipeDismiss) {
            AdvancedSettingsScreen(onBack = { nav.pop() })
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
        entry<SettingsRoute.Profile>(swipeDismiss = swipeDismiss) {
            ProfileSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.InputStats>(swipeDismiss = swipeDismiss) {
            InputStatsSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.PackageList>(swipeDismiss = swipeDismiss) {
            PackageListSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.SchemaList>(swipeDismiss = swipeDismiss) {
            SchemaListSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.UserDict>(swipeDismiss = swipeDismiss) {
            UserDictSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Git>(swipeDismiss = swipeDismiss) {
            GitSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.CustomTasks>(swipeDismiss = swipeDismiss) {
            CustomTasksSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.Developer>(swipeDismiss = swipeDismiss) {
            DeveloperSettingsScreen(onBack = { nav.pop() })
        }
        entry<SettingsRoute.License>(swipeDismiss = swipeDismiss) {
            LicenseSettingsScreen(onBack = { nav.pop() })
        }
    }
}
