/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.osfans.trime.R
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.prefs.PreferenceRows

@Composable
fun GeneralSettingsScreen(onBack: () -> Unit) {
    SettingsPage(title = stringResource(R.string.general), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "general") {
                PreferenceRows(AppPrefs.defaultInstance().general)
            }
        }
    }
}

private val candidateWindowBehaviorKeys = setOf(
    AppPrefs.Candidates.MODE,
    AppPrefs.Candidates.LAYOUT,
    AppPrefs.Candidates.POSITION,
    AppPrefs.Candidates.DISABLE_WINDOW_ON_LANDSCAPE,
    AppPrefs.Candidates.REVERSE_VERTICAL,
)

private val candidateWindowStyleKeys = setOf(
    AppPrefs.Candidates.WINDOW_PADDING_VERTICAL,
    AppPrefs.Candidates.WINDOW_PADDING_HORIZONTAL,
    AppPrefs.Candidates.WINDOW_ITEM_PADDING_VERTICAL,
    AppPrefs.Candidates.WINDOW_ITEM_PADDING_HORIZONTAL,
    AppPrefs.Candidates.WINDOW_MIN_WIDTH,
    AppPrefs.Candidates.WINDOW_CORNER_RADIUS,
    AppPrefs.Candidates.WINDOW_BORDER,
    AppPrefs.Candidates.WINDOW_SHADOW,
    AppPrefs.Candidates.WINDOW_ALPHA,
    AppPrefs.Candidates.WINDOW_LABEL_FONT_SIZE,
    AppPrefs.Candidates.WINDOW_TEXT_FONT_SIZE,
    AppPrefs.Candidates.WINDOW_COMMENT_FONT_SIZE,
)

private val candidateBarStyleKeys = setOf(
    AppPrefs.Candidates.CANDIDATE_BAR_BORDER,
    AppPrefs.Candidates.CANDIDATE_BAR_BORDER_ROUND,
    AppPrefs.Candidates.CANDIDATE_BAR_PADDING,
    AppPrefs.Candidates.CANDIDATE_BAR_SPACING,
    AppPrefs.Candidates.CANDIDATE_BAR_TEXT_VERTICAL_BIAS,
    AppPrefs.Candidates.CANDIDATE_BAR_HEIGHT,
    AppPrefs.Candidates.CANDIDATE_ITEM_CORNER_RADIUS,
    AppPrefs.Candidates.CANDIDATE_SHOW_LABEL,
    AppPrefs.Candidates.CANDIDATE_COMMENT_HEIGHT,
    AppPrefs.Candidates.CANDIDATE_COMMENT_POSITION,
    AppPrefs.Candidates.CANDIDATE_COMMENT_VERTICAL_BIAS,
)

@Composable
fun CandidatesSettingsScreen(onBack: () -> Unit) {
    val candidates = AppPrefs.defaultInstance().candidates
    val styleTitle = stringResource(R.string.candidate_window_style)
    val barStyleTitle = stringResource(R.string.candidate_bar_style)
    SettingsPage(title = stringResource(R.string.candidates_window), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "candidates") {
                PreferenceRows(candidates, excludedKeys = candidateWindowStyleKeys + candidateBarStyleKeys)
            }
            settingsSection(
                title = barStyleTitle,
                key = "candidate-bar-style",
            ) {
                PreferenceRows(candidates, excludedKeys = candidateWindowBehaviorKeys + candidateWindowStyleKeys)
            }
            settingsSection(
                title = styleTitle,
                key = "candidate-window-style",
            ) {
                PreferenceRows(candidates, excludedKeys = candidateWindowBehaviorKeys + candidateBarStyleKeys)
            }
        }
    }
}
