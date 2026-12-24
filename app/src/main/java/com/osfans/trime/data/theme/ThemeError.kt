/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

data class ParsedThemeError(
    val stage: String,
    val message: String,
    val path: String? = null,
) {
    fun format(): String = if (path.isNullOrEmpty()) message else "$path: $message"
}

private val errorJson = Json { ignoreUnknownKeys = true }

internal fun parseThemeError(raw: String?): ParsedThemeError? {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty() || !text.startsWith("{\"error\":")) return null
    return runCatching {
        val root = errorJson.parseToJsonElement(text).jsonObject
        when (val error = root["error"]) {
            is JsonObject -> ParsedThemeError(
                stage = (error["stage"] as? JsonPrimitive)?.contentOrNull ?: "exec",
                message = (error["message"] as? JsonPrimitive)?.contentOrNull ?: text,
                path = (error["path"] as? JsonPrimitive)?.contentOrNull,
            )

            is JsonPrimitive -> ParsedThemeError(
                stage = "exec",
                message = error.contentOrNull ?: text,
            )

            else -> null
        }
    }.getOrNull()
}

internal fun Throwable.toThemeError(): ParsedThemeError {
    val raw = message?.trim().orEmpty()
    parseThemeError(raw)?.let { return it }
    return ParsedThemeError(
        stage = "exec",
        message = raw.ifEmpty { javaClass.simpleName },
    )
}
