/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.sidebar

import android.view.KeyEvent
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.core.SyllableGraphChoice
import com.carlson.lyraime.core.SyllableGraphChoices
import com.carlson.lyraime.daemon.RimeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class SidebarInputController(
    private val rime: RimeSession,
    private val layout: SidebarLayout,
) {
    data class PinYinToken(
        val pos: Int,
        val raw: String,
        val pinYin: String,
        val display: String = pinYin,
        val nativeRevision: Long? = null,
        val nativeIndex: Int = -1,
    ) {
        internal val isNative: Boolean
            get() = nativeRevision != null && nativeIndex >= 0
    }

    enum class Behavior {
        NONE,
        NORMAL,
        SEGMENT,
        SELECT_PINYIN,
        SELECT_CANDIDATE,
        PASSTHROUGH,
    }

    private val inputQueue = ArrayDeque<String>()
    private val selectedQueue = ArrayDeque<PinYinToken>()
    private val behaviorQueue = ArrayDeque<Behavior>()

    var onCandidatesChanged: ((List<PinYinToken>) -> Unit)? = null

    private var cachedInputString = ""
    private var expectedRaw = ""

    var stateVersion = 0
        private set

    @Volatile
    private var pendingRawSets = 0

    @Volatile
    private var literalMaskGeneration = 0L
    private var messageJob: Job? = null
    private var nativeRefreshJob: Job? = null
    private val nativeRefreshGeneration = AtomicLong(0)
    private val nativeSelectionCount = AtomicInteger(0)

    @Volatile
    private var nativeActive = false

    @Volatile
    private var nativeTokens: List<PinYinToken> = emptyList()

    private data class RimeInputState(
        val input: String,
        val literalMask: String,
    )

    companion object {
        const val SEGMENT_KEY_CHAR = '\''
        const val SEGMENT_KEY_CHAR_ALIAS = '1'
        const val KEY_XLIT_LITERAL_PROPERTY = "layout_key_xlit_literal"

        private fun utf8Length(codePoint: Int): Int = when {
            codePoint < 0x80 -> 1
            codePoint < 0x800 -> 2
            codePoint < 0x10000 -> 3
            else -> 4
        }

        private fun charIndexForByteOffset(text: String, byteOffset: Int): Int {
            if (byteOffset <= 0) return 0
            var bytes = 0
            var index = 0
            while (index < text.length && bytes < byteOffset) {
                val codePoint = text.codePointAt(index)
                bytes += utf8Length(codePoint)
                index += Character.charCount(codePoint)
            }
            return index
        }
    }

    init {
        messageJob = rime.lifecycleScope.launch {
            rime.run { messageFlow }.collect { message ->
                when (message) {
                    is RimeMessage.CommitTextMessage -> {
                        val text = message.data.text
                        if (!text.isNullOrEmpty()) {
                            clear()
                        }
                    }

                    is RimeMessage.SchemaMessage -> resetNativeState()

                    else -> {}
                }
            }
        }
    }

    fun destroy() {
        messageJob?.cancel()
        messageJob = null
        nativeRefreshJob?.cancel()
        nativeRefreshJob = null
    }

    fun onKeyChar(char: String) {
        if (char.length != 1) return
        stateVersion++
        val c = char[0]
        if (c == SEGMENT_KEY_CHAR_ALIAS && layout.useSegmentAlias) {
            if (!addSegmentToModel()) {
                // Keep the literal alias in the model so it mirrors Rime's raw input.
                inputQueue.add(char)
                cachedInputString += char
                behaviorQueue.add(Behavior.PASSTHROUGH)
            }
            expectedRaw += c
            fireCandidatesIfFallback()
            return
        }
        inputQueue.add(char)
        cachedInputString += char
        behaviorQueue.add(
            if (layout.isPinyinKeyChar(c)) Behavior.NORMAL else Behavior.PASSTHROUGH,
        )
        expectedRaw += char
        fireCandidatesIfFallback()
    }

    /**
     * Called after Rime processed a key, so the sidebar model follows any raw
     * input changes made by Rime or other processors (e.g. ids-reverse).
     */
    fun onRimeInputChanged(
        raw: String,
        version: Int = stateVersion,
    ) {
        if (version != stateVersion) return
        if (pendingRawSets > 0) return
        if (raw != expectedRaw) {
            resyncFromRaw(raw)
            fireCandidatesChanged()
        }
        requestNativeChoices()
    }

    fun onBackspace(): Boolean {
        if (nativeActive) {
            if (nativeSelectionCount.get() <= 0) return false
            undoNativeSelection()
            return true
        }
        if (behaviorQueue.isEmpty()) {
            return false
        }
        syncWithRime()
        if (behaviorQueue.isEmpty()) {
            return false
        }
        if (behaviorQueue.last() == Behavior.PASSTHROUGH) {
            // This character did not come from the sidebar's own pinyin model.
            // Let Rime apply its own backspace semantics, e.g. ids-reverse may
            // remove a whole component instead of a single character.
            removeLastOptimistically()
            return false
        }

        var modified = false
        when (val behavior = behaviorQueue.removeLast()) {
            Behavior.SELECT_PINYIN -> {
                if (selectedQueue.isNotEmpty()) {
                    val lastSelected = selectedQueue.last()
                    val code =
                        layout.codeMatchingPhysical(lastSelected.pinYin, lastSelected.raw)
                            ?: SidebarPinYin.keyCodeOf(lastSelected.pinYin, layout)
                            ?: lastSelected.pinYin
                    if (!expectedRaw.contains(code)) {
                        behaviorQueue.addLast(behavior)
                        return false
                    }
                    selectedQueue.removeLast()
                    modified = true
                }
            }

            Behavior.SELECT_CANDIDATE -> {
            }

            else -> {
                if (inputQueue.isNotEmpty()) {
                    inputQueue.removeLast()
                    cachedInputString = cachedInputString.dropLast(1)
                    modified = true
                }
            }
        }
        if (modified) {
            stateVersion++
            fireCandidatesChanged()
        }
        return modified
    }

    fun onSegmentKey(): Boolean {
        if (!addSegmentToModel()) {
            return true
        }
        expectedRaw += SEGMENT_KEY_CHAR
        fireCandidatesIfFallback()
        return false
    }

    fun isSegmentKeyCode(keyEventCode: Int): Boolean = keyEventCode == KeyEvent.KEYCODE_APOSTROPHE

    fun onSelectToken(token: PinYinToken) {
        if (token.isNative) {
            selectNativeToken(token)
            return
        }
        onSelectPinyin(token.pos, token.raw, token.pinYin)
    }

    fun onSelectPinyin(
        pos: Int,
        raw: String,
        pinYin: String,
    ) {
        if (nativeActive) {
            nativeTokens
                .firstOrNull {
                    it.isNative &&
                        it.pos == pos &&
                        it.raw == raw &&
                        it.pinYin == pinYin
                }?.let { selectNativeToken(it) }
            return
        }
        val resynced = syncWithRime()
        val token =
            if (resynced) {
                computeCandidates().firstOrNull { it.pinYin == pinYin && it.raw == raw }
                    ?: run {
                        fireCandidatesChanged()
                        return
                    }
            } else {
                PinYinToken(pos, raw, pinYin)
            }
        stateVersion++
        selectedQueue.add(token)
        behaviorQueue.add(Behavior.SELECT_PINYIN)
        updateRimeInput()
        fireCandidatesChanged()
    }

    fun computeCandidates(): List<PinYinToken> = if (nativeActive) nativeTokens else computeFallbackCandidates()

    private fun computeFallbackCandidates(): List<PinYinToken> {
        if (inputQueue.isEmpty()) return emptyList()
        val position = nextSequencePosition()
        if (position >= cachedInputString.length) return emptyList()
        val sequence = cachedInputString.substring(position)
        return SidebarPinYin.possibleCombinations(sequence, layout).mapNotNull { pinYin ->
            val code = layout.physicalCodeOf(pinYin) ?: return@mapNotNull null
            var raw = sequence.substring(0, minOf(code.length, sequence.length))
            if (sequence.getOrNull(code.length) == SEGMENT_KEY_CHAR) {
                raw += SEGMENT_KEY_CHAR.toString()
            }
            PinYinToken(position, raw, pinYin, display = SidebarPinYin.displayPinyin(pinYin))
        }
    }

    fun buildRimeInput(): String = buildRimeInputState().input

    internal fun buildRimeLiteralMask(): String = buildRimeInputState().literalMask

    private fun buildRimeInputState(): RimeInputState {
        val input = cachedInputString
        if (selectedQueue.isEmpty()) return RimeInputState(input, "")
        val first = selectedQueue.first()
        val last = selectedQueue.last()
        val start = first.pos
        val end = last.pos + last.raw.length
        if (start < 0 || end > input.length) return RimeInputState(input, "")
        val result = StringBuilder()
        val mask = StringBuilder()

        fun appendText(
            text: String,
            literal: Boolean,
        ) {
            if (text.isEmpty()) return
            result.append(text)
            val byteCount = text.toByteArray(Charsets.UTF_8).size
            val marker = if (literal) '1' else '0'
            repeat(byteCount) { mask.append(marker) }
        }

        appendText(input.substring(0, start), false)
        var cursor = start
        val rawTail = input.substring(end)
        var trailingSeparator = false
        for ((index, token) in selectedQueue.withIndex()) {
            if (token.pos > cursor) {
                appendText(input.substring(cursor, token.pos), false)
            }
            val rawEnd = token.pos + token.raw.length
            if (rawEnd <= input.length && input.regionMatches(
                    token.pos,
                    token.raw,
                    0,
                    token.raw.length,
                )
            ) {
                val code =
                    layout.codeMatchingPhysical(token.pinYin, token.raw)
                        ?: SidebarPinYin.keyCodeOf(token.pinYin, layout)
                        ?: token.pinYin
                appendText(code, true)
                val separatorNeeded =
                    layout.scheme.isFull || token.raw.endsWith(SEGMENT_KEY_CHAR.toString())
                if (index == selectedQueue.lastIndex && rawTail.isNotEmpty() && rawTail.all { !it.isLowerCase() }) {
                    trailingSeparator = separatorNeeded
                } else if (separatorNeeded) {
                    appendText(SEGMENT_KEY_CHAR.toString(), false)
                }
            } else {
                appendText(input.substring(token.pos, rawEnd), false)
            }
            cursor = rawEnd
        }
        appendText(input.substring(end), false)
        if (trailingSeparator) {
            appendText(SEGMENT_KEY_CHAR.toString(), false)
        }
        val literalMask = if (mask.contains('1')) mask.toString() else ""
        return RimeInputState(result.toString(), literalMask)
    }

    fun updateRimeInput() {
        if (nativeActive) return
        val state = buildRimeInputState()
        expectedRaw = state.input
        pendingRawSets++
        val generation = ++literalMaskGeneration
        val job =
            rime.lifecycleScope.launch {
                rime.runOnReady {
                    if (generation == literalMaskGeneration) {
                        setRawInput(state.input)
                        setRuntimeProperty(KEY_XLIT_LITERAL_PROPERTY, state.literalMask)
                    }
                }
            }
        job.invokeOnCompletion { pendingRawSets-- }
    }

    fun clear() {
        val hadNative = nativeActive
        resetNativeState(deactivate = false)
        stateVersion++
        inputQueue.clear()
        selectedQueue.clear()
        behaviorQueue.clear()
        cachedInputString = ""
        expectedRaw = ""
        resetLiteralMask()
        if (hadNative) {
            rime.lifecycleScope.launch {
                try {
                    rime.runOnReady { clearSyllableGraphChoices() }
                } catch (_: Throwable) {
                    // Ignore cleanup failures when the native module is unavailable.
                }
            }
        }
        fireCandidatesChanged()
    }

    private fun requestNativeChoices() {
        val generation = nativeRefreshGeneration.incrementAndGet()
        nativeRefreshJob?.cancel()
        nativeRefreshJob =
            rime.lifecycleScope.launch {
                val result =
                    runCatching {
                        rime.runOnReady { getSyllableGraphChoices() }
                    }.getOrNull()
                if (generation != nativeRefreshGeneration.get()) return@launch
                if (result != null) {
                    if (!nativeActive) {
                        nativeActive = true
                        resetLiteralMask()
                    }
                    nativeTokens = buildNativeTokens(result)
                    fireCandidatesChanged()
                } else if (nativeActive) {
                    nativeTokens = emptyList()
                    fireCandidatesChanged()
                }
            }
    }

    private fun buildNativeTokens(choices: SyllableGraphChoices): List<PinYinToken> {
        val rawInput = choices.input
        val rawBytes = rawInput.toByteArray(Charsets.UTF_8)
        val seen = HashSet<String>()
        val result = ArrayList<PinYinToken>()
        choices.choices.forEachIndexed { index, choice ->
            if (choice.kind != SyllableGraphChoice.KIND_SYLLABLE &&
                choice.kind != SyllableGraphChoice.KIND_INITIAL
            ) {
                return@forEachIndexed
            }
            val start = choice.position
            val end = start + choice.span
            if (start < 0 || choice.span <= 0 || end > rawBytes.size) {
                return@forEachIndexed
            }
            val label = choice.label
            if (label.isEmpty() || !seen.add(label)) return@forEachIndexed
            val raw = String(rawBytes, start, choice.span, Charsets.UTF_8)
            result.add(
                PinYinToken(
                    pos = charIndexForByteOffset(rawInput, start),
                    raw = raw,
                    pinYin = label,
                    display = SidebarPinYin.displayPinyin(label),
                    nativeRevision = choices.revision,
                    nativeIndex = index,
                ),
            )
        }
        return result
    }

    private fun selectNativeToken(token: PinYinToken) {
        val revision = token.nativeRevision ?: return
        val index = token.nativeIndex
        rime.lifecycleScope.launch {
            val selected =
                runCatching {
                    rime.runOnReady { selectSyllableGraphChoice(revision, index) }
                }.getOrDefault(false)
            if (selected) {
                nativeSelectionCount.incrementAndGet()
            }
            requestNativeChoices()
        }
    }

    private fun undoNativeSelection() {
        rime.lifecycleScope.launch {
            val undone =
                runCatching {
                    rime.runOnReady { undoSyllableGraphChoice() }
                }.getOrDefault(false)
            if (undone) {
                nativeSelectionCount.updateAndGet { count -> (count - 1).coerceAtLeast(0) }
            } else {
                nativeSelectionCount.set(0)
            }
            requestNativeChoices()
        }
    }

    private fun resetNativeState(deactivate: Boolean = true) {
        if (deactivate) nativeActive = false
        nativeTokens = emptyList()
        nativeSelectionCount.set(0)
        nativeRefreshGeneration.incrementAndGet()
        nativeRefreshJob?.cancel()
        nativeRefreshJob = null
    }

    private fun resetLiteralMask() {
        val generation = ++literalMaskGeneration
        rime.lifecycleScope.launch {
            rime.runOnReady {
                if (generation == literalMaskGeneration) {
                    setRuntimeProperty(KEY_XLIT_LITERAL_PROPERTY, "")
                }
            }
        }
    }

    private fun syncWithRime(): Boolean {
        if (pendingRawSets > 0) return false
        val actual = runCatching { rime.run { getRawInput() } }.getOrNull() ?: return false
        if (actual == expectedRaw) return false
        resyncFromRaw(actual)
        fireCandidatesChanged()
        return true
    }

    private fun resyncFromRaw(raw: String) {
        stateVersion++
        inputQueue.clear()
        selectedQueue.clear()
        behaviorQueue.clear()
        cachedInputString = raw
        for (c in raw) {
            inputQueue.add(c.toString())
            behaviorQueue.add(Behavior.PASSTHROUGH)
        }
        expectedRaw = raw
        nativeSelectionCount.set(0)
        resetLiteralMask()
    }

    private fun removeLastOptimistically() {
        stateVersion++
        behaviorQueue.removeLast()
        inputQueue.removeLast()
        cachedInputString = cachedInputString.dropLast(1)
        if (expectedRaw.isNotEmpty()) {
            expectedRaw = expectedRaw.dropLast(1)
        }
        fireCandidatesChanged()
    }

    private fun addSegmentToModel(): Boolean {
        if (inputQueue.isEmpty()) return false
        if (behaviorQueue.lastOrNull() == Behavior.SEGMENT) return false
        if (!hasUnselectedCode()) return false
        stateVersion++
        inputQueue.add(SEGMENT_KEY_CHAR.toString())
        cachedInputString += SEGMENT_KEY_CHAR.toString()
        behaviorQueue.add(Behavior.SEGMENT)
        return true
    }

    private fun hasUnselectedCode(): Boolean = cachedInputString.indices.any { idx ->
        layout.isPinyinKeyChar(cachedInputString[idx]) && !isSelected(idx)
    }

    private fun fireCandidatesIfFallback() {
        if (!nativeActive) fireCandidatesChanged()
    }

    private fun fireCandidatesChanged() {
        onCandidatesChanged?.invoke(computeCandidates())
    }

    private fun nextSequencePosition(): Int {
        var pos = 0
        while (pos < cachedInputString.length) {
            if (isSelected(pos)) {
                pos++
                continue
            }
            if (layout.isPinyinKeyChar(cachedInputString[pos])) {
                return pos
            }
            pos++
        }
        return pos
    }

    private fun isSelected(pos: Int): Boolean = selectedQueue.any {
        pos >= it.pos && pos < it.pos + it.raw.length
    }
}
