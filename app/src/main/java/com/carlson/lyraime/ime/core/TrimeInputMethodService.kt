/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.core

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.ClipData
import android.content.ClipDescription
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.RectF
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.widget.FrameLayout
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.core.KeyModifiers
import com.carlson.lyraime.core.KeyValue
import com.carlson.lyraime.core.RimeApi
import com.carlson.lyraime.core.RimeKeyMapping
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.prefs.PreferenceDelegate
import com.carlson.lyraime.data.prefs.PreferenceDelegateProvider
import com.carlson.lyraime.data.stats.InputStatsRepository
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ime.command.CandidateCommand
import com.carlson.lyraime.ime.command.CandidateCommandParser
import com.carlson.lyraime.ime.composition.CandidatesView
import com.carlson.lyraime.ime.composition.TargetTextSnapshot
import com.carlson.lyraime.ime.keyboard.InputFeedbackManager
import com.carlson.lyraime.ime.keyboard.KeyCode
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import com.carlson.lyraime.link.SherpaSpeechClient
import com.carlson.lyraime.receiver.RimeIntentReceiver
import com.carlson.lyraime.util.any
import com.carlson.lyraime.util.buildIntentFromArgument
import com.carlson.lyraime.util.customFormatDateTime
import com.carlson.lyraime.util.forceShowSelf
import com.carlson.lyraime.util.ignoreErrors
import com.carlson.lyraime.util.monitorCursorAnchor
import com.carlson.lyraime.util.styledFloat
import com.carlson.lyraime.util.toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import splitties.bitflags.hasFlag
import splitties.systemservices.clipboardManager
import splitties.systemservices.inputMethodManager
import timber.log.Timber

/** [輸入法][InputMethodService]主程序  */

private const val TEXT_SNAPSHOT_LIMIT = 20_000

open class TrimeInputMethodService : LifecycleInputMethodService() {
    private lateinit var rime: RimeSession
    private val jobs = Channel<Job>(capacity = Channel.UNLIMITED)

    private val prefs = AppPrefs.defaultInstance()
    private lateinit var decorView: View
    private lateinit var contentView: FrameLayout
    private lateinit var lastKnownConfig: Configuration
    private var inputView: InputView? = null
    private var candidatesView: CandidatesView? = null
    private val navBarManager = NavigationBarManager()
    val inputDeviceManager = InputDeviceManager { useVirtualKeyboard, useCandidatesView ->
        postRimeJob {
            setCandidatePagingMode(useCandidatesView)
        }
        currentInputConnection?.monitorCursorAnchor(useCandidatesView)
        window.window?.let {
            navBarManager.evaluate(it, useVirtualKeyboard)
        }
    }
    private val rimeIntentReceiver = RimeIntentReceiver()

    private var lastCommittedText: String = ""

    @Volatile
    var lastDismissedUri: String? = null

    private var composingText: String = ""
    private var cursorComposingText: String = ""

    private var cursorUpdateIndex = 0

    private val syncInputHandler = Handler(Looper.getMainLooper())
    private val syncInputUpdateRunnable = Runnable { refreshFloatingSyncInputNow() }

    private val recreateInputViewPrefs: Array<PreferenceDelegate<*>> = arrayOf(
        prefs.keyboard.hideInputBar,
        prefs.keyboard.keyboardSidePadding,
        prefs.keyboard.keyboardSidePaddingLandscape,
        prefs.keyboard.keyboardBottomPadding,
        prefs.advanced.ignoreSystemGestureInsets,
        prefs.advanced.customGestureInsetHeight,
        prefs.keyboard.keyboardHeightPortrait,
        prefs.keyboard.keyboardHeightLandscape,
        prefs.keyboard.autoCaps,
        prefs.keyboard.resetAsciiModeOnFocusChange,
        prefs.keyboard.enterLabelMode,
        prefs.keyboard.lockOnAppSwitch,
        prefs.keyboard.resetAsciiModeOnSwitch,
        prefs.candidates.candidateBarBorder,
        prefs.candidates.candidateBarBorderRound,
        prefs.candidates.candidateBarPadding,
        prefs.candidates.candidateBarSpacing,
        prefs.candidates.candidateBarTextVerticalBias,
        prefs.candidates.candidateBarHeight,
        prefs.candidates.candidateItemCornerRadius,
        prefs.candidates.candidateShowLabel,
        prefs.candidates.candidateCommentHeight,
        prefs.candidates.candidateCommentPosition,
        prefs.candidates.candidateCommentVerticalBias,
        prefs.keyboard.liquidColumns,
        prefs.keyboard.liquidRows,
        prefs.keyboard.liquidBottomPadding,
        prefs.keyboard.liquidCategoryOrder,
        prefs.toolbar.selectedKeys,
        prefs.toolbar.candidatesSelectedKeys,
        prefs.toolbar.candidatePopupWidth,
    )

    @Keep
    private val recreateInputViewListener =
        PreferenceDelegate.OnChangeListener<Any> { _, _ ->
            replaceInputView(ThemeManager.activeTheme)
        }

