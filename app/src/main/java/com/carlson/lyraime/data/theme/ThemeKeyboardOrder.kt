/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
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
