/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.theme.model

import android.os.Parcelable
import com.osfans.trime.data.theme.themeJsonFormat
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Parcelize
@Serializable
data class KeyboardRow(
    val height: Float = 0f,
    val split: Boolean = false,
    val keys: List<TextKeyboard.TextKey>,
) : Parcelable {
    fun isStructurallyIdenticalTo(other: KeyboardRow): Boolean {
        if (keys.size != other.keys.size) return false
        for (i in keys.indices) {
            val k1 = keys[i]
            val k2 = other.keys[i]
            if (k1.width != k2.width) return false
            if (k1.spacer != k2.spacer) return false
        }
        return true
    }
}

@Parcelize
@Serializable(with = TextKeyboardSerializer::class)
data class TextKeyboard(
    val name: String = "",
    val author: String = "",
    val keyboardHeight: Int = 0,
    val keyboardHeightLand: Int = 0,
    val autoHeightIndex: Int = -1,
    val horizontalGap: Int = 0,
    val verticalGap: Int = 0,
    val offset: KeyOffsets = KeyOffsets(),
    val roundCorner: RoundCorner = RoundCorner(),
    val shadow: KeyShadow = KeyShadow(),
    val border: KeyBorder = KeyBorder(),
    val asciiMode: Boolean = true,
    val resetAsciiMode: Boolean = false,
    val labelTransform: LabelTransform = LabelTransform.NONE,
    val lock: Boolean = false,
    val asciiKeyboard: String = "",
    val landscapeKeyboard: String = "",
    val keyXlit: String = "",
    val soundTheme: String = "",
    val landscapeSplitPercent: Int = 0,
    val importPreset: String = "",
    val navbar: Boolean = false,
    val sidebarMode: Boolean = false,
    val sidebarLayout: String = "",
    val sidebarLayoutConfig: SidebarLayoutConfig? = null,
    val keyboardPaddingTop: Int = 0,
    val sidebarWidth: Float = 0.15f,
    val sidebarPosition: String = "left",
    val sidebarSpanRows: Int = 3,
    val sidebarShowItems: Int = 4,
    val sidebarTextSize: Float = 0f,
    val sidebarSymbols: List<String> = emptyList(),
    val dynamicMode: Boolean = false,
    val dynamicOriginal: String = "",
    val rows: List<KeyboardRow> = emptyList(),
) : Parcelable {
    init {
        KeyXlitMapping.validate(keyXlit)
        require(
            roundCorner.topLeft == null &&
                roundCorner.topRight == null &&
                roundCorner.bottomLeft == null &&
                roundCorner.bottomRight == null,
        ) { "keyboard.round_corner only allows 'all'" }
    }

    fun isStructurallyIdenticalTo(other: TextKeyboard): Boolean {
        if (this === other) return true
        if (keyboardHeight != other.keyboardHeight) return false
        if (keyboardHeightLand != other.keyboardHeightLand) return false
        if (horizontalGap != other.horizontalGap) return false
        if (verticalGap != other.verticalGap) return false
        if (keyboardPaddingTop != other.keyboardPaddingTop) return false
        if (keyXlit != other.keyXlit) return false
        if (landscapeSplitPercent != other.landscapeSplitPercent) return false
        if (offset != other.offset) return false
        if (roundCorner != other.roundCorner) return false
        if (shadow != other.shadow) return false
        if (border != other.border) return false
        if (sidebarMode != other.sidebarMode) return false
        if (sidebarLayout != other.sidebarLayout) return false
        if (sidebarLayoutConfig != other.sidebarLayoutConfig) return false
        if (sidebarTextSize != other.sidebarTextSize) return false
        if (dynamicMode != other.dynamicMode) return false
        if (rows.size != other.rows.size) return false
        for (i in rows.indices) {
            val r1 = rows[i]
            val r2 = other.rows[i]
            if (r1.height != r2.height) return false
            if (r1.split != r2.split) return false
            if (!r1.isStructurallyIdenticalTo(r2)) return false
        }
        return true
    }

    @Serializable
    enum class LabelTransform {
        NONE,
        UPPERCASE,
    }

    @Serializable
    enum class Align {
        LEFT,
        CENTER,
        RIGHT,
        JUSTIFY,
    }

    @Serializable
    enum class VerticalAlign {
        TOP,
        CENTER,
        BOTTOM,
        JUSTIFY,
    }

    @Parcelize
    @Serializable
    data class LabelSegment(
        val text: String = "",
        val bold: Boolean = false,
        val color: String? = null,
        val scale: Float? = null,
        val align: Align? = null,
        val valign: VerticalAlign? = null,
    ) : Parcelable

    @Parcelize
    @Serializable(with = TextKeySerializer::class)
    data class TextKey(
        val width: Float = 0f,
        val spacer: Boolean = false,
        val style: String = "default",
        val label: List<LabelSegment> = emptyList(),
        val asciiLabel: List<LabelSegment> = emptyList(),
        val labelSymbol: List<LabelSegment> = emptyList(),
        val hint: List<LabelSegment> = emptyList(),
        val actions: KeyActions = KeyActions(),
        val offset: KeyOffsets = KeyOffsets(),
        val roundCorner: RoundCorner = RoundCorner(),
        val shadow: KeyShadow = KeyShadow(),
        val fonts: KeyFonts = KeyFonts(),
        val border: KeyBorder = KeyBorder(),
        val sendBindings: Boolean = true,
        val keyTextColor: String = "",
        val keyBackColor: String = "",
        val keySymbolColor: String = "",
        @kotlinx.serialization.SerialName("hilited_key_text_color")
        val hlKeyTextColor: String = "",
        @kotlinx.serialization.SerialName("hilited_key_back_color")
        val hlKeyBackColor: String = "",
        @kotlinx.serialization.SerialName("hilited_key_symbol_color")
        val hlKeySymbolColor: String = "",
        val popup: List<ActionValue> = emptyList(),
        val dynamic: String = "",
    ) : Parcelable
}

