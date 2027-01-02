/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import android.os.Parcelable
import com.carlson.lyraime.data.theme.themeJsonFormat
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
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
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

@Parcelize
@Serializable(with = ActionValueSerializer::class)
sealed class ActionValue : Parcelable {
    data class Direct(val token: String) : ActionValue()

    data class Spec(val spec: ActionSpec) : ActionValue()

    companion object {
        fun direct(token: String): ActionValue = Direct(token)
    }
}

val ActionValue.isBlank: Boolean
    get() = this is ActionValue.Direct && token.isEmpty()

@Parcelize
@Serializable
data class ActionSpec(
    val send: String = "",
    val command: String = "",
    val option: String = "",
    val select: String = "",
    val toggle: String = "",
    val commit: String = "",
    val text: String = "",
    val sequence: List<ActionValue> = emptyList(),
    @Serializable(with = LabelSpecSerializer::class)
    val label: List<TextKeyboard.LabelSegment> = emptyList(),
    @Serializable(with = LabelSpecSerializer::class)
    val asciiLabel: List<TextKeyboard.LabelSegment> = emptyList(),
    val popupLabel: String = "",
    val preview: String? = null,
    val shiftLock: String = "",
    val states: List<String> = emptyList(),
    val sticky: Boolean = false,
    val repeatable: Boolean = false,
    val slideCursor: Boolean = false,
    val slideDelete: Boolean = false,
    val functional: Boolean = false,
) : Parcelable

object ActionValueSerializer : KSerializer<ActionValue> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("ActionValue", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): ActionValue {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw SerializationException("ActionValue can only be decoded from JSON")
        return when (val element = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> {
                if (!element.isString) {
                    throw SerializationException("ActionValue string expected, got: $element")
                }
                ActionValue.Direct(element.content)
            }

            is JsonObject -> {
                if (element.containsKey("\$ref")) {
                    throw SerializationException("Unresolved \$ref in ActionValue: $element")
                }
                ActionValue.Spec(
                    jsonDecoder.json.decodeFromJsonElement(ActionSpec.serializer(), element),
                )
            }

            else -> throw SerializationException("ActionValue must be a string or ActionSpec object, got: $element")
        }
    }

    override fun serialize(encoder: Encoder, value: ActionValue) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw SerializationException("ActionValue can only be encoded to JSON")
        val element: JsonElement = when (value) {
            is ActionValue.Direct -> JsonPrimitive(value.token)
            is ActionValue.Spec -> jsonEncoder.json.encodeToJsonElement(ActionSpec.serializer(), value.spec)
        }
        jsonEncoder.encodeJsonElement(element)
    }
}

/** Decodes a JSON array of action values. */
fun decodeActionValueList(element: JsonElement?): List<ActionValue> = when (element) {
    null -> emptyList()
    is JsonArray -> element.map { themeJsonFormat.decodeFromJsonElement(ActionValueSerializer, it) }
    else -> throw SerializationException("Expected an array of action values, got: $element")
}
