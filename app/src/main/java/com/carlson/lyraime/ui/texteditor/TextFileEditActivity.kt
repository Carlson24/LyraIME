/*
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 *
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package com.carlson.lyraime.ui.texteditor

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.R
import com.carlson.lyraime.daemon.RimeDaemon
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.settings.ConfirmDialog
import com.carlson.lyraime.util.AppUtils
import com.carlson.lyraime.util.Logcat
import io.github.rosemoe.sora.event.PublishSearchResultEvent
import io.github.rosemoe.sora.event.ScrollEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.EditorSearcher
import io.github.rosemoe.sora.widget.SymbolPairMatch
import io.github.rosemoe.sora.widget.component.EditorAutoCompletion
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.ErrorCorrection
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Log1
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Redo
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Underline
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.channels.FileChannel
import java.nio.charset.CharsetDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.regex.PatternSyntaxException

class TextFileEditActivity : AppCompatActivity() {

    private lateinit var editor: ArrowTabCodeEditor

    private var searchVisible by mutableStateOf(false)
    private var findQuery by mutableStateOf("")
    private var replaceQuery by mutableStateOf("")
    private var regexEnabled by mutableStateOf(false)
    private var matchInfoText by mutableStateOf("")
    private var wordWrapState by mutableStateOf(true)
    private var whitespaceState by mutableStateOf(false)
    private var tabSpacesState by mutableStateOf(true)
    private var yamlCheckState by mutableStateOf(false)
    private var dirtyState by mutableStateOf(false)
    private var canUndoState by mutableStateOf(false)
    private var canRedoState by mutableStateOf(false)
    private var subtitleText by mutableStateOf("")
    private var showMoreMenu by mutableStateOf(false)
    private var showDiscardDialog by mutableStateOf(false)
    private var showClearLogDialog by mutableStateOf(false)
    private var yamlErrorPrompt by mutableStateOf<String?>(null)
    private var pendingYamlConfirm by mutableStateOf<CompletableDeferred<Boolean>?>(null)

    private var isViewReady: Boolean = false
    private lateinit var docUri: Uri
    private lateinit var prefs: SharedPreferences
    private var displayName: String = ""
    private var originalText: String = ""
    private var wordWrap: Boolean = true
    private var showWhitespace: Boolean = false
    private var useTab: Boolean = true
    private var fileSizeBytes: Long = 0L
    private var isLargeFile: Boolean = false
    private var deferredSyntaxHighlightPending: Boolean = false
    private var lowMemoryMode: Boolean = false
    private var lowMemoryNoticeShown: Boolean = false
    private var yamlCheckJob: Job? = null
    private var yamlCheckEnabled: Boolean = false
    private var largeFilePager: LargeFilePager? = null
    private var largeFileFullyLoaded: Boolean = false
    private var largeFileLoadInFlight: Boolean = false
    private var largeFileDirty: Boolean = false
    private var suppressLargeFileDirtyTracking: Boolean = false
    private val largeFilePagerMutex = Mutex()
    private val crashHandler = CoroutineExceptionHandler { _, throwable ->
        Timber.e(throwable, "Unhandled editor coroutine error")
        if (isViewReady) {
            window?.decorView?.post {
                toast(getString(R.string.text_editor_runtime_recovered))
            }
        }
    }

    private val draftFile: File by lazy {
        val key = docUri.toString()
        val hex = MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        File(cacheDir, "fileedit/$hex.draft")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        if (uri == null) {
            Handler(Looper.getMainLooper()).post { finish() }
            return
        }
        docUri = uri
        displayName = intent.getStringExtra(EXTRA_DISPLAY_NAME)
            ?: DocumentFile.fromSingleUri(this, uri)?.name
            ?: uri.lastPathSegment
            ?: "?"

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        wordWrap = prefs.getBoolean(PREF_WORD_WRAP, true)
        showWhitespace = prefs.getBoolean(PREF_SHOW_WHITESPACE, false)
        useTab = prefs.getBoolean(PREF_USE_TAB, true)
        fileSizeBytes = fileLength()
        isLargeFile = TextFileSupport.isLargeFile(fileSizeBytes)
        deferredSyntaxHighlightPending = TextFileSupport.shouldUseDeferredSyntaxHighlight(
            fileSizeBytes,
            displayName,
        )
        if (isLargeFile) wordWrap = false

        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
        }

        wordWrapState = wordWrap
        whitespaceState = showWhitespace
        tabSpacesState = !useTab
        yamlCheckEnabled = TextFileSupport.detectScopeName(displayName) == "source.yaml"
        yamlCheckState = yamlCheckEnabled
        subtitleText = sizeSubtitle()

        setContent {
            TrimeComposeTheme {
                EditorScreen()
            }
        }

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    handleBack()
                }
            },
        )
    }

    private fun onEditorCreated(created: ArrowTabCodeEditor) {
        editor = created
        isViewReady = true
        editor.apply {
            val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            TextMateSetup.applyTheme(isDark, assets)
            colorScheme = TextMateSetup.createColorScheme(assets)
            colorScheme.setColor(
                EditorColorScheme.NON_PRINTABLE_CHAR,
                if (isDark) 0x1ACCCCCC else 0x1A444444,
            )
            colorScheme.setColor(
                EditorColorScheme.HIGHLIGHTED_DELIMITERS_BACKGROUND,
                if (isDark) 0x40FFFFFF else 0x30000000,
            )
            colorScheme.setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_FOREGROUND, 0)
            colorScheme.setColor(EditorColorScheme.HIGHLIGHTED_DELIMITERS_UNDERLINE, 0)
            colorScheme.setColor(
                EditorColorScheme.LINE_DIVIDER,
                if (isDark) 0x33FFFFFF else 0x22000000,
            )
            setEditorLanguage(
                TextMateSetup.createLanguage(initialScopeName(), assets, useTab),
            )
            setTextSize(readFontSize().toFloat())
            applyUserTypeface(this)
            tabWidth = readTabWidth()
            setWordwrap(wordWrap)
            nonPrintablePaintingFlags = whitespaceFlags()
            props.disallowSuggestions = true
            props.cacheRenderNodeForLongLines = !isLargeFile
            props.deleteEmptyLineFast = false
            installDefaultSymbolPairs(props.overrideSymbolPairs)
            if (isLargeFile) {
                getComponent(EditorAutoCompletion::class.java).isEnabled = false
                setHighlightCurrentBlock(false)
                setHighlightCurrentLine(false)
                setHighlightBracketPair(false)
                setDiagnostics(null)
            }
        }

        editor.subscribeAlways(io.github.rosemoe.sora.event.ContentChangeEvent::class.java) {
            if (isLargeFile && !suppressLargeFileDirtyTracking) {
                largeFileDirty = true
            }
            editor.post { updateMenuState() }
            if (yamlCheckEnabled) scheduleYamlCheck()
        }
        editor.subscribeAlways(PublishSearchResultEvent::class.java) {
            updateMatchInfo()
        }
        editor.subscribeAlways(ScrollEvent::class.java) {
            if (isLargeFile) tryLoadNextLargeFilePage()
        }

        loadFile()
        updateMenuState()
    }

    private fun handleBack() {
        if (searchVisible) {
            closeSearch()
            return
        }
        if (isDirty()) {
            showDiscardDialog = true
        } else {
            finish()
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            enterLowMemoryMode(level)
        }
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        enterLowMemoryMode(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
    }

    override fun onResume() {
        super.onResume()
        if (!::editor.isInitialized || !isViewReady) return
        val newTabWidth = readTabWidth()
        if (editor.tabWidth != newTabWidth) editor.tabWidth = newTabWidth
        val newFontSize = readFontSize()
        editor.setTextSize(newFontSize.toFloat())
        applyUserTypeface(editor)
    }

    private fun readTabWidth(): Int = prefs.getInt(EditorOptionsActivity.PREF_TAB_WIDTH, EditorOptionsActivity.DEFAULT_TAB_WIDTH)
        .coerceIn(EditorOptionsActivity.MIN_TAB_WIDTH, EditorOptionsActivity.MAX_TAB_WIDTH)

    private fun readFontSize(): Int = prefs.getInt(PREF_FONT_SIZE, EditorOptionsActivity.DEFAULT_FONT_SIZE)
        .coerceIn(EditorOptionsActivity.MIN_FONT_SIZE, EditorOptionsActivity.MAX_FONT_SIZE)

    private fun applyUserTypeface(editor: io.github.rosemoe.sora.widget.CodeEditor) {
        val raw = prefs.getString(EditorOptionsActivity.PREF_FONT_FALLBACK, null).orEmpty()
        val files = EditorOptionsActivity.enabledFontFiles(raw)
        val tf = FontLoader.loadTypeface(files)
        if (editor.typefaceText !== tf) editor.typefaceText = tf
        if (editor.typefaceLineNumber !== tf) editor.typefaceLineNumber = tf
    }

    private fun activeScopeName(): String? = if (isLargeFile || lowMemoryMode) null else TextFileSupport.detectScopeName(displayName)

    private fun initialScopeName(): String? = if (deferredSyntaxHighlightPending) null else activeScopeName()

    private fun installDefaultSymbolPairs(target: SymbolPairMatch) {
        target.putPair('(', SymbolPairMatch.SymbolPair("(", ")"))
        target.putPair('[', SymbolPairMatch.SymbolPair("[", "]"))
        target.putPair('{', SymbolPairMatch.SymbolPair("{", "}"))
        val surroundOnSelection = object : SymbolPairMatch.SymbolPair.SymbolPairEx {
            override fun shouldDoAutoSurround(content: io.github.rosemoe.sora.text.Content): Boolean = content.cursor.isSelected
        }
        target.putPair('"', SymbolPairMatch.SymbolPair("\"", "\"", surroundOnSelection))
        target.putPair('\'', SymbolPairMatch.SymbolPair("'", "'", surroundOnSelection))
        target.putPair('`', SymbolPairMatch.SymbolPair("`", "`", surroundOnSelection))
    }

    private fun whitespaceFlags(): Int = if (showWhitespace) {
        CodeEditor.FLAG_DRAW_WHITESPACE_LEADING or
            CodeEditor.FLAG_DRAW_WHITESPACE_INNER or
            CodeEditor.FLAG_DRAW_WHITESPACE_TRAILING or
            CodeEditor.FLAG_DRAW_WHITESPACE_FOR_EMPTY_LINE or
            CodeEditor.FLAG_DRAW_LINE_SEPARATOR
    } else {
        0
    }

    private fun openSearch() {
        searchVisible = true
        if (findQuery.isNotEmpty()) safeSearch(findQuery)
        updateMatchInfo()
    }

    private fun closeSearch() {
        editor.searcher.stopSearch()
        searchVisible = false
        regexEnabled = false
        matchInfoText = ""
    }

    private fun onFindQueryChanged(query: String) {
        findQuery = query
        if (query.isEmpty()) {
            editor.searcher.stopSearch()
        } else {
            safeSearch(query)
        }
        updateMatchInfo()
    }

    private fun toggleRegex() {
        regexEnabled = !regexEnabled
        editor.searcher.stopSearch()
        if (findQuery.isNotEmpty()) safeSearch(findQuery)
        updateMatchInfo()
    }

    private fun findPrevious() {
        if (editor.searcher.hasQuery()) editor.searcher.gotoPrevious()
    }

    private fun findNextMatch() {
        if (editor.searcher.hasQuery()) editor.searcher.gotoNext()
    }

    private fun replaceCurrent() {
        if (!editor.searcher.hasQuery()) return
        editor.searcher.replaceCurrentMatch(replaceQuery)
    }

    private fun replaceAllMatches() {
        if (!editor.searcher.hasQuery()) return
        editor.searcher.replaceAll(replaceQuery)
    }

    private fun safeSearch(query: String) {
        try {
            editor.searcher.search(query, currentSearchOptions())
        } catch (_: PatternSyntaxException) {
            editor.searcher.stopSearch()
            editor.invalidate()
        }
    }

    private fun currentSearchOptions(): EditorSearcher.SearchOptions = if (regexEnabled) {
        EditorSearcher.SearchOptions(EditorSearcher.SearchOptions.TYPE_REGULAR_EXPRESSION, false)
    } else {
        EditorSearcher.SearchOptions(false, false)
    }

    private fun sendKey(keyCode: Int) {
        val now = SystemClock.uptimeMillis()
        editor.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        editor.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    private fun updateMatchInfo() {
        val searcher = editor.searcher
        matchInfoText = when {
            findQuery.isEmpty() -> ""
            !searcher.hasQuery() -> ""
            searcher.matchedPositionCount == 0 -> getString(R.string.text_editor_no_matches)
            else -> "${searcher.currentMatchedPositionIndex + 1}/${searcher.matchedPositionCount}"
        }
    }

    private fun updateMenuState() {
        val dirty = isDirty()
        dirtyState = dirty
        canUndoState = editor.canUndo()
        canRedoState = editor.canRedo()
        subtitleText = if (dirty) {
            getString(R.string.text_editor_unsaved_changes)
        } else {
            sizeSubtitle()
        }
    }

    private fun saveIfDirty() {
        if (isDirty()) saveFile()
    }

    private fun undo() {
        if (editor.canUndo()) editor.undo()
    }

    private fun redo() {
        if (editor.canRedo()) editor.redo()
    }

    private fun toggleWordWrap() {
        wordWrap = !wordWrap
        wordWrapState = wordWrap
        editor.setWordwrap(wordWrap)
        prefs.edit().putBoolean(PREF_WORD_WRAP, wordWrap).apply()
    }

    private fun toggleWhitespace() {
        showWhitespace = !showWhitespace
        whitespaceState = showWhitespace
        editor.nonPrintablePaintingFlags = whitespaceFlags()
        prefs.edit().putBoolean(PREF_SHOW_WHITESPACE, showWhitespace).apply()
    }

    private fun toggleTabSpaces() {
        useTab = !useTab
        tabSpacesState = !useTab
        editor.setEditorLanguage(
            TextMateSetup.createLanguage(activeScopeName(), assets, useTab),
        )
        editor.installOnlineBracketsMatcher()
        prefs.edit().putBoolean(PREF_USE_TAB, useTab).apply()
    }

    private fun toggleYamlCheck() {
        yamlCheckEnabled = !yamlCheckEnabled
        yamlCheckState = yamlCheckEnabled
        if (yamlCheckEnabled) {
            scheduleYamlCheck()
        } else {
            yamlCheckJob?.cancel()
            editor.setDiagnostics(null)
        }
    }

    private fun sizeSubtitle(): String {
        val size = formatSize(fileLength())
        return if (isLargeFile) "$size · ${getString(R.string.text_editor_plain_mode)}" else size
    }

    private fun fileLength(): Long = DocumentFile.fromSingleUri(this, docUri)?.length() ?: 0L

    private fun fileLastModified(): Long = DocumentFile.fromSingleUri(this, docUri)?.lastModified() ?: 0L

    private fun loadFile() {
        lifecycleScope.launch(crashHandler) {
            if (isLargeFile) {
                loadLargeFilePaged()
                return@launch
            }
            val original = try {
                withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(docUri)?.use {
                        it.readBytes().decodeToString()
                    } ?: error("openInputStream returned null")
                }
            } catch (e: Exception) {
                if (!isFinishing && !isDestroyed) {
                    toast(getString(R.string.text_editor_error_open_file, e.message ?: displayName))
                    Handler(Looper.getMainLooper()).post { finish() }
                }
                return@launch
            }
            originalText = original
            val draft = withContext(Dispatchers.IO) {
                runCatching {
                    val f = draftFile
                    if (f.exists() && f.lastModified() >= fileLastModified()) f.readText() else null
                }.getOrNull()
            }
            editor.setText(draft ?: original)
            editor.installOnlineBracketsMatcher()
            scheduleDeferredSyntaxHighlightIfNeeded()
            if (yamlCheckEnabled) scheduleYamlCheck()
            updateMenuState()
        }
    }

    private fun scheduleYamlCheck() {
        if (!yamlCheckEnabled || isLargeFile) return
        yamlCheckJob?.cancel()
        yamlCheckJob = lifecycleScope.launch(crashHandler + Dispatchers.IO) {
            delay(YAML_CHECK_DEBOUNCE_MS)
            val text = withContext(Dispatchers.Main) { editor.text.toString() }
            val diagnostics = YamlSyntaxChecker.check(text)
            withContext(Dispatchers.Main) {
                if (diagnostics != null) {
                    editor.setDiagnostics(diagnostics)
                }
            }
        }
    }

    private fun scheduleDeferredSyntaxHighlightIfNeeded() {
        if (!deferredSyntaxHighlightPending || lowMemoryMode || isLargeFile) return
        val scope = TextFileSupport.detectScopeName(displayName) ?: run {
            deferredSyntaxHighlightPending = false
            return
        }
        editor.postDelayed({
            if (!deferredSyntaxHighlightPending || lowMemoryMode || isLargeFile || isFinishing) {
                return@postDelayed
            }
            runCatching {
                editor.setEditorLanguage(
                    TextMateSetup.createLanguage(scope, assets, useTab),
                )
                editor.installOnlineBracketsMatcher()
                deferredSyntaxHighlightPending = false
            }.onFailure {
                Timber.e(it, "Deferred highlight activation failed")
                deferredSyntaxHighlightPending = false
            }
        }, DEFERRED_HIGHLIGHT_DELAY_MS)
    }

    private suspend fun loadLargeFilePaged() {
        val pager = try {
            withContext(Dispatchers.IO) { LargeFilePager(this@TextFileEditActivity, docUri) }
        } catch (e: Exception) {
            if (!isFinishing && !isDestroyed) {
                toast(getString(R.string.text_editor_error_open_file, e.message ?: displayName))
                Handler(Looper.getMainLooper()).post { finish() }
            }
            return
        }
        largeFilePager = pager
        val firstPage = try {
            withContext(Dispatchers.IO) { pager.readNextTextPage().orEmpty() }
        } catch (e: Exception) {
            pager.close()
            largeFilePager = null
            if (!isFinishing && !isDestroyed) {
                toast(getString(R.string.text_editor_error_open_file, e.message ?: displayName))
                Handler(Looper.getMainLooper()).post { finish() }
            }
            return
        }
        originalText = ""
        largeFileDirty = false
        withSuppressedLargeFileDirtyTracking {
            editor.setText(firstPage)
        }
        editor.installOnlineBracketsMatcher()
        largeFileFullyLoaded = pager.isFullyConsumed
        if (largeFileFullyLoaded) {
            pager.close()
            largeFilePager = null
        }
        updateMenuState()
        tryLoadNextLargeFilePage(force = true)
    }

    private fun tryLoadNextLargeFilePage(force: Boolean = false) {
        if (!isLargeFile || largeFileLoadInFlight || largeFileFullyLoaded) return
        val pager = largeFilePager ?: return
        val remainingScroll = editor.scrollMaxY - editor.offsetY
        if (!force && remainingScroll > editor.height * PREFETCH_VIEWPORT_MULTIPLIER) return

        largeFileLoadInFlight = true
        lifecycleScope.launch(crashHandler) {
            try {
                largeFilePagerMutex.withLock {
                    val nextPage = withContext(Dispatchers.IO) { pager.readNextTextPage() }
                    if (nextPage.isNullOrEmpty()) {
                        if (pager.isFullyConsumed) {
                            largeFileFullyLoaded = true
                            pager.close()
                            largeFilePager = null
                        }
                    } else {
                        withSuppressedLargeFileDirtyTracking {
                            appendTextToEditor(nextPage)
                        }
                        if (pager.isFullyConsumed) {
                            largeFileFullyLoaded = true
                            pager.close()
                            largeFilePager = null
                        }
                    }
                }
            } catch (e: Exception) {
                Timber.e(e, "Failed paging read for $docUri")
                largeFileFullyLoaded = true
                try {
                    pager.close()
                } catch (_: Throwable) {
                    // ignore close failures while recovering from a read error
                }
                largeFilePager = null
                toast(getString(R.string.text_editor_error_open_file, e.message ?: displayName))
            } finally {
                largeFileLoadInFlight = false
                updateMenuState()
            }
        }
    }

    private fun appendTextToEditor(text: String) {
        if (text.isEmpty()) return
        val content = editor.text
        val lastLine = content.lineCount - 1
        val lastColumn = content.getColumnCount(lastLine)
        content.insert(lastLine, lastColumn, text)
    }

    private inline fun withSuppressedLargeFileDirtyTracking(block: () -> Unit) {
        val old = suppressLargeFileDirtyTracking
        suppressLargeFileDirtyTracking = true
        try {
            block()
        } finally {
            suppressLargeFileDirtyTracking = old
        }
    }

    private fun isDirty(): Boolean {
        if (isLargeFile) return largeFileDirty
        return editor.text.toString() != originalText
    }

    private fun saveFile(onSuccess: (() -> Unit)? = null) {
        lifecycleScope.launch(crashHandler) {
            try {
                if (isLargeFile) {
                    loadRemainingLargeFilePagesForSave()
                }
                val content = editor.text.toString()
                if (yamlCheckEnabled) {
                    val error = withContext(Dispatchers.IO) {
                        YamlSyntaxChecker.firstError(content)
                    }
                    if (error != null) {
                        val confirmed = CompletableDeferred<Boolean>()
                        withContext(Dispatchers.Main) {
                            pendingYamlConfirm = confirmed
                            yamlErrorPrompt = getString(
                                R.string.text_editor_yaml_error_on_save,
                                error.line,
                                error.column,
                                error.message,
                            )
                        }
                        val proceed = confirmed.await()
                        yamlErrorPrompt = null
                        pendingYamlConfirm = null
                        if (!proceed) return@launch
                    }
                }
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(docUri, "wt")?.use {
                        it.write(content.toByteArray())
                    } ?: error("openOutputStream returned null")
                    runCatching { draftFile.delete() }
                }
                originalText = content
                if (isLargeFile) {
                    largeFileDirty = false
                }
                toast(getString(R.string.text_editor_saved))
                updateMenuState()
                onSuccess?.invoke()
            } catch (e: Exception) {
                Timber.e(e, "Failed to save $docUri")
                toast(getString(R.string.text_editor_error_save_file, e.message ?: ""))
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (!::docUri.isInitialized || !::editor.isInitialized || !isViewReady || isLargeFile) return
        val current = editor.text.toString()
        try {
            if (current != originalText) {
                draftFile.parentFile?.mkdirs()
                draftFile.writeText(current)
            } else if (draftFile.exists()) {
                draftFile.delete()
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun loadRemainingLargeFilePagesForSave() {
        if (!isLargeFile || largeFileFullyLoaded) return
        val pager = largeFilePager ?: return
        largeFileLoadInFlight = true
        try {
            largeFilePagerMutex.withLock {
                while (true) {
                    val nextPage = withContext(Dispatchers.IO) { pager.readNextTextPage() } ?: break
                    if (nextPage.isNotEmpty()) {
                        withSuppressedLargeFileDirtyTracking {
                            appendTextToEditor(nextPage)
                        }
                    }
                }
                if (pager.isFullyConsumed) {
                    largeFileFullyLoaded = true
                    pager.close()
                    largeFilePager = null
                }
            }
        } finally {
            largeFileLoadInFlight = false
        }
    }

    private fun enterLowMemoryMode(level: Int) {
        if (!isViewReady || lowMemoryMode) return
        lowMemoryMode = true
        deferredSyntaxHighlightPending = false
        yamlCheckJob?.cancel()
        yamlCheckEnabled = false
        runCatching {
            editor.apply {
                setStyles(null)
                setDiagnostics(null)
                setEditorLanguage(TextMateSetup.createLanguage(null, assets, useTab))
                installOnlineBracketsMatcher()
                getComponent(EditorAutoCompletion::class.java).isEnabled = false
                props.cacheRenderNodeForLongLines = false
                props.disallowSuggestions = true
            }
            if (!lowMemoryNoticeShown) {
                lowMemoryNoticeShown = true
                toast(getString(R.string.text_editor_low_memory_features_disabled))
            }
            Timber.w("Entered low memory mode, level=$level")
        }.onFailure {
            Timber.e(it, "Failed to degrade editor on low memory")
        }
    }

    override fun onDestroy() {
        try {
            largeFilePager?.close()
        } catch (_: Throwable) {
            // ignore close failures during teardown
        }
        largeFilePager = null
        if (::editor.isInitialized && isViewReady) editor.release()
        super.onDestroy()
    }

    @Composable
    private fun EditorScreen() {
        BackHandler { handleBack() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = displayName,
                    subtitle = subtitleText,
                    expandable = false,
                    navigationIcon = {
                        IconButton(onClick = ::handleBack) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                                contentDescription = stringResource(R.string.text_editor_unsaved_changes),
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { RimeDaemon.restartRime(fullCheck = true) }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                                contentDescription = stringResource(R.string.deploy),
                            )
                        }
                        IconButton(onClick = ::openSearch) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                                contentDescription = stringResource(R.string.text_editor_find_replace),
                            )
                        }
                        IconButton(onClick = { AppUtils.launchLogActivity(this@TextFileEditActivity) }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Log1),
                                contentDescription = stringResource(R.string.real_time_logs),
                            )
                        }
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                                contentDescription = null,
                            )
                        }
                    },
                )
            },
            bottomBar = { EditorKeyBar() },
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                if (searchVisible) {
                    EditorSearchBar()
                }
                AndroidView(
                    factory = { context ->
                        ArrowTabCodeEditor(context).also { created ->
                            if (!::editor.isInitialized) onEditorCreated(created)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
        MiuixPopupHost()

        if (showMoreMenu) EditorMoreDialog()
        if (showDiscardDialog) EditorDiscardDialog()
        if (showClearLogDialog) {
            ConfirmDialog(
                title = stringResource(R.string.real_time_logs_clear),
                message = stringResource(R.string.real_time_logs_confirm),
                onConfirm = {
                    Logcat.default.clearLog()
                    toast(getString(R.string.real_time_logs_clear))
                },
                onDismiss = { showClearLogDialog = false },
            )
        }
        yamlErrorPrompt?.let { message ->
            ConfirmDialog(
                title = stringResource(R.string.text_editor_yaml_check),
                message = message,
                confirmText = stringResource(R.string.text_editor_save),
                onConfirm = { pendingYamlConfirm?.complete(true) },
                onDismiss = {
                    pendingYamlConfirm?.complete(false)
                    pendingYamlConfirm = null
                    yamlErrorPrompt = null
                },
            )
        }
    }

    @Composable
    private fun EditorSearchBar() {
        val findState = rememberTextFieldState(findQuery)
        val replaceState = rememberTextFieldState(replaceQuery)
        LaunchedEffect(findState) {
            snapshotFlow { findState.text.toString() }.collect(::onFindQueryChanged)
        }
        LaunchedEffect(replaceState) {
            snapshotFlow { replaceState.text.toString() }.collect { replaceQuery = it }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MiuixTheme.colorScheme.surface),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    state = findState,
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.text_editor_find),
                    useLabelAsPlaceholder = true,
                    insideMargin = DpSize(12.dp, 6.dp),
                    cornerRadius = 10.dp,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                Text(
                    text = matchInfoText,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                IconButton(
                    onClick = ::toggleRegex,
                    minWidth = 36.dp,
                    minHeight = 36.dp,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_baseline_regex_24),
                        contentDescription = stringResource(R.string.text_editor_regex),
                        tint = if (regexEnabled) {
                            MiuixTheme.colorScheme.primary
                        } else {
                            MiuixTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = ::findPrevious,
                    minWidth = 36.dp,
                    minHeight = 36.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                        contentDescription = stringResource(R.string.text_editor_find_prev),
                        modifier = Modifier.size(20.dp).rotate(180f),
                    )
                }
                IconButton(
                    onClick = ::findNextMatch,
                    minWidth = 36.dp,
                    minHeight = 36.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                        contentDescription = stringResource(R.string.text_editor_find_next),
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = ::closeSearch,
                    minWidth = 36.dp,
                    minHeight = 36.dp,
                ) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                        contentDescription = stringResource(R.string.text_editor_search_close),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    state = replaceState,
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.text_editor_replace_with),
                    useLabelAsPlaceholder = true,
                    insideMargin = DpSize(12.dp, 6.dp),
                    cornerRadius = 10.dp,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                TextButton(
                    text = stringResource(R.string.text_editor_replace_one),
                    onClick = ::replaceCurrent,
                    minWidth = 46.dp,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
                TextButton(
                    text = stringResource(R.string.text_editor_replace_all_button),
                    onClick = ::replaceAllMatches,
                    minWidth = 46.dp,
                    minHeight = 36.dp,
                    insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                )
            }
            HorizontalDivider()
        }
    }

    @Composable
    private fun EditorKeyBar() {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MiuixTheme.colorScheme.surface)
                .imePadding()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Save),
                    description = R.string.text_editor_save,
                    enabled = dirtyState,
                    onClick = ::saveIfDirty,
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Undo),
                    description = R.string.text_editor_undo,
                    enabled = canUndoState,
                    onClick = ::undo,
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Redo),
                    description = R.string.text_editor_redo,
                    enabled = canRedoState,
                    onClick = ::redo,
                )
                KeyBarButton(
                    painter = painterResource(R.drawable.ic_baseline_keyboard_tab_24),
                    description = R.string.text_editor_tab,
                    onClick = { sendKey(KeyEvent.KEYCODE_TAB) },
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                    description = R.string.text_editor_find_replace,
                    onClick = ::openSearch,
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    description = R.string.text_editor_left,
                    rotate = 90f,
                    onClick = { sendKey(KeyEvent.KEYCODE_DPAD_LEFT) },
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    description = R.string.text_editor_up,
                    rotate = 180f,
                    onClick = { sendKey(KeyEvent.KEYCODE_DPAD_UP) },
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    description = R.string.text_editor_down,
                    onClick = { sendKey(KeyEvent.KEYCODE_DPAD_DOWN) },
                )
                KeyBarButton(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.ArrowDown),
                    description = R.string.text_editor_right,
                    rotate = 270f,
                    onClick = { sendKey(KeyEvent.KEYCODE_DPAD_RIGHT) },
                )
            }
        }
    }

    @Composable
    private fun KeyBarButton(
        painter: Painter,
        description: Int,
        enabled: Boolean = true,
        rotate: Float = 0f,
        onClick: () -> Unit,
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
        ) {
            Icon(
                painter = painter,
                contentDescription = stringResource(description),
                tint = if (enabled) {
                    MiuixTheme.colorScheme.onSurface
                } else {
                    MiuixTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                },
                modifier = Modifier.size(22.dp).rotate(rotate),
            )
        }
    }

    @Composable
    private fun EditorMoreDialog() {
        OverlayDialog(
            show = true,
            title = null,
            onDismissRequest = { showMoreMenu = false },
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ArrowPreference(
                    title = stringResource(R.string.text_editor_editor_options),
                    startAction = { DialogIcon(MiuixIcons.Symbol.Tune) },
                    onClick = {
                        showMoreMenu = false
                        startActivity(Intent(this@TextFileEditActivity, EditorOptionsActivity::class.java))
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.real_time_logs_clear),
                    titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                    startAction = { DialogIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error) },
                    onClick = {
                        showMoreMenu = false
                        showClearLogDialog = true
                    },
                )
                SwitchPreference(
                    title = stringResource(R.string.text_editor_word_wrap),
                    startAction = { DialogIcon(MiuixIcons.Symbol.FitToScreen) },
                    checked = wordWrapState,
                    enabled = !isLargeFile,
                    onCheckedChange = { toggleWordWrap() },
                )
                SwitchPreference(
                    title = stringResource(R.string.text_editor_show_whitespace),
                    startAction = { DialogIcon(MiuixIcons.Symbol.Underline) },
                    checked = whitespaceState,
                    onCheckedChange = { toggleWhitespace() },
                )
                SwitchPreference(
                    title = stringResource(R.string.text_editor_tab_inserts_spaces),
                    startAction = { DialogIcon(MiuixIcons.Symbol.Keyboard) },
                    checked = tabSpacesState,
                    onCheckedChange = { toggleTabSpaces() },
                )
                if (TextFileSupport.detectScopeName(displayName) == "source.yaml") {
                    SwitchPreference(
                        title = stringResource(R.string.text_editor_yaml_check),
                        startAction = { DialogIcon(MiuixIcons.Symbol.ErrorCorrection) },
                        checked = yamlCheckState,
                        onCheckedChange = { toggleYamlCheck() },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        text = stringResource(android.R.string.cancel),
                        onClick = { showMoreMenu = false },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    @Composable
    private fun DialogIcon(
        symbol: VariableSymbol,
        tint: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.onSurface,
    ) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.padding(end = 16.dp).size(24.dp),
        )
    }

    @Composable
    private fun EditorDiscardDialog() {
        OverlayDialog(
            show = true,
            title = stringResource(R.string.text_editor_unsaved_changes),
            summary = stringResource(R.string.text_editor_confirm_discard_changes),
            onDismissRequest = { showDiscardDialog = false },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = { showDiscardDialog = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(R.string.text_editor_discard_changes),
                    onClick = {
                        showDiscardDialog = false
                        finish()
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.error,
                        textColor = MiuixTheme.colorScheme.onPrimary,
                    ),
                )
                TextButton(
                    text = stringResource(R.string.text_editor_save),
                    onClick = {
                        showDiscardDialog = false
                        saveFile { finish() }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    private fun formatSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        return "%.1f MB".format(mb)
    }

    private fun toast(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_DISPLAY_NAME = "display_name"
        private const val PREFS_NAME = "text_editor"
        private const val PREF_WORD_WRAP = "word_wrap"
        private const val PREF_SHOW_WHITESPACE = "show_whitespace"
        private const val PREF_USE_TAB = "use_tab"
        private const val PREF_FONT_SIZE = "font_size"
        private const val LARGE_FILE_PAGE_BYTES = 256 * 1024
        private const val PREFETCH_VIEWPORT_MULTIPLIER = 2
        private const val DEFERRED_HIGHLIGHT_DELAY_MS = 180L
        private const val YAML_CHECK_DEBOUNCE_MS = 500L
    }

    private class LargeFilePager(
        private val context: Context,
        private val uri: Uri,
    ) : AutoCloseable {

        private var pfd: ParcelFileDescriptor? = null
        private var channel: FileChannel? = null
        private var mappedSize: Long = 0L
        private var mappedOffset: Long = 0L
        private var stream: BufferedInputStream? = null
        private var sourceExhausted: Boolean = false
        private val decoder: CharsetDecoder = StandardCharsets.UTF_8.newDecoder()
        private var carry: ByteArray = ByteArray(0)

        val isFullyConsumed: Boolean
            get() = sourceExhausted && carry.isEmpty()

        init {
            if (!openMappedSource()) {
                openStreamSource()
            }
        }

        fun readNextTextPage(): String? {
            if (isFullyConsumed) return null
            val bytes = when {
                channel != null -> readMappedBytes(LARGE_FILE_PAGE_BYTES)
                stream != null -> readStreamBytes(LARGE_FILE_PAGE_BYTES)
                else -> ByteArray(0)
            }
            if (bytes.isEmpty() && isFullyConsumed) {
                return null
            }
            return decodeUtf8(bytes, sourceExhausted)
        }

        private fun openMappedSource(): Boolean {
            return try {
                val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return false
                val fileChannel = FileInputStream(descriptor.fileDescriptor).channel
                mappedSize = fileChannel.size()
                pfd = descriptor
                channel = fileChannel
                sourceExhausted = mappedSize == 0L
                true
            } catch (_: Exception) {
                try {
                    channel?.close()
                } catch (_: Throwable) {
                    // ignore
                }
                try {
                    pfd?.close()
                } catch (_: Throwable) {
                    // ignore
                }
                channel = null
                pfd = null
                false
            }
        }

        private fun openStreamSource() {
            stream = BufferedInputStream(
                context.contentResolver.openInputStream(uri)
                    ?: error("openInputStream returned null"),
            )
            sourceExhausted = false
        }

        private fun readMappedBytes(maxBytes: Int): ByteArray {
            val fileChannel = channel ?: return ByteArray(0)
            val remaining = mappedSize - mappedOffset
            if (remaining <= 0) {
                sourceExhausted = true
                return ByteArray(0)
            }
            val toRead = minOf(maxBytes.toLong(), remaining).toInt()
            val mapped = fileChannel.map(FileChannel.MapMode.READ_ONLY, mappedOffset, toRead.toLong())
            val out = ByteArray(toRead)
            mapped.get(out)
            mappedOffset += toRead
            if (mappedOffset >= mappedSize) sourceExhausted = true
            return out
        }

        private fun readStreamBytes(maxBytes: Int): ByteArray {
            val input = stream ?: return ByteArray(0)
            val buf = ByteArray(maxBytes)
            val read = input.read(buf)
            if (read < 0) {
                sourceExhausted = true
                return ByteArray(0)
            }
            return if (read == buf.size) buf else buf.copyOf(read)
        }

        private fun decodeUtf8(bytes: ByteArray, endInput: Boolean): String {
            val merged = if (carry.isEmpty()) {
                bytes
            } else {
                ByteArray(carry.size + bytes.size).also {
                    carry.copyInto(it, 0)
                    bytes.copyInto(it, carry.size)
                }
            }
            val inBuffer = ByteBuffer.wrap(merged)
            var outBuffer = CharBuffer.allocate((merged.size * decoder.maxCharsPerByte()).toInt() + 8)
            while (true) {
                val result = decoder.decode(inBuffer, outBuffer, endInput)
                if (result.isOverflow) {
                    val grown = CharBuffer.allocate(outBuffer.capacity() * 2)
                    outBuffer.flip()
                    grown.put(outBuffer)
                    outBuffer = grown
                    continue
                }
                if (result.isError) result.throwException()
                break
            }
            if (endInput) {
                while (true) {
                    val flush = decoder.flush(outBuffer)
                    if (flush.isOverflow) {
                        val grown = CharBuffer.allocate(outBuffer.capacity() * 2)
                        outBuffer.flip()
                        grown.put(outBuffer)
                        outBuffer = grown
                        continue
                    }
                    if (flush.isError) flush.throwException()
                    break
                }
                decoder.reset()
                carry = ByteArray(0)
            } else {
                val remain = inBuffer.remaining()
                carry = ByteArray(remain)
                if (remain > 0) inBuffer.get(carry)
            }
            outBuffer.flip()
            return outBuffer.toString()
        }

        override fun close() {
            try {
                stream?.close()
            } catch (_: Throwable) {
                // ignore
            }
            try {
                channel?.close()
            } catch (_: Throwable) {
                // ignore
            }
            try {
                pfd?.close()
            } catch (_: Throwable) {
                // ignore
            }
            stream = null
            channel = null
            pfd = null
            sourceExhausted = true
            carry = ByteArray(0)
            decoder.reset()
        }
    }
}
