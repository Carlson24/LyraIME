/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.theme.model.TextKeyboard
import com.osfans.trime.util.appContext
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class ThemeCheckStage {
    FILE,
    LUA,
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
    fun isUserTheme(configId: String): Boolean = DataManager.themesDir.resolve("$configId.lua").exists()

    fun check(
        configId: String,
        isCancelled: () -> Boolean = { false },
    ): ThemeCheckResult {
        val userFile = DataManager.themesDir.resolve("$configId.lua")
        val issues = mutableListOf<ThemeCheckIssue>()
        checkCancelled(isCancelled)

        val jsonStr = if (userFile.exists()) {
            try {
                LuaThemeBridge.nativeLoadTheme(userFile.absolutePath)
            } catch (e: Exception) {
                issues += ThemeCheckIssue(ThemeCheckStage.LUA, message = e.readableMessage())
                return ThemeCheckResult(configId, issues)
            }
        } else {
            val assetPath = "$BUILTIN_THEMES_ASSET_DIR/$configId.lua"
            val source = runCatching {
                appContext.assets.open(assetPath).use { it.readBytes() }
            }.getOrElse {
                issues += ThemeCheckIssue(ThemeCheckStage.FILE, detail = assetPath)
                return ThemeCheckResult(configId, issues)
            }
            checkCancelled(isCancelled)
            try {
                LuaThemeBridge.nativeLoadThemeFromBytes(source, "@$assetPath")
            } catch (e: Exception) {
                issues += ThemeCheckIssue(ThemeCheckStage.LUA, message = e.readableMessage())
                return ThemeCheckResult(configId, issues)
            }
        }
        checkCancelled(isCancelled)

        val root = try {
            Theme.json.parseToJsonElement(jsonStr).jsonObject
        } catch (e: Exception) {
            issues += ThemeCheckIssue(ThemeCheckStage.THEME, message = e.readableMessage())
            return ThemeCheckResult(configId, issues)
        }

        val themeName = root.themeNameOrNull() ?: configId

        val keyboardsElement = root["preset_keyboards"]
        if (keyboardsElement != null && keyboardsElement !is JsonObject) {
            issues += ThemeCheckIssue(
                ThemeCheckStage.THEME,
                message = "preset_keyboards must be an object",
            )
        }
        val keyboards = (keyboardsElement as? JsonObject)?.toSortedMap().orEmpty()
        for ((keyboardName, keyboardElement) in keyboards) {
            checkCancelled(isCancelled)
            runCatching { Theme.json.decodeFromJsonElement<TextKeyboard>(keyboardElement) }
                .onFailure { e ->
                    issues += ThemeCheckIssue(
                        stage = ThemeCheckStage.KEYBOARD,
                        detail = keyboardName,
                        message = e.readableMessage(),
                    )
                }
        }

        checkCancelled(isCancelled)
        val stripped = JsonObject(
            root.toMutableMap().apply {
                this["preset_keyboards"] = JsonObject(emptyMap())
            },
        )
        runCatching { Theme.json.decodeFromJsonElement<Theme>(stripped) }
            .onFailure { e ->
                issues += ThemeCheckIssue(ThemeCheckStage.THEME, message = e.readableMessage())
            }

        return ThemeCheckResult(themeName, issues)
    }

    private fun checkCancelled(isCancelled: () -> Boolean) {
        if (isCancelled()) throw CancellationException("Theme check cancelled")
    }

    private fun JsonObject.themeNameOrNull(): String? = runCatching {
        this["name"]?.jsonPrimitive?.content
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun Throwable.readableMessage(): String {
        val raw = message?.trim().orEmpty()
        if (raw.startsWith(ERROR_PREFIX) && raw.endsWith(ERROR_SUFFIX)) {
            return raw.substring(ERROR_PREFIX.length, raw.length - ERROR_SUFFIX.length)
        }
        return raw.ifEmpty { javaClass.simpleName }
    }

    private const val ERROR_PREFIX = "{\"error\":\""
    private const val ERROR_SUFFIX = "\"}"
}
