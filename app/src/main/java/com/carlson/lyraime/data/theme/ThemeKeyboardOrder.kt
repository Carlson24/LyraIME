/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Applies the user's `keyboard_order` preference to the available keyboard ids.
 * Configured ids come first in the configured order; unlisted ids keep their
 * default order. Unknown or duplicate entries are ignored defensively.
 */
internal fun orderKeyboardNames(
    configuredOrder: List<String>,
    availableNames: Collection<String>,
): List<String> {
    if (configuredOrder.isEmpty()) return availableNames.toList()
    val available = availableNames.toSet()
    val ordered = LinkedHashSet<String>(available.size)
    for (id in configuredOrder) {
        if (id in available) ordered.add(id)
    }
    ordered.addAll(availableNames)
    return ordered.toList()
}

private val keyboardOrderJson = Json

internal fun decodeKeyboardOrder(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return runCatching { keyboardOrderJson.decodeFromString<List<String>>(raw) }
        .getOrDefault(emptyList())
        .filter { it.isNotBlank() }
        .distinct()
}

internal fun encodeKeyboardOrder(order: List<String>): String {
    if (order.isEmpty()) return ""
    return keyboardOrderJson.encodeToString(order.filter { it.isNotBlank() }.distinct())
}

/**
 * 应用旧版的动态布局过滤规则：带 `dynamic_original` 的布局视为内部动态布局，
 * 只展示其原始布局 id，并按首次出现顺序去重。
 */
internal fun filterSelectableKeyboardNames(
    availableOrder: List<String>,
    dynamicOriginals: Map<String, String>,
): List<String> {
    val visible = LinkedHashSet<String>(availableOrder.size)
    for (id in availableOrder) {
        val original = dynamicOriginals[id]
        if (!original.isNullOrEmpty()) {
            visible.add(original)
        } else {
            visible.add(id)
        }
    }
    return visible.toList()
}

/** 从键盘布局顺序偏好中移除当前布局包的内部动态布局 id，保留原始布局 id。 */
internal fun sanitizeKeyboardOrder(
    configuredOrder: List<String>,
    dynamicOriginals: Map<String, String>,
): List<String> = configuredOrder.filterNot { id ->
    val original = dynamicOriginals[id]
    !original.isNullOrEmpty() && original != id
}
