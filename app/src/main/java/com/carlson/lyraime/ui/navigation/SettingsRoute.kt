/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.navigation

import com.carlson.lyraime.ui.main.NavigationRoute
import com.carlson.lyraime.util.FeatureSupport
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

    @SerialName("profile_sync")
    @Serializable
    data object ProfileSync : SettingsRoute

    @SerialName("profile_backup")
    @Serializable
    data object ProfileBackup : SettingsRoute

    @SerialName("profile_maintenance")
    @Serializable
    data object ProfileMaintenance : SettingsRoute

    @SerialName("general")
    @Serializable
    data object General : SettingsRoute

    @SerialName("input_keyboard")
    @Serializable
    data object InputKeyboard : SettingsRoute

    @SerialName("input_keyboard_layout")
    @Serializable
    data object InputKeyboardLayout : SettingsRoute

    @SerialName("layout_editor")
    @Serializable
    data object LayoutEditor : SettingsRoute

    @SerialName("input_keyboard_behavior")
    @Serializable
    data object InputKeyboardBehavior : SettingsRoute

    @SerialName("input_keyboard_size")
    @Serializable
    data object InputKeyboardSize : SettingsRoute

    @SerialName("input_keyboard_liquid")
    @Serializable
    data object InputKeyboardLiquid : SettingsRoute

    @SerialName("input_keyboard_liquid_categories")
    @Serializable
    data object InputKeyboardLiquidCategories : SettingsRoute

    @SerialName("input_appearance")
    @Serializable
    data object InputAppearance : SettingsRoute

    @SerialName("input_candidates")
    @Serializable
    data object InputCandidates : SettingsRoute

    @SerialName("input_candidates_behavior")
    @Serializable
    data object InputCandidatesBehavior : SettingsRoute

    @SerialName("input_candidates_window_style")
    @Serializable
    data object InputCandidatesWindowStyle : SettingsRoute

    @SerialName("input_candidates_bar_style")
    @Serializable
    data object InputCandidatesBarStyle : SettingsRoute

    @SerialName("input_voice_grammar")
    @Serializable
    data object InputVoiceGrammar : SettingsRoute

    @SerialName("toolbar")
    @Serializable
    data object Toolbar : SettingsRoute

    @SerialName("toolbar_top")
    @Serializable
    data object ToolbarTop : SettingsRoute

    @SerialName("toolbar_candidates")
    @Serializable
    data object ToolbarCandidates : SettingsRoute

    @SerialName("toolbar_popup")
    @Serializable
    data object ToolbarPopup : SettingsRoute

    @SerialName("toolbar_popup_type")
    @Serializable
    data class ToolbarPopupType(val type: String) : SettingsRoute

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

    @SerialName("theme_editor")
    @Serializable
    data object ThemeEditor : SettingsRoute

    @SerialName("preedit")
    @Serializable
    data object Preedit : SettingsRoute

    @SerialName("sync_input")
    @Serializable
    data object SyncInput : SettingsRoute

    @SerialName("clipboard")
    @Serializable
    data object Clipboard : SettingsRoute

    @SerialName("clipboard_basic")
    @Serializable
    data object ClipboardBasic : SettingsRoute

    @SerialName("clipboard_rules")
    @Serializable
    data object ClipboardRules : SettingsRoute

    @SerialName("clipboard_sync")
    @Serializable
    data object ClipboardSync : SettingsRoute

    @SerialName("advanced")
    @Serializable
    data object Advanced : SettingsRoute

    @SerialName("resource_usage")
    @Serializable
    data object ResourceUsage : SettingsRoute

    @SerialName("git")
    @Serializable
    data object Git : SettingsRoute

    @SerialName("git_repo")
    @Serializable
    data object GitRepo : SettingsRoute

    @SerialName("git_history")
    @Serializable
    data object GitHistory : SettingsRoute

    @SerialName("git_credentials")
    @Serializable
    data object GitCredentials : SettingsRoute

    @SerialName("git_advanced")
    @Serializable
    data object GitAdvanced : SettingsRoute

    @SerialName("custom_tasks")
    @Serializable
    data object CustomTasks : SettingsRoute

    @SerialName("custom_task_detail")
    @Serializable
    data class CustomTaskDetail(val taskId: String) : SettingsRoute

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
    NavigationRoute.Git -> if (FeatureSupport.gitAndPlum) SettingsRoute.Git else SettingsRoute.Main
    NavigationRoute.CustomTaskSettings -> SettingsRoute.CustomTasks
    NavigationRoute.Developer -> SettingsRoute.Main
    NavigationRoute.About -> SettingsRoute.About
    NavigationRoute.License -> SettingsRoute.License
}
