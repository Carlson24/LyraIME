/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import com.carlson.lyraime.data.theme.model.ActionSpec
import com.carlson.lyraime.data.theme.model.CandidatesTool
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.GeneralStyle
import com.carlson.lyraime.data.theme.model.KeyActions
import com.carlson.lyraime.data.theme.model.KeyBorder
import com.carlson.lyraime.data.theme.model.KeyFonts
import com.carlson.lyraime.data.theme.model.KeyList
import com.carlson.lyraime.data.theme.model.KeyOffsets
import com.carlson.lyraime.data.theme.model.KeyPreset
import com.carlson.lyraime.data.theme.model.KeyShadow
import com.carlson.lyraime.data.theme.model.KeyStyle
import com.carlson.lyraime.data.theme.model.LayoutPackage
import com.carlson.lyraime.data.theme.model.LiquidKeyboard
import com.carlson.lyraime.data.theme.model.OffsetPoint
import com.carlson.lyraime.data.theme.model.RoundCorner
import com.carlson.lyraime.data.theme.model.StateActions
import com.carlson.lyraime.data.theme.model.SwipeActions
import com.carlson.lyraime.data.theme.model.ThemeModelFields
import com.carlson.lyraime.data.theme.model.ToolBar
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import java.io.File

class ThemeSchemaConsistencyTest :
    StringSpec({
        val repoRoot = File("..").canonicalFile
        val schemaFile = File(repoRoot, "schema/theme-schema.json")
        val schema = Json.parseToJsonElement(schemaFile.readText()).jsonObject
        val shapes = schema.getValue("shapes").jsonObject

        fun shapeFields(name: String): Set<String> = shapes.getValue(name).jsonObject.getValue("fields").jsonObject.keys

        fun shapeDefault(shape: String, field: String): Float {
            val value = shapes.getValue(shape).jsonObject.getValue("fields").jsonObject
                .getValue(field).jsonObject.getValue("default").jsonPrimitive
            return value.content.toFloat()
        }

        fun <T> descriptorFields(serializer: kotlinx.serialization.KSerializer<T>): Set<String> {
            val d = serializer.descriptor
            return (0 until d.elementsCount).map { d.getElementName(it).toSnakeCase() }.toSet()
        }

        fun assertModelMatchesShape(
            shapeName: String,
            actual: Set<String>,
            allowedExtraSchemaFields: Set<String> = emptySet(),
        ) {
            val expected = shapeFields(shapeName) - allowedExtraSchemaFields
            actual shouldContainExactlyInAnyOrder expected
        }

        "Kotlin model fields match schema shapes" {
            assertModelMatchesShape("ActionSpec", descriptorFields(ActionSpec.serializer()))
            assertModelMatchesShape("KeyActions", descriptorFields(KeyActions.serializer()))
            assertModelMatchesShape("SwipeActions", descriptorFields(SwipeActions.serializer()))
            assertModelMatchesShape("StateActions", descriptorFields(StateActions.serializer()))
            assertModelMatchesShape("KeyStyle", descriptorFields(KeyStyle.serializer()))
            assertModelMatchesShape("ColorScheme", descriptorFields(ColorScheme.serializer()))
            assertModelMatchesShape("GeneralStyle", descriptorFields(GeneralStyle.serializer()))
            assertModelMatchesShape("StyleFonts", descriptorFields(GeneralStyle.FontStyle.serializer()))
            assertModelMatchesShape("EnterLabel", descriptorFields(GeneralStyle.EnterLabel.serializer()))
            assertModelMatchesShape("Appearance", descriptorFields(Appearance.serializer()))
            assertModelMatchesShape("Theme", descriptorFields(Theme.serializer()), allowedExtraSchemaFields = setOf("extends"))
            assertModelMatchesShape("LayoutPackage", descriptorFields(LayoutPackage.serializer()))
            assertModelMatchesShape("KeyList", descriptorFields(KeyList.serializer()))
            assertModelMatchesShape("KeyPreset", descriptorFields(KeyPreset.serializer()))
            assertModelMatchesShape("KeyOffsets", descriptorFields(KeyOffsets.serializer()))
            assertModelMatchesShape("OffsetPoint", descriptorFields(OffsetPoint.serializer()))
            assertModelMatchesShape("KeyRoundCorner", descriptorFields(RoundCorner.serializer()))
            assertModelMatchesShape("KeyShadow", descriptorFields(KeyShadow.serializer()))
            assertModelMatchesShape("KeyFonts", descriptorFields(KeyFonts.serializer()))
            assertModelMatchesShape("KeyBorder", descriptorFields(KeyBorder.serializer()))
            assertModelMatchesShape("ToolBar", descriptorFields(ToolBar.serializer()))
            assertModelMatchesShape("ToolBarButton", descriptorFields(ToolBar.Button.serializer()))
            assertModelMatchesShape("ButtonBackground", descriptorFields(ToolBar.Button.Background.serializer()))
            assertModelMatchesShape("ButtonForeground", descriptorFields(ToolBar.Button.Foreground.serializer()))
            assertModelMatchesShape("CandidatesTool", descriptorFields(CandidatesTool.serializer()))
            assertModelMatchesShape("LiquidKeyboardEntry", descriptorFields(LiquidKeyboard.Keyboard.serializer()))
            assertModelMatchesShape("LiquidKeyItem", descriptorFields(LiquidKeyboard.KeyItem.serializer()))
        }

        "custom TextKeyboard / TextKey field sets match schema" {
            ThemeModelFields.textKeyboardAllowed shouldContainExactlyInAnyOrder shapeFields("TextKeyboard")
            ThemeModelFields.textKeyAllowed shouldContainExactlyInAnyOrder shapeFields("TextKey")
        }

        "model defaults match schema defaults" {
            val general = GeneralStyle()
            general.roundCorner.all shouldBe shapeDefault("StyleRoundCorner", "all")
            general.shadow.radius shouldBe shapeDefault("StyleShadow", "radius")
            general.border.width shouldBe shapeDefault("StyleBorder", "width").toInt()
            general.fonts.key shouldBe shapeDefault("StyleFonts", "key")
            general.fonts.keyLong shouldBe shapeDefault("StyleFonts", "key_long")
            general.fonts.candidate shouldBe shapeDefault("StyleFonts", "candidate")
            general.fonts.clipboardCategory shouldBe shapeDefault("StyleFonts", "clipboard_category")
            general.fonts.sidebar shouldBe shapeDefault("StyleFonts", "sidebar")

            RoundCorner().all shouldBe shapeDefault("KeyRoundCorner", "all")
            KeyShadow().radius shouldBe shapeDefault("KeyShadow", "radius")
            KeyBorder().width shouldBe shapeDefault("KeyBorder", "width").toInt()
            KeyFonts().key shouldBe shapeDefault("KeyFonts", "key")
            OffsetPoint().x shouldBe shapeDefault("OffsetPoint", "x")
            ActionSpec().send shouldBe ""
            ActionSpec().repeatable shouldBe false
            com.carlson.lyraime.data.theme.model.TextKeyboard().sidebarRoundCorner shouldBe
                shapeDefault("TextKeyboard", "sidebar_round_corner")
            Theme().name shouldBe ""
        }

        "generated schema assets and fallback table are in sync" {
            val generatedSchema = File(repoRoot, "app/src/main/builtin-assets/theme/theme_schema.json")
            Json.parseToJsonElement(generatedSchema.readText()) shouldBe Json.parseToJsonElement(schemaFile.readText())

            val fallbackObj = schema.getValue("fallback_colors").jsonObject
            val expectedFallbacks = buildMap<String, String> {
                for ((key, value) in fallbackObj) {
                    put(key, value.jsonPrimitive.contentOrNull.orEmpty())
                }
                val suffixes = schema.getValue("key_color_suffixes").jsonArray.map { it.jsonPrimitive.content }
                for ((id, parentElem) in schema.getValue("key_color_styles").jsonObject) {
                    val parent = parentElem.jsonPrimitive.content
                    for (suffix in suffixes) {
                        put(
                            "${id}_$suffix",
                            if (parent == "default") suffix else "${parent}_$suffix",
                        )
                    }
                }
            }
            ThemeBuiltinFallbacks.colorFallbacks shouldBe expectedFallbacks
            ThemeBuiltinFallbacks.colorFallbacks shouldNotBe emptyMap<String, String>()

            val expectedParents = schema.getValue("key_color_styles").jsonObject.mapValues {
                it.value.jsonPrimitive.content
            }
            ThemeBuiltinKeyStyles.parents shouldBe expectedParents
            expectedParents.size shouldBe 102
            ThemeBuiltinFallbacks.colorFallbacks["q_key_back_color"] shouldBe "top_row_key_back_color"
            ThemeBuiltinFallbacks.colorFallbacks["top_row_key_back_color"] shouldBe "mainkey_key_back_color"
            ThemeBuiltinFallbacks.colorFallbacks["num0_key_text_color"] shouldBe "num_row_key_text_color"
            ThemeBuiltinFallbacks.colorFallbacks["func_key_back_color"] shouldBe "key_back_color"

            val asciiSymbolStyles = listOf(
                "exclam", "quotedbl", "numbersign", "dollar", "percent", "ampersand", "apostrophe",
                "parenleft", "parenright", "asterisk", "plus", "comma", "minus", "period", "slash",
                "colon", "semicolon", "less", "equal", "greater", "question", "at", "bracketleft",
                "backslash", "bracketright", "asciicircum", "underscore", "grave", "braceleft", "bar",
                "braceright", "asciitilde",
            )
            val suffixes = listOf(
                "key_back_color",
                "key_text_color",
                "key_symbol_color",
                "key_border_color",
                "hilited_key_back_color",
                "hilited_key_text_color",
                "hilited_key_symbol_color",
            )
            for (symbol in asciiSymbolStyles) {
                ThemeBuiltinKeyStyles.parents[symbol] shouldBe "func"
                for (suffix in suffixes) {
                    ThemeBuiltinFallbacks.colorFallbacks["${symbol}_$suffix"] shouldBe "func_$suffix"
                }
            }
        }

        "generated LuaLS stubs document all schema shapes and new types" {
            val dsl = File(repoRoot, "doc/theme-dsl.lua").readText()
            for (shapeName in shapes.keys) {
                dsl.contains("---@class $shapeName") shouldBe true
            }
            dsl.contains("---@alias Palette table<string, string>") shouldBe true
            dsl.contains("---@class SchemeColors") shouldBe true
            dsl.contains("---@field back_color Color") shouldBe true
            dsl.contains("---@field key_back_color? Color") shouldBe true
            dsl.contains("---@field colors? SchemeColors") shouldBe true
            dsl.contains("---@field palettes? Palettes") shouldBe true
            dsl.contains("---@field keyboard_order? string[]") shouldBe false
            dsl.contains("---@field auto_caps? boolean") shouldBe false
            dsl.contains("---@field q_key_back_color? Color") shouldBe true
            dsl.contains("---@field func_key_back_color? Color") shouldBe true
            dsl.contains("---@field enter_key_back_color? Color") shouldBe true
            (dsl.contains("---@field light_scheme?") shouldBe false)
            (dsl.contains("---@field dark_scheme?") shouldBe false)
            dsl.contains("function action(t) return t end") shouldBe true
            dsl.contains("function key(t) return t end") shouldBe true
        }
    })

private fun String.toSnakeCase(): String = buildString {
    for ((index, ch) in this@toSnakeCase.withIndex()) {
        if (ch.isUpperCase()) {
            if (index > 0) append('_')
            append(ch.lowercaseChar())
        } else {
            append(ch)
        }
    }
}
