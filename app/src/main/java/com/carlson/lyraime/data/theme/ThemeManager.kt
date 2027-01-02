/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.content.res.Configuration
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
const val DEFAULT_LAYOUT_PACKAGE_ID = "catppuccin"

private const val FALLBACK_THEME_ID = "fallback"
internal const val BUILTIN_THEMES_ASSET_DIR = "themes"

data class ThemeLoadError(
    val kind: String,
    val id: String,
    val message: String,
)

object ThemeManager {
    fun interface OnThemeChangeListener {
        fun onThemeChange(theme: Theme)
    }

    fun interface OnLoadErrorListener {
        fun onLoadError(error: ThemeLoadError)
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
                val resolved = resolveSelectedTheme()
                applyResolvedTheme(resolved, persistSelection = false)
            }
            return _activeTheme
        }
        private set(value) {
            if (::_activeTheme.isInitialized && _activeTheme == value) return
            _activeTheme = value
            fireChange()
        }

    private var currentAppearance: ActiveAppearance? = null

    val activeAppearance: ActiveAppearance
        get() {
            if (!::_activeTheme.isInitialized) {
                val resolved = resolveSelectedTheme()
                applyResolvedTheme(resolved, persistSelection = false)
            }
            return currentAppearance ?: createFallbackAppearance()
        }

    private val onChangeListeners = WeakHashSet<OnThemeChangeListener>()
    private val loadErrorListeners = WeakHashSet<OnLoadErrorListener>()

    fun addOnChangedListener(listener: OnThemeChangeListener) {
        onChangeListeners.add(listener)
    }

    fun removeOnChangedListener(listener: OnThemeChangeListener) {
        onChangeListeners.remove(listener)
    }

    fun addOnLoadErrorListener(listener: OnLoadErrorListener) {
        loadErrorListeners.add(listener)
    }

    fun removeOnLoadErrorListener(listener: OnLoadErrorListener) {
        loadErrorListeners.remove(listener)
    }

    private fun fireChange() {
        onChangeListeners.forEach { it.onThemeChange(_activeTheme) }
    }

    private fun reportLoadError(
        kind: String,
        id: String,
        e: Throwable,
    ) {
        val message = e.toThemeError().format()
        loadErrorListeners.forEach { it.onLoadError(ThemeLoadError(kind, id, message)) }
    }

    val prefs = AppPrefs.defaultInstance().registerProvider(::ThemePrefs)
    private val keyboardPrefs = AppPrefs.defaultInstance().keyboard

    @Keep
    private val themePrefsChangeListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            when (key) {
                ThemePrefs.THEME_FONT_LIST -> {
                    FontManager.resetCache()
                    if (::_activeTheme.isInitialized) fireChange()
                }

                ThemePrefs.NORMAL_MODE_COLOR, ThemePrefs.FOLLOW_SYSTEM_DAY_NIGHT -> {
                    if (::_activeTheme.isInitialized) {
                        ColorManager.refreshColorScheme()
                        updateAppearanceColorScheme()
                    }
                }
            }
        }

    @Keep
    private val keyboardPrefsChangeListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            when (key) {
                AppPrefs.Keyboard.KEYBOARD_ORDER -> {
                    if (!suppressKeyboardOrderListener) {
                        reorderKeyboards()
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

    private val colorChangeListener =
        ColorManager.OnColorChangeListener {
            updateAppearanceColorScheme()
        }

    init {
        ColorManager.bindPrefs(prefs)
        ColorManager.addOnChangedListener(colorChangeListener)
        prefs.registerOnChangeListener(themePrefsChangeListener)
        keyboardPrefs.registerOnChangeListener(keyboardPrefsChangeListener)
    }

    private fun reorderKeyboards() {
        cachedSelectableKeyboardNames = null
        if (keyboards.isEmpty()) return
        val orderedNames = orderKeyboardNames(keyboardOrder, keyboards.keys)
        val current = LinkedHashMap(keyboards)
        keyboards.clear()
        for (name in orderedNames) {
            keyboards[name] = current.getValue(name)
        }
        publishAppearance()
    }

    private data class ResolvedTheme(
        val configId: String,
        val theme: Theme,
    )

    private val themeCache = mutableMapOf<String, Pair<Long, Theme>>()
    private val layoutPackageCache = mutableMapOf<String, Pair<Long, LayoutPackageBundle>>()
    private var activeThemeConfigId = DEFAULT_THEME_ID
    private var appliedLayoutPackageRequest: String? = null

    private val keyboards = linkedMapOf<String, TextKeyboard>()
    private var activeDynamicOriginals: Map<String, String> = emptyMap()
    private var cachedSelectableKeyboardNames: List<String>? = null
    private var suppressKeyboardOrderListener = false
    private val keyboardOrder: List<String>
        get() = decodeKeyboardOrder(keyboardPrefs.keyboardOrder.getValue())
    val keyboardNames: List<String> get() = orderKeyboardNames(keyboardOrder, keyboards.keys)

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

    fun getKeyboard(name: String): TextKeyboard? = keyboards[name]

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
            if (id != DEFAULT_THEME_ID) reportLoadError("theme", id, e)
            return null
        }

        val resolved = try {
            ThemeActionResolver.resolve(raw)
        } catch (e: Exception) {
            Timber.e(e, "Failed to resolve actions for theme '$id'")
            if (id != DEFAULT_THEME_ID) reportLoadError("theme", id, e)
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
        if (id != DEFAULT_THEME_ID) reportLoadError("theme", id, e)
        null
    }

    private fun loadLayoutPackage(id: String): LayoutPackageBundle? {
        if (!LayoutPackageLoader.hasLayoutPackage(id)) {
            Timber.w("Layout package '$id' not found")
            return null
        }
        val stamp = LayoutPackageLoader.sourceStamp(id)
        layoutPackageCache[id]?.let { (cachedStamp, cachedPackage) ->
            if (cachedStamp == stamp) return cachedPackage
        }
        return try {
            LayoutPackageLoader.loadBundle(id).also {
                layoutPackageCache[id] = stamp to it
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to load layout package '$id'")
            if (id != DEFAULT_LAYOUT_PACKAGE_ID) reportLoadError("layout package", id, e)
            null
        }
    }

    private fun loadLayoutPackageIntoState(id: String): LayoutPackageBundle? {
        val bundle = loadLayoutPackage(id) ?: return null
        val pkg = bundle.layoutPackage
        keyboards.clear()
        activeDynamicOriginals = pkg.dynamicOriginals
        cachedSelectableKeyboardNames = null
        val orderedNames = orderKeyboardNames(keyboardOrder, pkg.keyboards.keys)
        for (name in orderedNames) {
            keyboards[name] = pkg.keyboards.getValue(name)
        }
        sanitizeKeyboardOrderPreference()
        activeKeyList = bundle.keyList
        activeLiquidKeyboards = bundle.liquidKeyboards
        return bundle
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

    private fun normalizedLayoutPackagePreference(): String = keyboardPrefs.layoutPackage.getValue().trim().ifBlank { DEFAULT_LAYOUT_PACKAGE_ID }

    private fun applyLayoutPackagePreference() {
        if (!::_activeTheme.isInitialized) return
        val requested = normalizedLayoutPackagePreference()
        if (requested == appliedLayoutPackageRequest && currentAppearance != null) return
        loadKeyboardsForTheme(activeThemeConfigId, _activeTheme)
        KeyActionManager.resetCache()
        LiquidData.init(_activeTheme)
        publishAppearance()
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
        appliedLayoutPackageRequest = requested
        val bundle = loadLayoutPackageIntoState(requested)
            ?: if (requested != DEFAULT_LAYOUT_PACKAGE_ID) {
                loadLayoutPackageIntoState(DEFAULT_LAYOUT_PACKAGE_ID)
            } else {
                null
            }
        if (bundle == null) {
            keyboards.clear()
            activeDynamicOriginals = emptyMap()
            cachedSelectableKeyboardNames = null
            activeLayoutPackageId = requested
            activeKeyList = KeyList()
            activeLiquidKeyboards = emptyList()
            Timber.e("Unable to load layout package '$requested' or fallback '$DEFAULT_LAYOUT_PACKAGE_ID'")
        } else {
            val loaded = bundle.layoutPackage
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
        colorSchemes = listOf(
            com.carlson.lyraime.data.theme.model.ColorScheme(
                id = "default",
                name = "Default",
                appearance = "light",
                colors = mapOf(
                    "text_color" to "#000000",
                    "back_color" to "#FFFFFF",
                ),
            ),
        ),
    )

    private fun resolveSelectedTheme(): ResolvedTheme {
        val rawSelectedThemeId = prefs.selectedTheme.getValue()
        val selectedThemeId = rawSelectedThemeId
            .takeUnless { it.isBlank() || it == FALLBACK_THEME_ID }
            ?: DEFAULT_THEME_ID
        return getThemeById(selectedThemeId)
    }

    private fun applyResolvedTheme(
        resolved: ResolvedTheme,
        persistSelection: Boolean,
    ) {
        val theme = resolved.theme
        activeThemeConfigId = resolved.configId
        KeyActionManager.resetCache()
        loadKeyboardsForTheme(resolved.configId, theme)
        FontManager.resetCache()
        val currentColor = prefs.normalModeColor.getValue()
        val normalizedColor = ColorSchemeSelector.normalizeNormalModeColor(theme, currentColor)
        if (normalizedColor != currentColor) {
            prefs.normalModeColor.setValue(normalizedColor)
        }
        ColorManager.switchTheme(theme, resolved.configId, suppressFireChange = true)
        LiquidData.init(theme)
        _activeTheme = theme
        publishAppearance()
        if (persistSelection && resolved.configId != FALLBACK_THEME_ID) {
            if (prefs.selectedTheme.getValue() != resolved.configId) {
                prefs.selectedTheme.setValue(resolved.configId)
            }
        }
    }

    private fun publishAppearance() {
        if (!::_activeTheme.isInitialized) return
        currentAppearance =
            ActiveAppearance(
                themeId = activeThemeConfigId,
                layoutPackageId = activeLayoutPackageId,
                theme = _activeTheme,
                colorScheme = ColorManager.activeColorSchemeOrNull ?: ColorSchemeSelector.evaluate(
                    _activeTheme,
                    prefs.normalModeColor.getValue(),
                    prefs.followSystemDayNight.getValue(),
                    false,
                ),
                keyboards = LinkedHashMap(keyboards),
                keyList = activeKeyList,
                liquidKeyboards = activeLiquidKeyboards,
            )
    }

    private fun updateAppearanceColorScheme() {
        val current = currentAppearance ?: return
        currentAppearance = current.copy(colorScheme = ColorManager.activeColorScheme)
    }

    private fun createFallbackAppearance(): ActiveAppearance = ActiveAppearance(
        themeId = FALLBACK_THEME_ID,
        layoutPackageId = DEFAULT_LAYOUT_PACKAGE_ID,
        theme = createFallbackTheme(),
        colorScheme = ColorSchemeSelector.evaluate(
            createFallbackTheme(),
            prefs.normalModeColor.getValue(),
            prefs.followSystemDayNight.getValue(),
            false,
        ),
        keyboards = emptyMap(),
        keyList = KeyList(),
        liquidKeyboards = emptyList(),
    )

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
        val resolved = resolveSelectedTheme()
        applyResolvedTheme(resolved, persistSelection = true)
    }

    fun init(configuration: Configuration) {
        initNative()
        ColorManager.init(configuration)
    }

    private fun invalidateLayoutCaches(): String {
        val requested = normalizedLayoutPackagePreference()
        val id = requested.takeIf { LayoutPackageLoader.hasLayoutPackage(it) } ?: DEFAULT_LAYOUT_PACKAGE_ID
        LayoutPackageLoader.invalidateCache(id)
        layoutPackageCache.remove(id)
        return id
    }

    fun reloadLayoutPackage() {
        invalidateLayoutCaches()
        val theme = activeTheme
        loadKeyboardsForTheme(activeThemeConfigId, theme)
        KeyActionManager.resetCache()
        LiquidData.init(theme)
        publishAppearance()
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
        val resolved = getThemeById(configId)
        applyResolvedTheme(resolved, persistSelection = true)
        fireChange()
    }
}
