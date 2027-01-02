/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.util.appContext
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

        checkCancelled(isCancelled)
        runCatching { themeJsonFormat.decodeFromJsonElement<Theme>(resolved) }
            .onFailure { e ->
                issues += ThemeCheckIssue(ThemeCheckStage.THEME, message = e.toThemeError().format())
            }

        val layoutPackageId = AppPrefs.defaultInstance().keyboard.layoutPackage.getValue()
            .trim()
            .ifBlank { DEFAULT_LAYOUT_PACKAGE_ID }
        if (!LayoutPackageLoader.hasLayoutPackage(layoutPackageId)) {
            issues += ThemeCheckIssue(
                stage = ThemeCheckStage.KEYBOARD,
                detail = layoutPackageId,
                message = "Layout package '$layoutPackageId' not found",
            )
        } else {
            runCatching { LayoutPackageLoader.loadBundle(layoutPackageId, useCache = false) }
                .onSuccess { bundle ->
                    for ((name, error) in bundle.auxErrors) {
                        issues += ThemeCheckIssue(
                            stage = ThemeCheckStage.KEYBOARD,
                            detail = "$layoutPackageId:$name",
                            message = error.toThemeError().format(),
                        )
                    }
                }
                .onFailure { e ->
                    issues += ThemeCheckIssue(
                        stage = ThemeCheckStage.KEYBOARD,
                        detail = layoutPackageId,
                        message = e.toThemeError().format(),
                    )
                }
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
