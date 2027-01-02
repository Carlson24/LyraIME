/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.packaging

import android.content.Context
import android.content.SharedPreferences
import com.carlson.lyraime.data.theme.DEFAULT_THEME_ID
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object PackageStateManager {
    private const val PREFS_NAME = "package_states"
    private const val KEY_PREFIX = "state_"

    @Serializable
    data class PackageState(
        val lastSchemaId: String = "",
        val lastThemeId: String = DEFAULT_THEME_ID,
        val customName: String = "",
    )

    private val json = Json { ignoreUnknownKeys = true }

    private val prefs: SharedPreferences
        get() = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getState(packageId: String): PackageState {
        val raw = prefs.getString(KEY_PREFIX + packageId, null) ?: return PackageState()
        return runCatching {
            json.decodeFromString<PackageState>(raw)
        }.getOrDefault(PackageState())
    }

    fun saveState(packageId: String, state: PackageState) {
        prefs.edit().putString(KEY_PREFIX + packageId, json.encodeToString(PackageState.serializer(), state)).apply()
    }

    fun updateSchemaAndTheme(packageId: String, lastSchemaId: String, lastThemeId: String) {
        val current = getState(packageId)
        saveState(packageId, current.copy(lastSchemaId = lastSchemaId, lastThemeId = lastThemeId))
    }

    fun updateLastSchema(packageId: String, lastSchemaId: String) {
        if (packageId.isEmpty() || lastSchemaId.isEmpty()) return
        val current = getState(packageId)
        if (current.lastSchemaId == lastSchemaId) return
        saveState(packageId, current.copy(lastSchemaId = lastSchemaId))
    }

    fun getCustomName(packageId: String): String? {
        val name = getState(packageId).customName
        return name.ifEmpty { null }
    }

    fun setCustomName(packageId: String, name: String) {
        val current = getState(packageId)
        saveState(packageId, current.copy(customName = name))
    }

    fun removeState(packageId: String) {
        prefs.edit().remove(KEY_PREFIX + packageId).apply()
    }

    fun getAllStates(): Map<String, PackageState> {
        val result = mutableMapOf<String, PackageState>()
        prefs.all.forEach { (key, value) ->
            if (key.startsWith(KEY_PREFIX) && value is String) {
                val pkgId = key.removePrefix(KEY_PREFIX)
                runCatching {
                    json.decodeFromString<PackageState>(value)
                }.onSuccess { result[pkgId] = it }
            }
        }
        return result
    }
}
