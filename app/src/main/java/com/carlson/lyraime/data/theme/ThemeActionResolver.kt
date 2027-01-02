/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Expands the internal `action_defs` + `{ "$ref": "<id>" }` structure produced
 * by the Lua normalizer into regular inline ActionSpec objects.
 */
object ThemeActionResolver {
    private const val REF_KEY = "\$ref"
    private const val DEFS_KEY = "action_defs"

    fun resolve(root: JsonObject): JsonObject {
        val defsElement = root[DEFS_KEY]
        val defs: Map<String, JsonObject> = when (defsElement) {
            null -> emptyMap()

            is JsonObject -> defsElement.mapValues { (id, value) ->
                value as? JsonObject
                    ?: throw IllegalArgumentException("action_defs.$id must be an object")
            }

            else -> throw IllegalArgumentException("action_defs must be an object")
        }

        val result = linkedMapOf<String, JsonElement>()
        for ((key, value) in root) {
            if (key == DEFS_KEY) continue
            result[key] = expandElement(value, defs, emptySet(), key)
        }
        return JsonObject(result)
    }

    private fun expandElement(
        element: JsonElement,
        defs: Map<String, JsonObject>,
        stack: Set<String>,
        path: String,
    ): JsonElement = when (element) {
        is JsonObject -> {
            val ref = element[REF_KEY]
            if (ref != null) {
                if (element.size != 1) {
                    throw IllegalArgumentException("$path: \$ref object must not contain other fields")
                }
                val id = (ref as? JsonPrimitive)?.takeIf { it.isString }?.content
                    ?: throw IllegalArgumentException("$path: \$ref must be a string")
                if (id in stack) {
                    throw IllegalArgumentException("$path: cyclic action reference '$id'")
                }
                val def = defs[id]
                    ?: throw IllegalArgumentException("$path: unknown action reference '$id'")
                val expanded = expandElement(def, defs, stack + id, "\$ref($id)")
                // Validate the expanded definition against the strict ActionSpec serializer.
                val action = themeJsonFormat.decodeFromJsonElement(ActionSpec.serializer(), expanded)
                themeJsonFormat.encodeToJsonElement(ActionSpec.serializer(), action)
            } else {
                JsonObject(
                    element.mapValues { (key, value) ->
                        expandElement(value, defs, stack, "$path.$key")
                    },
                )
            }
        }

        is JsonArray -> JsonArray(
            element.mapIndexed { index, value ->
                expandElement(value, defs, stack, "$path[$index]")
            },
        )

        else -> element
    }
}
