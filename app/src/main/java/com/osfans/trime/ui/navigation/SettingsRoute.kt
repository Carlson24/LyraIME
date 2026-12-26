/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.navigation

import com.osfans.trime.ui.main.NavigationRoute
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface SettingsRoute : NavKey {
    @SerialName("main")
    @Serializable
    data object Main : SettingsRoute

    @SerialName("package_list")
    @Serializable
    data object PackageList : SettingsRoute

    @SerialName("plum")
    @Serializable
    data object Plum : SettingsRoute

    @SerialName("schema_list")
    @Serializable
    data object SchemaList : SettingsRoute

    @SerialName("user_dict")
    @Serializable
    data object UserDict : SettingsRoute

    @SerialName("profile")
    @Serializable
    data object Profile : SettingsRoute

    @SerialName("general")
    @Serializable
    data object General : SettingsRoute

    @SerialName("input_keyboard")
    @Serializable
    data object InputKeyboard : SettingsRoute

    @SerialName("input_appearance")
    @Serializable
    data object InputAppearance : SettingsRoute

    @SerialName("input_candidates")
    @Serializable
    data object InputCandidates : SettingsRoute

    @SerialName("input_voice_grammar")
    @Serializable
    data object InputVoiceGrammar : SettingsRoute

    @SerialName("toolbar")
    @Serializable
    data object Toolbar : SettingsRoute

    @SerialName("key_feedback")
    @Serializable
    data object KeyFeedback : SettingsRoute

    @SerialName("voice_input")
    @Serializable
    data object VoiceInput : SettingsRoute

    @SerialName("grammar_model")
    @Serializable
    data object GrammarModel : SettingsRoute

    @SerialName("input_stats")
    @Serializable
    data object InputStats : SettingsRoute

    @SerialName("theme_fonts")
    @Serializable
    data object ThemeFonts : SettingsRoute

    @SerialName("preedit")
    @Serializable
    data object Preedit : SettingsRoute

    @SerialName("sync_input")
    @Serializable
    data object SyncInput : SettingsRoute

    @SerialName("clipboard")
    @Serializable
    data object Clipboard : SettingsRoute

    @SerialName("advanced")
    @Serializable
    data object Advanced : SettingsRoute

    @SerialName("resource_usage")
    @Serializable
    data object ResourceUsage : SettingsRoute

    @SerialName("git")
    @Serializable
    data object Git : SettingsRoute

    @SerialName("custom_tasks")
    @Serializable
    data object CustomTasks : SettingsRoute

    @SerialName("dict_tool")
    @Serializable
    data object DictTool : SettingsRoute

    @SerialName("about")
    @Serializable
    data object About : SettingsRoute

    @SerialName("license")
    @Serializable
    data object License : SettingsRoute
}

fun NavigationRoute.toSettingsRoute(): SettingsRoute = when (this) {
    NavigationRoute.Main -> SettingsRoute.Main
    NavigationRoute.PackageList -> SettingsRoute.PackageList
    NavigationRoute.SchemaList -> SettingsRoute.SchemaList
    NavigationRoute.UserDict -> SettingsRoute.UserDict
    NavigationRoute.Profile -> SettingsRoute.Profile
    NavigationRoute.General -> SettingsRoute.General
    NavigationRoute.VirtualKeyboard -> SettingsRoute.InputKeyboard
    NavigationRoute.VoiceInput -> SettingsRoute.VoiceInput
    NavigationRoute.InputStats -> SettingsRoute.InputStats
    NavigationRoute.CandidatesWindow -> SettingsRoute.InputCandidates
    NavigationRoute.Theme -> SettingsRoute.InputAppearance
    NavigationRoute.Clipboard -> SettingsRoute.Clipboard
    NavigationRoute.Advanced -> SettingsRoute.Advanced
    NavigationRoute.Git -> SettingsRoute.Git
    NavigationRoute.CustomTaskSettings -> SettingsRoute.CustomTasks
    NavigationRoute.Developer -> SettingsRoute.Main
    NavigationRoute.About -> SettingsRoute.About
    NavigationRoute.License -> SettingsRoute.License
}
