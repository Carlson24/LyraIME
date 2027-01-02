/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.symbol

import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString

object LiquidData {
    @Serializable
    enum class Type {
        SINGLE,
        SYMBOL,
        TABS,
        HISTORY,
        VAR_LENGTH,
    }

    data class Tag(val id: String = "", val label: String = "", val type: Type)

    private val data = arrayListOf<Pair<Tag, Array<LiquidKeyboard.KeyItem>>>()

    fun init(theme: Theme) {
        data.clear()

        val selected = selectCategories(
            ThemeManager.activeLiquidKeyboards,
            AppPrefs.defaultInstance().keyboard.liquidCategoryOrder.getValue(),
        )
        val transformed = selected.map {
            Tag(id = it.id, label = it.name, type = it.type) to
                it.keys.toTypedArray()
        }
        data.addAll(transformed)
    }

    fun selectCategories(
        categories: List<LiquidKeyboard.Keyboard>,
        rawOrder: String,
    ): List<LiquidKeyboard.Keyboard> {
        val trimmed = rawOrder.trim()
        if (trimmed.isEmpty()) return categories
        val order = runCatching {
            kotlinx.serialization.json.Json.decodeFromString<List<String>>(trimmed)
        }.getOrNull() ?: return categories
        val byId = categories.associateBy { it.id }
        return order.mapNotNull { byId[it] }
    }

    fun getTagList() = data.map { it.first }

    fun getDataByIndex(index: Int): List<LiquidKeyboard.KeyItem> {
        val item = data[index]
        val tag = item.first
        return if (tag.type == Type.TABS) {
            data.mapNotNull {
                if (it.first.type != Type.TABS) LiquidKeyboard.KeyItem(it.first.label) else null
            }
        } else {
            item.second.toList()
        }
    }
}