internal object ThemeModelFields {
    val textKeyLegacy = mapOf(
        "click" to "use actions.click",
        "long_click" to "use actions.long_click",
        "double_click" to "use actions.double_click",
        "swipe_up" to "use actions.swipe.up",
        "swipe_down" to "use actions.swipe.down",
        "swipe_left" to "use actions.swipe.left",
        "swipe_right" to "use actions.swipe.right",
        "composing" to "use actions.state.composing",
        "has_menu" to "use actions.state.has_menu",
        "paging" to "use actions.state.paging",
        "ascii" to "use actions.state.ascii",
        "combo" to "use actions.combo",
        "extra" to "use actions.extra",
        "lazy_double_click" to "lazy_double_click has been removed; use double_click",
        "key_text_offset_x" to "use offset.text.x",
        "key_text_offset_y" to "use offset.text.y",
        "key_symbol_offset_x" to "use offset.symbol.x",
        "key_symbol_offset_y" to "use offset.symbol.y",
        "key_hint_offset_x" to "use offset.hint.x",
        "key_hint_offset_y" to "use offset.hint.y",
        "key_press_offset_x" to "use offset.press.x",
        "key_press_offset_y" to "use offset.press.y",
        "round_corner_top_left" to "use round_corner.top_left",
        "round_corner_top_right" to "use round_corner.top_right",
        "round_corner_bottom_left" to "use round_corner.bottom_left",
        "round_corner_bottom_right" to "use round_corner.bottom_right",
        "key_border" to "use border.width",
        "key_border_color" to "use border.color",
        "key_text_size" to "use fonts.key",
        "symbol_text_size" to "use fonts.symbol",
        "hint_text_size" to "use fonts.hint",
        "key_shadow_radius" to "use shadow.radius",
        "key_shadow_direction" to "use shadow.direction",
    )

    val textKeyAllowed = setOf(
        "width", "spacer", "style", "label", "ascii_label", "label_symbol", "hint",
        "actions", "offset", "round_corner", "shadow", "fonts", "border",
        "send_bindings", "key_text_color", "key_back_color", "key_symbol_color",
        "hilited_key_text_color", "hilited_key_back_color", "hilited_key_symbol_color",
        "popup", "dynamic",
    )

