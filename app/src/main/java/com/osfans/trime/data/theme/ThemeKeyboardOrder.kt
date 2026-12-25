/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Applies the theme's `keyboard_order` preference to the available keyboard ids.
 * Configured ids come first in the authored order; unlisted ids keep their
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

/** Returns a user-facing issue description for invalid `keyboard_order` entries, or null if valid. */
internal fun findKeyboardOrderIssue(root: JsonObject): String? {
    val orderElement = root["keyboard_order"] as? JsonArray ?: return null
    val available = (root["preset_keyboards"] as? JsonObject)?.keys.orEmpty()
    val seen = mutableSetOf<String>()
    orderElement.forEachIndexed { index, element ->
        val id = (element as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        if (id.isEmpty()) {
            return "keyboard_order[$index]: keyboard id must not be empty"
        }
        if (!seen.add(id)) {
            return "keyboard_order[$index]: duplicate keyboard id '$id'"
        }
        if (id !in available) {
            return "keyboard_order[$index]: unknown keyboard id '$id'"
        }
    }
    return null
}
