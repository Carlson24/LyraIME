// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ime.sidebar

import com.osfans.trime.core.RimeApi
import com.osfans.trime.core.RimeMessage
import com.osfans.trime.daemon.RimeSession
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.lang.reflect.Proxy

private class FakeRime {
    var raw = ""
    val messages = MutableSharedFlow<RimeMessage<*>>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private val api: RimeApi =
        Proxy.newProxyInstance(
            RimeApi::class.java.classLoader,
            arrayOf(RimeApi::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "getRawInput" -> raw

                "setRawInput" -> {
                    raw = args!![0] as String
                    true
                }

                "getMessageFlow" -> messages

                "toString" -> "FakeRimeApi"

                "hashCode" -> System.identityHashCode(proxy)

                "equals" -> proxy === args?.get(0)

                else -> error("Unexpected RimeApi call: ${method.name}")
            }
        } as RimeApi

    val session =
        object : RimeSession {
            override fun <T> run(block: suspend RimeApi.() -> T): T = runBlocking { block(api) }

            override suspend fun <T> runOnReady(block: suspend RimeApi.() -> T): T = block(api)

            override fun runIfReady(block: suspend RimeApi.() -> Unit) {
                scope.launch { block(api) }
            }

            override val lifecycleScope: CoroutineScope get() = scope
        }

    fun destroy() {
        scope.cancel()
    }
}

private fun type(
    controller: SidebarInputController,
    rime: FakeRime,
    text: String,
) {
    for (c in text) {
        controller.onKeyChar(c.toString())
        rime.raw += c
    }
}

class SidebarInputControllerTest :
    StringSpec({
        "t9 prefix is preserved when selecting pinyin" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "O426")
                controller.buildRimeInput() shouldBe "O426"

                val token = controller.computeCandidates().first { it.pinYin == "han" }
                token.pos shouldBe 1
                token.raw shouldBe "426"

                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.raw shouldBe "Ohan'"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "t9 prefix survives backspace" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "I4646")
                controller.onBackspace() shouldBe true
                controller.updateRimeInput()
                rime.raw shouldBe "I464"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "t9 prefix survives undoing a selected pinyin" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "O426")
                val token = controller.computeCandidates().first { it.pinYin == "han" }
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.raw shouldBe "Ohan'"

                controller.onBackspace() shouldBe true
                controller.updateRimeInput()
                rime.raw shouldBe "O426"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "key14 uppercase prefix is skipped when computing candidates" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.KEY14)
            try {
                type(controller, rime, "Igab")
                val token = controller.computeCandidates().first { it.pinYin == "han" }
                token.pos shouldBe 1
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.raw shouldBe "Ihan'"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "externally changed raw is preserved when selecting pinyin" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "O426")
                // ids-reverse replaces the pending code with a component.
                rime.raw = "O重新'"
                type(controller, rime, "426")

                // The token was computed from the stale sidebar model.
                controller.onSelectPinyin(1, "426", "han")
                rime.raw shouldBe "O重新'han'"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "stale selection is ignored after external raw change" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "O426")
                rime.raw = "O重新'"

                controller.onSelectPinyin(1, "426", "han")
                rime.raw shouldBe "O重新'"
                controller.computeCandidates().shouldBeEmpty()
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "post key sync adopts external raw before the next selection" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, SidebarLayout.T9)
            try {
                type(controller, rime, "O426")
                rime.raw = "O重新'"
                controller.onRimeInputChanged(rime.raw)
                controller.buildRimeInput() shouldBe "O重新'"

                type(controller, rime, "426")
                val token = controller.computeCandidates().first { it.pinYin == "han" }
                token.pos shouldBe 4
                token.raw shouldBe "426"
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.raw shouldBe "O重新'han'"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }
    })