    val textKeyboardLegacy = mapOf(
        "key_border" to "use border.width",
        "key_border_color" to "use border.color",
        "key_text_offset_x" to "use offset.text.x",
        "key_text_offset_y" to "use offset.text.y",
        "key_symbol_offset_x" to "use offset.symbol.x",
        "key_symbol_offset_y" to "use offset.symbol.y",
        "key_hint_offset_x" to "use offset.hint.x",
        "key_hint_offset_y" to "use offset.hint.y",
        "key_press_offset_x" to "use offset.press.x",
        "key_press_offset_y" to "use offset.press.y",
        "key_shadow_radius" to "use shadow.radius",
        "key_shadow_direction" to "use shadow.direction",
        "round_corner_top_left" to "round_corner corners are only allowed on keys",
        "round_corner_top_right" to "round_corner corners are only allowed on keys",
        "round_corner_bottom_left" to "round_corner corners are only allowed on keys",
        "round_corner_bottom_right" to "round_corner corners are only allowed on keys",
    )

    val textKeyboardAllowed = setOf(
        "name", "author", "keyboard_height", "keyboard_height_land", "auto_height_index",
        "horizontal_gap", "vertical_gap", "offset", "round_corner", "shadow", "border",
        "ascii_mode", "reset_ascii_mode", "label_transform", "lock", "ascii_keyboard",
        "landscape_keyboard", "key_xlit", "sound_theme", "landscape_split_percent",
        "import_preset", "navbar", "sidebar_mode", "sidebar_layout", "keyboard_padding_top",
        "sidebar_width", "sidebar_position", "sidebar_span_rows", "sidebar_show_items",
        "sidebar_text_size", "sidebar_symbols", "dynamic_mode", "dynamic_original", "rows",
    )

    fun checkAllowedKeys(
        obj: JsonObject,
        allowed: Set<String>,
        legacy: Map<String, String>,
        path: String,
    ) {
        for (key in obj.keys) {
            if (key in allowed) continue
            val hint = legacy[key]
            if (hint != null) {
                throw IllegalArgumentException("$path: field '$key' is not supported; $hint")
            }
            throw IllegalArgumentException("$path: unknown field '$key'")
        }
    }
}

