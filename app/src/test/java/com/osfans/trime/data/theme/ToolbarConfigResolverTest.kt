/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme

import com.osfans.trime.data.theme.model.ActionValue
import com.osfans.trime.data.theme.model.CandidatesTool
import com.osfans.trime.data.theme.model.KeyList
import com.osfans.trime.data.theme.model.KeyPreset
import com.osfans.trime.data.theme.model.ToolBar
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class ToolbarConfigResolverTest :
    StringSpec({
        val settingsAction = ActionValue.Direct("SETTINGS")
        val hideAction = ActionValue.Direct("BACK")
        val keyList = KeyList(
            toolbar = listOf(
                KeyPreset(id = "settings", name = "设置", icon = "ic@cogs", action = settingsAction),
                KeyPreset(
                    id = "hide",
                    name = "隐藏",
                    icon = "ic@keyboard-close",
                    action = hideAction,
                    longPressAction = ActionValue.Direct("MENU"),
                ),
            ),
            candidateBar = listOf(
                KeyPreset(id = "up", name = "上翻", icon = "ic@arrow-up", action = ActionValue.Direct("Up")),
            ),
            candidatePopup = listOf(
                KeyPreset(id = "pin", name = "置顶", label = "置顶", action = ActionValue.Direct("Control+t")),
            ),
        )
        val theme = Theme(
            name = "Test",
            toolBar = ToolBar(
                primaryButton = ToolBar.Button(
                    action = settingsAction,
                    background = ToolBar.Button.Background(type = "circle"),
                    foreground = ToolBar.Button.Foreground(style = "ic@cogs", normal = "text_color"),
                ),
                buttons = listOf(
                    ToolBar.Button(
                        action = hideAction,
                        foreground = ToolBar.Button.Foreground(style = "ic@keyboard-close", normal = "text_color"),
                    ),
                ),
            ),
            candidatesTool = CandidatesTool(
                navWidth = 44,
                buttons = listOf(
                    ToolBar.Button(
                        action = ActionValue.Direct("Up"),
                        foreground = ToolBar.Button.Foreground(style = "ic@arrow-up", fontSize = 14f),
                    ),
                ),
                popup = listOf(
                    CandidatesTool.PopupAction(action = ActionValue.Direct("Control+t"), label = "置顶"),
                ),
            ),
        )

        "empty selection follows theme" {
            ToolbarConfigResolver.resolveToolBar(theme, keyList, "") shouldBe theme.toolBar
            ToolbarConfigResolver.resolveCandidatesTool(theme, keyList, "") shouldBe theme.candidatesTool
        }

        "toolbar selection resolves functional fields from presets and styles from theme" {
            val resolved = ToolbarConfigResolver.resolveToolBar(
                theme,
                keyList,
                """{"primary_key":"hide","buttons":["settings","hide","missing"]}""",
            )
            resolved.primaryButton?.action shouldBe hideAction
            resolved.primaryButton?.longPressAction shouldBe ActionValue.Direct("MENU")
            resolved.primaryButton?.background?.type shouldBe "circle"
            resolved.primaryButton?.foreground?.style shouldBe "ic@keyboard-close"
            resolved.buttons.map { it.action } shouldBe listOf(settingsAction, hideAction)
            resolved.buttons[0].foreground?.normal shouldBe "text_color"
            resolved.buttons[1].longPressAction shouldBe ActionValue.Direct("MENU")
        }

        "toolbar selection can explicitly disable primary button" {
            val resolved = ToolbarConfigResolver.resolveToolBar(theme, keyList, """{"buttons":[]}""")
            resolved.primaryButton shouldBe null
            resolved.buttons shouldBe emptyList()
        }

        "candidate selection resolves buttons, popup and per-type menu" {
            val resolved = ToolbarConfigResolver.resolveCandidatesTool(
                theme,
                keyList,
                """{
                  "buttons":["up"],
                  "popup":["pin"],
                  "popup_by_type":{"pinned":["pin","missing"]}
                }""",
            )
            resolved shouldNotBe null
            resolved!!.navWidth shouldBe 44
            resolved.buttons.single().foreground?.fontSize shouldBe 14f
            resolved.popup.single().label shouldBe "置顶"
            resolved.popupByType["pinned"]?.popup?.single()?.label shouldBe "置顶"
        }

        "invalid selection JSON falls back to theme" {
            ToolbarConfigResolver.resolveToolBar(theme, keyList, "not-json") shouldBe theme.toolBar
            ToolbarConfigResolver.resolveCandidatesTool(theme, keyList, "not-json") shouldBe theme.candidatesTool
        }
    })
