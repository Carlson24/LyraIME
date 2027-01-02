/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.dependency

import android.content.Context
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.ime.bar.InputBarDelegate
import com.carlson.lyraime.ime.broadcast.EnterKeyDisplayDelegate
import com.carlson.lyraime.ime.broadcast.InputBroadcastReceiver
import com.carlson.lyraime.ime.broadcast.InputBroadcaster
import com.carlson.lyraime.ime.candidates.compact.CompactCandidateDelegate
import com.carlson.lyraime.ime.composition.PreeditDelegate
import com.carlson.lyraime.ime.core.InputView
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.keyboard.CommonKeyboardActionListener
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import com.carlson.lyraime.ime.popup.PopupDelegate
import com.carlson.lyraime.ime.symbol.LiquidWindow
import com.carlson.lyraime.ime.window.BoardWindowManager
import org.kodein.di.DI
import org.kodein.di.allInstances
import org.kodein.di.bindSingleton
import org.kodein.di.instance

class InputDependencyManager(
    inputView: InputView,
    context: Context,
    theme: Theme,
    service: TrimeInputMethodService,
    rime: RimeSession,
) {
    val inputModule = DI.Module("input") {
        bindSingleton { inputView }
        bindSingleton { context }
        bindSingleton { theme }
        bindSingleton { service }
        bindSingleton { rime }
        bindSingleton { InputBroadcaster() }
        bindSingleton { PopupDelegate() }
        bindSingleton { EnterKeyDisplayDelegate() }
        bindSingleton { PreeditDelegate() }
        bindSingleton { CommonKeyboardActionListener() }
        bindSingleton { BoardWindowManager() }
        bindSingleton { InputBarDelegate() }
        bindSingleton { CompactCandidateDelegate() }
        bindSingleton { KeyboardWindow() }
        bindSingleton { LiquidWindow() }
    }

    val di = DI {
        import(inputModule)
    }

    private val broadcaster: InputBroadcaster by di.instance()
    private val keyboardWindow: KeyboardWindow by di.instance()

    fun start() {
        val receivers: List<InputBroadcastReceiver> by di.allInstances()
        receivers.forEach { broadcaster.addReceiver(it) }
    }

    fun stop() {
        keyboardWindow.release()
        broadcaster.clear()
    }

    companion object Factory {
        private var instance: InputDependencyManager? = null

        fun initialize(
            inputView: InputView,
            context: Context,
            theme: Theme,
            service: TrimeInputMethodService,
            rime: RimeSession,
        ): InputDependencyManager = InputDependencyManager(inputView, context, theme, service, rime).also {
            instance = it
        }

        fun getInstance(): InputDependencyManager = instance ?: throw IllegalStateException(
            "InputDependencyManager is not initialized. Call InputDependencyManager.initialize(...) before getInstance().",
        )
    }
}
