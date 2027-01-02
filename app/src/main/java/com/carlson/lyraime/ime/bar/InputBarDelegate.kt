/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.bar

import android.content.Context
import android.os.Build
import android.util.Size
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InlineSuggestion
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.ViewAnimator
import android.widget.inline.InlineContentView
import androidx.annotation.Keep
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.R
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.data.db.ClipboardHelper
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.model.isBlank
import com.carlson.lyraime.ime.bar.ui.AlwaysUi
import com.carlson.lyraime.ime.bar.ui.CandidateUi
import com.carlson.lyraime.ime.bar.ui.KeyboardNavBar
import com.carlson.lyraime.ime.bar.ui.TabUi
import com.carlson.lyraime.ime.broadcast.InputBroadcastReceiver
import com.carlson.lyraime.ime.candidates.compact.CompactCandidateDelegate
import com.carlson.lyraime.ime.candidates.unrolled.window.FlexboxUnrolledCandidateWindow
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.dependency.InputDependencyManager
import com.carlson.lyraime.ime.keyboard.CommonKeyboardActionListener
import com.carlson.lyraime.ime.keyboard.KeyBehavior
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import com.carlson.lyraime.ime.switches.SwitchOptionWindow
import com.carlson.lyraime.ime.window.BoardWindow
import com.carlson.lyraime.ime.window.BoardWindowManager
import com.carlson.lyraime.link.AsrkbVoiceHoldSessionController
import com.carlson.lyraime.util.AppUtils
import com.carlson.lyraime.util.isLandscape
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.kodein.di.instance
import splitties.dimensions.dp
import splitties.views.dsl.core.add
import splitties.views.dsl.core.lParams
import splitties.views.dsl.core.matchParent
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

class InputBarDelegate : InputBroadcastReceiver {
    private val di = InputDependencyManager.getInstance().di
    private val context: Context by di.instance()
    private val service: TrimeInputMethodService by di.instance()
    private val theme: Theme by di.instance()
    private val windowManager: BoardWindowManager by di.instance()
    private val commonKeyboardActionListener: CommonKeyboardActionListener by di.instance()
    private val candidate: CompactCandidateDelegate by di.instance()
    private val keyboardWindow: KeyboardWindow by di.instance()

    val themedHeight: Int
        get() = CandidateStyleResolver.resolve(theme).let { it.viewHeight + it.commentHeight }

    private val prefs = AppPrefs.defaultInstance()

    private val hideQuickBar by prefs.keyboard.hideInputBar
    private val disableWindowOnLandscape by prefs.candidates.disableWindowOnLandscape

    private val shouldShowInputBar: Boolean
        get() {
            val isLandscape = context.resources.configuration.isLandscape()
            // Show input bar when:
            // 1. Not hidden by preference, OR
            // 2. Temporarily shown in landscape mode despite being hidden
            return !hideQuickBar || (disableWindowOnLandscape && isLandscape)
        }

    private val clipboardSuggestion by prefs.clipboard.clipboardSuggestion
    private val clipboardMaskSensitive by prefs.clipboard.clipboardMaskSensitive

    private val clipboardSuggestionTimeout by prefs.clipboard.clipboardSuggestionTimeout

    private val asrkbVoiceHoldController by lazy {
        AsrkbVoiceHoldSessionController(
            service = service,
            showOverlay = { keyboardWindow.showAsrkbVoiceOverlay() },
            startWave = { keyboardWindow.startAsrkbVoiceOverlayWave() },
            updateAmplitude = { amplitude -> keyboardWindow.updateAsrkbVoiceOverlayAmplitude(amplitude) },
            hideOverlay = { keyboardWindow.hideAsrkbVoiceOverlay() },
            onSessionFinished = {
                service.postRimeJob { setRuntimeOption("_voice_assist", false) }
            },
            useAidl = { asrkbAidlVoiceInputEnabled },
        )
    }

    private val asrkbAidlVoiceInputEnabled by prefs.voiceInput.asrkbAidlVoiceInputEnabled

    private var clipboardTimeoutJob: Job? = null

    private var isClipboardFresh: Boolean = false
    private var isInlineSuggestionPresent: Boolean = false

    @Keep
    private val onClipboardUpdateListener = ClipboardHelper.OnClipboardUpdateListener {
        if (!clipboardSuggestion) return@OnClipboardUpdateListener
        val dismissedUri = service.lastDismissedUri
        if (dismissedUri != null && it.text == dismissedUri) {
            service.lastDismissedUri = null
            return@OnClipboardUpdateListener
        }
        service.lifecycleScope.launch {
            alwaysUi.clipboardUi.updateClipboardContent(it)
            if (it.text.isEmpty()) {
                isClipboardFresh = false
            } else {
                isClipboardFresh = true
                launchClipboardTimeoutJob()
            }
            evalAlwaysUiState()
        }
    }

