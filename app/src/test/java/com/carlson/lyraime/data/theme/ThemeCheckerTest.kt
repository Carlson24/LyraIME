/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File

class ThemeCheckerTest :
    StringSpec({
        val repoRoot = File("..").canonicalFile
        val schema = Json.parseToJsonElement(File(repoRoot, "schema/theme-schema.json").readText()).jsonObject

        "structured theme error includes path and source line" {
            val raw =
                """{"error":{"stage":"validate","message":"unknown field 'click'; use actions.click","path":"preset_keyboards.default.rows[0].keys[0].click","source":"themes/MyTheme.jsonnet","line":42}}"""
            val parsed = parseThemeError(raw)
            parsed shouldBe ParsedThemeError(
                stage = "validate",
                message = "unknown field 'click'; use actions.click",
                path = "preset_keyboards.default.rows[0].keys[0].click",
                source = "themes/MyTheme.jsonnet",
                line = 42,
            )
            parsed!!.format() shouldContain "preset_keyboards.default.rows[0].keys[0].click"
            parsed.format() shouldContain "themes/MyTheme.jsonnet:42"
        }

        "plain exception falls back to readable message" {
            val parsed = parseThemeError("not json")
            parsed shouldBe null
            val error = IllegalArgumentException("boom").toThemeError()
            error.stage shouldBe "exec"
            error.format() shouldBe "boom"
        }

        "schema validator accepts a valid theme" {
            val root = Json.parseToJsonElement(
                """
                {
                  "name": "Demo",
                  "style": {
                    "round_corner": { "all": 6 },
                    "offset": { "text": { "x": 1, "y": 2 } },
                    "shadow": { "radius": 0, "direction": ["right", "down"] },
                    "border": { "width": 1 },
                    "fonts": { "key": 19 }
                  },
                  "palettes": { "latte": { "base": "#eff1f5", "text": "#4c4f69" } },
                  "appearance": { "light": "default" },
                  "key_styles": { "default": { "back": "key_back_color" } },
                  "preset_color_schemes": [
                    {
                      "id": "default", "name": "Default", "appearance": "light",
                      "palette": "latte", "colors": { "back_color": "base" }
                    }
                  ]
                }
                """.trimIndent(),
            ).jsonObject
            ThemeSchemaValidator.validate(root, schema)

            val layoutPackage = Json.parseToJsonElement(
                """
                {
                  "name": "Catppuccin",
                  "keyboards": {
                    "default": {
                      "rows": [
                        { "keys": [ { "actions": { "click": "q", "long_click": { "send": "BackSpace" } } } ] }
                      ]
                    }
                  }
                }
                """.trimIndent(),
            ).jsonObject
            ThemeSchemaValidator.validateLayoutPackage(layoutPackage, schema)
        }

        "schema validator rejects legacy fields with migration hints" {
            val presetKeys = Json.parseToJsonElement(
                """{"name":"t","preset_keys":{}}""",
            ).jsonObject
            val presetError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(presetKeys, schema)
            }
            presetError.message.orEmpty() shouldContain "preset_keys"
            presetError.message.orEmpty() shouldContain "local variables"

            val oldKeyboards = Json.parseToJsonElement(
                """{"name":"t","preset_keyboards":{"default":{"rows":[{"keys":[{"click":"q"}]}]}}}""",
            ).jsonObject
            val oldKeyboardsError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(oldKeyboards, schema)
            }
            oldKeyboardsError.message.orEmpty() shouldContain "preset_keyboards"
            oldKeyboardsError.message.orEmpty() shouldContain "layout package"

            val oldKey = Json.parseToJsonElement(
                """{"keyboards":{"default":{"rows":[{"keys":[{"click":"q"}]}]}}}""",
            ).jsonObject
            val keyError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validateLayoutPackage(oldKey, schema)
            }
            keyError.message.orEmpty() shouldContain "use actions.click"

            val lazyKey = Json.parseToJsonElement(
                """{"keyboards":{"default":{"rows":[{"keys":[{"lazy_double_click":"x"}]}]}}}""",
            ).jsonObject
            val lazyError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validateLayoutPackage(lazyKey, schema)
            }
            lazyError.message.orEmpty() shouldContain "lazy_double_click"

            val movedBehavior = Json.parseToJsonElement(
                """{"name":"t","style":{"auto_caps":true}}""",
            ).jsonObject
            val behaviorError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedBehavior, schema)
            }
            behaviorError.message.orEmpty() shouldContain "auto_caps"
            behaviorError.message.orEmpty() shouldContain "app settings"

            val movedKeyboardOrder = Json.parseToJsonElement(
                """{"name":"t","keyboard_order":["default"]}""",
            ).jsonObject
            val orderError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedKeyboardOrder, schema)
            }
            orderError.message.orEmpty() shouldContain "keyboard_order"
            orderError.message.orEmpty() shouldContain "app settings"

            val dynamicOriginal = Json.parseToJsonElement(
                """{"keyboards":{"default":{"dynamic_original":"wanlssp"}}}""",
            ).jsonObject
            ThemeSchemaValidator.validateLayoutPackage(dynamicOriginal, schema)

            val removedDynamic = Json.parseToJsonElement(
                """{"keyboards":{"default":{"dynamic_mode":true,"import_preset":"x"}}}""",
            ).jsonObject
            val dynamicError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validateLayoutPackage(removedDynamic, schema)
            }
            dynamicError.message.orEmpty() shouldContain "dynamic_mode"
            dynamicError.message.orEmpty() shouldContain "dynamic bindings"

            val removedPresetKeyboardsInPackage = Json.parseToJsonElement(
                """{"keyboards":{},"preset_keyboards":{}}""",
            ).jsonObject
            val packageMigrationError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validateLayoutPackage(removedPresetKeyboardsInPackage, schema)
            }
            packageMigrationError.message.orEmpty() shouldContain "preset_keyboards"
            packageMigrationError.message.orEmpty() shouldContain "use 'keyboards'"

            val movedLiquidKeyboards = Json.parseToJsonElement(
                """{"name":"t","liquid_keyboard":{"columns":6}}""",
            ).jsonObject
            val liquidError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedLiquidKeyboards, schema)
            }
            liquidError.message.orEmpty() shouldContain "liquid_keyboard"
            liquidError.message.orEmpty() shouldContain "app settings"

            val movedLayoutPackage = Json.parseToJsonElement(
                """{"name":"t","layout_package":"catppuccin"}""",
            ).jsonObject
            val layoutError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedLayoutPackage, schema)
            }
            layoutError.message.orEmpty() shouldContain "layout_package"
            layoutError.message.orEmpty() shouldContain "app settings"

            val movedKeyboardHeight = Json.parseToJsonElement(
                """{"name":"t","style":{"keyboard_height":240,"keyboard_height_land":200}}""",
            ).jsonObject
            val keyboardHeightError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedKeyboardHeight, schema)
            }
            keyboardHeightError.message.orEmpty() shouldContain "keyboard_height"
            keyboardHeightError.message.orEmpty() shouldContain "percentage"

            val movedLayoutKeyboardHeight = Json.parseToJsonElement(
                """{"keyboards":{"default":{"keyboard_height":240,"rows":[]}}}""",
            ).jsonObject
            val layoutHeightError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validateLayoutPackage(movedLayoutKeyboardHeight, schema)
            }
            layoutHeightError.message.orEmpty() shouldContain "keyboard_height"
            layoutHeightError.message.orEmpty() shouldContain "percentage"

            val movedPopup = Json.parseToJsonElement(
                """{"name":"t","candidates_tool":{"popup":[{"action":"Control+t","label":"置顶"}]}}""",
            ).jsonObject
            val popupError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedPopup, schema)
            }
            popupError.message.orEmpty() shouldContain "candidates_tool.popup"
            popupError.message.orEmpty() shouldContain "app settings"

            val movedPopupWidth = Json.parseToJsonElement(
                """{"name":"t","candidates_tool":{"popup_width":65}}""",
            ).jsonObject
            val popupWidthError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedPopupWidth, schema)
            }
            popupWidthError.message.orEmpty() shouldContain "candidates_tool.popup_width"
            popupWidthError.message.orEmpty() shouldContain "fixed default"

            val movedPopupByType = Json.parseToJsonElement(
                """{"name":"t","candidates_tool":{"popup_by_type":{"pinned":{"popup":[]}}}}""",
            ).jsonObject
            val popupByTypeError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedPopupByType, schema)
            }
            popupByTypeError.message.orEmpty() shouldContain "popup_by_type"
            popupByTypeError.message.orEmpty() shouldContain "app settings"

            val movedCandidateFields = Json.parseToJsonElement(
                """{"name":"t","style":{"candidate_view_height":28,"comment_position":"RIGHT","sidebar_round_corner":-1}}""",
            ).jsonObject
            val candidateError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(movedCandidateFields, schema)
            }
            candidateError.message.orEmpty() shouldContain "app settings"
            val sidebarRoundError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(
                    Json.parseToJsonElement("""{"name":"t","style":{"sidebar_round_corner":-1}}""").jsonObject,
                    schema,
                )
            }
            sidebarRoundError.message.orEmpty() shouldContain "layout packages"

            val keyList = Json.parseToJsonElement(
                """
                {
                  "toolbar": [
                    { "id": "settings", "name": "设置", "action": { "send": "SETTINGS" } }
                  ],
                  "candidate_bar": [],
                  "candidate_popup": [
                    { "id": "pin", "name": "置顶", "label": "置顶", "action": "Control+t" }
                  ]
                }
                """.trimIndent(),
            ).jsonObject
            ThemeSchemaValidator.validateKeyList(keyList, schema)

            val liquidCategories = Json.parseToJsonElement(
                """[{"id":"common","type":"SINGLE","name":"常用","keys":["，","。"]}]""",
            ) as kotlinx.serialization.json.JsonArray
            ThemeSchemaValidator.validateLiquidKeyboards(liquidCategories, schema)
        }

        "schema validator reports type errors and paths" {
            val invalid = Json.parseToJsonElement(
                """{"name":"t","style":{"fonts":{"key":"not-a-number"}}}""",
            ).jsonObject
            val error = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(invalid, schema)
            }
            error.message.orEmpty() shouldContain "style.fonts.key"
            error.message.orEmpty() shouldContain "expected number"

            val badEnum = Json.parseToJsonElement(
                """{"name":"t","preset_color_schemes":[{"id":"x","appearance":"WRONG","colors":{"back_color":"#000","text_color":"#fff"}}]}""",
            ).jsonObject
            val enumError = shouldThrow<IllegalArgumentException> {
                ThemeSchemaValidator.validate(badEnum, schema)
            }
            enumError.message.orEmpty() shouldContain "appearance"
            enumError.message.orEmpty() shouldContain "invalid value"
        }
    })
