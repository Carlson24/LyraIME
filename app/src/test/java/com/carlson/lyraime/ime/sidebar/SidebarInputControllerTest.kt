/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.sidebar

import com.carlson.lyraime.core.RimeApi
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.core.SyllableGraphChoice
import com.carlson.lyraime.core.SyllableGraphChoices
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.data.theme.model.SidebarLayoutConfig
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
    val properties = mutableMapOf<String, String>()
    val messages = MutableSharedFlow<RimeMessage<*>>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    var graphChoices: SyllableGraphChoices? = null
    val selectedChoices = mutableListOf<Pair<Long, Int>>()
    var undoCount = 0
    var clearCount = 0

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

                "setRuntimeProperty" -> {
                    properties[args!![0] as String] = args[1] as String
                }

                "getMessageFlow" -> messages

                "getSyllableGraphChoices" -> graphChoices

                "selectSyllableGraphChoice" -> {
                    selectedChoices.add(args!![0] as Long to args[1] as Int)
                    true
                }

                "undoSyllableGraphChoice" -> {
                    undoCount++
                    true
                }

                "clearSyllableGraphChoices" -> {
                    clearCount++
                    true
                }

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

private const val T9_XLIT = "abcdefghijklmnopqrstuvwxyz>22233344455566677778889999"
private const val KEY14_XLIT = "qwertyuiopasdfghjklzxcvbnm>qqeettuuooaaddggjjlzzccbbm"