internal object TextKeySerializer : KSerializer<TextKeyboard.TextKey> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("TextKey", PrimitiveKind.STRING)

    private fun str(obj: JsonObject, key: String, default: String = ""): String = obj[key]?.jsonPrimitive?.contentOrNull ?: default

    private fun flt(obj: JsonObject, key: String, default: Float = 0f): Float = obj[key]?.jsonPrimitive?.float ?: default

    private fun bool(obj: JsonObject, key: String, default: Boolean = false): Boolean = obj[key]?.jsonPrimitive?.boolean ?: default

    internal fun parseStringOrList(obj: JsonObject, key: String): List<String>? {
        val el = obj[key] ?: return null
        return when (el) {
            is JsonPrimitive -> {
                val v = el.contentOrNull
                if (!v.isNullOrEmpty()) listOf(v) else null
            }

            is JsonArray -> el.mapNotNull { it.jsonPrimitive.contentOrNull }.takeIf { it.isNotEmpty() }

            else -> null
        }
    }

    private fun labelSegments(obj: JsonObject, key: String): List<TextKeyboard.LabelSegment> = LabelSpecParser.parseElement(obj[key], key, allowString = true)

    private fun labelSegmentsToJson(segs: List<TextKeyboard.LabelSegment>): JsonElement = LabelSpecParser.toJson(segs)

    override fun serialize(encoder: Encoder, value: TextKeyboard.TextKey) {
        val jsonEncoder = encoder as JsonEncoder
        jsonEncoder.encodeJsonElement(serializeKey(value))
    }

    internal fun serializeKey(value: TextKeyboard.TextKey): JsonObject {
        val map = linkedMapOf<String, JsonElement>()
        map["width"] = JsonPrimitive(value.width)
        map["spacer"] = JsonPrimitive(value.spacer)
        map["style"] = JsonPrimitive(value.style)
        map["label"] = labelSegmentsToJson(value.label)
        map["ascii_label"] = labelSegmentsToJson(value.asciiLabel)
        map["label_symbol"] = labelSegmentsToJson(value.labelSymbol)
        map["hint"] = labelSegmentsToJson(value.hint)
        map["actions"] = themeJsonFormat.encodeToJsonElement(KeyActions.serializer(), value.actions)
        map["offset"] = themeJsonFormat.encodeToJsonElement(KeyOffsets.serializer(), value.offset)
        map["round_corner"] = themeJsonFormat.encodeToJsonElement(RoundCorner.serializer(), value.roundCorner)
        map["shadow"] = themeJsonFormat.encodeToJsonElement(KeyShadow.serializer(), value.shadow)
        map["fonts"] = themeJsonFormat.encodeToJsonElement(KeyFonts.serializer(), value.fonts)
        map["border"] = themeJsonFormat.encodeToJsonElement(KeyBorder.serializer(), value.border)
        map["send_bindings"] = JsonPrimitive(value.sendBindings)
        map["key_text_color"] = JsonPrimitive(value.keyTextColor)
        map["key_back_color"] = JsonPrimitive(value.keyBackColor)
        map["key_symbol_color"] = JsonPrimitive(value.keySymbolColor)
        map["hilited_key_text_color"] = JsonPrimitive(value.hlKeyTextColor)
        map["hilited_key_back_color"] = JsonPrimitive(value.hlKeyBackColor)
        map["hilited_key_symbol_color"] = JsonPrimitive(value.hlKeySymbolColor)
        map["popup"] = JsonArray(
            value.popup.map { action ->
                themeJsonFormat.encodeToJsonElement(ActionValueSerializer, action)
            },
        )
        map["dynamic"] = JsonPrimitive(value.dynamic)
        return JsonObject(map)
    }

    override fun deserialize(decoder: Decoder): TextKeyboard.TextKey {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject
        return deserializeKey(obj)
    }

    internal fun deserializeKey(obj: JsonObject, path: String = "key"): TextKeyboard.TextKey {
        ThemeModelFields.checkAllowedKeys(
            obj,
            ThemeModelFields.textKeyAllowed,
            ThemeModelFields.textKeyLegacy,
            path,
        )

        return TextKeyboard.TextKey(
            width = flt(obj, "width"),
            spacer = bool(obj, "spacer"),
            style = str(obj, "style", "default").ifEmpty { "default" },
            label = labelSegments(obj, "label"),
            asciiLabel = labelSegments(obj, "ascii_label"),
            labelSymbol = labelSegments(obj, "label_symbol"),
            hint = labelSegments(obj, "hint"),
            actions = obj["actions"]?.let { themeJsonFormat.decodeFromJsonElement(KeyActions.serializer(), it) }
                ?: KeyActions(),
            offset = obj["offset"]?.let { themeJsonFormat.decodeFromJsonElement(KeyOffsets.serializer(), it) }
                ?: KeyOffsets(),
            roundCorner = obj["round_corner"]?.let { themeJsonFormat.decodeFromJsonElement(RoundCorner.serializer(), it) }
                ?: RoundCorner(),
            shadow = obj["shadow"]?.let { themeJsonFormat.decodeFromJsonElement(KeyShadow.serializer(), it) }
                ?: KeyShadow(),
            fonts = obj["fonts"]?.let { themeJsonFormat.decodeFromJsonElement(KeyFonts.serializer(), it) }
                ?: KeyFonts(),
            border = obj["border"]?.let { themeJsonFormat.decodeFromJsonElement(KeyBorder.serializer(), it) }
                ?: KeyBorder(),
            sendBindings = bool(obj, "send_bindings", true),
            keyTextColor = str(obj, "key_text_color"),
            keyBackColor = str(obj, "key_back_color"),
            keySymbolColor = str(obj, "key_symbol_color"),
            hlKeyTextColor = str(obj, "hilited_key_text_color"),
            hlKeyBackColor = str(obj, "hilited_key_back_color"),
            hlKeySymbolColor = str(obj, "hilited_key_symbol_color"),
            popup = decodeActionValueList(obj["popup"]),
            dynamic = str(obj, "dynamic"),
        )
    }
}

