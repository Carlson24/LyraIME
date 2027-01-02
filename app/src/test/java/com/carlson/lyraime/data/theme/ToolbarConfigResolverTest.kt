/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.data.theme.model.CandidatesTool
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.KeyPreset
import com.carlson.lyraime.data.theme.model.ResolvedCandidatesTool
import com.carlson.lyraime.data.theme.model.ToolBar
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain

class ToolbarConfigResolverTest :
    StringSpec({
        val settingsAction = ActionValue.Direct("SETTINGS")
        val hideAction = ActionValue.Direct("BACK")
        val pinAction = ActionValue.Direct("Control+t")
        val deleteAction = ActionValue.Direct("Control+Delete")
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
                KeyPreset(
                    id = "up",
                    name = "上翻",
                    icon = "ic@arrow-up",
                    action = ActionValue.Direct("Up"),
                    default = true,
                ),
                KeyPreset(
                    id = "down",
                    name = "下翻",
                    icon = "ic@arrow-down",
                    action = ActionValue.Direct("Down"),
                ),
            ),
            candidatePopup = listOf(
                KeyPreset(id = "pin", name = "置顶", label = "置顶", action = pinAction),
                KeyPreset(id = "unpin", name = "取消置顶", label = "取消置顶", action = pinAction),
                KeyPreset(id = "delete", name = "删除", label = "删除", action = deleteAction),
            ),
        )
        val theme = Theme(
            name = "Test",
            toolBar = ToolBar(
                primaryButton = ToolBar.Button(
                    background = ToolBar.Button.Background(type = "circle"),
                    foreground = ToolBar.Button.Foreground(normal = "text_color", fontSize = 20f, padding = 4),
                ),
                buttons = listOf(
                    ToolBar.Button(
                        background = ToolBar.Button.Background(type = "rectangle"),
                        foreground = ToolBar.Button.Foreground(normal = "text_color", fontSize = 18f, padding = 2),
                        size = listOf(36, 36),
                    ),
                ),
                backStyle = "ic@chevron-triple-left",
            ),
            candidatesTool = CandidatesTool(
                navWidth = 41,
                background = "back_color",
                separatorColor = "back_color",
                buttons = listOf(
                    ToolBar.Button(
                        foreground = ToolBar.Button.Foreground(normal = "text_color", fontSize = 14f, padding = 2),
                    ),
                ),
            ),
        )

        "empty toolbar selection has no buttons" {
            val resolved = ToolbarConfigResolver.resolveToolBar(theme, keyList, "")
            resolved.primaryButton shouldBe null
            resolved.buttons shouldBe emptyList()
            resolved.backStyle shouldBe "ic@chevron-triple-left"
        }

        "empty candidates selection derives default buttons with empty popup menu" {
            val resolved = ToolbarConfigResolver.resolveCandidatesTool(theme, keyList, "")
            resolved shouldNotBe null
            val tool = resolved!!
            tool.navWidth shouldBe 41
            tool.buttons.map { it.action } shouldBe listOf(ActionValue.Direct("Up"))
            tool.buttons.single().foreground.style shouldBe "ic@arrow-up"
            tool.buttons.single().foreground.normal shouldBe "text_color"
            tool.buttons.single().foreground.fontSize shouldBe 14f
            tool.buttons.single().foreground.padding shouldBe 2
            tool.popup shouldBe emptyList()
            tool.popupByType shouldBe emptyMap()
        }

        "candidate popup width uses type width or configured default" {
            val emptyType = ResolvedCandidatesTool.TypePopupConfig(popupWidth = 0)
            val customType = ResolvedCandidatesTool.TypePopupConfig(popupWidth = 120)
            ToolbarConfigResolver.DEFAULT_CANDIDATE_POPUP_WIDTH shouldBe 65
            ToolbarConfigResolver.resolveCandidatePopupWidth(null) shouldBe 65
            ToolbarConfigResolver.resolveCandidatePopupWidth(null, defaultWidth = 90) shouldBe 90
            ToolbarConfigResolver.resolveCandidatePopupWidth(emptyType) shouldBe 65
            ToolbarConfigResolver.resolveCandidatePopupWidth(emptyType, defaultWidth = 90) shouldBe 90
            ToolbarConfigResolver.resolveCandidatePopupWidth(customType, defaultWidth = 90) shouldBe 120
            ToolbarConfigResolver.resolveCandidatePopupWidth(null, defaultWidth = 0) shouldBe 65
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
            resolved.primaryButton?.foreground?.normal shouldBe "text_color"
            resolved.primaryButton?.foreground?.fontSize shouldBe 20f
            resolved.buttons.map { it.action } shouldBe listOf(settingsAction, hideAction)
            resolved.buttons[0].foreground.style shouldBe "ic@cogs"
            resolved.buttons[0].foreground.padding shouldBe 2
            resolved.buttons[0].background.type shouldBe "rectangle"
            resolved.buttons[0].size shouldBe listOf(36, 36)
            resolved.buttons[1].longPressAction shouldBe ActionValue.Direct("MENU")
        }

        "toolbar selection can explicitly disable primary button" {
            val resolved = ToolbarConfigResolver.resolveToolBar(theme, keyList, """{"buttons":[]}""")
            resolved.primaryButton shouldBe null
            resolved.buttons shouldBe emptyList()
        }

        "candidate selection resolves custom type menus and widths" {
            val resolved = ToolbarConfigResolver.resolveCandidatesTool(
                theme,
                keyList,
                """{
                  "buttons":["down","missing"],
                  "popup":["pin"],
                  "popup_types":[
                    {"type":"pinned","popup":["unpin","delete","missing"],"popup_width":100},
                    {"type":"user_phrase","popup":[],"popup_width":0},
                    {"type":"","popup":["pin"],"popup_width":80},
                    {"type":"pinned","popup":["delete"],"popup_width":50}
                  ]
                }""",
            )
            resolved shouldNotBe null
            resolved!!.buttons.single().action shouldBe ActionValue.Direct("Down")
            resolved.buttons.single().foreground.style shouldBe "ic@arrow-down"
            resolved.popup.single().label shouldBe "置顶"
            resolved.popupByType.keys.toList() shouldContainExactly listOf("pinned", "user_phrase")
            resolved.popupByType["pinned"]?.popupWidth shouldBe 100
            resolved.popupByType["pinned"]?.popup?.map { it.label } shouldContainExactly listOf("取消置顶", "删除")
            resolved.popupByType["user_phrase"]?.popupWidth shouldBe 0
            resolved.popupByType["user_phrase"]?.popup shouldBe emptyList()
            ToolbarConfigResolver.resolveCandidatePopupWidth(resolved.popupByType["pinned"]) shouldBe 100
            ToolbarConfigResolver.resolveCandidatePopupWidth(resolved.popupByType["user_phrase"]) shouldBe 65
        }

        "legacy popup_by_type pref is ignored while keeping buttons and popup" {
            val raw =
                """{"buttons":["down"],"popup":["pin"],"popup_by_type":{"pinned":["unpin"]}}"""
            val parsed = ToolbarConfigResolver.parseCandidatesSelection(raw)
            parsed shouldNotBe null
            parsed!!.buttons shouldBe listOf("down")
            parsed.popup shouldBe listOf("pin")
            parsed.popupTypes shouldBe emptyList()

            val resolved = ToolbarConfigResolver.resolveCandidatesTool(theme, keyList, raw)
            resolved shouldNotBe null
            resolved!!.buttons.single().action shouldBe ActionValue.Direct("Down")
            resolved.popup.single().label shouldBe "置顶"
            resolved.popupByType shouldBe emptyMap()
        }

        "candidate selection serializes popup type widths" {
            val encoded = ToolbarConfigResolver.encodeCandidatesSelection(
                CandidatesSelection(
                    popupTypes = listOf(
                        CandidatePopupType(type = "pinned", popup = listOf("pin"), popupWidth = 100),
                    ),
                ),
            )
            encoded shouldContain "\"popup_types\""
            encoded shouldContain "\"popup_width\":100"
        }

        "invalid selection falls back to defaults" {
            val toolbar = ToolbarConfigResolver.resolveToolBar(theme, keyList, "not-json")
            toolbar.primaryButton shouldBe null
            toolbar.buttons shouldBe emptyList()

            val candidates = ToolbarConfigResolver.resolveCandidatesTool(theme, keyList, "not-json")
            candidates!!.buttons.map { it.action } shouldBe listOf(ActionValue.Direct("Up"))
            candidates.popup shouldBe emptyList()
            candidates.popupByType shouldBe emptyMap()
        }
    })
