package com.osfans.trime.ime.sidebar

import android.view.KeyEvent
import com.osfans.trime.core.RimeMessage
import com.osfans.trime.daemon.RimeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class SidebarInputController(
    private val rime: RimeSession,
    private val layout: SidebarLayout,
) {
    data class PinYinToken(
        val pos: Int,
        val raw: String,
        val pinYin: String,
        val display: String = pinYin,
    )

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

    private data class RimeInputState(
        val input: String,
        val literalMask: String,
    )

    companion object {
        const val SEGMENT_KEY_CHAR = '\''
        const val SEGMENT_KEY_CHAR_ALIAS = '1'
        const val KEY_XLIT_LITERAL_PROPERTY = "layout_key_xlit_literal"
    }

    init {
        messageJob = rime.lifecycleScope.launch {
            rime.run { messageFlow }.collect { message ->
                if (message is RimeMessage.CommitTextMessage) {
                    val text = message.data.text
                    if (!text.isNullOrEmpty()) {
                        clear()
                    }
                }
            }
        }
    }

    fun destroy() {
        messageJob?.cancel()
        messageJob = null
    }

    fun onKeyChar(char: String) {
        if (char.length != 1) return
        stateVersion++
        val c = char[0]
        if (c == SEGMENT_KEY_CHAR_ALIAS && layout.isT9Style) {
            if (!addSegmentToModel()) {
                // Keep the literal alias in the model so it mirrors Rime's raw input.
                inputQueue.add(char)
                cachedInputString += char
                behaviorQueue.add(Behavior.PASSTHROUGH)
            }
            expectedRaw += c
            fireCandidatesChanged()
            return
        }
        inputQueue.add(char)
        cachedInputString += char
        behaviorQueue.add(
            if (layout.isPinyinKeyChar(c)) Behavior.NORMAL else Behavior.PASSTHROUGH,
        )
        expectedRaw += char
        fireCandidatesChanged()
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
        if (raw == expectedRaw) return
        resyncFromRaw(raw)
        fireCandidatesChanged()
    }

    fun onBackspace(): Boolean {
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
        fireCandidatesChanged()
        return false
    }

    fun isSegmentKeyCode(keyEventCode: Int): Boolean = keyEventCode == KeyEvent.KEYCODE_APOSTROPHE

    fun onSelectPinyin(
        pos: Int,
        raw: String,
        pinYin: String,
    ) {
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

    fun computeCandidates(): List<PinYinToken> {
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
                    layout.scheme == PinyinScheme.FULL || token.raw.endsWith(SEGMENT_KEY_CHAR.toString())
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
        stateVersion++
        inputQueue.clear()
        selectedQueue.clear()
        behaviorQueue.clear()
        cachedInputString = ""
        expectedRaw = ""
        resetLiteralMask()
        fireCandidatesChanged()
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