internal object TextKeyboardSerializer : KSerializer<TextKeyboard> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("TextKeyboard", PrimitiveKind.STRING)

    private fun str(obj: JsonObject, key: String, default: String = ""): String = obj[key]?.jsonPrimitive?.contentOrNull ?: default

    private fun flt(obj: JsonObject, key: String, default: Float = 0f): Float = obj[key]?.jsonPrimitive?.float ?: default

    private fun int(obj: JsonObject, key: String, default: Int = 0): Int = obj[key]?.jsonPrimitive?.int ?: default

    private fun bool(obj: JsonObject, key: String, default: Boolean = false): Boolean = obj[key]?.jsonPrimitive?.boolean ?: default

    private fun strList(obj: JsonObject, key: String): List<String> = obj[key]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()

    private fun strMap(obj: JsonObject, key: String): Map<String, String> {
        val map = obj[key] as? JsonObject ?: return emptyMap()
        return map.mapNotNull { (k, v) ->
            val primitive = v as? JsonPrimitive ?: return@mapNotNull null
            val value = primitive.contentOrNull ?: return@mapNotNull null
            k to value
        }.toMap()
    }

    private fun parseSidebarLayoutConfig(obj: JsonObject): SidebarLayoutConfig {
        val keys =
            when (val keysEl = obj["keys"]) {
                is JsonPrimitive -> keysEl.contentOrNull.orEmpty()
                else -> ""
            }
        var schemeName = ""
        var initials = emptyMap<String, String>()
        var finals = emptyMap<String, String>()
        var zeroInitials = emptyMap<String, String>()
        var zeroInitialAlts = emptyMap<String, String>()
        when (val schemeEl = obj["scheme"]) {
            is JsonPrimitive -> schemeName = schemeEl.contentOrNull.orEmpty()

            is JsonObject -> {
                initials = strMap(schemeEl, "initials")
                finals = strMap(schemeEl, "finals")
                zeroInitials = strMap(schemeEl, "zero_initials")
                zeroInitialAlts = strMap(schemeEl, "zero_initial_alts")
            }

            else -> {}
        }
        return SidebarLayoutConfig(
            keys = keys,
            scheme = schemeName,
            initials = initials,
            finals = finals,
            zeroInitials = zeroInitials,
            zeroInitialAlts = zeroInitialAlts,
            segmentAlias = bool(obj, "segment_alias", false),
        )
    }

    private fun stringMapToJson(map: Map<String, String>): JsonObject = JsonObject(map.mapValues { (_, value) -> JsonPrimitive(value) })

    private fun sidebarLayoutConfigToJson(config: SidebarLayoutConfig): JsonObject {
        val map = linkedMapOf<String, JsonElement>()
        if (config.keys.isNotEmpty()) map["keys"] = JsonPrimitive(config.keys)
        if (config.scheme.isNotEmpty()) {
            map["scheme"] = JsonPrimitive(config.scheme)
        } else if (
            config.initials.isNotEmpty() ||
            config.finals.isNotEmpty() ||
            config.zeroInitials.isNotEmpty() ||
            config.zeroInitialAlts.isNotEmpty()
        ) {
            val scheme = linkedMapOf<String, JsonElement>()
            if (config.initials.isNotEmpty()) scheme["initials"] = stringMapToJson(config.initials)
            if (config.finals.isNotEmpty()) scheme["finals"] = stringMapToJson(config.finals)
            if (config.zeroInitials.isNotEmpty()) scheme["zero_initials"] = stringMapToJson(config.zeroInitials)
            if (config.zeroInitialAlts.isNotEmpty()) scheme["zero_initial_alts"] = stringMapToJson(config.zeroInitialAlts)
            map["scheme"] = JsonObject(scheme)
        }
        if (config.segmentAlias) map["segment_alias"] = JsonPrimitive(true)
        return JsonObject(map)
    }

    override fun serialize(encoder: Encoder, value: TextKeyboard) {
        val jsonEncoder = encoder as JsonEncoder
        val map = linkedMapOf<String, JsonElement>()
        map["name"] = JsonPrimitive(value.name)
        map["author"] = JsonPrimitive(value.author)
        map["keyboard_height"] = JsonPrimitive(value.keyboardHeight)
        map["keyboard_height_land"] = JsonPrimitive(value.keyboardHeightLand)
        map["auto_height_index"] = JsonPrimitive(value.autoHeightIndex)
        map["horizontal_gap"] = JsonPrimitive(value.horizontalGap)
        map["vertical_gap"] = JsonPrimitive(value.verticalGap)
        map["offset"] = themeJsonFormat.encodeToJsonElement(KeyOffsets.serializer(), value.offset)
        map["round_corner"] = themeJsonFormat.encodeToJsonElement(RoundCorner.serializer(), value.roundCorner)
        map["shadow"] = themeJsonFormat.encodeToJsonElement(KeyShadow.serializer(), value.shadow)
        map["border"] = themeJsonFormat.encodeToJsonElement(KeyBorder.serializer(), value.border)
        map["ascii_mode"] = JsonPrimitive(value.asciiMode)
        map["reset_ascii_mode"] = JsonPrimitive(value.resetAsciiMode)
        map["label_transform"] = JsonPrimitive(value.labelTransform.name.lowercase())
        map["lock"] = JsonPrimitive(value.lock)
        map["ascii_keyboard"] = JsonPrimitive(value.asciiKeyboard)
        map["landscape_keyboard"] = JsonPrimitive(value.landscapeKeyboard)
        map["key_xlit"] = JsonPrimitive(value.keyXlit)
        map["sound_theme"] = JsonPrimitive(value.soundTheme)
        map["landscape_split_percent"] = JsonPrimitive(value.landscapeSplitPercent)
        map["import_preset"] = JsonPrimitive(value.importPreset)
        map["navbar"] = JsonPrimitive(value.navbar)
        map["sidebar_mode"] = JsonPrimitive(value.sidebarMode)
        map["sidebar_layout"] =
            value.sidebarLayoutConfig?.let { sidebarLayoutConfigToJson(it) }
                ?: JsonPrimitive(value.sidebarLayout)
        map["keyboard_padding_top"] = JsonPrimitive(value.keyboardPaddingTop)
        map["sidebar_width"] = JsonPrimitive(value.sidebarWidth)
        map["sidebar_position"] = JsonPrimitive(value.sidebarPosition)
        map["sidebar_span_rows"] = JsonPrimitive(value.sidebarSpanRows)
        map["sidebar_show_items"] = JsonPrimitive(value.sidebarShowItems)
        map["sidebar_text_size"] = JsonPrimitive(value.sidebarTextSize)
        map["sidebar_symbols"] = JsonArray(value.sidebarSymbols.map { JsonPrimitive(it) })
        map["dynamic_mode"] = JsonPrimitive(value.dynamicMode)
        map["dynamic_original"] = JsonPrimitive(value.dynamicOriginal)
        map["rows"] = JsonArray(
            value.rows.map { row ->
                JsonObject(
                    buildMap {
                        put("height", JsonPrimitive(row.height))
                        put("split", JsonPrimitive(row.split))
                        put("keys", JsonArray(row.keys.map { TextKeySerializer.serializeKey(it) }))
                    },
                )
            },
        )
        jsonEncoder.encodeJsonElement(JsonObject(map))
    }

    override fun deserialize(decoder: Decoder): TextKeyboard {
        val jsonDecoder = decoder as JsonDecoder
        val obj = jsonDecoder.decodeJsonElement().jsonObject

        ThemeModelFields.checkAllowedKeys(
            obj,
            ThemeModelFields.textKeyboardAllowed,
            ThemeModelFields.textKeyboardLegacy,
            "keyboard",
        )

        val rowsArr = obj["rows"]?.jsonArray
        val rows = if (rowsArr != null) {
            rowsArr.mapIndexed { rowIdx, rowEl ->
                val rowObj = rowEl.jsonObject
                val keysArr = rowObj["keys"]?.jsonArray
                val keys = if (keysArr != null) {
                    keysArr.mapIndexed { keyIdx, keyEl ->
                        try {
                            TextKeySerializer.deserializeKey(
                                keyEl.jsonObject,
                                "keyboard.rows[$rowIdx].keys[$keyIdx]",
                            )
                        } catch (e: Exception) {
                            throw IllegalArgumentException(
                                "${e.message}\nFailed to deserialize key at row $rowIdx, key $keyIdx: $keyEl",
                                e,
                            )
                        }
                    }
                } else {
                    emptyList<TextKeyboard.TextKey>()
                }
                KeyboardRow(
                    height = flt(rowObj, "height"),
                    split = bool(rowObj, "split"),
                    keys = keys,
                )
            }
        } else {
            emptyList<KeyboardRow>()
        }

        val sidebarLayoutEl = obj["sidebar_layout"]
        val sidebarLayout =
            if (sidebarLayoutEl is JsonPrimitive) sidebarLayoutEl.contentOrNull.orEmpty() else ""
        val sidebarLayoutConfig =
            if (sidebarLayoutEl is JsonObject) parseSidebarLayoutConfig(sidebarLayoutEl) else null

        return TextKeyboard(
            name = str(obj, "name"),
            author = str(obj, "author"),
            keyboardHeight = int(obj, "keyboard_height"),
            keyboardHeightLand = int(obj, "keyboard_height_land"),
            autoHeightIndex = int(obj, "auto_height_index", -1),
            horizontalGap = int(obj, "horizontal_gap"),
            verticalGap = int(obj, "vertical_gap"),
            offset = obj["offset"]?.let { themeJsonFormat.decodeFromJsonElement(KeyOffsets.serializer(), it) }
                ?: KeyOffsets(),
            roundCorner = obj["round_corner"]?.let { themeJsonFormat.decodeFromJsonElement(RoundCorner.serializer(), it) }
                ?: RoundCorner(),
            shadow = obj["shadow"]?.let { themeJsonFormat.decodeFromJsonElement(KeyShadow.serializer(), it) }
                ?: KeyShadow(),
            border = obj["border"]?.let { themeJsonFormat.decodeFromJsonElement(KeyBorder.serializer(), it) }
                ?: KeyBorder(),
            asciiMode = bool(obj, "ascii_mode", true),
            resetAsciiMode = bool(obj, "reset_ascii_mode"),
            labelTransform = str(obj, "label_transform", "none").let {
                TextKeyboard.LabelTransform.valueOf(it.uppercase())
            },
            lock = bool(obj, "lock"),
            asciiKeyboard = str(obj, "ascii_keyboard"),
            landscapeKeyboard = str(obj, "landscape_keyboard"),
            keyXlit = str(obj, "key_xlit"),
            soundTheme = str(obj, "sound_theme"),
            landscapeSplitPercent = int(obj, "landscape_split_percent"),
            importPreset = str(obj, "import_preset"),
            navbar = bool(obj, "navbar"),
            sidebarMode = bool(obj, "sidebar_mode"),
            sidebarLayout = sidebarLayout,
            sidebarLayoutConfig = sidebarLayoutConfig,
            keyboardPaddingTop = int(obj, "keyboard_padding_top"),
            sidebarWidth = flt(obj, "sidebar_width", 0.15f),
            sidebarPosition = str(obj, "sidebar_position", "left"),
            sidebarSpanRows = int(obj, "sidebar_span_rows", 3),
            sidebarShowItems = int(obj, "sidebar_show_items", 4),
            sidebarTextSize = flt(obj, "sidebar_text_size"),
            sidebarSymbols = strList(obj, "sidebar_symbols"),
            dynamicMode = bool(obj, "dynamic_mode"),
            dynamicOriginal = str(obj, "dynamic_original"),
            rows = rows,
        )
    }
}