    @Keep
    private val recreateCandidatesViewListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            if (key == AppPrefs.Candidates.DISABLE_WINDOW_ON_LANDSCAPE) {
                inputDeviceManager.reapplyWindowMode(this)
                inputView?.updateInputBarVisibility()
            } else {
                replaceCandidateView(ThemeManager.activeTheme)
            }
        }

    @Keep
    private val preeditChangeListener =
        PreferenceDelegateProvider.OnChangeListener { key ->
            if (key == AppPrefs.Preedit.USE_SOFT_CURSOR) {
                postRimeJob { updateRimeOption(this) }
            }
        }

    @Keep
    private val onThemeChangeListener =
        ThemeManager.OnThemeChangeListener {
            replaceInputViews(it)
        }

    @Keep
    private val onColorChangeListener =
        ColorManager.OnColorChangeListener {
            ContextCompat.getMainExecutor(this).execute {
                replaceInputViews(it)
            }
        }

    @Keep
    private val onThemeLoadErrorListener =
        ThemeManager.OnLoadErrorListener { error ->
            ContextCompat.getMainExecutor(this).execute {
                toast("Failed to load ${error.kind} '${error.id}': ${error.message}")
            }
        }

    private fun invalidateInputViewColors(theme: Theme) {
        navBarManager.evaluate(window.window!!, inputDeviceManager.useVirtualKeyboard)
        inputView?.reloadColors()
        candidatesView?.invalidateAllColors()
        inputView?.updateEnterKeyLabel(currentInputEditorInfo)
    }

    private fun CandidatesView.invalidateAllColors() {
        invalidate()
    }

    private fun postJob(
        scope: CoroutineScope,
        block: suspend () -> Unit,
    ): Job {
        val job = scope.launch(start = CoroutineStart.LAZY) { block() }
        jobs.trySend(job)
        return job
    }

    /**
     * Post a rime operation to [jobs] to be executed
     *
     * Unlike `rime.runOnReady` or `rime.launchOnReady` where
     * subsequent operations can start if the prior operation is not finished (suspended),
     * [postRimeJob] ensures that operations are executed sequentially.
     */
    fun postRimeJob(block: suspend RimeApi.() -> Unit) = postJob(rime.lifecycleScope) { rime.runOnReady(block) }

    fun postKeyJob(block: suspend RimeApi.() -> Unit) {
        rime.lifecycleScope.launch { rime.runOnReady(block) }
    }

    private suspend fun updateRimeOption(api: RimeApi) {
        try {
            api.setRuntimeOption("soft_cursor", prefs.preedit.useSoftCursor.getValue()) // 軟光標
        } catch (e: Exception) {
            Timber.e(e)
        }
    }

    private fun registerReceiver() {
        val intentFilter =
            IntentFilter().apply {
                addAction(RimeIntentReceiver.ACTION_DEPLOY)
                addAction(RimeIntentReceiver.ACTION_SYNC_USER_DATA)
            }
        ContextCompat.registerReceiver(
            this,
            rimeIntentReceiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onCreate() {
        rime = RimeDaemon.createSession(javaClass.name)
        lifecycleScope.launch {
            jobs.consumeEach { it.join() }
        }
        lifecycleScope.launch {
            rime.run { messageFlow }.collect {
                handleRimeMessage(it)
            }
        }
        recreateInputViewPrefs.forEach {
            it.registerOnChangeListener(recreateInputViewListener)
        }
        prefs.candidates.registerOnChangeListener(recreateCandidatesViewListener)
        prefs.preedit.registerOnChangeListener(preeditChangeListener)
        ThemeManager.init(resources.configuration)
        ThemeManager.addOnChangedListener(onThemeChangeListener)
        ThemeManager.addOnLoadErrorListener(onThemeLoadErrorListener)
        ColorManager.addOnChangedListener(onColorChangeListener)
        InputFeedbackManager.init(this)
        registerReceiver()
        super.onCreate()
        SherpaSpeechClient.prewarmAsync(this)
        Timber.d("onCreate")
        decorView = window.window!!.decorView
        contentView = decorView.findViewById(android.R.id.content)
        lastKnownConfig = Configuration(resources.configuration)
    }

    private fun handleRimeMessage(it: RimeMessage<*>) {
        when (it) {
            is RimeMessage.CommitTextMessage -> {
                val text = it.data.text
                if (!text.isNullOrEmpty()) {
                    if (CandidateCommandParser.isCommandCandidate(text)) {
                        handleCommandCandidate(text)
                    } else {
                        commitText(text)
                    }
                }
            }

            is RimeMessage.InlinePreeditMessage -> {
                updateComposingText(it.data, it.cursorPos)
            }

            is RimeMessage.KeyMessage ->
                it.data.let msg@{
                    if (it.isVirtual) {
                        when (it.value.value) {
                            RimeKeyMapping.RimeKey_Return -> handleReturnKey()

                            else -> {
                                val keyCode = it.value.keyCode
                                if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                                    // recognized keyCode
                                    sendDownUpKeyEvent(
                                        keyCode,
                                        it.modifiers.metaState or meta(
                                            alt = it.modifiers.alt,
                                            shift = it.modifiers.shift,
                                            ctrl = it.modifiers.ctrl,
                                            meta = it.modifiers.meta,
                                        ),
                                    )
                                    if (it.modifiers.ctrl && keyCode == KeyEvent.KEYCODE_C) clearTextSelection()
                                } else {
                                    if (it.value.value > 0) {
                                        runCatching {
                                            commitText(Character.toString(it.value.value))
                                        }.getOrElse { t -> Timber.w(t, "Unhandled Virtual KeyEvent: $it") }
                                    } else {
                                        Timber.w("Unhandled Virtual KeyEvent: $it")
                                    }
                                }
                            }
                        }
                    } else {
                        val keyCode = it.value.keyCode
                        if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                            // recognized keyCode
                            val eventTime = SystemClock.uptimeMillis()
                            if (it.modifiers.release) {
                                sendUpKeyEvent(eventTime, keyCode, it.modifiers.metaState)
                            } else {
                                sendDownKeyEvent(eventTime, keyCode, it.modifiers.metaState)
                            }
                        } else {
                            if (!it.modifiers.release && it.value.value > 0) {
                                runCatching {
                                    commitText(Character.toString(it.value.value))
                                }.getOrElse { t -> Timber.w(t, "Unhandled Rime KeyEvent: $it") }
                            } else {
                                Timber.w("Unhandled Rime KeyEvent: $it")
                            }
                        }
                    }
                }

            is RimeMessage.DeployMessage -> {
                if (it.data == RimeMessage.DeployMessage.State.Success) {
                    ThemeManager.selectTheme(ThemeManager.prefs.selectedTheme.getValue(), forceReload = true)
                    inputDeviceManager.reapplyWindowMode(this)
                }
            }

            else -> {}
        }
    }

    private fun handleCommandCandidate(text: String) {
        val candidate = CandidateCommandParser.parse(text) ?: return
        discardComposingTextForCommand()
        when (val command = candidate.command) {
            is CandidateCommand.Run -> runCandidateCommand(command.target)

            is CandidateCommand.Send -> sendCandidateKey(command.keySpec)

            is CandidateCommand.Toggle -> toggleCandidateOption(command.option)

            is CandidateCommand.Date -> commitText(customFormatDateTime(command.pattern))

            is CandidateCommand.Text -> if (command.text.isNotEmpty()) commitText(command.text)

            is CandidateCommand.Unknown -> {
                Timber.w("Unknown candidate command: ${command.name}(${command.argument})")
            }
        }
    }

    private fun runCandidateCommand(target: String) {
        val intent =
            buildIntentFromArgument(target) ?: run {
                Timber.w("Unknown candidate command target: $target")
                return
            }
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY
        runCatching { startActivity(intent) }
            .onFailure { Timber.w(it, "Failed to run candidate command target: $target") }
    }

    private fun sendCandidateKey(keySpec: String) {
        val (keyCode, modifiers) = KeyCode.parse(keySpec)
        if (keyCode == 0) {
            Timber.w("Invalid candidate command key sequence: $keySpec")
            return
        }
        sendDownUpKeyEvent(keyCode, modifiers)
    }

    private fun toggleCandidateOption(option: String) {
        if (option.isEmpty()) {
            Timber.w("Empty candidate command option")
            return
        }
        postRimeJob {
            val current = getRuntimeOption(option)
            setRuntimeOption(option, !current)
        }
    }

    private fun discardComposingTextForCommand() {
        currentInputConnection?.let { ic ->
            runCatching {
                ic.beginBatchEdit()
                try {
                    if (composingText.isNotEmpty()) {
                        ic.setComposingText("", 1)
                    }
                    ic.finishComposingText()
                } finally {
                    ic.endBatchEdit()
                }
            }.onFailure { Timber.w(it, "discardComposingTextForCommand failed") }
        }
        composingText = ""
        cursorComposingText = ""
        scheduleFloatingSyncInputUpdate()
    }

    private fun replaceInputView(theme: Theme): InputView {
        val newInputView = InputView(this, rime, theme)
        setInputView(newInputView)
        inputDeviceManager.setInputView(newInputView)
        inputView = newInputView
        scheduleFloatingSyncInputUpdate(0L)
        return newInputView
    }

    private fun replaceCandidateView(theme: Theme): CandidatesView {
        val newCandidatesView = CandidatesView(this, rime, theme)
        contentView.removeView(candidatesView)
        contentView.addView(newCandidatesView)
        inputDeviceManager.setCandidatesView(newCandidatesView)
        candidatesView = newCandidatesView
        if (decorLocationUpdated) {
            candidatesView?.updateCursorAnchor(anchorPosition, contentSize)
        } else {
            workaroundNullCursorAnchorInfo()
        }
        return newCandidatesView
    }

    private fun replaceInputViews(theme: Theme) {
        navBarManager.evaluate(window.window!!, inputDeviceManager.useVirtualKeyboard)
        replaceInputView(theme)
        replaceCandidateView(theme)
        inputView?.updateEnterKeyLabel(currentInputEditorInfo)
    }

    override fun onDestroy() {
        InputFeedbackManager.destroy()
        InputStatsRepository.flushAsync()
        syncInputHandler.removeCallbacks(syncInputUpdateRunnable)
        KeyboardWindow.releaseDynamicController()
        inputView = null
        recreateInputViewPrefs.forEach {
            it.unregisterOnChangeListener(recreateInputViewListener)
        }
        prefs.candidates.unregisterOnChangeListener(recreateCandidatesViewListener)
        prefs.preedit.unregisterOnChangeListener(preeditChangeListener)
        ThemeManager.removeOnChangedListener(onThemeChangeListener)
        ThemeManager.removeOnLoadErrorListener(onThemeLoadErrorListener)
        ColorManager.removeOnChangedListener(onColorChangeListener)
        super.onDestroy()
        unregisterReceiver(rimeIntentReceiver)
        RimeDaemon.destroySession(javaClass.name)
    }

    private fun handleReturnKey() {
        currentInputEditorInfo.run {
            if (inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_NULL ||
                imeOptions.hasFlag(EditorInfo.IME_FLAG_NO_ENTER_ACTION)
            ) {
                sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                return
            }
            if (!actionLabel.isNullOrEmpty() && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
                currentInputConnection.performEditorAction(actionId)
                return
            }
            when (val action = imeOptions and EditorInfo.IME_MASK_ACTION) {
                EditorInfo.IME_ACTION_UNSPECIFIED,
                EditorInfo.IME_ACTION_NONE,
                -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)

                else -> currentInputConnection.performEditorAction(action)
            }
        }
    }

    /**
     * https://github.com/fcitx5-android/fcitx5-android/blob/fe3a618c8fd18842305d2f8ec2880fcc67ec1679/app/src/main/java/org/fcitx/fcitx5/android/input/FcitxInputMethodService.kt#L523-#L547
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        postRimeJob { clearComposition() }
        val keyboardUiModeMask = ActivityInfo.CONFIG_KEYBOARD or
            ActivityInfo.CONFIG_KEYBOARD_HIDDEN or
            ActivityInfo.CONFIG_UI_MODE
        val diff = lastKnownConfig.diff(newConfig)
        Timber.d("onConfigurationChanged diff=$diff")
        val orientationChanged = lastKnownConfig.orientation != newConfig.orientation
        if (diff and keyboardUiModeMask != diff) {
            super.onConfigurationChanged(newConfig)
        }
        if (orientationChanged) {
            inputDeviceManager.reapplyWindowMode(this)
            inputView?.refreshForConfigurationChange()
            inputView?.updateInputBarVisibility()
            if (prefs.keyboard.autoFloatLandscape.getValue()) {
                val isLandscape = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
                postRimeJob { setRuntimeOption("_floating_keyboard", isLandscape) }
            }
        }
        lastKnownConfig.setTo(newConfig)
    }

    private val contentSize = floatArrayOf(0f, 0f)
    private val decorLocation = floatArrayOf(0f, 0f)
    private val decorLocationInt = intArrayOf(0, 0)
    private var decorLocationUpdated = false

    private fun updateDecorLocation() {
        contentSize[0] = contentView.width.toFloat()
        contentSize[1] =
            if (inputDeviceManager.useVirtualKeyboard) {
                inputViewLocation[1].toFloat()
            } else {
                contentView.height.toFloat()
            }
        decorView.getLocationOnScreen(decorLocationInt)
        decorLocation[0] = decorLocationInt[0].toFloat()
        decorLocation[1] = decorLocationInt[1].toFloat()
        // contentSize and decorLocation can be completely wrong,
        // when measuring right after the very first onStartInputView() of an IMS' lifecycle
        if (contentSize[0] > 0 && contentSize[1] > 0) {
            decorLocationUpdated = true
        }
    }

    private val anchorPosition = RectF()

    private fun workaroundNullCursorAnchorInfo() {
        anchorPosition.set(0f, contentSize[1], 0f, contentSize[1])
        candidatesView?.updateCursorAnchor(anchorPosition, contentSize)
    }

    override fun onUpdateCursorAnchorInfo(info: CursorAnchorInfo) {
        val bounds = info.getCharacterBounds(0)
        // update anchorPosition
        if (bounds == null) {
            // composing is disabled in target app or trime settings
            // use the position of the insertion marker instead
            anchorPosition.top = info.insertionMarkerTop
            anchorPosition.left = info.insertionMarkerHorizontal
            anchorPosition.bottom = info.insertionMarkerBottom
            anchorPosition.right = info.insertionMarkerHorizontal
        } else {
            // for different writing system (e.g. right to left languages),
            // we have to calculate the correct RectF
            val horizontal = if (candidatesView?.layoutDirection == View.LAYOUT_DIRECTION_RTL) bounds.right else bounds.left
            anchorPosition.top = bounds.top
            anchorPosition.left = horizontal
            anchorPosition.bottom = bounds.bottom
            anchorPosition.right = horizontal
        }
        if (!decorLocationUpdated) {
            updateDecorLocation()
        }
        if (anchorPosition.any(Float::isNaN)) {
            workaroundNullCursorAnchorInfo()
            return
        }
        info.matrix.mapRect(anchorPosition)
        val (dX, dY) = decorLocation
        anchorPosition.offset(-dX, -dY)
        candidatesView?.updateCursorAnchor(anchorPosition, contentSize)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart,
            oldSelEnd,
            newSelStart,
            newSelEnd,
            candidatesStart,
            candidatesEnd,
        )
        if (BuildConfig.DEBUG) {
            Timber.d(
                "onUpdateSelection: old=($oldSelStart,$oldSelEnd) new=($newSelStart,$newSelEnd) candidates=($candidatesStart,$candidatesEnd) composing='$composingText'",
            )
        }
        cursorUpdateIndex += 1
        handleCursorUpdate(newSelStart, newSelEnd, candidatesStart, candidatesEnd, cursorUpdateIndex)
        inputView?.updateSelection(newSelStart, newSelEnd)
        scheduleFloatingSyncInputUpdate()
    }

    private fun handleCursorUpdate(
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
        updateIndex: Int,
    ) {
        if (newSelStart == newSelEnd) {
            if (candidatesStart == candidatesEnd) return
            if (newSelStart in candidatesStart..candidatesEnd) {
                val position = newSelStart - candidatesStart
                val movedInsideComposition = composingText == cursorComposingText
                cursorComposingText = composingText
                if (position != composingText.length) {
                    postRimeJob {
                        if (updateIndex != cursorUpdateIndex) return@postRimeJob
                        if (BuildConfig.DEBUG) Timber.d("handleCursorUpdate: move rime cursor to $position")
                        moveCursorPos(position)
                    }
                }
                if (movedInsideComposition) {
                    // The caret reported here is relative to the pre-edit text, while the
                    // dynamic keyboard stack is indexed by raw input, so read the raw caret.
                    postRimeJob {
                        if (updateIndex != cursorUpdateIndex) return@postRimeJob
                        val rawCaret = getCaretPos()
                        val controller = KeyboardWindow.dynamicController
                        ContextCompat.getMainExecutor(this@TrimeInputMethodService).execute {
                            controller?.onCaretMoved(rawCaret)
                        }
                    }
                }
            } else {
                if (BuildConfig.DEBUG) Timber.d("handleCursorUpdate: clear composition")
                cursorComposingText = ""
                KeyboardWindow.dynamicController?.clear()
                postRimeJob {
                    clearComposition()
                }
            }
        }
    }

    private val inputViewLocation = intArrayOf(0, 0)

    override fun onComputeInsets(outInsets: Insets) {
        val inputView = this.inputView
        if (inputView?.isFloating == true) {
            outInsets.contentTopInsets = inputView.height
            outInsets.visibleTopInsets = inputView.height
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            inputView.getFloatingKeyboardRegion(outInsets.touchableRegion)
            return
        }

        if (inputDeviceManager.useVirtualKeyboard) {
            inputView?.keyboardView?.getLocationInWindow(inputViewLocation)
            outInsets.apply {
                contentTopInsets = inputViewLocation[1]
                visibleTopInsets = inputViewLocation[1]
                touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            }
        } else {
            val n = decorView.findViewById<View>(android.R.id.navigationBarBackground)?.height ?: 0
            val h = decorView.height - n
            outInsets.apply {
                contentTopInsets = h
                visibleTopInsets = h
                touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            }
        }
    }

    // always show InputView since we delegate CandidatesView's visibility to it
    @SuppressLint("MissingSuperCall")
    override fun onEvaluateInputViewShown() = true

    fun superEvaluateInputViewShown() = super.onEvaluateInputViewShown()

    override fun onCreateInputView(): View? {
        Timber.d("onCreateInputView")
        replaceInputViews(ThemeManager.activeTheme)
        // We will call `setInputView` by ourselves. This is fine.
        return null
    }

    override fun setInputView(view: View) {
        super.setInputView(view)
        val inputArea = contentView.findViewById<FrameLayout>(android.R.id.inputArea)
        inputArea.updateLayoutParams<ViewGroup.LayoutParams> {
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
        view.updateLayoutParams<ViewGroup.LayoutParams> {
            height = ViewGroup.LayoutParams.MATCH_PARENT
        }
    }

    override fun onConfigureWindow(
        win: Window,
        isFullscreen: Boolean,
        isCandidatesOnly: Boolean,
    ) {
        win.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override fun onStartInput(
        attribute: EditorInfo,
        restarting: Boolean,
    ) {
        composingText = ""
        cursorComposingText = ""
        Timber.d("onStartInput: restarting=$restarting")
        val isNullType = attribute.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_NULL
        postRimeJob {
            if (restarting) {
                // when input restarts in the same editor, clear previous composition
                clearComposition()
            }
            setNullInputType(isNullType)
        }
    }

    private val inlineSuggestions by prefs.general.inlineSuggestions

    @RequiresApi(Build.VERSION_CODES.R)
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (!inlineSuggestions || !inputDeviceManager.useVirtualKeyboard) return null
        return InlineSuggestions.createRequest(this)
    }

    @SuppressLint("NewApi")
    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        if (!inputDeviceManager.useVirtualKeyboard) return false
        return inputView?.handleInlineSuggestions(response) == true
    }

    override fun onStartInputView(
        attribute: EditorInfo,
        restarting: Boolean,
    ) {
        Timber.d("onStartInputView: restarting=$restarting")
        InputFeedbackManager.startInput()
        postRimeJob {
            updateRimeOption(this)
        }
        val (useVirtualKeyboard, useCandidatesView) =
            inputDeviceManager.evaluateOnStartInputView(attribute, this)
        if (useVirtualKeyboard) {
            inputView?.startInput(attribute, restarting)
            scheduleFloatingSyncInputUpdate(0L)
        }
        if (useCandidatesView) {
            if (currentInputConnection?.monitorCursorAnchor() != true) {
                if (!decorLocationUpdated) {
                    updateDecorLocation()
                }
                workaroundNullCursorAnchorInfo()
            }
        }
    }

    override fun onWindowHidden() {
        inputView?.dismissVariantPanel()
        super.onWindowHidden()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        Timber.d("onFinishInputView: finishingInput=$finishingInput")
        inputView?.dismissVariantPanel()
        inputView?.dismissCandidateActionMenu()
        KeyboardWindow.sidebarController?.clear()
        decorLocationUpdated = false
        inputDeviceManager.onFinishInputView()
        currentInputConnection?.apply {
            finishComposingText()
            monitorCursorAnchor(false)
        }
        composingText = ""
        cursorComposingText = ""
        postRimeJob {
            clearComposition()
        }
        SherpaSpeechClient.forceStop()
        inputView?.stopVoiceRecognition()
        InputFeedbackManager.finishInput()
        InputStatsRepository.flushAsync()
        cancelFloatingSyncInputUpdate()
    }

    fun commitText(text: String) {
        val ic = currentInputConnection ?: return

        // when composing text equals commit content, finish composing text as-is
        if (composingText.isNotEmpty() && composingText == text) {
            ic.finishComposingText()
        } else {
            ic.commitText(text, 1)
        }
        lastCommittedText = text
        composingText = ""
        cursorComposingText = ""
        InputFeedbackManager.textCommitSpeak(text)
        scheduleFloatingSyncInputUpdate()
    }

    fun commitImage(
        uri: Uri,
        mimeType: String,
        updateClipboard: Boolean = true,
    ) {
        val ic = currentInputConnection ?: return

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                var success = false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                    val desc = ClipDescription("Image", arrayOf(mimeType))
                    val info = InputContentInfo(uri, desc)
                    success = ic.commitContent(info, InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
                }
                if (!success) {
                    if (updateClipboard) {
                        lastDismissedUri = uri.toString()
                        val clipData = ClipData.newRawUri("Image", uri)
                        clipboardManager.setPrimaryClip(clipData)
                    }
                    success = ic.performContextMenuAction(android.R.id.paste)
                }
                if (!success) {
                    withContext(Dispatchers.Main) {
                        toast(R.string.image_paste_failed)
                    }
                } else {
                    lastCommittedText = uri.toString()
                    composingText = ""
                    cursorComposingText = ""
                    withContext(Dispatchers.Main) {
                        InputFeedbackManager.textCommitSpeak(uri.toString())
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed to paste image from URI")
                withContext(Dispatchers.Main) {
                    toast(R.string.image_paste_failed)
                }
            }
        }
    }

    /**
     * Constructs a meta state integer flag which can be used for setting the `metaState` field when sending a KeyEvent
     * to the input connection. If this method is called without a meta modifier set to true, the default value `0` is
     * returned.
     *
     * @param ctrl Set to true to enable the CTRL meta modifier. Defaults to false.
     * @param alt Set to true to enable the ALT meta modifier. Defaults to false.
     * @param shift Set to true to enable the SHIFT meta modifier. Defaults to false.
     *
     * @return An integer containing all meta flags passed and formatted for use in a [KeyEvent].
     */
    fun meta(
        alt: Boolean = false,
        ctrl: Boolean = false,
        shift: Boolean = false,
        meta: Boolean = false,
        sym: Boolean = false,
    ): Int {
        var metaState = 0
        if (alt) metaState = KeyEvent.META_ALT_ON or KeyEvent.META_ALT_LEFT_ON
        if (ctrl) metaState = metaState or KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
        if (shift) metaState = metaState or KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON
        if (meta) metaState = metaState or KeyEvent.META_META_ON or KeyEvent.META_META_LEFT_ON
        if (sym) metaState = metaState or KeyEvent.META_SYM_ON
        return metaState
    }

    private fun sendDownKeyEvent(
        eventTime: Long,
        keyEventCode: Int,
        metaState: Int = 0,
    ): Boolean {
        val ic = currentInputConnection ?: return false
        return ic.sendKeyEvent(
            KeyEvent(
                eventTime,
                eventTime,
                KeyEvent.ACTION_DOWN,
                keyEventCode,
                0,
                metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
                InputDevice.SOURCE_KEYBOARD,
            ),
        )
    }

    private fun sendUpKeyEvent(
        eventTime: Long,
        keyEventCode: Int,
        metaState: Int = 0,
    ): Boolean {
        val ic = currentInputConnection ?: return false
        return ic.sendKeyEvent(
            KeyEvent(
                eventTime,
                SystemClock.uptimeMillis(),
                KeyEvent.ACTION_UP,
                keyEventCode,
                0,
                metaState,
                KeyCharacterMap.VIRTUAL_KEYBOARD,
                0,
                KeyEvent.FLAG_SOFT_KEYBOARD or KeyEvent.FLAG_KEEP_TOUCH_MODE,
                InputDevice.SOURCE_KEYBOARD,
            ),
        )
    }

    /**
     * Same as [InputMethodService.sendDownUpKeyEvents] but also allows to set meta state.
     *
     * @param keyEventCode The key code to send, use a key code defined in Android's [KeyEvent].
     * @param metaState Flags indicating which meta keys are currently pressed.
     *
     * @return True on success, false if an error occurred or the input connection is invalid.
     */
    fun sendDownUpKeyEvent(
        keyEventCode: Int,
        metaState: Int = meta(),
    ): Boolean {
        val eventTime = SystemClock.uptimeMillis()
        if (metaState and KeyEvent.META_ALT_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_ALT_LEFT)
        }
        if (metaState and KeyEvent.META_CTRL_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_CTRL_LEFT)
        }
        if (metaState and KeyEvent.META_SHIFT_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_SHIFT_LEFT)
        }
        if (metaState and KeyEvent.META_META_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_META_LEFT)
        }
        if (metaState and KeyEvent.META_SYM_ON != 0) {
            sendDownKeyEvent(eventTime, KeyEvent.KEYCODE_SYM)
        }
        sendDownKeyEvent(eventTime, keyEventCode, metaState)
        sendUpKeyEvent(eventTime, keyEventCode, metaState)
        if (metaState and KeyEvent.META_SYM_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_SYM)
        }
        if (metaState and KeyEvent.META_META_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_META_LEFT)
        }
        if (metaState and KeyEvent.META_SHIFT_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_SHIFT_LEFT)
        }
        if (metaState and KeyEvent.META_CTRL_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_CTRL_LEFT)
        }
        if (metaState and KeyEvent.META_ALT_ON != 0) {
            sendUpKeyEvent(eventTime, KeyEvent.KEYCODE_ALT_LEFT)
        }
        return true
    }

    private fun forwardKeyEvent(event: KeyEvent): Boolean {
        val keyVal = KeyValue.fromKeyEvent(event)
        if (keyVal.value != RimeKeyMapping.RimeKey_VoidSymbol) {
            val modifiers = KeyModifiers.fromKeyEvent(event)
            postRimeJob {
                processKey(keyVal, modifiers, isVirtual = false)
            }
            return true
        }
        Timber.d("Skipped KeyEvent: $event")
        return false
    }

    var onSearchKeyListener: ((KeyEvent) -> Boolean)? = null
    var onSearchCommitListener: ((String) -> Boolean)? = null

    override fun onKeyDown(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (inputView?.handleVariantPanelKey(event) == true) return true
        if (onSearchKeyListener?.invoke(event) == true) return true
        if (inputDeviceManager.evaluateOnKeyDown(event, this)) {
            decorLocationUpdated = false
            forceShowSelf()
        }
        return forwardKeyEvent(event) || super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(
        keyCode: Int,
        event: KeyEvent,
    ): Boolean {
        if (inputView?.handleVariantPanelKey(event) == true) return true
        return forwardKeyEvent(event) || super.onKeyUp(keyCode, event)
    }

    // Added in API level 14, deprecated in 29
    // it's needed because editors still use it even on API 36
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onViewClicked(focusChanged: Boolean) {
        super.onViewClicked(focusChanged)
        inputDeviceManager.evaluateOnViewClicked(this)
    }

    @RequiresApi(34)
    override fun onUpdateEditorToolType(toolType: Int) {
        super.onUpdateEditorToolType(toolType)
        inputDeviceManager.evaluateOnUpdateEditorToolType(toolType, this)
    }

    fun switchToPrevIme() {
        try {
            switchToPreviousInputMethod()
        } catch (e: Exception) {
            Timber.e(e, "Unable to switch to the previous IME.")
            inputMethodManager.showInputMethodPicker()
        }
    }

    fun switchToNextIme() {
        try {
            switchToNextInputMethod(false)
        } catch (e: Exception) {
            Timber.e(e, "Unable to switch to the next IME.")
            inputMethodManager.showInputMethodPicker()
        }
    }

    fun shareText(): Boolean {
        val ic = currentInputConnection ?: return false
        val cs = ic.getSelectedText(0)
        if (cs == null) ic.performContextMenuAction(android.R.id.selectAll)
        return ic.performContextMenuAction(android.R.id.shareText)
    }

    fun clearTextSelection() {
        val ic = currentInputConnection ?: return
        val etr = ExtractedTextRequest().apply { token = 0 }
        val et = currentInputConnection.getExtractedText(etr, 0)
        et?.let {
            if (it.selectionStart != it.selectionEnd) {
                ic.setSelection(it.selectionEnd, it.selectionEnd)
            }
        }
    }

    internal fun updateComposingText(text: String, cursorPos: Int = 1) {
        val ic = currentInputConnection ?: return
        ic.beginBatchEdit()
        if (composingText.isNotEmpty() || text.isNotEmpty()) {
            if (!ic.getSelectedText(0).isNullOrEmpty()) {
                ic.deleteSurroundingText(1, 0)
            }
            ic.setComposingText(text, 1)
            if (text.isEmpty()) {
                ic.finishComposingText()
            }
        }
        composingText = text
        ic.endBatchEdit()
        scheduleFloatingSyncInputUpdate()
    }

    fun scheduleFloatingSyncInputUpdate(delayMs: Long = 50L) {
        syncInputHandler.removeCallbacks(syncInputUpdateRunnable)
        if (inputView?.isFloating != true || !prefs.syncInput.floatingSyncInput.getValue()) {
            inputView?.hideSyncInputBox()
            return
        }
        syncInputHandler.postDelayed(syncInputUpdateRunnable, delayMs)
    }

    fun cancelFloatingSyncInputUpdate() {
        syncInputHandler.removeCallbacks(syncInputUpdateRunnable)
        inputView?.hideSyncInputBox()
    }

    private fun refreshFloatingSyncInputNow() {
        val view = inputView ?: return
        if (!view.isFloating || !prefs.syncInput.floatingSyncInput.getValue()) {
            view.hideSyncInputBox()
            return
        }
        view.updateSyncInputBox(extractTargetTextSnapshot())
    }

    private fun extractTargetTextSnapshot(): TargetTextSnapshot? {
        val ic = currentInputConnection ?: return null
        val editorInfo = currentInputEditorInfo ?: return null
        val inputType = editorInfo.inputType
        if ((inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_NULL) return null
        if (isPasswordInputType(inputType)) return null

        val request = ExtractedTextRequest().apply { token = 0 }
        val extracted = runCatching { ic.getExtractedText(request, 0) }.getOrNull()
        if (extracted?.text != null) {
            return TargetTextSnapshot(
                text = extracted.text.toString(),
                startOffset = extracted.startOffset,
                selectionStart = extracted.selectionStart,
                selectionEnd = extracted.selectionEnd,
                editable = true,
                truncatedBefore = extracted.partialStartOffset >= 0 || extracted.startOffset > 0,
                truncatedAfter = extracted.partialEndOffset >= 0,
            )
        }

        val before = runCatching { ic.getTextBeforeCursor(TEXT_SNAPSHOT_LIMIT, 0) }.getOrNull()?.toString().orEmpty()
        val after = runCatching { ic.getTextAfterCursor(TEXT_SNAPSHOT_LIMIT, 0) }.getOrNull()?.toString().orEmpty()
        val selected = runCatching { ic.getSelectedText(0) }.getOrNull()?.toString().orEmpty()
        if (before.isEmpty() && after.isEmpty() && selected.isEmpty()) return null

        return TargetTextSnapshot(
            text = before + selected + after,
            startOffset = 0,
            selectionStart = before.length,
            selectionEnd = before.length + selected.length,
            editable = before.length < TEXT_SNAPSHOT_LIMIT,
            truncatedBefore = before.length >= TEXT_SNAPSHOT_LIMIT,
            truncatedAfter = after.length >= TEXT_SNAPSHOT_LIMIT,
        )
    }

    fun setTargetSelection(
        start: Int,
        end: Int,
    ) {
        val ic = currentInputConnection ?: return
        if (!currentInputEditorInfo.isEditableTextInput()) return

        val from = minOf(start, end).coerceAtLeast(0)
        val to = maxOf(start, end).coerceAtLeast(0)
        val applySelection = {
            runCatching {
                ic.beginBatchEdit()
                ic.setSelection(from, to)
            }.onFailure {
                Timber.w(it, "setTargetSelection failed")
            }
            ignoreErrors { ic.endBatchEdit() }
            Unit
        }

        if (rime.run { statusCached.isComposing } || composingText.isNotEmpty()) {
            rime.launchOnReady { api ->
                api.commitComposition()
                withContext(Dispatchers.Main) { applySelection() }
            }
        } else {
            applySelection()
        }
    }

    private fun isPasswordInputType(inputType: Int): Boolean {
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT ->
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD

            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

            else -> false
        }
    }

    private fun EditorInfo?.isEditableTextInput(): Boolean {
        val type = this?.inputType ?: return false
        return (type and InputType.TYPE_MASK_CLASS) != InputType.TYPE_NULL
    }

    fun getActiveText(type: Int): String {
        val rimeComposition = rime.run { compositionCached }
        val selected = currentInputConnection?.getSelectedText(0)?.toString()
        val commitPreview = rimeComposition.commitTextPreview
        val preedit = rimeComposition.preedit ?: ""
        val beforeCursor = getTextAroundCursor(1024, before = true) ?: ""
        val afterCursor = getTextAroundCursor(before = false) ?: ""
        val lastCommitted = lastCommittedText

        return sequenceOf(
            when (type) {
                2 -> preedit
                3 -> selected
                4 -> beforeCursor
                1 -> lastCommitted
                else -> null
            },
            commitPreview,
            selected,
            lastCommitted,
            beforeCursor,
            afterCursor,
        )
            .firstOrNull { it?.isNotEmpty() == true } ?: ""
    }

    private fun getTextAroundCursor(
        initialStep: Int = 1024,
        before: Boolean,
    ): String? {
        val ic = currentInputConnection ?: return null
        var step = initialStep
        while (true) {
            val text = (if (before) ic.getTextBeforeCursor(step, 0) else ic.getTextAfterCursor(step, 0)) ?: return ""
            if (text.length < step) return text.toString()
            step *= 2
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    private var showingDialog: Dialog? = null

    fun showDialog(dialog: Dialog) {
        showingDialog?.dismiss()
        dialog.window?.also {
            it.attributes.apply {
                token = decorView.windowToken
                type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG
            }
            it.addFlags(
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or WindowManager.LayoutParams.FLAG_DIM_BEHIND,
            )
            it.setDimAmount(styledFloat(android.R.attr.backgroundDimAmount))
        }
        dialog.setOnDismissListener {
            showingDialog = null
        }
        dialog.show()
        showingDialog = dialog
    }
}
