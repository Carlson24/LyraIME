/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.core

import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.opencc.OpenCCDictManager
import com.carlson.lyraime.data.packaging.BUILTIN_PACKAGE_ID
import com.carlson.lyraime.data.packaging.BUILTIN_SCHEMA_ID
import com.carlson.lyraime.data.packaging.PackageStateManager
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.ime.command.withCommandDisplayText
import com.carlson.lyraime.ime.core.InlinePreeditMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Rime JNI and instance methods
 *
 * @see [librime](https://github.com/rime/librime)
 */
class Rime :
    RimeApi,
    RimeLifecycleOwner {
    private val lifecycleRegistry = RimeLifecycleRegistry()
    override val lifecycle get() = lifecycleRegistry

    override val messageFlow = messageFlow_.asSharedFlow()

    override val isReady: Boolean
        get() = lifecycle.currentState == RimeLifecycle.State.READY

    override var schemaCached = RimeSchema(".default")
        private set

    override var statusCached = StatusProto()
        private set

    override var compositionCached = CompositionProto()
        private set

    override var hasMenu: Boolean = false
        private set

    override var paging: Boolean = false
        private set

    private val dispatcher =
        RimeDispatcher(
            object : RimeDispatcher.RimeController {
                override fun nativeStartup() {
                    startRime(false)
                    lifecycleRegistry.emitState(RimeLifecycle.State.READY)
                }

                override fun nativeFinalize() {
                    exitRime()
                }
            },
        )

    private val inlinePreeditMode by AppPrefs.defaultInstance().general.inlinePreeditMode
    private val showAsciiSwitchTips by AppPrefs.defaultInstance().general.asciiSwitchTips

    private var asciiSwitchTipsJob: Job? = null
    private var isNullInputType = true
    private var lastAsciiTipsText = ""
    private var pagingMode = false

    init {
        if (lifecycle.currentState != RimeLifecycle.State.STOPPED) {
            throw IllegalStateException("Rime has already been created!")
        }
    }

    private suspend inline fun <T> withRimeContext(crossinline block: suspend () -> T): T = withContext(dispatcher) {
        block()
    }

    override suspend fun isEmpty(): Boolean = withRimeContext {
        getCurrentRimeSchema() == ".default" // 無方案
    }

    override suspend fun deploy() = withRimeContext {
        try {
            exitRime()
            startRime(true)
        } catch (e: Exception) {
            Timber.w(e, "deploy failed")
        }
    }

    private fun rememberCurrentSchema(
        schemaId: String,
        packageId: String = SchemaPackageManager.activePackageId,
    ) {
        if (packageId.isEmpty() || schemaId.isEmpty() || schemaId.startsWith(".")) return
        PackageStateManager.updateLastSchema(packageId, schemaId)
    }

    private fun savePackageState(packageId: String) {
        if (packageId.isEmpty()) return
        val currentSchemaId = getCurrentRimeSchema()
        val state = PackageStateManager.getState(packageId)
        PackageStateManager.updateSchemaAndTheme(
            packageId,
            lastSchemaId = currentSchemaId.takeUnless { it.isEmpty() || it.startsWith(".") } ?: state.lastSchemaId,
            lastThemeId = ThemeManager.prefs.selectedTheme.getValue(),
        )
    }

    override suspend fun switchPackage(packageId: String): Boolean = withRimeContext {
        try {
            val oldId = SchemaPackageManager.activePackageId
            if (oldId == packageId) return@withRimeContext false

            savePackageState(oldId)

            val packageSchemaIds = SchemaPackageManager.discoverPackages()
                .firstOrNull { it.id == packageId }
                ?.schemas
                ?.map { it.id }
                .orEmpty()
            val enabledIds = SchemaPackageManager.getEnabledSchemaIds(packageId)
                .ifEmpty { packageSchemaIds.toSet() }
            val targetSchemaId = SchemaPackageManager.resolveSchemaId(
                packageSchemaIds = packageSchemaIds,
                enabledIds = enabledIds,
                preferredSchemaId = PackageStateManager.getState(packageId).lastSchemaId,
            )

            SchemaPackageManager.setActivePackageId(packageId)
            exitRime()
            startRime()

            if (targetSchemaId != null && selectRimeSchema(targetSchemaId)) {
                PackageStateManager.updateLastSchema(packageId, targetSchemaId)
            } else if (targetSchemaId != null) {
                Timber.w("switchPackage: failed to select schema '$targetSchemaId' for package '$packageId'")
            }
            true
        } catch (e: Exception) {
            Timber.w(e, "switchPackage failed")
            false
        }
    }

    override suspend fun updateConfig() = withRimeContext {
        try {
            exitRime()
            startRime(false)
        } catch (e: Exception) {
            Timber.w(e, "updateConfig failed")
        }
    }

    override suspend fun syncUserData(): Boolean = withRimeContext {
        try {
            syncRimeUserData()
        } catch (e: Exception) {
            Timber.w(e, "syncUserData failed")
            false
        }
    }

    override suspend fun processKey(
        value: Int,
        modifiers: UInt,
        isVirtual: Boolean,
    ): Boolean = withRimeContext {
        processKeyInner(value, modifiers.toInt(), isVirtual)
    }

    override suspend fun processKey(
        value: KeyValue,
        modifiers: KeyModifiers,
        isVirtual: Boolean,
    ): Boolean = withRimeContext {
        processKeyInner(value.value, modifiers.toInt(), isVirtual)
    }

    override suspend fun simulateKeySequence(sequence: String): Boolean = withRimeContext {
        Timber.d("simulateKeySequence: $sequence")
        if (simulateRimeKeySequence(sequence)) {
            val commit = getRimeCommit()
            val input = getRimeRawInput()
            if (!commit.text.isNullOrEmpty() || input.isNotEmpty()) {
                emitResponse { commit }
                true
            } else {
                emitResponse { CommitProto(sequence) }
                false
            }
        } else {
            false
        }.also { Timber.d("simulateKeySequence ${if (it) "success" else "failed"}") }
    }

    override suspend fun selectCandidate(idx: Int, global: Boolean): Boolean = withRimeContext {
        selectRimeCandidate(idx, global).also { emitResponse() }
    }

    override suspend fun highlightCandidate(idx: Int, global: Boolean): Boolean = withRimeContext {
        highlightRimeCandidate(idx, global).also { emitResponse() }
    }

    override suspend fun deleteCandidate(idx: Int, global: Boolean): Boolean = withRimeContext {
        deleteRimeCandidate(idx, global).also { emitResponse() }
    }

    override suspend fun changeCandidatePage(backward: Boolean): Boolean = withRimeContext {
        changeRimeCandidatePage(backward).also { emitResponse() }
    }

    override suspend fun moveCursorPos(position: Int) = withRimeContext {
        setRimeCaretPos(position)
        emitResponse()
    }

    override suspend fun getCaretPos(): Int = withRimeContext { getRimeCaretPos() }

    override suspend fun availableSchemata(): Array<SchemaItem> = withRimeContext { getAvailableRimeSchemaList() }

    override suspend fun enabledSchemata(): Array<SchemaItem> = withRimeContext { getSelectedRimeSchemaList() }

    override suspend fun setEnabledSchemata(schemaIds: Array<String>) = withRimeContext { selectRimeSchemas(schemaIds) }

    override suspend fun selectedSchemata(): Array<SchemaItem> = withRimeContext { getRimeSchemaList() }

    override suspend fun selectedSchemaId(): String = withRimeContext { getCurrentRimeSchema() }

    override suspend fun selectSchema(schemaId: String): Boolean = withRimeContext {
        selectRimeSchema(schemaId).also { selected ->
            if (selected) rememberCurrentSchema(schemaId)
        }
    }

    override suspend fun selectSchemaCrossPackage(schemaId: String): Boolean = withRimeContext {
        try {
            val pkgId = SchemaPackageManager.findPackageForSchema(schemaId) ?: return@withRimeContext false
            val currentPkg = SchemaPackageManager.activePackageId

            val selected = if (pkgId == currentPkg) {
                selectRimeSchema(schemaId)
            } else {
                savePackageState(currentPkg)
                SchemaPackageManager.setActivePackageId(pkgId)
                exitRime()
                startRime()
                selectRimeSchema(schemaId)
            }

            if (selected) {
                PackageStateManager.updateSchemaAndTheme(
                    pkgId,
                    lastSchemaId = schemaId,
                    lastThemeId = ThemeManager.prefs.selectedTheme.getValue(),
                )
            }
            selected
        } catch (e: Exception) {
            Timber.w(e, "selectSchemaCrossPackage failed")
            false
        }
    }

    override suspend fun currentSchema(): RimeSchema = withRimeContext {
        RimeSchema(getCurrentRimeSchema())
    }

    override suspend fun commitComposition(appendText: String?): Boolean = withRimeContext {
        val committed = commitRimeComposition()
        if (committed || !appendText.isNullOrEmpty()) {
            val commit = getRimeCommit()
            val text = buildString {
                append(commit.text.orEmpty())
                append(appendText.orEmpty())
            }
            emitResponse { CommitProto(text) }
        }
        committed
    }

    override suspend fun clearComposition() = withRimeContext {
        clearRimeComposition()
        emitResponse()
    }

    override suspend fun canShowVariantAction(): Boolean = withRimeContext {
        nativeVariantAvailable()
    }

    override suspend fun beginVariantSession(componentIndex: Int): VariantSession? = withRimeContext {
        parseVariantSession(nativeVariantBegin(componentIndex))
    }

    override suspend fun applyVariantSession(requestId: Long, codePoint: Int): Boolean = withRimeContext {
        nativeVariantApply(requestId, codePoint).also { applied ->
            if (applied) emitResponse()
        }
    }

    override suspend fun cancelVariantSession(requestId: Long) = withRimeContext {
        nativeVariantCancel(requestId)
    }

    override suspend fun getRawInput(): String = withRimeContext {
        getRimeRawInput()
    }

    override suspend fun setRawInput(input: String): Boolean = withRimeContext {
        setRimeRawInput(input).also {
            if (it) emitResponse()
        }
    }

    override suspend fun setRuntimeOption(
        option: String,
        value: Boolean,
    ): Unit = withRimeContext {
        setRimeOption(option, value)
    }

    override suspend fun getRuntimeOption(option: String): Boolean = withRimeContext {
        getRimeOption(option)
    }

    override suspend fun setRuntimeProperty(
        key: String,
        value: String,
    ): Unit = withRimeContext {
        setRimeProperty(key, value)
    }

    override suspend fun setNullInputType(value: Boolean) = withRimeContext {
        isNullInputType = value
    }

    override suspend fun getCandidates(
        startIndex: Int,
        limit: Int,
    ): Array<CandidateProto> = withRimeContext {
        getRimeCandidates(startIndex, limit).withCommandDisplayText()
    }

    override suspend fun setCandidatePagingMode(enabled: Boolean) = withRimeContext {
        pagingMode = enabled
    }

    override suspend fun getSyllableGraphChoices(): SyllableGraphChoices? = withRimeContext {
        getRimeSyllableGraphChoices()
    }

    override suspend fun selectSyllableGraphChoice(
        revision: Long,
        index: Int,
    ): Boolean = withRimeContext {
        selectRimeSyllableGraphChoice(revision, index).also { if (it) emitResponse() }
    }

    override suspend fun undoSyllableGraphChoice(): Boolean = withRimeContext {
        undoRimeSyllableGraphChoice().also { if (it) emitResponse() }
    }

    override suspend fun clearSyllableGraphChoices(): Boolean = withRimeContext {
        clearRimeSyllableGraphChoices().also { if (it) emitResponse() }
    }

    private fun startRime(fullCheck: Boolean? = null) {
        val needsDeploy = fullCheck ?: run {
            val staging: File = DataManager.stagingDir
            !staging.exists() || (staging.list()?.isEmpty() ?: true)
        }
        DataManager.sync()
        val sharedDataDir = DataManager.sharedDataDir.absolutePath
        val userDataDir = DataManager.userDataDir.absolutePath
        Timber.d(
            """
            Starting rime with:
            sharedDataDir: $sharedDataDir
            userDataDir: $userDataDir
            fullCheck: $needsDeploy
            """.trimIndent(),
        )
        startupRime(sharedDataDir, userDataDir, BuildConfig.BUILD_VERSION_NAME, needsDeploy)
    }

    private fun processKeyInner(value: Int, modifiers: Int, isVirtual: Boolean): Boolean {
        lastAsciiTipsText = asciiTipsText
        val handled = processRimeKey(value, modifiers)
        emitResponseFast()
        if (!handled) {
            handleRimeMessage(
                10, // RimeMessage.MessageType.Key,
                arrayOf(value, modifiers, isVirtual),
            )
        }
        return handled
    }

    private fun emitResponseFast() {
        val response = getRimeResponse()
        val commit = response[0] as CommitProto
        handleRimeMessage(4, arrayOf(commit))
        val context = response[1] as ContextProto
        handlePreedit(context.composition)
        val status = response[5] as StatusProto
        val newTips = computeAsciiTips(status)
        if (context.composition.length <= 0 && lastAsciiTipsText != newTips) {
            asciiTipsTextCached = newTips
            showAsciiSwitchTips()
        } else {
            asciiTipsTextCached = newTips
        }
        if (pagingMode) {
            handleRimeMessage(7, arrayOf(context.menu))
        } else {
            val bulk = arrayOf(response[2], response[3], response[4])
            handleRimeMessage(9, bulk)
        }
        handleRimeMessage(8, arrayOf(status))
    }

    private fun computeAsciiTips(status: StatusProto): String = if (status.isAsciiMode) {
        "En"
    } else if (status.schemaName.isNotEmpty() &&
        !status.schemaName.startsWith('.')
    ) {
        status.schemaName.takeCodePoints(2)
    } else {
        ""
    }

    /** Takes [count] code points instead of UTF-16 units, so surrogate pairs stay intact. */
    private fun String.takeCodePoints(count: Int): String {
        val codePoints = codePointCount(0, length)
        if (codePoints <= count) return this
        return substring(0, offsetByCodePoints(0, count))
    }

    private fun emitResponse(
        commit: (() -> CommitProto) = { getRimeCommit() },
    ) {
        handleRimeMessage(4, arrayOf(commit.invoke()))
        val context = getRimeContext()
        handlePreedit(context.composition)
        if (context.composition.length <= 0 && lastAsciiTipsText != asciiTipsText) {
            showAsciiSwitchTips()
        }
        if (pagingMode) {
            handleRimeMessage(7, arrayOf(context.menu))
        } else {
            val bulk = getRimeBulkCandidates()
            handleRimeMessage(9, bulk)
        }
        handleRimeMessage(8, arrayOf(getRimeStatus()))
    }

    private val asciiTipsText: String
        get() = asciiTipsTextCached

    private var asciiTipsTextCached: String = ""

    private fun handlePreedit(composition: CompositionProto) {
        val mode = if (isNullInputType) {
            InlinePreeditMode.DISABLE
        } else {
            inlinePreeditMode
        }
        val inlinePreedit = when (mode) {
            InlinePreeditMode.DISABLE -> ""
            InlinePreeditMode.COMPOSING_TEXT -> composition.preedit ?: ""
            InlinePreeditMode.COMMIT_TEXT_PREVIEW -> composition.commitTextPreview ?: ""
        }
        val compositionCursorPos = composition.cursorPos
        val compositionMsg = if (mode == InlinePreeditMode.COMPOSING_TEXT) {
            CompositionProto()
        } else {
            composition
        }
        handleRimeMessage(5, arrayOf(inlinePreedit, compositionCursorPos))
        handleRimeMessage(6, arrayOf(compositionMsg))
    }

    private fun handleRimeMessage(it: RimeMessage<*>) {
        when (it) {
            is RimeMessage.SchemaMessage -> {
                statusCached = getRimeStatus()
                schemaCached = RimeSchema(it.data.id)
                rememberCurrentSchema(it.data.id)
            }

            is RimeMessage.OptionMessage -> {
                // Option change won't trigger response update
                val status = getRimeStatus()
                statusCached = status
                updateSchemaCached(status)
                if (it.data.option == "ascii_mode") {
                    asciiTipsTextCached = computeAsciiTips(status)
                    showAsciiSwitchTips()
                }
            }

            is RimeMessage.DeployMessage -> {
                when (it.data) {
                    RimeMessage.DeployMessage.State.Start -> {
                        OpenCCDictManager.buildOpenCCDict()
                    }

                    RimeMessage.DeployMessage.State.Success -> {
                        lifecycleScope.launch {
                            withRimeContext { restoreDefaultSchemaAfterDeploy() }
                        }
                    }

                    else -> {}
                }
            }

            is RimeMessage.CompositionMessage -> {
                val composition = it.data
                compositionCached = composition
            }

            is RimeMessage.CandidateMenuMessage -> {
                val menu = it.data
                paging = menu.pageNumber != 0
                hasMenu = menu.candidates.isNotEmpty()
            }

            is RimeMessage.CandidateListMessage -> {
                hasMenu = it.data.candidates.isNotEmpty()
            }

            is RimeMessage.StatusMessage -> {
                statusCached = it.data
                updateSchemaCached(it.data)
            }

            else -> {}
        }
    }

    private fun restoreDefaultSchemaAfterDeploy() {
        if (getCurrentRimeSchema() != ".default") return
        val packageId = SchemaPackageManager.activePackageId
        val enabledIds = SchemaPackageManager.getEnabledSchemaIds(packageId)
        val preferred = PackageStateManager.getState(packageId).lastSchemaId
        val candidates = buildList {
            if (preferred in enabledIds) add(preferred)
            enabledIds.filterTo(this) { it != preferred }
            if (packageId == BUILTIN_PACKAGE_ID && BUILTIN_SCHEMA_ID !in this) {
                add(BUILTIN_SCHEMA_ID)
            }
        }
        val selectedSchemaId = candidates.firstOrNull { candidate ->
            selectRimeSchema(candidate).also { selected ->
                if (selected) {
                    Timber.i("Deploy finished; selecting schema '$candidate'")
                }
            }
        }
        if (selectedSchemaId != null) {
            PackageStateManager.updateLastSchema(packageId, selectedSchemaId)
            emitResponse()
        } else {
            Timber.w("Failed to select a schema after deploy for package '$packageId'")
        }
    }

    private fun updateSchemaCached(status: StatusProto) {
        val (schemaId, schemaName) = status
        // Engine response update won't send SchemaMessage, but usually update RimeStatus
        if (schemaId != schemaCached.schemaId) {
            schemaCached = RimeSchema(schemaId)
            rememberCurrentSchema(schemaId)
            // notify downstream consumers that schema has changed
            messageFlow_.tryEmit(
                RimeMessage.SchemaMessage(
                    SchemaItem(schemaId, schemaName),
                ),
            )
        }
    }

    private fun showAsciiSwitchTips() {
        if (!showAsciiSwitchTips) return
        val tipsText = asciiTipsText
        if (tipsText.isEmpty()) return

        lastAsciiTipsText = tipsText

        val tips = CompositionProto(tipsText)
        messageFlow_.tryEmit(RimeMessage.CompositionMessage(tips))
        compositionCached = tips
        asciiSwitchTipsJob?.cancel()
        asciiSwitchTipsJob = lifecycleScope.launch {
            delay(1000L)
            val ctx = getRimeContext()
            handleRimeMessage(6, arrayOf(ctx.composition))
        }
    }

    fun startup() {
        if (!DataManager.userDataBaseDir.canWrite()) {
            Timber.w("Skip starting rime: user data directory is not writable!")
            return
        }
        if (lifecycle.currentState != RimeLifecycle.State.STOPPED) {
            Timber.w("Skip starting rime: not at stopped state!")
            return
        }
        registerRimeMessageHandler(::handleRimeMessage)
        lifecycleRegistry.emitState(RimeLifecycle.State.STARTING)
        dispatcher.start()
    }

    fun finalize() {
        if (lifecycle.currentState != RimeLifecycle.State.READY) {
            Timber.w("Skip stopping rime: not at ready state!")
            return
        }
        lifecycleRegistry.emitState(RimeLifecycle.State.STOPPING)
        Timber.i("Rime finalize()")
        dispatcher.stop().let {
            if (it.isNotEmpty()) {
                Timber.w("${it.size} job(s) didn't get a chance to run!")
            }
        }
        lifecycleRegistry.emitState(RimeLifecycle.State.STOPPED)
        unregisterRimeMessageHandler(::handleRimeMessage)
    }

    companion object {
        private val messageFlow_ =
            MutableSharedFlow<RimeMessage<*>>(
                extraBufferCapacity = 15,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

        private val rimeMessageHandlers = CopyOnWriteArrayList<(RimeMessage<*>) -> Unit>()

        init {
            System.loadLibrary("rime_jni")
        }

        // init
        @JvmStatic
        external fun startupRime(
            sharedDir: String,
            userDir: String,
            versionName: String,
            fullCheck: Boolean,
        )

        @JvmStatic
        external fun exitRime()

        @JvmStatic
        external fun deployRimeSchemaFile(schemaFile: String): Boolean

        @JvmStatic
        external fun deployRimeConfigFile(
            fileName: String,
            versionKey: String,
        ): Boolean

        @JvmStatic
        external fun syncRimeUserData(): Boolean

        // input
        @JvmStatic
        external fun processRimeKey(
            keycode: Int,
            mask: Int,
        ): Boolean

        @JvmStatic
        external fun commitRimeComposition(): Boolean

        @JvmStatic
        external fun clearRimeComposition()

        // output
        @JvmStatic
        external fun getRimeCommit(): CommitProto

        @JvmStatic
        external fun getRimeContext(): ContextProto

        @JvmStatic
        external fun getRimeStatus(): StatusProto

        // runtime options
        @JvmStatic
        external fun setRimeOption(
            option: String,
            value: Boolean,
        )

        @JvmStatic
        external fun getRimeOption(option: String): Boolean

        @JvmStatic
        external fun setRimeProperty(
            key: String,
            value: String,
        )

        @JvmStatic
        external fun getRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun getCurrentRimeSchema(): String

        @JvmStatic
        external fun selectRimeSchema(schemaId: String): Boolean

        // testing
        @JvmStatic
        external fun simulateRimeKeySequence(keySequence: String): Boolean

        @JvmStatic
        external fun nativeVariantAvailable(): Boolean

        @JvmStatic
        external fun nativeVariantBegin(componentIndex: Int): String

        @JvmStatic
        external fun nativeVariantApply(requestId: Long, codePoint: Int): Boolean

        @JvmStatic
        external fun nativeVariantCancel(requestId: Long)

        @JvmStatic
        external fun getRimeRawInput(): String

        @JvmStatic
        external fun setRimeRawInput(input: String): Boolean

        @JvmStatic
        external fun getRimeCaretPos(): Int

        @JvmStatic
        external fun setRimeCaretPos(caretPos: Int)

        @JvmStatic
        external fun selectRimeCandidate(index: Int, global: Boolean): Boolean

        @JvmStatic
        external fun highlightRimeCandidate(index: Int, global: Boolean): Boolean

        @JvmStatic
        external fun deleteRimeCandidate(index: Int, global: Boolean): Boolean

        @JvmStatic
        external fun changeRimeCandidatePage(backward: Boolean): Boolean

        @JvmStatic
        external fun getAvailableRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun getSelectedRimeSchemaList(): Array<SchemaItem>

        @JvmStatic
        external fun selectRimeSchemas(schemaIds: Array<String>): Boolean

        @JvmStatic
        external fun getRimeCandidates(
            startIndex: Int,
            limit: Int,
        ): Array<CandidateProto>

        @JvmStatic
        external fun getRimeBulkCandidates(): Array<Any>

        @JvmStatic
        external fun getRimeResponse(): Array<Any>

        @JvmStatic
        external fun getRimeSyllableGraphChoices(): SyllableGraphChoices?

        @JvmStatic
        external fun selectRimeSyllableGraphChoice(
            revision: Long,
            index: Int,
        ): Boolean

        @JvmStatic
        external fun undoRimeSyllableGraphChoice(): Boolean

        @JvmStatic
        external fun clearRimeSyllableGraphChoices(): Boolean

        @JvmStatic
        fun handleRimeMessage(
            type: Int,
            params: Array<Any>,
        ) {
            val message = RimeMessage.nativeCreate(type, params)
            Timber.d("Handling $message")
            rimeMessageHandlers.forEach { it.invoke(message) }
            messageFlow_.tryEmit(message)
        }

        @JvmStatic
        fun registerRimeMessageHandler(handler: (RimeMessage<*>) -> Unit) {
            if (rimeMessageHandlers.contains(handler)) return
            rimeMessageHandlers.add(handler)
        }

        @JvmStatic
        fun unregisterRimeMessageHandler(handler: (RimeMessage<*>) -> Unit) {
            rimeMessageHandlers.remove(handler)
        }
    }
}
