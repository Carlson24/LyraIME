/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import androidx.annotation.Keep
import androidx.core.content.ContextCompat
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.core.SchemaItem
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.soundeffect.SoundEffectManager
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.ime.bar.InputBarDelegate
import com.carlson.lyraime.ime.broadcast.EnterKeyDisplayDelegate
import com.carlson.lyraime.ime.broadcast.InputBroadcastReceiver
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.dynamic.DynamicController
import com.carlson.lyraime.ime.keyboard.KeyboardPrefs.isLandscapeMode
import com.carlson.lyraime.ime.popup.PopupDelegate
import com.carlson.lyraime.ime.sidebar.SidebarInputController
import com.carlson.lyraime.ime.window.BoardWindow
import com.carlson.lyraime.ime.window.ResidentWindow
import com.carlson.lyraime.util.isLandscape
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.kodein.di.instance
import splitties.views.dsl.core.add
import splitties.views.dsl.core.frameLayout
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.matchParent
import timber.log.Timber

class KeyboardWindow :
    BoardWindow.NoBarBoardWindow(),
    ResidentWindow,
    InputBroadcastReceiver {
    private val service: TrimeInputMethodService by di.instance()
    private val theme: Theme by di.instance()
    private val rime: RimeSession by di.instance()
    private val commonKeyboardActionListener: CommonKeyboardActionListener by di.instance()
    private val popup: PopupDelegate by di.instance()
    private val enterKeyDisplay: EnterKeyDisplayDelegate by di.instance()
    private val inputBarDelegate: InputBarDelegate by di.instance()

    private val cursorCapsMode: Int
        get() =
            service.currentInputEditorInfo.run {
                if (inputType != InputType.TYPE_NULL) {
                    service.currentInputConnection?.getCursorCapsMode(inputType) ?: 0
                } else {
                    0
                }
            }

    /**
     * Natural (unscaled) height of the currently attached keyboard view.
     *
     * Emitted on every keyboard attach, not only when the value changes, so consumers can also
     * reset per-view state (e.g. the floating scale transform) when the view instance changes.
     */
    private val _currentKeyboardHeight =
        MutableSharedFlow<Int>(
            replay = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    val currentKeyboardHeight = _currentKeyboardHeight.asSharedFlow()

    private lateinit var keyboardView: FrameLayout

    companion object : ResidentWindow.Key {
        private const val MAX_CACHED_KEYBOARDS = 8
        private const val KEY_XLIT_PROPERTY = "layout_key_xlit"

        lateinit var currentKeyboard: Keyboard
        var sidebarController: SidebarInputController? = null
            private set
        var dynamicController: DynamicController? = null
            private set

        fun releaseDynamicController(owner: DynamicController? = null) {
            val current = dynamicController ?: return
            if (owner != null && current !== owner) return
            current.destroy()
            dynamicController = null
        }
    }

    private var sidebarController: SidebarInputController? = null
    private var dynamicController: DynamicController? = null

    override val key: ResidentWindow.Key
        get() = KeyboardWindow

    private val appPrefs = AppPrefs.defaultInstance()
    private val internalPrefs = appPrefs.internal
    private val manualLayoutModePref = appPrefs.keyboard.manualLayoutMode
    private val manualLayoutMode: Boolean
        get() = manualLayoutModePref.getValue()
    private val expandKeypressAreaPref = appPrefs.keyboard.expandKeypressArea
    private val autoCaps by appPrefs.keyboard.autoCaps
    private val resetAsciiModeOnFocusChange by appPrefs.keyboard.resetAsciiModeOnFocusChange
    private val presetKeyboardIds: List<String> = ThemeManager.selectableKeyboardNames
    private val presetKeyboardIdSet: Set<String> = presetKeyboardIds.toSet()
    private var initializeKeyboardId = internalPrefs.initializeKeyboardId.getValue()
    private var manualKeyboardId = internalPrefs.manualKeyboardId.getValue()
    private val keyboardSourceMap = mutableMapOf<String, String>()
    private var currentKeyboardId = ""
    private var keyboardLayoutHeightPx: Int? = null
    private var lastKeyboardId = ""
    private var lastLockKeyboardId = ""
    private var tempAsciiMode: Boolean? = null
    private val cachedKeyboards = mutableMapOf<String, Pair<Keyboard, KeyboardView>>()
    private val currentKeyboard: Keyboard? get() = cachedKeyboards[currentKeyboardId]?.first
    internal val currentKeyboardView: KeyboardView? get() = cachedKeyboards[currentKeyboardId]?.second

    private val keyboardActionListener = commonKeyboardActionListener.listener

    @Keep
    private val onExpandKeypressAreaChangeListener =
        PreferenceDelegate.OnChangeListener<Boolean> { _, _ ->
            refreshKeyboards(true)
        }

    @Keep
    private val onManualLayoutModeChangeListener =
        PreferenceDelegate.OnChangeListener<Boolean> { _, enabled ->
            if (enabled) {
                if (manualKeyboardId !in presetKeyboardIdSet) {
                    val remembered =
                        listOf(
                            internalPrefs.initializeKeyboardId.getValue(),
                            currentKeyboardId,
                        ).firstOrNull { it.isNotEmpty() && it in presetKeyboardIdSet }
                    if (remembered != null) {
                        manualKeyboardId = remembered
                        internalPrefs.manualKeyboardId.setValue(remembered)
                    }
                }
            } else {
                switchKeyboard(".default")
            }
        }

    private val onKeyboardViewLayoutChangeListener =
        View.OnLayoutChangeListener { v, left, _, right, _, _, _, _, _ ->
            val width = right - left
            if (width > 0 && KeyboardPending.allowedWidth != width) {
                val isPortrait = !context.resources.configuration.isLandscape()
                KeyboardPending.lastIsPortrait = isPortrait
                KeyboardPending.containerWidth = width
                KeyboardPending.allowedWidth = width
                v.post { refreshKeyboards() }
            }
        }

    override fun onCreateView(): View {
        keyboardView = context.frameLayout(R.id.keyboard_view)
        keyboardView.addOnLayoutChangeListener(onKeyboardViewLayoutChangeListener)

        restoreKeyboardSourceMap()
        // 使用记忆的键盘ID，否则根据方案匹配
        val rememberedId = if (manualLayoutMode) manualKeyboardId else initializeKeyboardId
        val targetKeyboardId = rememberedId.takeIf {
            it.isNotEmpty() && presetKeyboardIdSet.contains(it)
        } ?: ".default"

        attachKeyboard(evalKeyboard(targetKeyboardId))
        return keyboardView
    }

    private fun selectKeyboardConfig(name: String): TextKeyboard? = ThemeManager.getKeyboard(name) ?: ThemeManager.getKeyboard("default")

    fun currentKeyXlit(): String = getKeyboardConfig(currentKeyboardId)?.keyXlit.orEmpty()

    private fun getKeyboardConfig(name: String): TextKeyboard? {
        val cached = resolvedConfigCache[name]
        if (cached != null) return cached
        val config = selectKeyboardConfig(name)
        resolvedConfigCache[name] = config
        return config
    }

    private val resolvedConfigCache = mutableMapOf<String, TextKeyboard?>()

    private fun ensureDynamicController(
        config: TextKeyboard?,
        preserveSession: Boolean,
    ): DynamicController {
        val existing = dynamicController
        val controller =
            if (existing != null && !existing.isDestroyed) {
                existing
            } else {
                DynamicController { target, transient ->
                    switchKeyboard(target, transient)
                }.also {
                    dynamicController = it
                }
            }
        if (!preserveSession) {
            val dynamic = config?.hasDynamicKeys == true
            val original = config?.dynamicOriginal?.takeIf { it.isNotEmpty() }
                ?: if (dynamic && currentKeyboardId.isNotEmpty()) currentKeyboardId else ".default"
            controller.configure(original, dynamic)
            if (BuildConfig.DEBUG) {
                Timber.d(
                    "dynamic controller configured: original=${controller.originalKeyboard}, mode=${controller.isDynamicMode}",
                )
            }
        }
        KeyboardWindow.dynamicController = controller
        return controller
    }

    private fun cacheKeyboard(
        id: String,
        entry: Pair<Keyboard, KeyboardView>,
    ) {
        cachedKeyboards[id] = entry
        if (cachedKeyboards.size <= MAX_CACHED_KEYBOARDS) return
        val iterator = cachedKeyboards.keys.iterator()
        while (cachedKeyboards.size > MAX_CACHED_KEYBOARDS && iterator.hasNext()) {
            val key = iterator.next()
            if (key == currentKeyboardId) continue
            cachedKeyboards[key]?.second?.onDetach()
            iterator.remove()
        }
    }

    private fun syncKeyXlit(config: TextKeyboard?) {
        val xlit = config?.keyXlit.orEmpty()
        service.postRimeJob {
            setRuntimeProperty(KEY_XLIT_PROPERTY, xlit)
        }
    }

    private fun attachKeyboard(
        target: String,
        transient: Boolean = false,
    ) {
        val preserveSession = transient && dynamicController?.hasActiveStack == true
        currentKeyboardId = target
        if (!transient) lastKeyboardId = target

        val config = getKeyboardConfig(target)
        syncKeyXlit(config)
        SoundEffectManager.applyLayoutSoundTheme(config?.soundTheme.orEmpty())
        val keyboard = currentKeyboard ?: Keyboard(context, theme, config, keyboardLayoutHeightPx)

        val newSidebarController =
            if (keyboard.isSidebarMode) {
                sidebarController?.destroy()
                sidebarController?.clear()
                SidebarInputController(rime, keyboard.sidebarLayout).also { sidebarController = it }
            } else {
                sidebarController?.destroy()
                sidebarController?.clear()
                sidebarController = null
                null
            }
        KeyboardWindow.sidebarController = newSidebarController

        ensureDynamicController(config, preserveSession)

        val view = currentKeyboardView ?: KeyboardView(
            context,
            theme,
            keyboard,
            popup,
            service,
            keyboardActionListener,
            enterKeyDisplay,
            newSidebarController,
            autoFitTextEnabled = keyboardLayoutHeightPx != null,
        )

        if (currentKeyboard == null) {
            cacheKeyboard(target, keyboard to view)
            keyboard.lastAsciiMode = keyboard.asciiMode
        } else if (keyboard.isSidebarMode) {
            view.updateSidebarController(newSidebarController)
        }

        keyboard.also {
            if (!transient && it.isLock) lastLockKeyboardId = target
            dispatchCapsState(it::setShifted)

            val currentMode = rime.run { statusCached }.isAsciiMode
            val targetMode = if (it.resetAsciiMode) it.asciiMode else it.lastAsciiMode

            if (currentMode != targetMode) {
                service.postRimeJob {
                    commitComposition()
                    setRuntimeOption("ascii_mode", targetMode)
                }
            }

            KeyboardWindow.currentKeyboard = it
        }

        view.let {
            keyboardView.apply {
                removeAllViews()
                if (config?.navbar == true) {
                    inputBarDelegate.navBar.attach(
                        title = config.name,
                        onCloseClick = { service.requestHideSelf(0) },
                        onBackClick = { switchKeyboard(".previous") },
                    )
                } else {
                    inputBarDelegate.navBar.detach()
                }
                add(it, lParams(matchParent, matchParent))
            }
        }

        // Emit on every attach: the natural height often stays the same while the view instance
        // changes, but the InputView still has to reset (docked) or re-apply (floating) the scale
        // transform for the new view.
        _currentKeyboardHeight.tryEmit(keyboard.height + view.bottomShadowExtent)
    }

    private fun smartMatchKeyboard(): String {
        for (id in presetKeyboardIds) {
            if (id == "default" || id.startsWith(".")) continue
            val option = "_keyboard_$id"
            val enabled = runCatching { rime.run { getRuntimeOption(option) } }.getOrDefault(false)
            if (enabled) return id
        }

        // 主题的布局中包含方案id，直接采用
        val currentSchema = rime.run { statusCached }.schemaId
        if (presetKeyboardIds.contains(currentSchema)) {
            return currentSchema
        }
        val alphabet = rime.run { schemaCached }.alphabet
        val layout =
            when {
                alphabet.all { it.isLetter() } -> "qwerty"

                // 包含 26 个字母
                alphabet.all { it.isLetter() || ",./;".any(it::equals) } -> "qwerty_"

                // 包含 26 个字母和,./;
                alphabet.all { it.isLetterOrDigit() } -> "qwerty0"

                // 包含 26 个字母和数字键
                else -> "default"
            }
        return if (presetKeyboardIds.contains(layout)) layout else "default"
    }

    private fun persistKeyboardSourceMap() {
        val serialized = keyboardSourceMap.entries
            .joinToString(",") { "${it.key}:${it.value}" }
        internalPrefs.previousKeyboardIds.setValue(serialized)
    }

    private fun restoreKeyboardSourceMap() {
        val serialized = internalPrefs.previousKeyboardIds.getValue()
        serialized.takeIf { it.isNotEmpty() }?.split(",")
            ?.mapNotNull { entry ->
                entry.split(":").takeIf { it.size == 2 }?.let { (target, source) ->
                    target to source
                }?.takeIf { (target, source) ->
                    target in presetKeyboardIds && source in presetKeyboardIds
                }
            }?.toMap(keyboardSourceMap)
    }

    private fun evalKeyboard(
        id: String,
        persist: Boolean = true,
        userSelected: Boolean = false,
    ): String {
        val dot =
            if (id.isNotEmpty() && id in presetKeyboardIdSet) {
                id
            } else {
                when (id) {
                    ".default" -> {
                        val manualDefault = manualKeyboardId.takeIf {
                            manualLayoutMode && it in presetKeyboardIdSet
                        }
                        manualDefault ?: smartMatchKeyboard()
                    }

                    ".prior" -> {
                        val currentIdx = presetKeyboardIds.indexOfFirst { currentKeyboardId == it }
                        presetKeyboardIds.getOrNull(currentIdx - 1) ?: currentKeyboardId
                    }

                    ".next" -> {
                        val currentIdx = presetKeyboardIds.indexOfFirst { currentKeyboardId == it }
                        presetKeyboardIds.getOrNull(currentIdx + 1) ?: currentKeyboardId
                    }

                    ".last" -> lastKeyboardId

                    ".previous" -> keyboardSourceMap[currentKeyboardId] ?: currentKeyboardId

                    ".last_lock" -> lastLockKeyboardId

                    ".ascii" -> {
                        val ascii = currentKeyboard?.asciiKeyboard?.takeIf { it.isNotEmpty() } ?: lastLockKeyboardId
                        if (ascii in presetKeyboardIdSet) ascii else currentKeyboardId
                    }

                    else -> {
                        id.ifEmpty {
                            val manualDefault = manualKeyboardId.takeIf {
                                manualLayoutMode && it in presetKeyboardIdSet
                            }
                            manualDefault
                                ?: if (currentKeyboard?.isLock == true) currentKeyboardId else lastLockKeyboardId
                        }
                    }
                }
            }
        var final = dot.ifEmpty { smartMatchKeyboard() }

        // 记忆最终键盘ID（排除横屏键盘与动态键盘的临时切换）
        if (persist && final != currentKeyboardId) {
            initializeKeyboardId = final
            internalPrefs.initializeKeyboardId.setValue(final)
        }

        // 仅用户主动选择时更新手动布局记忆
        if (userSelected && final in presetKeyboardIdSet) {
            manualKeyboardId = final
            internalPrefs.manualKeyboardId.setValue(final)
        }

        // 切换到横屏布局
        if (service.isLandscapeMode()) {
            val landscape =
                ThemeManager.getKeyboard(final)?.landscapeKeyboard ?: ""
            if (landscape.isNotEmpty() && landscape in presetKeyboardIdSet) final = landscape
        }
        return final
    }

    private fun refreshSidebarForReopen() {
        sidebarController?.destroy()
        sidebarController?.clear()
        val newController = SidebarInputController(rime, currentKeyboard!!.sidebarLayout).also { sidebarController = it }
        KeyboardWindow.sidebarController = newController
        currentKeyboardView?.updateSidebarController(newController)
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            ContextCompat.getMainExecutor(service).execute { block() }
        }
    }

    fun switchKeyboard(
        to: String,
        transient: Boolean = false,
        userSelected: Boolean = false,
    ) {
        runOnMain {
            val target = evalKeyboard(to, persist = !transient, userSelected = userSelected)

            // A user-initiated switch always leaves the current dynamic session.
            if (!transient && dynamicController?.hasActiveStack == true) {
                dynamicController?.reset()
            }

            if (target == currentKeyboardId && cachedKeyboards.containsKey(target)) {
                syncKeyXlit(getKeyboardConfig(currentKeyboardId))
                if (currentKeyboard?.isSidebarMode == true) {
                    refreshSidebarForReopen()
                }
                ensureDynamicController(
                    getKeyboardConfig(currentKeyboardId),
                    preserveSession = transient && dynamicController?.hasActiveStack == true,
                )
                return@runOnMain
            }

            // 保存上一个键盘ID，用于来源键盘回退（如果是返回类操作、重新弹出或动态切换则不记录）
            if (!transient && to.isNotEmpty() && to !in setOf(".previous", ".last_lock")) {
                keyboardSourceMap[target] = currentKeyboardId
                persistKeyboardSourceMap()
            }

            val currentConfig = getKeyboardConfig(currentKeyboardId)
            val targetConfig = getKeyboardConfig(target)
            if (currentConfig != null && targetConfig != null &&
                currentConfig.isStructurallyIdenticalTo(targetConfig)
            ) {
                cachedKeyboards.remove(target)?.second?.onDetach()
                val moved = cachedKeyboards.remove(currentKeyboardId)
                if (moved == null) {
                    attachKeyboard(target, transient)
                    return@runOnMain
                }
                currentKeyboardId = target
                if (!transient) lastKeyboardId = target
                cacheKeyboard(target, moved)
                syncKeyXlit(targetConfig)
                SoundEffectManager.applyLayoutSoundTheme(targetConfig.soundTheme)
                val changed = currentKeyboard?.refreshKeyBehaviors(targetConfig) ?: emptySet()
                if (changed.isNotEmpty()) {
                    currentKeyboardView?.invalidateKeysByIndices(changed)
                }
                ensureDynamicController(
                    targetConfig,
                    preserveSession = transient && dynamicController?.hasActiveStack == true,
                )
                if (BuildConfig.DEBUG) Timber.d("Switched to keyboard (shared layout): $target")
                return@runOnMain
            }

            cachedKeyboards.remove(target)?.second?.onDetach()
            currentKeyboardView?.onDetach()
            currentKeyboard?.lastAsciiMode = rime.run { statusCached }.isAsciiMode
            attachKeyboard(target, transient)
            if (BuildConfig.DEBUG) Timber.d("Switched to keyboard: $target")
        }
    }

    fun refreshKeyboards(isAll: Boolean = false) {
        val id = currentKeyboardId.ifEmpty { return }
        dynamicController?.reset()
        currentKeyboardView?.onDetach()
        currentKeyboard?.lastAsciiMode = rime.run { statusCached }.isAsciiMode
        if (isAll) {
            cachedKeyboards.clear()
            resolvedConfigCache.clear()
        } else {
            cachedKeyboards.remove(id)
        }
        attachKeyboard(id)
    }

    /**
     * Overrides the height used to lay out key rows. Floating mode passes the actual card key-area
     * height so the keys are not laid out with the orientation's docked height and then stretched.
     * Pass null to fall back to the orientation-based docked height.
     */
    fun updateKeyboardLayoutHeight(heightPx: Int?) {
        val normalized = heightPx?.takeIf { it > 0 }
        if (normalized == keyboardLayoutHeightPx) return
        keyboardLayoutHeightPx = normalized
        refreshKeyboards(isAll = true)
    }

    /**
     * Rebuilds cached keyboards after a configuration/orientation change. The cached keyboard
     * instances hold dimensions computed for the previous orientation, so they must be discarded.
     */
    fun onConfigurationChanged() {
        val width = keyboardView.width.takeIf { it > 0 } ?: KeyboardPending.containerWidth
        KeyboardPending.lastIsPortrait = !context.resources.configuration.isLandscape()
        KeyboardPending.containerWidth = width
        KeyboardPending.allowedWidth = width
        refreshKeyboards(isAll = true)
    }

    /** Releases resources owned by this window, including the Rime message handler. */
    fun release() {
        val controller = dynamicController
        dynamicController = null
        if (controller != null) {
            controller.destroy()
            KeyboardWindow.releaseDynamicController(controller)
        }
        val sidebar = sidebarController
        sidebarController = null
        sidebar?.destroy()
        sidebar?.clear()
        if (KeyboardWindow.sidebarController === sidebar) {
            KeyboardWindow.sidebarController = null
        }
        cachedKeyboards.values.forEach { it.second.onDetach() }
        cachedKeyboards.clear()
        resolvedConfigCache.clear()
    }

    fun invalidateAllCachedKeyColors() {
        cachedKeyboards.values.forEach { (kbd, view) ->
            kbd.invalidateAllKeyColors()
            view.invalidateAllKeys()
        }
    }

    fun showAsrkbVoiceOverlay() {
        currentKeyboardView?.showVoiceOverlay()
    }

    fun hideAsrkbVoiceOverlay() {
        currentKeyboardView?.hideVoiceOverlay()
    }

    fun startAsrkbVoiceOverlayWave() {
        currentKeyboardView?.startVoiceOverlayWave()
    }

    fun updateAsrkbVoiceOverlayAmplitude(amplitude: Float) {
        currentKeyboardView?.updateVoiceOverlayAmplitude(amplitude)
    }

    override fun onStartInput(info: EditorInfo) {
        val targetKeyboard =
            when (info.imeOptions and EditorInfo.IME_FLAG_FORCE_ASCII) {
                EditorInfo.IME_FLAG_FORCE_ASCII -> ".ascii"

                else -> {
                    when (info.inputType and InputType.TYPE_MASK_CLASS) {
                        InputType.TYPE_CLASS_NUMBER,
                        InputType.TYPE_CLASS_PHONE,
                        InputType.TYPE_CLASS_DATETIME,
                        -> "number"

                        InputType.TYPE_CLASS_TEXT -> {
                            when (info.inputType and InputType.TYPE_MASK_VARIATION) {
                                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
                                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                                -> ".ascii"

                                else -> ""
                            }
                        }

                        else -> ""
                    }
                }
            }
        switchKeyboard(targetKeyboard)
        val isAsciiMode = rime.run { statusCached }.isAsciiMode
        if (targetKeyboard == ".ascii" || targetKeyboard == "number") {
            if (tempAsciiMode == null) {
                tempAsciiMode = isAsciiMode
            }
            if (!isAsciiMode) {
                service.postRimeJob { setRuntimeOption("ascii_mode", true) }
            }
        } else {
            tempAsciiMode?.let { saved ->
                if (isAsciiMode != saved) {
                    service.postRimeJob { setRuntimeOption("ascii_mode", saved) }
                }
                tempAsciiMode = null
            } ?: currentKeyboard?.let {
                if (resetAsciiModeOnFocusChange) {
                    val targetMode = if (it.resetAsciiMode) it.asciiMode else it.lastAsciiMode
                    if (isAsciiMode != targetMode) {
                        service.postRimeJob { setRuntimeOption("ascii_mode", targetMode) }
                    }
                }
            }
        }
    }

    private fun dispatchCapsState(setShift: (Boolean, Boolean) -> Unit) {
        val status = rime.run { statusCached }
        // TODO: 启用自动首句大写后，点击方向键时，保持Shift锁定状态功能将无法生效
        if (autoCaps && status.isAsciiMode && currentKeyboardView?.isCapsOn == false) {
            setShift(false, cursorCapsMode != 0)
        }
    }

    override fun onKeyAppearanceUpdate(composing: Boolean, menu: Boolean, paging: Boolean) {
        if (!rime.run { statusCached }.isAsciiMode) {
            currentKeyboard?.appearanceStateKeys?.forEach { key ->
                currentKeyboardView?.invalidateKeyByIndex(key.index)
            }
        }
    }

    override fun onSelectionUpdate(
        start: Int,
        end: Int,
    ) {
        dispatchCapsState { on, shifted ->
            currentKeyboard?.setShifted(on, shifted)?.let { if (it) currentKeyboardView?.invalidateAllKeys() }
        }
    }

    override fun onRimeSchemaUpdated(schema: SchemaItem) {
        if (manualLayoutMode) return
        switchKeyboard(".default")
    }

    override fun onRimeOptionUpdated(value: RimeMessage.OptionMessage.Data) {
        val option = value.option
        when {
            option.startsWith("_keyboard_") -> {
                if (!manualLayoutMode) {
                    val target = option.removePrefix("_keyboard_")
                    if (target.isNotEmpty()) {
                        switchKeyboard(target)
                    }
                }
            }

            option.startsWith("_key_") -> {
                val what = option.removePrefix("_key_")
                if (what.isNotEmpty() && value.value) {
                    commonKeyboardActionListener
                        .listener
                        .onAction(KeyActionManager.getAction(what))
                }
            }

            option == "_hide_key_symbol" -> {
                currentKeyboardView?.showKeySymbols = !value.value
            }

            option == "_hide_key_hint" -> {
                currentKeyboardView?.showKeyHints = !value.value
            }
        }
        currentKeyboardView?.invalidateAllKeys()
    }

    override fun onAttached() {
        expandKeypressAreaPref.registerOnChangeListener(onExpandKeypressAreaChangeListener)
        manualLayoutModePref.registerOnChangeListener(onManualLayoutModeChangeListener)
        if (sidebarController == null && currentKeyboard?.isSidebarMode == true) {
            val newController = SidebarInputController(rime, currentKeyboard!!.sidebarLayout)
            sidebarController = newController
            KeyboardWindow.sidebarController = newController
            currentKeyboardView?.updateSidebarController(newController)
        }
        ensureDynamicController(
            getKeyboardConfig(currentKeyboardId),
            preserveSession = dynamicController?.isDynamicMode == true,
        )
        val config = getKeyboardConfig(currentKeyboardId)
        if (config?.navbar == true) {
            inputBarDelegate.navBar.attach(
                title = config.name,
                onCloseClick = { service.requestHideSelf(0) },
                onBackClick = { switchKeyboard(".previous") },
            )
        }
    }

    override fun onDetached() {
        expandKeypressAreaPref.unregisterOnChangeListener(onExpandKeypressAreaChangeListener)
        manualLayoutModePref.unregisterOnChangeListener(onManualLayoutModeChangeListener)
        inputBarDelegate.navBar.detach()
        dynamicController?.reset()
        currentKeyboardView?.onDetach()
        inputBarDelegate.stopAsrkbVoiceFromToolbar()
    }

    fun setHorizontalGapScale(scale: Float) {
        val target = scale.coerceIn(0.5f, 1f)
        currentKeyboard?.let {
            if (kotlin.math.abs(it.horizontalGapScale - target) < 0.01f) return
            it.horizontalGapScale = target
        }
        refreshKeyboards()
    }
}
