/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.Keep
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.PreferenceDelegateProvider
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.ime.symbol.LiquidData
import com.carlson.lyraime.util.WeakHashSet
import com.carlson.lyraime.util.appContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import timber.log.Timber

/** Theme packaged inside the APK and used when the user has not chosen another one. */
const val DEFAULT_THEME_ID = "catppuccin"

/** Layout package packaged inside the APK and used as the final keyboard fallback. */
const val DEFAULT_LAYOUT_PACKAGE_ID = DEFAULT_THEME_ID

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
    private val keyboardPrefs = AppPrefs.defaultInstance().keyboard

    @Keep
    private val themePrefsChangeListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            if (key == ThemePrefs.THEME_FONT_LIST) {
                FontManager.resetCache()
                if (::_activeTheme.isInitialized) fireChange()
            }
        }

    @Keep
    private val keyboardPrefsChangeListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            when (key) {
                AppPrefs.Keyboard.KEYBOARD_ORDER -> {
                    if (!suppressKeyboardOrderListener) {
                        reorderKeyboardJsons()
                        if (::_activeTheme.isInitialized) fireChange()
                    }
                }

                AppPrefs.Keyboard.LAYOUT_PACKAGE -> applyLayoutPackagePreference()

                AppPrefs.Keyboard.LIQUID_CATEGORY_ORDER -> {
                    if (::_activeTheme.isInitialized) {
                        LiquidData.init(_activeTheme)
                        fireChange()
                    }
                }
            }
        }

    init {
        prefs.registerOnChangeListener(themePrefsChangeListener)
        keyboardPrefs.registerOnChangeListener(keyboardPrefsChangeListener)
    }

    private fun reorderKeyboardJsons() {
        cachedSelectableKeyboardNames = null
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
    private val layoutPackageCache = mutableMapOf<String, Pair<Long, LoadedLayoutPackage>>()
    private var activeThemeConfigId = DEFAULT_THEME_ID
    private var lastAppliedLayoutPackagePreference: String? = null

    private val keyboardJsons = linkedMapOf<String, String>()
    private val keyboardCache = mutableMapOf<String, TextKeyboard>()
    private var activeDynamicOriginals: Map<String, String> = emptyMap()
    private var cachedSelectableKeyboardNames: List<String>? = null
    private var suppressKeyboardOrderListener = false
    private val keyboardOrder: List<String>
        get() = decodeKeyboardOrder(keyboardPrefs.keyboardOrder.getValue())
    val keyboardNames: List<String> get() = orderKeyboardNames(keyboardOrder, keyboardJsons.keys)

    /**
     * 用户可见布局列表：保留旧过滤行为，带 `dynamic_original` 的内部动态布局
     * 只折叠显示其原始布局 id，并按首次出现顺序去重。
     */
    val selectableKeyboardNames: List<String>
        get() = cachedSelectableKeyboardNames ?: filterSelectableKeyboardNames(
            keyboardNames,
            activeDynamicOriginals,
        ).also { cachedSelectableKeyboardNames = it }

    var activeLayoutPackageId: String = ""
        private set

    var activeKeyList: KeyList = KeyList()
        private set

    var activeLiquidKeyboards: List<LiquidKeyboard.Keyboard> = emptyList()
        private set

    fun getKeyboard(name: String): TextKeyboard? {
        keyboardCache[name]?.let { return it }
        val json = keyboardJsons[name] ?: return null
        return Theme.json.decodeFromString<TextKeyboard>(json).also {
            keyboardCache[name] = it
        }
    }

    private fun loadThemeByIdOrNull(id: String): Theme? {
        val stamp = ThemeLoader.sourceStamp(id)
        themeCache[id]?.let { (cachedStamp, cachedTheme) ->
            if (cachedStamp == stamp) {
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
        Theme.json.decodeFromJsonElement<Theme>(resolvedObj)
    } catch (e: Exception) {
        Timber.e(e, "Failed to parse theme JSON for '$id'")
        null
    }

    private fun loadLayoutPackage(id: String): LoadedLayoutPackage? {
        if (!LayoutPackageLoader.hasLayoutPackage(id)) {
            Timber.w("Layout package '$id' not found")
            return null
        }
        val stamp = LayoutPackageLoader.sourceStamp(id)
        layoutPackageCache[id]?.let { (cachedStamp, cachedPackage) ->
            if (cachedStamp == stamp) return cachedPackage
        }
        return try {
            LayoutPackageLoader.loadPackage(id).also {
                layoutPackageCache[id] = stamp to it
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to load layout package '$id'")
            if (id != DEFAULT_LAYOUT_PACKAGE_ID) {
                val message = e.toThemeError().format()
                Handler(Looper.getMainLooper()).post {
                    Toast.makeText(
                        appContext,
                        "Failed to load layout package '$id': $message",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            null
        }
    }

    private fun loadLayoutPackageIntoState(id: String): LoadedLayoutPackage? {
        val pkg = loadLayoutPackage(id) ?: return null
        keyboardJsons.clear()
        keyboardCache.clear()
        activeDynamicOriginals = pkg.dynamicOriginals
        cachedSelectableKeyboardNames = null
        val orderedNames = orderKeyboardNames(keyboardOrder, pkg.keyboards.keys)
        for (name in orderedNames) {
            keyboardJsons[name] = pkg.keyboards.getValue(name)
        }
        sanitizeKeyboardOrderPreference()
        loadLayoutAuxData(pkg.id)
        return pkg
    }

    /** 移除历史偏好中当前布局包的内部动态布局 id，保留原始布局与其余排序项。 */
    private fun sanitizeKeyboardOrderPreference() {
        val decoded = decodeKeyboardOrder(keyboardPrefs.keyboardOrder.getValue())
        if (decoded.isEmpty()) return
        val cleaned = sanitizeKeyboardOrder(decoded, activeDynamicOriginals)
        if (cleaned == decoded) return
        suppressKeyboardOrderListener = true
        try {
            keyboardPrefs.keyboardOrder.setValue(encodeKeyboardOrder(cleaned))
        } finally {
            suppressKeyboardOrderListener = false
        }
        cachedSelectableKeyboardNames = null
    }

    private fun loadLayoutAuxData(id: String) {
        activeKeyList = runCatching { KeyListLoader.loadKeyList(id) }
            .onFailure { Timber.e(it, "Failed to load key list for layout package '$id'") }
            .getOrDefault(KeyList())
        activeLiquidKeyboards = runCatching { LiquidKeyboardLoader.loadLiquidKeyboards(id) }
            .onFailure { Timber.e(it, "Failed to load liquid keyboards for layout package '$id'") }
            .getOrDefault(emptyList())
    }

    private fun normalizedLayoutPackagePreference(): String = keyboardPrefs.layoutPackage.getValue().trim().ifBlank { DEFAULT_LAYOUT_PACKAGE_ID }

    private fun applyLayoutPackagePreference() {
        if (!::_activeTheme.isInitialized) return
        val requested = normalizedLayoutPackagePreference()
        if (requested == lastAppliedLayoutPackagePreference) return
        loadKeyboardsForTheme(activeThemeConfigId, _activeTheme)
        KeyActionManager.resetCache()
        LiquidData.init(_activeTheme)
        lastAppliedLayoutPackagePreference = requested
        fireChange()
    }

    /**
     * Selects a layout package and applies it immediately. The preference listener remains for
     * external changes, but UI/action selection no longer depends on asynchronous notification.
     */
    fun selectLayoutPackage(id: String) {
        val normalized = id.trim().ifBlank { DEFAULT_LAYOUT_PACKAGE_ID }
        if (keyboardPrefs.layoutPackage.getValue() != normalized) {
            keyboardPrefs.layoutPackage.setValue(normalized)
        }
        applyLayoutPackagePreference()
    }

    private fun loadKeyboardsForTheme(themeId: String, theme: Theme) {
        val requested = normalizedLayoutPackagePreference()
        lastAppliedLayoutPackagePreference = requested
        val loaded = loadLayoutPackageIntoState(requested)
            ?: if (requested != DEFAULT_LAYOUT_PACKAGE_ID) {
                loadLayoutPackageIntoState(DEFAULT_LAYOUT_PACKAGE_ID)
            } else {
                null
            }
        if (loaded == null) {
            keyboardJsons.clear()
            keyboardCache.clear()
            activeDynamicOriginals = emptyMap()
            cachedSelectableKeyboardNames = null
            activeLayoutPackageId = requested
            activeKeyList = KeyList()
            activeLiquidKeyboards = emptyList()
            Timber.e("Unable to load layout package '$requested' or fallback '$DEFAULT_LAYOUT_PACKAGE_ID'")
        } else {
            if (loaded.id != requested) {
                Timber.w("Layout package '$requested' unavailable, fallback to '${loaded.id}'")
            }
            activeLayoutPackageId = loaded.id
        }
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
        activeThemeConfigId = resolvedTheme.configId
        loadKeyboardsForTheme(resolvedTheme.configId, newTheme)
        if (resolvedTheme.configId != FALLBACK_THEME_ID && resolvedTheme.configId != rawSelectedThemeId) {
            prefs.selectedTheme.setValue(resolvedTheme.configId)
        }
        KeyActionManager.resetCache()
        FontManager.resetCache()
        ColorManager.switchTheme(newTheme, resolvedTheme.configId, suppressFireChange = true)
        LiquidData.init(newTheme)
        return newTheme
    }

    fun initNative() {
        try {
            val stdlib = appContext.assets.open("theme/theme_stdlib.lua").use { it.readBytes().decodeToString() }
            val schema = appContext.assets.open("theme/theme_schema.lua").use { it.readBytes().decodeToString() }
            // Shared Lua search path includes <themes>/lib and <themes>/layouts/lib.
            LuaThemeBridge.nativeInit(DataManager.layoutsDir.absolutePath, DataManager.themesDir.absolutePath, stdlib, schema)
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

    private fun invalidateLayoutCaches(): String {
        val requested = normalizedLayoutPackagePreference()
        val id = requested.takeIf { LayoutPackageLoader.hasLayoutPackage(it) } ?: DEFAULT_LAYOUT_PACKAGE_ID
        LayoutPackageLoader.invalidateCache(id)
        KeyListLoader.invalidateCache(id)
        LiquidKeyboardLoader.invalidateCache(id)
        layoutPackageCache.remove(id)
        return id
    }

    fun reloadLayoutPackage() {
        invalidateLayoutCaches()
        val theme = activeTheme
        loadKeyboardsForTheme(activeThemeConfigId, theme)
        KeyActionManager.resetCache()
        LiquidData.init(theme)
        fireChange()
    }

    fun reloadThemeAndLayout() {
        invalidateLayoutCaches()
        selectTheme(prefs.selectedTheme.getValue(), forceReload = true)
    }

    fun selectTheme(configId: String, forceReload: Boolean = false) {
        if (forceReload) {
            ThemeLoader.invalidateCache(configId)
            themeCache.remove(configId)
        }
        val resolvedTheme = getThemeById(configId)
        val theme = resolvedTheme.theme
        activeThemeConfigId = resolvedTheme.configId
        KeyActionManager.resetCache()
        loadKeyboardsForTheme(resolvedTheme.configId, theme)
        FontManager.resetCache()
        ColorManager.switchTheme(theme, resolvedTheme.configId, suppressFireChange = true)
        LiquidData.init(theme)
        _activeTheme = theme
        fireChange()
        if (resolvedTheme.configId != FALLBACK_THEME_ID) {
            prefs.selectedTheme.setValue(resolvedTheme.configId)
        }
    }
}
