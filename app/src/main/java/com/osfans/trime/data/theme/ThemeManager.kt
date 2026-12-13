/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.theme.model.GeneralStyle
import com.osfans.trime.data.theme.model.TextKeyboard
import com.osfans.trime.ime.symbol.LiquidData
import com.osfans.trime.util.WeakHashSet
import com.osfans.trime.util.appContext
import com.osfans.trime.util.ignoreErrors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonObject
import timber.log.Timber
import java.io.File
import kotlin.concurrent.thread

/** Theme packaged inside the APK and used when the user has not chosen another one. */
const val DEFAULT_THEME_ID = "catppuccin"

private const val FALLBACK_THEME_ID = "fallback"
internal const val BUILTIN_THEMES_ASSET_DIR = "themes"
private const val BUILTIN_THEME_CACHE_TIME = -1L

object ThemeManager {
    fun interface OnThemeChangeListener {
        fun onThemeChange(theme: Theme)
    }

    fun getAllThemes(): List<ThemeItem> {
        val bundledThemes = ThemeFilesManager.listThemes(appContext.assets, BUILTIN_THEMES_ASSET_DIR)
        val userThemes = ThemeFilesManager.listThemes(DataManager.userThemesDir)
        val userIds = userThemes.mapTo(mutableSetOf()) { it.configId }
        return bundledThemes.filterNot { it.configId in userIds } + userThemes
    }

    private lateinit var _activeTheme: Theme

    var activeTheme: Theme
        get() {
            if (!::_activeTheme.isInitialized) {
                _activeTheme = evaluateActiveTheme()
            }
            return _activeTheme
        }
        private set(value) {
            if (::_activeTheme.isInitialized && _activeTheme == value) return
            _activeTheme = value
            fireChange()
        }

    private val onChangeListeners = WeakHashSet<OnThemeChangeListener>()

    fun addOnChangedListener(listener: OnThemeChangeListener) {
        onChangeListeners.add(listener)
    }

    fun removeOnChangedListener(listener: OnThemeChangeListener) {
        onChangeListeners.remove(listener)
    }

    private fun fireChange() {
        onChangeListeners.forEach { it.onThemeChange(_activeTheme) }
    }

    val prefs = AppPrefs.defaultInstance().registerProvider(::ThemePrefs)

    init {
        prefs.registerOnChangeListener { key ->
            if (key == ThemePrefs.THEME_FONT_LIST) {
                FontManager.resetCache()
                if (::_activeTheme.isInitialized) fireChange()
            }
        }
    }

    private data class ResolvedTheme(
        val configId: String,
        val theme: Theme,
    )

    private val themeCache = mutableMapOf<String, Pair<Long, Theme>>()

    private val keyboardJsons = mutableMapOf<String, String>()
    private val keyboardCache = mutableMapOf<String, TextKeyboard>()
    private val keyboardJsonStore = mutableMapOf<String, Map<String, String>>()
    val keyboardNames: List<String> get() = keyboardJsons.keys.toList()

    fun getKeyboard(name: String): TextKeyboard? {
        keyboardCache[name]?.let { return it }
        val json = keyboardJsons[name] ?: return null
        return Theme.json.decodeFromString<TextKeyboard>(json).also {
            keyboardCache[name] = it
        }
    }

    private fun sortJsonKeys(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(
            element.toSortedMap().mapValues { (_, v) -> sortJsonKeys(v) },
        )

        is JsonArray -> JsonArray(element.map { sortJsonKeys(it) })

        else -> element
    }

    private fun restoreKeyboardCache(id: String) {
        keyboardJsonStore[id]?.let { store ->
            keyboardJsons.clear()
            keyboardJsons.putAll(store)
            keyboardCache.clear()
        }
    }

    private fun loadThemeByIdOrNull(id: String): Theme? {
        val userSource = DataManager.userThemesDir.resolve("$id.lua")
        if (userSource.exists()) {
            val lastModified = userSource.lastModified()
            themeCache[id]?.let { (cachedTime, cachedTheme) ->
                if (cachedTime == lastModified) {
                    restoreKeyboardCache(id)
                    return cachedTheme
                }
            }
            return loadThemeFromLua(userSource, id)
        }

        themeCache[id]?.let { (cachedTime, cachedTheme) ->
            if (cachedTime == BUILTIN_THEME_CACHE_TIME) {
                restoreKeyboardCache(id)
                return cachedTheme
            }
        }
        return loadBuiltinThemeFromAsset(id)
    }

    private data class ParsedTheme(
        val theme: Theme,
        val cacheContent: String,
    )

    private fun loadThemeFromLua(file: File, id: String): Theme? {
        val cacheFile = DataManager.userThemesDir.resolve("build/$id.json")
        val themesDir = file.parentFile!!
        val latestMtime = themesDir.walkTopDown()
            .filter { it.isFile && !it.startsWith(themesDir.resolve("build")) }
            .maxOfOrNull { it.lastModified() } ?: 0L

        val jsonStr = if (cacheFile.exists() && cacheFile.lastModified() >= latestMtime) {
            cacheFile.readText()
        } else {
            try {
                LuaThemeBridge.nativeLoadTheme(file.absolutePath)
            } catch (e: Exception) {
                Timber.e(e, "Failed to load theme '$id'")
                if (id != DEFAULT_THEME_ID) {
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            appContext,
                            "Failed to load theme '$id': ${e.message}",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }
                if (cacheFile.exists()) {
                    cacheFile.readText()
                } else {
                    return null
                }
            }
        }

        val parsed = parseThemeJson(jsonStr, id) ?: return null
        if (!cacheFile.exists() || cacheFile.lastModified() < latestMtime) {
            val cacheContent = parsed.cacheContent
            thread(name = "theme-cache-write", priority = Thread.MIN_PRIORITY) {
                ignoreErrors {
                    cacheFile.parentFile?.mkdirs()
                    cacheFile.writeText(cacheContent)
                }
            }
        }
        return parsed.theme.also {
            themeCache[id] = file.lastModified() to it
        }
    }

