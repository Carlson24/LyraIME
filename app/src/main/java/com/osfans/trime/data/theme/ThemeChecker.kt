/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.theme.model.TextKeyboard
import com.osfans.trime.util.appContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive

enum class ThemeCheckStage {
    FILE,
    LUA,
    SCHEMA,
    REFERENCE,
    THEME,
    KEYBOARD,
}

data class ThemeCheckIssue(
    val stage: ThemeCheckStage,
    val detail: String? = null,
    val message: String = "",
)

data class ThemeCheckResult(
    val themeName: String,
    val issues: List<ThemeCheckIssue>,
) {
    val isSuccess: Boolean get() = issues.isEmpty()
}

/**
 * Loads a theme source without touching the runtime caches, so problems are
 * reported even when a previously built `build/<id>.json` cache exists.
 */
object ThemeChecker {
    fun isUserTheme(configId: String): Boolean = ThemeLoader.hasUserTheme(configId)

    fun check(
        configId: String,
        isCancelled: () -> Boolean = { false },
    ): ThemeCheckResult {
        val issues = mutableListOf<ThemeCheckIssue>()
        checkCancelled(isCancelled)

        val assetPath = "$BUILTIN_THEMES_ASSET_DIR/$configId.lua"
        val hasAsset = runCatching {
            appContext.assets.open(assetPath).close()
            true
        }.getOrDefault(false)
        if (!ThemeLoader.hasUserTheme(configId) && !hasAsset) {
            issues += ThemeCheckIssue(ThemeCheckStage.FILE, detail = assetPath)
            return ThemeCheckResult(configId, issues)
        }

        val raw = try {
            ThemeLoader.loadRawThemeJson(configId, useCache = false, checkCancelled = { isCancelled() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            issues += e.toIssue()
            return ThemeCheckResult(configId, issues)
        }
        checkCancelled(isCancelled)

        val resolved = try {
            ThemeActionResolver.resolve(raw)
        } catch (e: Exception) {
            issues += ThemeCheckIssue(
                stage = ThemeCheckStage.REFERENCE,
                message = e.toThemeError().format(),
            )
            return ThemeCheckResult(configId, issues)
        }
        checkCancelled(isCancelled)

        val themeName = resolved.themeNameOrNull() ?: configId

        try {
            ThemeSchemaValidator.validate(resolved)
        } catch (e: Exception) {
            issues += ThemeCheckIssue(
                stage = ThemeCheckStage.SCHEMA,
                message = e.message ?: "invalid theme structure",
            )
            return ThemeCheckResult(themeName, issues)
        }

        findKeyboardOrderIssue(resolved)?.let { message ->
            issues += ThemeCheckIssue(
                stage = ThemeCheckStage.REFERENCE,
                message = message,
            )
        }

        val keyboardsElement = resolved["preset_keyboards"]
        if (keyboardsElement != null && keyboardsElement !is JsonObject) {
            issues += ThemeCheckIssue(
                ThemeCheckStage.THEME,
                message = "preset_keyboards must be an object",
            )
        }
        val keyboards = (keyboardsElement as? JsonObject)?.toSortedMap().orEmpty()
        for ((keyboardName, keyboardElement) in keyboards) {
            checkCancelled(isCancelled)
            runCatching { themeJsonFormat.decodeFromJsonElement<TextKeyboard>(keyboardElement) }
                .onFailure { e ->
                    issues += ThemeCheckIssue(
                        stage = ThemeCheckStage.KEYBOARD,
                        detail = keyboardName,
                        message = e.toThemeError().format(),
                    )
                }
        }

        checkCancelled(isCancelled)
        val stripped = JsonObject(
            resolved.toMutableMap().apply {
                this["preset_keyboards"] = JsonObject(emptyMap())
            },
        )
        runCatching { themeJsonFormat.decodeFromJsonElement<Theme>(stripped) }
            .onFailure { e ->
                issues += ThemeCheckIssue(ThemeCheckStage.THEME, message = e.toThemeError().format())
            }

        return ThemeCheckResult(themeName, issues)
    }

    private fun Throwable.toIssue(): ThemeCheckIssue {
        val raw = message?.trim().orEmpty()
        val parsed = parseThemeError(raw)
        if (parsed == null) {
            return ThemeCheckIssue(
                stage = ThemeCheckStage.THEME,
                message = raw.ifEmpty { javaClass.simpleName },
            )
        }
        val stage = when (parsed.stage) {
            "validate", "encode" -> ThemeCheckStage.SCHEMA
            "load", "exec" -> ThemeCheckStage.LUA
            else -> ThemeCheckStage.THEME
        }
        return ThemeCheckIssue(stage = stage, message = parsed.format())
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw CancellationException("Theme check cancelled")
    }

    private fun JsonObject.themeNameOrNull(): String? = runCatching {
        this["name"]?.jsonPrimitive?.content
    }.getOrNull()?.takeIf { it.isNotBlank() }
}
