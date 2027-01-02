/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.keyboard

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.core.KeyModifier
import com.carlson.lyraime.core.KeyModifiers
import com.carlson.lyraime.core.RimeApi
import com.carlson.lyraime.core.RimeKeyEvent
import com.carlson.lyraime.core.RimeKeyMapping
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.stats.InputStatsRepository
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.LayoutPackageLoader
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ime.bar.InputBarDelegate
import com.carlson.lyraime.ime.clipboard.ClipboardWindow
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.dependency.InputDependencyManager
import com.carlson.lyraime.ime.dialog.EnabledSchemaPickerDialog
import com.carlson.lyraime.ime.switches.SwitchOptionWindow
import com.carlson.lyraime.ime.symbol.LiquidData
import com.carlson.lyraime.ime.symbol.LiquidWindow
import com.carlson.lyraime.ime.window.BoardWindowManager
import com.carlson.lyraime.ui.main.settings.ColorPickerDialog
import com.carlson.lyraime.ui.main.settings.KeyboardPickerDialog
import com.carlson.lyraime.ui.main.settings.SoundEffectPickerDialog
import com.carlson.lyraime.ui.main.settings.ThemePickerDialog
import com.carlson.lyraime.util.AppUtils
import com.carlson.lyraime.util.buildIntentFromAction
import com.carlson.lyraime.util.buildIntentFromArgument
import com.carlson.lyraime.util.customFormatDateTime
import com.carlson.lyraime.util.isAsciiPrintable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.kodein.di.instance
import splitties.systemservices.clipboardManager
import splitties.systemservices.inputMethodManager
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

class CommonKeyboardActionListener {
    private val di = InputDependencyManager.getInstance().di

    private val context: Context by di.instance()
    private val service: TrimeInputMethodService by di.instance()
    private val rime: RimeSession by di.instance()
    private val windowManager: BoardWindowManager by di.instance()
    private val keyboardWindow: KeyboardWindow by di.instance()
    private val liquidWindow: LiquidWindow by di.instance()
    private val inputBarDelegate: InputBarDelegate by di.instance()

    private val prefs = AppPrefs.defaultInstance()

    private val keycodeCache = ConcurrentHashMap<String, Int>()

    @Volatile
    var shouldCancelRepeat: Boolean = false
    private var actionSequenceDepth: Int = 0

    private var shouldReleaseKey: Boolean = false

    private fun showDialog(dialog: suspend (RimeApi) -> Dialog) {
        rime.launchOnReady { api ->
            service.lifecycleScope.launch {
                service.showDialog(dialog(api))
            }
        }
    }

    private fun showThemePicker() {
        showDialog { api ->
            ThemePickerDialog.build(service.lifecycleScope, context) {
                api.commitComposition()
            }
        }
    }

    private fun showKeyboardPicker() {
        showDialog { api ->
            KeyboardPickerDialog.build(
                scope = service.lifecycleScope,
                context = context,
                afterConfirm = { api.commitComposition() },
                onSelectKeyboard = { id -> keyboardWindow.switchKeyboard(id, userSelected = true) },
            )
        }
    }

    private fun showColorPicker() {
        showDialog { api ->
            ColorPickerDialog.build(service.lifecycleScope, context) {
                api.commitComposition()
            }
        }
    }

    private fun showSoundEffectPicker() {
        showDialog {
            SoundEffectPickerDialog.build(service.lifecycleScope, context)
        }
    }

    private fun showEnabledSchemaPicker() {
        showDialog { api ->
            EnabledSchemaPickerDialog.build(api, service.lifecycleScope, context)
        }
    }

    private fun expandActiveText(input: String): String = if (input.matches(PLACEHOLDER_PATTERN)) {
        input.format(
            service.getActiveText(1),
            service.getActiveText(2),
            service.getActiveText(3),
            service.getActiveText(4),
        )
    } else {
        input
    }

