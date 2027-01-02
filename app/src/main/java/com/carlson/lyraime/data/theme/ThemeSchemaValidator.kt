/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Strict structural validator driven by the generated `theme/theme_schema.json`
 * asset. The Lua sandbox performs the same validation while loading theme
 * sources; this validator is used by [ThemeChecker] on the resolved/merged
 * JSON (including cached and inherited themes).
 */
object ThemeSchemaValidator {
    private val schemaJson = Json { ignoreUnknownKeys = true }

    private val schema: JsonObject by lazy {
        val text = appContext.assets.open("theme/theme_schema.json").use { it.readBytes().decodeToString() }
        schemaJson.parseToJsonElement(text).jsonObject
    }

    fun validate(root: JsonObject) = SchemaValidator(schema).validate(root)

    fun validateLayoutPackage(root: JsonObject) = SchemaValidator(schema).validateLayoutPackage(root)

    fun validateKeyList(root: JsonObject) = SchemaValidator(schema).validateKeyList(root)

    fun validateLiquidKeyboards(root: JsonArray) = SchemaValidator(schema).validateLiquidKeyboards(root)

    internal fun validate(root: JsonObject, schemaRoot: JsonObject) = SchemaValidator(schemaRoot).validate(root)

    internal fun validateLayoutPackage(root: JsonObject, schemaRoot: JsonObject) = SchemaValidator(schemaRoot).validateLayoutPackage(root)

    internal fun validateKeyList(root: JsonObject, schemaRoot: JsonObject) = SchemaValidator(schemaRoot).validateKeyList(root)

    internal fun validateLiquidKeyboards(root: JsonArray, schemaRoot: JsonObject) = SchemaValidator(schemaRoot).validateLiquidKeyboards(root)
}

private class SchemaValidator(private val schema: JsonObject) {
    private val shapes: JsonObject = schema.getValue("shapes").jsonObject

    fun validate(root: JsonObject) {
        val rootShape = schema["root"]?.jsonPrimitive?.contentOrNull ?: "Theme"
        validateShape(root, rootShape, "")
    }

    fun validateLayoutPackage(root: JsonObject) {
        validateShape(root, "LayoutPackage", "")
    }

    fun validateKeyList(root: JsonObject) {
        validateShape(root, "KeyList", "")
    }

    fun validateLiquidKeyboards(root: JsonArray) {
        root.forEachIndexed { index, element ->
            validateShape(element, "LiquidKeyboardEntry", "liquid_keyboards[$index]")
        }
    }

    private fun validateShape(value: JsonElement, shapeName: String, path: String) {
        val shape = shapes[shapeName]?.jsonObject
            ?: throw IllegalArgumentException("$path: unknown schema shape '$shapeName'")
        val type = shape["type"]?.jsonPrimitive?.contentOrNull ?: "object"
        if (type == "object") {
            validateObject(value, shape, path)
        } else {
            validateValue(value, shape, path)
        }
    }