    private fun launchClipboardTimeoutJob() {
        clipboardTimeoutJob?.cancel()
        val timeout = clipboardSuggestionTimeout * 1000L
        if (timeout < 0L) return
        clipboardTimeoutJob = service.lifecycleScope.launch {
            delay(timeout.milliseconds)
            isClipboardFresh = false
            clipboardTimeoutJob = null
            evalAlwaysUiState()
        }
    }

    private fun evalAlwaysUiState() {
        val newState =
            when {
                isClipboardFresh -> AlwaysUi.State.Clipboard
                isInlineSuggestionPresent -> AlwaysUi.State.InlineSuggestion
                else -> AlwaysUi.State.Toolbar
            }
        if (newState == alwaysUi.currentState) return
        alwaysUi.updateState(newState)
    }

    private val swipeDownHideKeyboardCallback: ((KeyBehavior) -> Unit) = { d ->
        if (d == KeyBehavior.SWIPE_DOWN) {
            service.requestHideSelf(0)
        }
    }

    private val alwaysUi: AlwaysUi by lazy {
        AlwaysUi(context, theme) { action, repeatContinuation ->
            if (!action.isBlank) {
                commonKeyboardActionListener.listener.onAction(
                    KeyActionManager.getAction(action),
                    repeatContinuation = repeatContinuation,
                )
            } else {
                windowManager.attachWindow(SwitchOptionWindow())
            }
        }.apply {
            hideKeyboardButton.apply {
                setOnClickListener { service.requestHideSelf(0) }
                onSwipe = swipeDownHideKeyboardCallback
            }
            clipboardUi.suggestionView.apply {
                setOnClickListener {
                    val bean = clipboardUi.currentBean
                    bean?.let {
                        if (it.isUriEntry() && it.type.startsWith("image/")) {
                            val uri = it.text.toUri()
                            service.commitImage(uri, it.type, updateClipboard = false)
                        } else {
                            val content = it.text
                            content.let { text -> service.commitText(text) }
                        }
                    }
                    dismissClipboardSuggestion()
                }
                setOnLongClickListener {
                    ClipboardHelper.lastBean?.let {
                        AppUtils.launchClipEdit(context, it.id)
                    }
                    true
                }
            }
            clipboardUi.dismiss.setOnClickListener {
                dismissClipboardSuggestion()
            }
        }
    }

    private fun dismissClipboardSuggestion() {
        service.lastDismissedUri = ClipboardHelper.lastBean?.text
        clipboardTimeoutJob?.cancel()
        clipboardTimeoutJob = null
        isClipboardFresh = false
        evalAlwaysUiState()
    }

    private val candidateUi by lazy {
        CandidateUi(context, theme, candidate.view).apply {
            unrollButton.apply {
                onSwipe = swipeDownHideKeyboardCallback
            }
        }
    }

    private val tabUi by lazy {
        TabUi(context, theme)
    }

    val navBar by lazy {
        KeyboardNavBar(
            context,
            theme,
            tabUi,
            onAttach = { barStateMachine.push(QuickBarStateMachine.TransitionEvent.BarBoardWindowAttached) },
            onDetach = { barStateMachine.push(QuickBarStateMachine.TransitionEvent.WindowDetached) },
        )
    }

    private val barStateMachine =
        QuickBarStateMachine.new {
            switchUiByState(it)
        }

    val unrollButtonStateMachine =
        UnrollButtonStateMachine.new {
            when (it) {
                UnrollButtonStateMachine.State.ClickToAttachWindow -> {
                    setUnrollButtonToAttach()
                    setUnrollButtonEnabled(true)
                }

                UnrollButtonStateMachine.State.ClickToDetachWindow -> {
                    setUnrollButtonToDetach()
                    setUnrollButtonEnabled(true)
                }

                UnrollButtonStateMachine.State.Hidden -> {
                    setUnrollButtonEnabled(false)
                }
            }
        }

    private fun setUnrollButtonToAttach() {
        candidateUi.unrollButton.setOnClickListener {
            windowManager.attachWindow(FlexboxUnrolledCandidateWindow())
        }
        candidateUi.unrollButton.setIcon(R.drawable.ic_baseline_expand_more_24)
    }

    private fun setUnrollButtonToDetach() {
        candidateUi.unrollButton.setOnClickListener {
            windowManager.attachWindow(KeyboardWindow)
        }
        candidateUi.unrollButton.setIcon(R.drawable.ic_baseline_expand_less_24)
    }

    private fun setUnrollButtonEnabled(enabled: Boolean) {
        candidateUi.unrollButton.visibility = if (enabled) View.VISIBLE else View.INVISIBLE
    }