private val t9Layout = SidebarLayout.fromConfig("keyboard", null, T9_XLIT)
private val key14Layout = SidebarLayout.fromConfig("keyboard", null, KEY14_XLIT)
private val key14FlypyLayout = SidebarLayout.fromConfig("keyboard_flypy", null, KEY14_XLIT)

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
            val controller = SidebarInputController(rime.session, t9Layout)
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
            val controller = SidebarInputController(rime.session, t9Layout)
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
            val controller = SidebarInputController(rime.session, t9Layout)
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
            val controller = SidebarInputController(rime.session, key14Layout)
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
            val controller = SidebarInputController(rime.session, t9Layout)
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
            val controller = SidebarInputController(rime.session, t9Layout)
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
            val controller = SidebarInputController(rime.session, t9Layout)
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

        "flypy selection marks canonical code as literal" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, key14FlypyLayout)
            try {
                type(controller, rime, "uj")
                val token = controller.computeCandidates().first { it.pinYin == "shan" }
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)

                rime.raw shouldBe "uj"
                controller.buildRimeLiteralMask() shouldBe "11"
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe "11"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "physical input after flypy selection remains non-literal" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, key14FlypyLayout)
            try {
                type(controller, rime, "uj")
                val token = controller.computeCandidates().first { it.pinYin == "shan" }
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)

                controller.onKeyChar("a")
                rime.raw += "a"
                controller.updateRimeInput()

                rime.raw shouldBe "uja"
                controller.buildRimeLiteralMask() shouldBe "110"
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe "110"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "undoing selection clears literal mask" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, key14FlypyLayout)
            try {
                type(controller, rime, "uj")
                val token = controller.computeCandidates().first { it.pinYin == "shan" }
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe "11"

                controller.onBackspace() shouldBe true
                controller.updateRimeInput()

                rime.raw shouldBe "uj"
                controller.buildRimeLiteralMask() shouldBe ""
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe ""
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "external raw resync and clear reset literal mask" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, key14FlypyLayout)
            try {
                type(controller, rime, "uj")
                val token = controller.computeCandidates().first { it.pinYin == "shan" }
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe "11"

                rime.raw = "O重新'"
                controller.onRimeInputChanged(rime.raw)
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe ""

                type(controller, rime, "uj")
                val next = controller.computeCandidates().first { it.pinYin == "shan" }
                controller.onSelectPinyin(next.pos, next.raw, next.pinYin)
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe "0000000011"

                controller.clear()
                rime.properties[SidebarInputController.KEY_XLIT_LITERAL_PROPERTY] shouldBe ""
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "segment alias is only active when explicitly configured" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, t9Layout)
            try {
                type(controller, rime, "426")
                controller.onKeyChar("1")
                controller.buildRimeInput() shouldBe "4261"
            } finally {
                controller.destroy()
                rime.destroy()
            }

            val aliasLayout =
                SidebarLayout.fromConfig(
                    null,
                    SidebarLayoutConfig(keys = T9_XLIT, segmentAlias = true),
                    null,
                )
            val aliasRime = FakeRime()
            val aliasController = SidebarInputController(aliasRime.session, aliasLayout)
            try {
                type(aliasController, aliasRime, "426")
                aliasController.onKeyChar("1")
                aliasController.buildRimeInput() shouldBe "426'"
            } finally {
                aliasController.destroy()
                aliasRime.destroy()
            }
        }

        "custom arbitrary key layout selects pinyin" {
            val rime = FakeRime()
            val layout =
                SidebarLayout.fromConfig(
                    null,
                    SidebarLayoutConfig(
                        keys = "abcdefghijklmnopqrstuvwxyz>12345678912345678912345678",
                    ),
                    null,
                )
            val controller = SidebarInputController(rime.session, layout)
            try {
                type(controller, rime, "815")
                val token = controller.computeCandidates().first { it.pinYin == "han" }
                token.raw shouldBe "815"
                controller.onSelectPinyin(token.pos, token.raw, token.pinYin)
                rime.raw shouldBe "han'"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "native choices are used when available and select/undo through native api" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, t9Layout)
            try {
                type(controller, rime, "426")
                rime.graphChoices =
                    SyllableGraphChoices(
                        revision = 7L,
                        input = rime.raw,
                        choices =
                        arrayOf(
                            SyllableGraphChoice("han", position = 0, span = 3, kind = SyllableGraphChoice.KIND_SYLLABLE),
                            SyllableGraphChoice("ha", position = 0, span = 2, kind = SyllableGraphChoice.KIND_SYLLABLE),
                            SyllableGraphChoice("h", position = 0, span = 1, kind = SyllableGraphChoice.KIND_INITIAL),
                            SyllableGraphChoice("4", position = 0, span = 1, kind = SyllableGraphChoice.KIND_RAW_KEY),
                        ),
                    )
                controller.onRimeInputChanged(rime.raw)

                val tokens = controller.computeCandidates()
                tokens.map { it.pinYin } shouldBe listOf("han", "ha", "h")
                val token = tokens.first { it.pinYin == "han" }
                token.pos shouldBe 0
                token.raw shouldBe "426"
                token.nativeRevision shouldBe 7L
                token.nativeIndex shouldBe 0
                token.display shouldBe "han"

                controller.onSelectToken(token)
                rime.selectedChoices shouldBe listOf(7L to 0)
                rime.raw shouldBe "426"
                controller.updateRimeInput()
                rime.raw shouldBe "426"

                controller.onBackspace() shouldBe true
                rime.undoCount shouldBe 1
                rime.raw shouldBe "426"

                controller.clear()
                rime.clearCount shouldBe 1
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }

        "native choice positions are converted from utf8 byte offsets" {
            val rime = FakeRime()
            val controller = SidebarInputController(rime.session, t9Layout)
            try {
                type(controller, rime, "重426")
                rime.graphChoices =
                    SyllableGraphChoices(
                        revision = 3L,
                        input = rime.raw,
                        choices =
                        arrayOf(
                            SyllableGraphChoice(
                                label = "han",
                                position = "重".toByteArray(Charsets.UTF_8).size,
                                span = 3,
                                kind = SyllableGraphChoice.KIND_SYLLABLE,
                            ),
                        ),
                    )
                controller.onRimeInputChanged(rime.raw)

                val token = controller.computeCandidates().single()
                token.pos shouldBe 1
                token.raw shouldBe "426"
                token.pinYin shouldBe "han"
            } finally {
                controller.destroy()
                rime.destroy()
            }
        }
    })
