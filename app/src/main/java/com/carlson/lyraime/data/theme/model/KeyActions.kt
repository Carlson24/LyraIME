/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import android.os.Parcelable
import com.carlson.lyraime.ime.keyboard.KeyBehavior
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Parcelize
@Serializable
data class KeyActions(
    val click: ActionValue? = null,
    @SerialName("long_click") val longClick: ActionValue? = null,
    @SerialName("double_click") val doubleClick: ActionValue? = null,
    val combo: ActionValue? = null,
    val extra: ActionValue? = null,
    val swipe: SwipeActions = SwipeActions(),
    val state: StateActions = StateActions(),
) : Parcelable {
    fun toBehaviorMap(): Map<KeyBehavior, ActionValue> = buildMap {
        click?.let { put(KeyBehavior.CLICK, it) }
        longClick?.let { put(KeyBehavior.LONG_CLICK, it) }
        doubleClick?.let { put(KeyBehavior.DOUBLE_CLICK, it) }
        combo?.let { put(KeyBehavior.COMBO, it) }
        extra?.let { put(KeyBehavior.EXTRA, it) }
        swipe.up?.let { put(KeyBehavior.SWIPE_UP, it) }
        swipe.down?.let { put(KeyBehavior.SWIPE_DOWN, it) }
        swipe.left?.let { put(KeyBehavior.SWIPE_LEFT, it) }
        swipe.right?.let { put(KeyBehavior.SWIPE_RIGHT, it) }
        state.composing?.let { put(KeyBehavior.COMPOSING, it) }
        state.hasMenu?.let { put(KeyBehavior.HAS_MENU, it) }
        state.paging?.let { put(KeyBehavior.PAGING, it) }
        state.ascii?.let { put(KeyBehavior.ASCII, it) }
    }
}

@Parcelize
@Serializable
data class SwipeActions(
    val up: ActionValue? = null,
    val down: ActionValue? = null,
    val left: ActionValue? = null,
    val right: ActionValue? = null,
) : Parcelable

@Parcelize
@Serializable
data class StateActions(
    val composing: ActionValue? = null,
    @SerialName("has_menu") val hasMenu: ActionValue? = null,
    val paging: ActionValue? = null,
    val ascii: ActionValue? = null,
) : Parcelable