    private fun validateObject(value: JsonElement, shape: JsonObject, path: String) {
        val obj = value as? JsonObject
            ?: throw IllegalArgumentException("$path: expected object, got ${elementType(value)}")
        val fields = shape["fields"]?.jsonObject ?: JsonObject(emptyMap())
        val shapeMigrations = shape["migrations"]?.jsonObject.orEmptyStrings()
        val globalMigrations = schema["migrations"]?.jsonObject.orEmptyStrings()
        for ((key, child) in obj) {
            val childPath = joinKey(path, key)
            val desc = fields[key]?.jsonObject
            if (desc == null) {
                val hint = shapeMigrations[key] ?: globalMigrations[key]
                val message = if (hint != null) {
                    "$childPath: unknown field '$key'; $hint"
                } else {
                    "$childPath: unknown field '$key'"
                }
                throw IllegalArgumentException(message)
            }
            validateValue(child, desc, childPath)
        }
        val required = (shape["required"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
        for (name in required) {
            if (!obj.containsKey(name)) {
                throw IllegalArgumentException("${joinKey(path, name)}: missing required field '$name'")
            }
        }
    }

    private fun validateValue(value: JsonElement, desc: JsonObject, path: String) {
        val shapeRef = desc["\$shape"]?.jsonPrimitive?.contentOrNull
        if (shapeRef != null) {
            validateShape(value, shapeRef, path)
            return
        }
        val kind = desc["type"]?.jsonPrimitive?.contentOrNull ?: "any"
        when (kind) {
            "string" -> {
                if (value !is JsonPrimitive || !value.isString) {
                    throw IllegalArgumentException("$path: expected string, got ${elementType(value)}")
                }
                checkEnum(value.content, desc, path)
            }

            "number" -> {
                if (!isNumber(value)) {
                    throw IllegalArgumentException("$path: expected number, got ${elementType(value)}")
                }
            }

            "integer" -> {
                if (!isInteger(value)) {
                    throw IllegalArgumentException("$path: expected integer, got ${elementType(value)}")
                }
            }

            "boolean" -> {
                if (value !is JsonPrimitive || value.isString || value.content !in setOf("true", "false")) {
                    throw IllegalArgumentException("$path: expected boolean, got ${elementType(value)}")
                }
            }

            "array" -> {
                val array = value as? JsonArray
                    ?: throw IllegalArgumentException("$path: expected array, got ${elementType(value)}")
                val item = desc["item"]?.jsonObject
                if (item != null) {
                    array.forEachIndexed { index, element ->
                        validateValue(element, item, "$path[$index]")
                    }
                }
            }

            "map" -> {
                val obj = value as? JsonObject
                    ?: throw IllegalArgumentException("$path: expected map, got ${elementType(value)}")
                val values = desc["values"]?.jsonObject
                if (values != null) {
                    for ((key, child) in obj) {
                        validateValue(child, values, joinKey(path, key))
                    }
                }
            }

            "ActionValue" -> {
                when {
                    value is JsonPrimitive && value.isString -> Unit
                    value is JsonObject -> validateShape(value, "ActionSpec", path)
                    else -> throw IllegalArgumentException("$path: expected string or ActionSpec, got ${elementType(value)}")
                }
            }

            "LabelSpec" -> validateLabelSpec(value, path)

            "stringOrList" -> {
                val valid = (value is JsonPrimitive && value.isString) ||
                    (
                        value is JsonArray && value.all {
                            it is JsonPrimitive && it.isString
                        }
                        )
                if (!valid) {
                    throw IllegalArgumentException("$path: expected string or array of strings, got ${elementType(value)}")
                }
            }

            "LiquidKeyItem" -> {
                when {
                    value is JsonPrimitive && value.isString -> Unit
                    value is JsonObject -> validateShape(value, "LiquidKeyItem", path)
                    else -> throw IllegalArgumentException("$path: expected string or LiquidKeyboardItem, got ${elementType(value)}")
                }
            }

            "any" -> Unit

            else -> throw IllegalArgumentException("$path: unknown schema type '$kind'")
        }
    }

    private fun validateLabelSpec(value: JsonElement, path: String) {
        when (value) {
            is JsonPrimitive -> {
                if (!value.isString) {
                    throw IllegalArgumentException("$path: expected string or LabelSpec, got ${elementType(value)}")
                }
            }

            is JsonArray -> value.forEachIndexed { index, segment ->
                if (segment !is JsonObject) {
                    throw IllegalArgumentException("$path[$index]: expected LabelSegment object, got ${elementType(segment)}")
                }
                validateLabelSegment(segment, "$path[$index]")
            }

            is JsonObject -> validateLabelSegment(value, path)
        }
    }

    private fun validateLabelSegment(segment: JsonObject, path: String) {
        val allowed = setOf("text", "bold", "color", "scale", "align", "valign")
        for (key in segment.keys) {
            if (key !in allowed) {
                throw IllegalArgumentException("${joinKey(path, key)}: unknown field '$key' in LabelSegment")
            }
        }
        fun checkScalarOrArray(
            key: String,
            check: (JsonPrimitive) -> Boolean,
            expected: String,
        ) {
            val element = segment[key] ?: return
            val childPath = joinKey(path, key)
            when (element) {
                is JsonArray -> element.forEachIndexed { index, item ->
                    if (item !is JsonPrimitive || !check(item)) {
                        throw IllegalArgumentException("$childPath[$index]: expected $expected, got ${elementType(item)}")
                    }
                }

                is JsonPrimitive -> {
                    if (!check(element)) {
                        throw IllegalArgumentException("$childPath: expected $expected, got ${elementType(element)}")
                    }
                }

                else -> throw IllegalArgumentException("$childPath: expected $expected or array, got ${elementType(element)}")
            }
        }
        checkScalarOrArray("text", { it.isString }, "string")
        checkScalarOrArray("bold", { !it.isString && it.content in setOf("true", "false") }, "boolean")
        checkScalarOrArray("color", { it.isString }, "string")
        checkScalarOrArray("scale", { isNumber(it) }, "number")
        checkScalarOrArray("align", { it.isString && it.content.lowercase() in setOf("left", "center", "right", "justify") }, "align")
        checkScalarOrArray("valign", { it.isString && it.content.lowercase() in setOf("top", "center", "bottom", "justify") }, "valign")
    }

    private fun checkEnum(value: String, desc: JsonObject, path: String) {
        val enum = (desc["enum"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: return
        if (value !in enum) {
            throw IllegalArgumentException(
                "$path: invalid value '$value'; expected one of ${enum.joinToString { "'$it'" }}",
            )
        }
    }

    private fun isNumber(element: JsonElement): Boolean {
        if (element !is JsonPrimitive || element.isString) return false
        return element.content.toDoubleOrNull()?.isFinite() == true
    }

    private fun isInteger(element: JsonElement): Boolean {
        if (!isNumber(element)) return false
        val value = (element as JsonPrimitive).content.toDoubleOrNull() ?: return false
        return value % 1.0 == 0.0
    }

    private fun elementType(element: JsonElement): String = when (element) {
        is JsonObject -> "object"

        is JsonArray -> "array"

        is JsonPrimitive -> when {
            element.isString -> "string"
            element.content in setOf("true", "false") -> "boolean"
            else -> "number"
        }
    }

    private fun joinKey(path: String, key: String): String = if (path.isEmpty()) key else "$path.$key"

    private fun JsonObject?.orEmptyStrings(): Map<String, String> = this?.mapValues { (_, v) ->
        (v as? JsonPrimitive)?.contentOrNull.orEmpty()
    }.orEmpty()
}