    override fun onCandidateListUpdate(data: RimeMessage.CandidateListMessage.Data) {
        barStateMachine.push(
            QuickBarStateMachine.TransitionEvent.CandidatesUpdated,
            QuickBarStateMachine.BooleanKey.CandidateEmpty to data.candidates.isEmpty(),
        )
    }

    private fun switchUiByState(state: QuickBarStateMachine.State) {
        val index = state.ordinal
        if (view.displayedChild == index) return
        val new = view.getChildAt(index)
        if (new != tabUi.root) {
            tabUi.setBackButtonOnClickListener { }
            tabUi.setTitle("")
            tabUi.removeExternal()
        }
        view.displayedChild = index
    }

    val view by lazy {
        ViewAnimator(context).apply {
            visibility =
                if (!shouldShowInputBar) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
            background =
                ColorManager.getDecorDrawable(
                    "candidate_background",
                    "candidate_border_color",
                    dp(CandidateStyleResolver.resolve(theme).border),
                    dp(CandidateStyleResolver.resolve(theme).borderRound),
                )
            add(alwaysUi.root, lParams(matchParent, matchParent))
            add(candidateUi.root, lParams(matchParent, matchParent))
            add(tabUi.root, lParams(matchParent, matchParent))

            evalAlwaysUiState()
            ClipboardHelper.addOnUpdateListener(onClipboardUpdateListener)

            addOnAttachStateChangeListener(
                object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {}

                    override fun onViewDetachedFromWindow(v: View) {
                        ClipboardHelper.removeOnUpdateListener(onClipboardUpdateListener)
                    }
                },
            )
        }
    }

    fun updateVisibility() {
        view.visibility = if (shouldShowInputBar) View.VISIBLE else View.GONE
    }

    override fun onStartInput(info: EditorInfo) {
        evalAlwaysUiState()
    }

    override fun onWindowAttached(window: BoardWindow) {
        if (window is BoardWindow.BarBoardWindow) {
            tabUi.setTitle(window.title)
            window.onCreateBarView()?.let { tabUi.addExternal(it, window.showTitle) }
            tabUi.setBackButtonOnClickListener {
                windowManager.attachWindow(KeyboardWindow)
            }
            barStateMachine.push(QuickBarStateMachine.TransitionEvent.BarBoardWindowAttached)
        }
    }

    override fun onWindowDetached(window: BoardWindow) {
        barStateMachine.push(QuickBarStateMachine.TransitionEvent.WindowDetached)
    }

    private val suggestionSize by lazy {
        Size(ViewGroup.LayoutParams.WRAP_CONTENT, context.dp(themedHeight))
    }

    private val directExecutor by lazy {
        Executor { it.run() }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    fun handleInlineSuggestions(response: InlineSuggestionsResponse): Boolean {
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) {
            isInlineSuggestionPresent = false
            return true
        }
        var pinned: InlineSuggestion? = null
        val scrollable = mutableListOf<InlineSuggestion>()
        var extraPinnedCount = 0
        suggestions.forEach {
            if (it.info.isPinned) {
                if (pinned == null) {
                    pinned = it
                } else {
                    scrollable.add(extraPinnedCount++, it)
                }
            } else {
                scrollable.add(it)
            }
        }
        service.lifecycleScope.launch {
            alwaysUi.inlineSuggestionsUi.setPinnedView(
                pinned?.let { inflateInlineContentView(it) },
            )
        }
        service.lifecycleScope.launch {
            val views = scrollable.map { s ->
                service.lifecycleScope.async {
                    inflateInlineContentView(s)
                }
            }.awaitAll()
            alwaysUi.inlineSuggestionsUi.setScrollableViews(views)
        }
        isInlineSuggestionPresent = true
        evalAlwaysUiState()
        return true
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun inflateInlineContentView(suggestion: InlineSuggestion): InlineContentView? = suspendCancellableCoroutine { c ->
        // callback view might be null
        suggestion.inflate(context, suggestionSize, directExecutor) { v ->
            c.resume(v)
        }
    }

    override fun onRimeOptionUpdated(value: RimeMessage.OptionMessage.Data) {
        alwaysUi.updateButtonsStyle()
        if (value.option == "_voice_assist") {
            if (value.value) {
                asrkbVoiceHoldController.start()
            } else {
                asrkbVoiceHoldController.stop()
            }
        }
    }

    private fun startAsrkbVoiceFromToolbar() {
        asrkbVoiceHoldController.start()
    }

    internal fun stopAsrkbVoiceFromToolbar() {
        asrkbVoiceHoldController.stop()
    }

    fun startVoiceHoldSession() {
        asrkbVoiceHoldController.start()
    }
}
