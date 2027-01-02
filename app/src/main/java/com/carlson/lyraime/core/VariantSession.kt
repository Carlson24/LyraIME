/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.core

enum class VariantTargetKind(val value: Int) {
    Result(1),
    Pending(2),
    Component(3),
    ;

    companion object {
        fun fromValue(value: Int): VariantTargetKind? = entries.firstOrNull { it.value == value }
    }
}

data class VariantComponentTarget(
    val index: Int,
    val codePoint: Int,
)

data class VariantSession(
    val requestId: Long,
    val kind: VariantTargetKind,
    val baseCodePoint: Int,
    val targetIndex: Int,
    val components: List<VariantComponentTarget>,
    val variants: List<Int>,
) {
    fun glyph(codePoint: Int): String = String(Character.toChars(codePoint))
}

internal fun parseVariantSession(raw: String): VariantSession? {
    if (raw.isBlank()) return null
    val fields = raw.split('|')
    if (fields.size != 6) return null
    val requestId = fields[0].toLongOrNull() ?: return null
    val kind = VariantTargetKind.fromValue(fields[1].toIntOrNull() ?: return null) ?: return null
    val base = fields[2].toIntOrNull() ?: return null
    val targetIndex = fields[3].toIntOrNull() ?: -1
    val components =
        fields[4]
            .takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapNotNull { item ->
                val parts = item.split(':')
                val index = parts.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                val cp = parts.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
                VariantComponentTarget(index, cp)
            }.orEmpty()
    val variants =
        fields[5]
            .takeIf { it.isNotEmpty() }
            ?.split(',')
            ?.mapNotNull { it.toIntOrNull() }
            .orEmpty()
    return VariantSession(requestId, kind, base, targetIndex, components, variants)
}