    val listener by lazy {
        object : KeyboardActionListener {
            override fun onPress(keyEventCode: Int) {
                shouldCancelRepeat = false
                InputFeedbackManager.run {
                    keyPressSound(keyEventCode)
                }
                service.lifecycleScope.launch(Dispatchers.Default) {
                    InputFeedbackManager.keyPressSpeak(keyEventCode)
                }
            }

            override fun onRelease(keyEventCode: Int) {
                if (shouldReleaseKey) {
                    val name = KeyCode.codeToKeyName(keyEventCode) ?: "VoidSymbol"
                    val value = keycodeCache.getOrPut(name) { RimeKeyEvent.getKeycodeByName(name) }
                    if (value != RimeKeyMapping.RimeKey_VoidSymbol) {
                        service.postKeyJob {
                            processKey(value, KeyModifier.Release.modifier)
                        }
                    }
                }
            }

            override fun onAction(
                action: KeyAction,
                key: Key?,
                behavior: KeyBehavior,
                repeatContinuation: Boolean,
            ) {
                if (action.sequence.isNotEmpty()) {
                    if (actionSequenceDepth < 32) {
                        actionSequenceDepth++
                        try {
                            action.sequence.forEach { step ->
                                onAction(KeyActionManager.getAction(step), key, behavior, repeatContinuation)
                            }
                        } finally {
                            actionSequenceDepth--
                        }
                    }
                    return
                }
                if (!repeatContinuation) recordKeyStatistics(action)

                val shouldHandle = when {
                    action.commit.isNotEmpty() -> {
                        val commitText = action.commit
                        service.postKeyJob {
                            commitComposition(appendText = commitText)
                        }
                        false
                    }

                    KeyboardWindow.currentKeyboard.let { keyboard ->
                        action.getText(keyboard).isNotEmpty()
                    } -> {
                        onText(action.getText(KeyboardWindow.currentKeyboard))
                        false
                    }

                    else -> true
                }

                if (shouldHandle) {
                    when (action.code) {
                        KeyEvent.KEYCODE_SWITCH_CHARSET -> handleSwitchCharset(action)

                        KeyEvent.KEYCODE_EISU -> {
                            if (KeyboardWindow.dynamicController?.isDynamicMode == true) {
                                KeyboardWindow.dynamicController?.reset()
                            }
                            keyboardWindow.switchKeyboard(action.select, userSelected = true)
                        }

                        KeyEvent.KEYCODE_LANGUAGE_SWITCH -> handleLanguageSwitch(action)

                        KeyEvent.KEYCODE_FUNCTION -> handleFunctionCommand(action)

                        KeyEvent.KEYCODE_SETTINGS -> handleSettings(action)

                        KeyEvent.KEYCODE_PROG_GREEN -> showKeyboardPicker()

                        KeyEvent.KEYCODE_PROG_RED -> showColorPicker()

                        KeyEvent.KEYCODE_MENU -> showEnabledSchemaPicker()

                        KeyEvent.KEYCODE_VOICE_ASSIST -> switchToVoiceInputMethod()

                        else -> handleDefaultKeyAction(action)
                    }
                }

                val sc = KeyboardWindow.dynamicController
                if (sc != null) {
                    val isSwipe = behavior == KeyBehavior.SWIPE_UP ||
                        behavior == KeyBehavior.SWIPE_DOWN ||
                        behavior == KeyBehavior.SWIPE_LEFT ||
                        behavior == KeyBehavior.SWIPE_RIGHT
                    val skip = action.code in setOf(
                        KeyEvent.KEYCODE_SWITCH_CHARSET,
                        KeyEvent.KEYCODE_EISU,
                        KeyEvent.KEYCODE_LANGUAGE_SWITCH,
                        KeyEvent.KEYCODE_FUNCTION,
                        KeyEvent.KEYCODE_SETTINGS,
                        KeyEvent.KEYCODE_PROG_GREEN,
                        KeyEvent.KEYCODE_PROG_RED,
                        KeyEvent.KEYCODE_MENU,
                        KeyEvent.KEYCODE_VOICE_ASSIST,
                    ) || action.code == KeyEvent.KEYCODE_DEL ||
                        action.code == KeyEvent.KEYCODE_SPACE ||
                        action.code == KeyEvent.KEYCODE_ENTER ||
                        action.code == KeyEvent.KEYCODE_TAB ||
                        action.code == KeyEvent.KEYCODE_DPAD_LEFT ||
                        action.code == KeyEvent.KEYCODE_DPAD_RIGHT ||
                        action.code == KeyEvent.KEYCODE_MOVE_HOME ||
                        action.code == KeyEvent.KEYCODE_MOVE_END ||
                        isSwipe
                    if (!skip) {
                        key?.dynamicTarget?.let { sc.onInput(it) }
                    }
                    if (!sc.isEmpty && sc.isDynamicMode &&
                        action.code in setOf(KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER)
                    ) {
                        sc.reset()
                        keyboardWindow.switchKeyboard(sc.originalKeyboard, transient = true)
                    }
                }
            }

            private fun recordKeyStatistics(action: KeyAction) {
                val rimeState = runCatching {
                    rime.run {
                        RimeKeyStatsState(
                            schemaId = statusCached.schemaId,
                            schemaName = statusCached.schemaName,
                            asciiMode = statusCached.isAsciiMode,
                            hasMenu = hasMenu,
                        )
                    }
                }.getOrNull() ?: return
                val text = if (action.code == KeyEvent.KEYCODE_UNKNOWN) {
                    runCatching { action.getText(KeyboardWindow.currentKeyboard) }.getOrNull()
                } else {
                    null
                }
                val keyXlit = runCatching { keyboardWindow.currentKeyXlit() }.getOrNull()
                InputStatsRepository.recordKey(
                    code = action.code,
                    text = text,
                    keyXlit = keyXlit,
                    schemaId = rimeState.schemaId,
                    schemaName = rimeState.schemaName,
                    asciiMode = rimeState.asciiMode,
                    hasMenu = rimeState.hasMenu,
                )
            }

            private fun handleSwitchCharset(action: KeyAction) {
                val option = action.toggle.ifEmpty { return }

                rime.launchOnReady { api ->
                    service.lifecycleScope.launch {
                        val isEnabled = api.getRuntimeOption(option)
                        val isComposing = api.statusCached.isComposing
                        api.setRuntimeOption(option, !isEnabled)
                        if (option == "ascii_mode" && isComposing) {
                            api.getRawInput().takeIf { it.isNotEmpty() }?.let {
                                service.commitText(it)
                                api.clearComposition()
                            }
                        }
                    }
                }
            }

            private fun handleLanguageSwitch(action: KeyAction) {
                when {
                    action.select == ".next" -> service.switchToNextIme()
                    action.select.isNotEmpty() -> service.switchToPrevIme()
                    else -> inputMethodManager.showInputMethodPicker()
                }
            }

            private fun handleFunctionCommand(action: KeyAction) {
                val arg = expandActiveText(action.option)

                when (action.command) {
                    "liquid_keyboard" -> handleLiquidKeyboard(arg)

                    "menu_keyboard" -> windowManager.attachWindow(SwitchOptionWindow())

                    "clipboard_window" -> handleClipboardWindow(arg)

                    "set_color_scheme" -> handleColorScheme(arg)

                    "set_theme" -> handleTheme(arg)

                    "set_layout" -> handleLayout(arg)

                    "reload_all" -> ThemeManager.reloadThemeAndLayout()

                    "set_schema" -> handleSetSchema(arg)

                    "broadcast" -> service.sendBroadcast(Intent(arg))

                    "clipboard" -> handleClipboard()

                    "commit" -> service.commitText(arg)

                    "date" -> service.commitText(customFormatDateTime(arg))

                    "run" -> handleRunCommand(arg)

                    "apply" -> handleApplyCommand(arg)

                    "share_text" -> service.shareText()

                    "select_candidate" -> handleSelectCandidate(arg)

                    "sidebar_clear" -> {
                        KeyboardWindow.sidebarController?.clear()
                        rime.launchOnReady { api ->
                            service.lifecycleScope.launch {
                                api.clearComposition()
                            }
                        }
                    }

                    "dynamic_clear" -> {
                        KeyboardWindow.dynamicController?.clear()
                        rime.launchOnReady { api ->
                            service.lifecycleScope.launch {
                                api.clearComposition()
                            }
                        }
                    }

                    else -> handleIntentAction(action.command, arg)
                }
            }

            private fun handleLiquidKeyboard(arg: String) {
                // for compatibility
                if (arg == "剪贴" || arg == "clipboard") {
                    windowManager.attachWindow(ClipboardWindow())
                    return
                }
                val liquidTagList = LiquidData.getTagList()
                val index = liquidTagList.indexOfFirst { tag ->
                    tag.id == arg || runCatching {
                        LiquidData.Type.valueOf(arg.uppercase())
                    }.getOrNull() == tag.type
                }

                if (index >= 0) {
                    windowManager.attachWindow(LiquidWindow)
                    liquidWindow.setDataByIndex(index)
                } else {
                    windowManager.attachWindow(KeyboardWindow)
                }
            }

            private fun handleClipboardWindow(arg: String) {
                val category = when (arg.toIntOrNull()) {
                    0 -> com.carlson.lyraime.data.db.ClipboardCategory.All
                    1 -> com.carlson.lyraime.data.db.ClipboardCategory.Favorites
                    else -> com.carlson.lyraime.data.db.ClipboardCategory.All
                }
                windowManager.attachWindow(ClipboardWindow(category))
            }

            private fun handleColorScheme(arg: String) {
                ThemeManager.activeTheme.colorSchemes
                    .find { it.id == arg }
                    ?.let { ColorManager.setColorScheme(it) }
            }

            private fun handleSetSchema(arg: String) {
                rime.launchOnReady { api ->
                    api.selectSchemaCrossPackage(arg)
                }
            }

            private fun handleTheme(arg: String) {
                if (arg == $$"$reload") {
                    ThemeManager.selectTheme(ThemeManager.prefs.selectedTheme.getValue(), forceReload = true)
                } else {
                    ThemeManager.getAllThemes()
                        .find { it.name.equals(arg, ignoreCase = true) }?.let {
                            ThemeManager.selectTheme(it.configId)
                        }
                }
            }

            private fun handleLayout(arg: String) {
                if (arg == $$"$reload") {
                    ThemeManager.reloadLayoutPackage()
                } else {
                    LayoutPackageLoader.listLayoutPackages()
                        .find { it.id == arg || it.name.equals(arg, ignoreCase = true) }?.let {
                            ThemeManager.selectLayoutPackage(it.id)
                        }
                }
            }

            private fun handleClipboard() {
                clipboardManager.primaryClip
                    ?.getItemAt(0)
                    ?.coerceToText(service)
                    ?.let { service.commitText(it.toString()) }
            }

            private fun handleRunCommand(arg: String) {
                buildIntentFromArgument(arg)?.let { intent ->
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY
                    service.startActivity(intent)
                }
            }

            private fun handleApplyCommand(arg: String) {
                when (arg) {
                    "DEPLOY" -> {
                        Timber.i("try to start maintenance via command ...")
                        rime.launchOnReady { api -> api.deploy() }
                    }

                    "RESTART_RIME" -> {
                        Timber.i("try to restart rime via command ...")
                        RimeDaemon.restartRime()
                    }

                    "SYNC_USER_DATA" -> {
                        Timber.i("try to sync rime user data via command ...")
                        rime.launchOnReady { api -> api.syncUserData() }
                    }

                    "UPDATE_CONFIG" -> {
                        Timber.i("try to update rime config via command ...")
                        rime.launchOnReady { api ->
                            api.updateConfig()
                            service.lifecycleScope.launch {
                                Toast.makeText(service, R.string.done, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    else -> Timber.w("Unknown apply method: $arg")
                }
            }

            private fun handleIntentAction(command: String, arg: String) {
                buildIntentFromAction(command, arg)?.let { intent ->
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY
                    service.startActivity(intent)
                }
            }

            private fun handleSelectCandidate(arg: String) {
                val index = arg.toIntOrNull() ?: return
                rime.launchOnReady { api ->
                    service.lifecycleScope.launch {
                        api.selectCandidate(index, false)
                    }
                }
            }

            private fun handleSettings(action: KeyAction) {
                when (action.option) {
                    "theme" -> showThemePicker()
                    "color" -> showColorPicker()
                    "schema" -> AppUtils.launchMainToSchemaList(context)
                    "sound" -> showSoundEffectPicker()
                    else -> AppUtils.launchMainActivity(service)
                }
            }

            private fun switchToVoiceInputMethod() {
                inputBarDelegate.startVoiceHoldSession()
            }

            private fun handleDefaultKeyAction(action: KeyAction) {
                val shouldHookShiftKey =
                    action.code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 ||
                        action.code in KeyEvent.KEYCODE_GRAVE..KeyEvent.KEYCODE_SLASH ||
                        action.code == KeyEvent.KEYCODE_COMMA ||
                        action.code == KeyEvent.KEYCODE_PERIOD

                if (action.modifier == 0 && KeyboardWindow.currentKeyboard.isOnlyShiftOn && shouldHookShiftKey) {
                    onKey(action.code, 0)
                    return
                }

                val modifier = when {
                    action.modifier == 0 -> KeyboardWindow.currentKeyboard.modifier

                    (action.modifier and KeyEvent.META_CTRL_ON) != 0 && isNavigationKey(action.code) ->
                        action.modifier or KeyboardWindow.currentKeyboard.modifier

                    else -> action.modifier
                }

                onKey(action.code, modifier)
            }

            private fun isNavigationKey(keyCode: Int): Boolean = keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_RIGHT ||
                keyCode == KeyEvent.KEYCODE_MOVE_HOME ||
                keyCode == KeyEvent.KEYCODE_MOVE_END

            override fun onKey(
                keyEventCode: Int,
                metaState: Int,
            ) {
                shouldReleaseKey = false

                val sidebarC = KeyboardWindow.sidebarController
                if (sidebarC != null && KeyboardWindow.currentKeyboard.isSidebarMode) {
                    val keyChar =
                        when {
                            keyEventCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                                (keyEventCode - KeyEvent.KEYCODE_0 + '0'.code).toChar()
                            }

                            keyEventCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> {
                                val base = (keyEventCode - KeyEvent.KEYCODE_A + 'a'.code).toChar()
                                if (metaState and KeyEvent.META_SHIFT_ON != 0) {
                                    base.uppercaseChar()
                                } else {
                                    base
                                }
                            }

                            else -> null
                        }
                    when {
                        keyChar != null -> {
                            sidebarC.onKeyChar(keyChar.toString())
                        }

                        keyEventCode == KeyEvent.KEYCODE_DEL -> {
                            if (sidebarC.onBackspace()) {
                                sidebarC.updateRimeInput()
                                return
                            }
                        }

                        sidebarC.isSegmentKeyCode(keyEventCode) -> {
                            if (sidebarC.onSegmentKey()) {
                                return
                            }
                        }
                    }
                }
                val sidebarVersion = sidebarC?.stateVersion

                val dc = KeyboardWindow.dynamicController

                val name = KeyCode.codeToKeyName(keyEventCode) ?: "VoidSymbol"
                val value = keycodeCache.getOrPut(name) { RimeKeyEvent.getKeycodeByName(name) }
                val m = if (keyEventCode in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_EQUALS) {
                    metaState or KeyEvent.META_NUM_LOCK_ON
                } else {
                    metaState
                }
                val modifiers = KeyModifiers.fromMetaState(m).modifiers
                service.postKeyJob {
                    val isDel = keyEventCode == KeyEvent.KEYCODE_DEL
                    val lenBefore = getRawInput().length

                    val handled = processKey(value, modifiers)
                    val rawAfter = getRawInput()
                    val lenAfter = rawAfter.length

                    shouldCancelRepeat = isDel && lenBefore > 0 && lenAfter == 0

                    val controller = dc
                    if (controller?.isDynamicMode == true) {
                        val caret = getCaretPos()
                        ContextCompat.getMainExecutor(service).execute {
                            controller.onInputChanged(lenAfter, caret, isDel)
                        }
                    }

                    if (sidebarC != null && KeyboardWindow.currentKeyboard.isSidebarMode) {
                        val version = sidebarVersion ?: sidebarC.stateVersion
                        ContextCompat.getMainExecutor(service).execute {
                            sidebarC.onRimeInputChanged(rawAfter, version)
                        }
                    }

                    if (BuildConfig.DEBUG) {
                        Timber.d("handleKey: lenBefore=$lenBefore, lenAfter=$lenAfter, isDel=$isDel")
                    }

                    if (handled) {
                        shouldReleaseKey = true
                        if (BuildConfig.DEBUG) Timber.d("handleKey: processKey")
                        return@postKeyJob
                    }
                    if (AppUtils.launchKeyCategory(service, keyEventCode)) {
                        Timber.d("handleKey: openCategory")
                        return@postKeyJob
                    }
                    // other special cases
                    if (keyEventCode == KeyEvent.KEYCODE_BACK) {
                        service.requestHideSelf(0)
                    }
                    shouldReleaseKey = false
                }
            }

            override fun onText(input: String) {
                if (input.isEmpty()) return
                Timber.d("onText: $input")

                val escaped = input.replace("{}", "{braceleft}{braceright}")
                val values = buildList {
                    var i = 0
                    while (i < escaped.length) {
                        val value = when (val match = TEXT_INPUT_PATTERN.matchEntire(escaped.substring(i))) {
                            match if (match != null) -> match.groupValues[1]
                            else -> escaped[i].toString()
                        }
                        add(value)
                        i += value.length
                    }
                }

                service.postKeyJob {
                    for (value in values) {
                        when {
                            value.run { startsWith('{') && endsWith('}') } -> {
                                val token = value.removeSurrounding("{", "}")
                                onAction(KeyActionManager.getAction(token))
                            }

                            !value[0].isAsciiPrintable() -> {
                                // Commit through Rime's message flow so the symbol is
                                // ordered after the composition commit on the main thread.
                                commitComposition(appendText = value)
                            }

                            else -> simulateKeySequence(value)
                        }
                    }
                }

                shouldReleaseKey = false
            }

            override fun shouldContinueRepeat(): Boolean = !shouldCancelRepeat
        }
    }

    companion object {
        /**
         * Regex for combined key events.
         * group(1) captures either:
         *   - a plain prefix (optionally preceded by {Escape}) from the left branch,
         *   - or a standalone {xxx} block from the right branch.
         * The trailing .* consumes the rest of the input without affecting group(1).
         */
        private val TEXT_INPUT_PATTERN = """^((?:\{Escape\})?[^{}]+|\{[^{}]+\}).*$""".toRegex()

        private val PLACEHOLDER_PATTERN = Regex(".*(%([1-4]\\$)?s).*")
    }
}

private data class RimeKeyStatsState(
    val schemaId: String,
    val schemaName: String,
    val asciiMode: Boolean,
    val hasMenu: Boolean,
)
