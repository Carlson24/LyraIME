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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import timber.log.Timber

/** Theme packaged inside the APK and used when the user has not chosen another one. */
const val DEFAULT_THEME_ID = "catppuccin"

private const val FALLBACK_THEME_ID = "fallback"
internal const val BUILTIN_THEMES_ASSET_DIR = "themes"

object ThemeManager {
    fun interface OnThemeChangeListener {
        fun onThemeChange(theme: Theme)
    }

    fun getAllThemes(): List<ThemeItem> {
        val bundledThemes = ThemeFilesManager.listThemes(appContext.assets, BUILTIN_THEMES_ASSET_DIR)
        val userThemes = ThemeFilesManager.listThemes(DataManager.themesDir)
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
            when (key) {
                ThemePrefs.THEME_FONT_LIST -> {
                    FontManager.resetCache()
                    if (::_activeTheme.isInitialized) fireChange()
                }

                ThemePrefs.THEME_KEYBOARD_ORDER -> {
                    reorderKeyboardJsons()
                    if (::_activeTheme.isInitialized) fireChange()
                }
            }
        }
    }

    private fun reorderKeyboardJsons() {
        if (keyboardJsons.isEmpty()) return
        val orderedNames = orderKeyboardNames(keyboardOrder, keyboardJsons.keys)
        val current = LinkedHashMap(keyboardJsons)
        keyboardJsons.clear()
        for (name in orderedNames) {
            keyboardJsons[name] = current.getValue(name)
        }
    }

    private data class ResolvedTheme(
        val configId: String,
        val theme: Theme,
    )

    private val themeCache = mutableMapOf<String, Pair<Long, Theme>>()

    private val keyboardJsons = linkedMapOf<String, String>()
    private val keyboardCache = mutableMapOf<String, TextKeyboard>()
    private val keyboardJsonStore = mutableMapOf<String, LinkedHashMap<String, String>>()
    private val keyboardOrder: List<String>
        get() = decodeKeyboardOrder(prefs.keyboardOrder.getValue())
    val keyboardNames: List<String> get() = orderKeyboardNames(keyboardOrder, keyboardJsons.keys)

    fun getKeyboard(name: String): TextKeyboard? {
        keyboardCache[name]?.let { return it }
        val json = keyboardJsons[name] ?: return null
        return Theme.json.decodeFromString<TextKeyboard>(json).also {
            keyboardCache[name] = it
        }
    }

    private fun restoreKeyboardCache(id: String) {
        keyboardJsonStore[id]?.let { store ->
            keyboardJsons.clear()
            keyboardJsons.putAll(store)
            keyboardCache.clear()
        }
    }

    private fun loadThemeByIdOrNull(id: String): Theme? {
        val stamp = ThemeLoader.sourceStamp(id)
        themeCache[id]?.let { (cachedStamp, cachedTheme) ->
            if (cachedStamp == stamp) {
                restoreKeyboardCache(id)
                return cachedTheme
            }
        }

        val raw = try {
            ThemeLoader.loadRawThemeJson(id, useCache = true)
        } catch (e: Exception) {
            Timber.e(e, "Failed to load theme '$id'")
            if (id != DEFAULT_THEME_ID) {
                val message = e.toThemeError().format()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        appContext,
                        "Failed to load theme '$id': $message",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            return null
        }

        val resolved = try {
            ThemeActionResolver.resolve(raw)
        } catch (e: Exception) {
            Timber.e(e, "Failed to resolve actions for theme '$id'")
            return null
        }

        return parseResolvedTheme(resolved, id)?.also {
            themeCache[id] = stamp to it
        }
    }

    private fun parseResolvedTheme(resolvedObj: JsonObject, id: String): Theme? = try {
        keyboardJsons.clear()
        keyboardCache.clear()
        val decodedKeyboards = linkedMapOf<String, String>()
        val keyboardsObj = resolvedObj["preset_keyboards"] as? JsonObject
        if (keyboardsObj != null) {
            for ((name, kbElement) in keyboardsObj.toSortedMap()) {
                decodedKeyboards[name] = themeJsonFormat.encodeToString(JsonElement.serializer(), kbElement)
            }
        }
        val strippedObj = JsonObject(
            resolvedObj.toMutableMap().apply {
                this["preset_keyboards"] = JsonObject(emptyMap())
            },
        )
        val theme = Theme.json.decodeFromJsonElement<Theme>(strippedObj)
        val orderedNames = orderKeyboardNames(keyboardOrder, decodedKeyboards.keys)
        for (name in orderedNames) {
            keyboardJsons[name] = decodedKeyboards.getValue(name)
        }
        keyboardJsonStore[id] = LinkedHashMap(keyboardJsons)
        theme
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
            val stdlib = appContext.assets.open("theme/theme_stdlib.lua").use { it.readBytes().decodeToString() }
            val schema = appContext.assets.open("theme/theme_schema.lua").use { it.readBytes().decodeToString() }
            LuaThemeBridge.nativeInit("", DataManager.themesDir.absolutePath, stdlib, schema)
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
            ThemeLoader.invalidateCache(configId)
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
