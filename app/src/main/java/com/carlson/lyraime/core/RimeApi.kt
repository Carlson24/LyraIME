/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.core

import kotlinx.coroutines.flow.SharedFlow

interface RimeApi {
    val messageFlow: SharedFlow<RimeMessage<*>>

    val isReady: Boolean

    val schemaCached: RimeSchema

    val statusCached: StatusProto

    val compositionCached: CompositionProto

    val hasMenu: Boolean

    val paging: Boolean

    suspend fun isEmpty(): Boolean

    suspend fun deploy()

    suspend fun switchPackage(packageId: String): Boolean

    suspend fun updateConfig()

    suspend fun syncUserData(): Boolean

    suspend fun processKey(
        value: Int,
        modifiers: UInt = 0u,
        isVirtual: Boolean = true,
    ): Boolean

    suspend fun processKey(
        value: KeyValue,
        modifiers: KeyModifiers,
        isVirtual: Boolean = true,
    ): Boolean

    suspend fun simulateKeySequence(
        sequence: String,
    ): Boolean

    suspend fun selectCandidate(idx: Int, global: Boolean): Boolean

    suspend fun highlightCandidate(idx: Int, global: Boolean): Boolean

    suspend fun deleteCandidate(idx: Int, global: Boolean): Boolean

    suspend fun changeCandidatePage(backward: Boolean): Boolean

    suspend fun moveCursorPos(position: Int)

    suspend fun availableSchemata(): Array<SchemaItem>

    suspend fun enabledSchemata(): Array<SchemaItem>

    suspend fun setEnabledSchemata(schemaIds: Array<String>): Boolean

    suspend fun selectedSchemata(): Array<SchemaItem>

    suspend fun selectedSchemaId(): String

    suspend fun selectSchema(schemaId: String): Boolean

    suspend fun selectSchemaCrossPackage(schemaId: String): Boolean

    suspend fun currentSchema(): RimeSchema

    /**
     * Commit the current composition, optionally appending [appendText] to the committed text.
     * If there is no composition, [appendText] is committed on its own.
     */
    suspend fun commitComposition(appendText: String? = null): Boolean

    suspend fun clearComposition()

    /** 当前 O 模式会话是否可以对选中候选查询异体字。 */
    suspend fun canShowVariantAction(): Boolean

    /** 建立一次异体字替换请求；componentIndex < 0 表示当前选中候选。 */
    suspend fun beginVariantSession(componentIndex: Int = -1): VariantSession?

    /** 确认替换。只改变 O 模式状态，不会直接上屏。 */
    suspend fun applyVariantSession(requestId: Long, codePoint: Int): Boolean

    suspend fun cancelVariantSession(requestId: Long)

    suspend fun getCaretPos(): Int

    suspend fun getRawInput(): String

    suspend fun setRawInput(input: String): Boolean

    suspend fun setRuntimeOption(
        option: String,
        value: Boolean,
    )

    suspend fun getRuntimeOption(option: String): Boolean

    suspend fun setRuntimeProperty(
        key: String,
        value: String,
    )

    suspend fun setNullInputType(value: Boolean)

    suspend fun getCandidates(
        startIndex: Int,
        limit: Int,
    ): Array<CandidateProto>

    suspend fun setCandidatePagingMode(enabled: Boolean)

    /**
     * Returns the native syllable-graph choices for the current composition.
     * Returns null when the `disambiguation` module is unavailable, the current
     * schema does not enable `disambiguation_processor`, or there are no
     * choices for the current position.
     */
    suspend fun getSyllableGraphChoices(): SyllableGraphChoices?

    suspend fun selectSyllableGraphChoice(
        revision: Long,
        index: Int,
    ): Boolean

    suspend fun undoSyllableGraphChoice(): Boolean

    suspend fun clearSyllableGraphChoices(): Boolean
}
