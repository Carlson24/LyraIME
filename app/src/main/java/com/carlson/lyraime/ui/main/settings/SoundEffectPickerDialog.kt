/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.main.settings

import android.content.Context
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.LifecycleCoroutineScope
import com.carlson.lyraime.R
import com.carlson.lyraime.data.soundeffect.SoundEffectManager
import com.carlson.lyraime.ui.common.pickSingle

object SoundEffectPickerDialog {
    fun build(
        scope: LifecycleCoroutineScope,
        context: Context,
    ): AlertDialog {
        val all = SoundEffectManager.getAllSoundEffects().map { it.name }
        val current = SoundEffectManager.activeSoundEffect?.name ?: ""
        val currentIndex = all.indexOfFirst { it == current }
        return context.pickSingle(
            scope = scope,
            title = R.string.custom_sound_effect_name,
            items = all.toTypedArray(),
            selectedIndex = currentIndex,
            emptyMessage = R.string.no_effect_to_select,
            onSelect = { index ->
                if (index != currentIndex) {
                    SoundEffectManager.switchEffect(all[index])
                }
            },
        )
    }
}