    private fun loadBuiltinThemeFromAsset(id: String): Theme? {
        val assetPath = "$BUILTIN_THEMES_ASSET_DIR/$id.lua"
        val source = runCatching {
            appContext.assets.open(assetPath).use { it.readBytes() }
        }.getOrElse { e ->
            Timber.w(e, "Built-in theme asset not found: $assetPath")
            return null
        }

        val jsonStr = try {
            LuaThemeBridge.nativeLoadThemeFromBytes(source, "@$assetPath")
        } catch (e: Exception) {
            Timber.e(e, "Failed to load built-in theme '$id'")
            return null
        }

        return parseThemeJson(jsonStr, id)?.theme?.also {
            themeCache[id] = BUILTIN_THEME_CACHE_TIME to it
        }
    }

    private fun parseThemeJson(jsonStr: String, id: String): ParsedTheme? = try {
        val sorted = sortJsonKeys(Theme.json.parseToJsonElement(jsonStr))
        val sortedObj = sorted.jsonObject

        keyboardJsons.clear()
        keyboardCache.clear()
        val keyboardsObj = sortedObj["preset_keyboards"]?.jsonObject
        if (keyboardsObj != null) {
            for ((name, kbElement) in keyboardsObj.toSortedMap()) {
                keyboardJsons[name] = Theme.json.encodeToString(kbElement)
            }
        }
        keyboardJsonStore[id] = keyboardJsons.toMap()
        val strippedObj = JsonObject(
            sortedObj.toMutableMap().apply {
                this["preset_keyboards"] = JsonObject(emptyMap())
            },
        )

        ParsedTheme(
            theme = Theme.json.decodeFromJsonElement<Theme>(strippedObj),
            cacheContent = Theme.json.encodeToString(sorted),
        )
    } catch (e: Exception) {
        Timber.e(e, "Failed to parse theme JSON for '$id'")
        null
    }

    private fun getThemeById(id: String): ResolvedTheme {
        loadThemeByIdOrNull(id)?.let { return ResolvedTheme(id, it) }

        if (id != DEFAULT_THEME_ID) {
            loadThemeByIdOrNull(DEFAULT_THEME_ID)?.let {
                Timber.w("Theme '$id' is unavailable, fallback to default theme '$DEFAULT_THEME_ID'")
                return ResolvedTheme(DEFAULT_THEME_ID, it)
            }
        }

        for (fallbackId in getAllThemes().map { it.configId }.distinct()) {
            loadThemeByIdOrNull(fallbackId)?.let {
                Timber.w("Theme '$id' is unavailable, fallback to available theme '$fallbackId'")
                return ResolvedTheme(fallbackId, it)
            }
        }

        Timber.e("All themes failed to load, using hardcoded fallback")
        return ResolvedTheme(FALLBACK_THEME_ID, createFallbackTheme())
    }

    private fun createFallbackTheme(): Theme = Theme(
        name = "Fallback",
        generalStyle = GeneralStyle(),
    )

    private fun evaluateActiveTheme(): Theme {
        val rawSelectedThemeId = prefs.selectedTheme.getValue()
        val selectedThemeId = rawSelectedThemeId
            .takeUnless { it.isBlank() || it == FALLBACK_THEME_ID }
            ?: DEFAULT_THEME_ID
        val resolvedTheme = getThemeById(selectedThemeId)
        val newTheme = resolvedTheme.theme
        if (resolvedTheme.configId != FALLBACK_THEME_ID && resolvedTheme.configId != rawSelectedThemeId) {
            prefs.selectedTheme.setValue(resolvedTheme.configId)
        }
        KeyActionManager.resetCache()
        FontManager.resetCache()
        ColorManager.switchTheme(newTheme, suppressFireChange = true)
        LiquidData.init(newTheme)
        return newTheme
    }

    fun initNative() {
        try {
            LuaThemeBridge.nativeInit("", DataManager.userThemesDir.absolutePath)
            Timber.d("nativeInit succeeded")
        } catch (e: Throwable) {
            Timber.e(e, "nativeInit FAILED")
            throw e
        }
        _activeTheme = evaluateActiveTheme()
    }

    fun init(configuration: Configuration) {
        initNative()
        ColorManager.init(configuration)
    }

    fun selectTheme(configId: String, forceReload: Boolean = false) {
        if (forceReload) {
            themeCache.remove(configId)
            keyboardJsonStore.remove(configId)
        }
        val resolvedTheme = getThemeById(configId)
        val theme = resolvedTheme.theme
        KeyActionManager.resetCache()
        keyboardCache.clear()
        FontManager.resetCache()
        ColorManager.switchTheme(theme, suppressFireChange = true)
        LiquidData.init(theme)
        _activeTheme = theme
        fireChange()
        if (resolvedTheme.configId != FALLBACK_THEME_ID) {
            prefs.selectedTheme.setValue(resolvedTheme.configId)
        }
    }
}
