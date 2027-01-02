/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.main.clipsearch

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.paging.LoadState
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.carlson.lyraime.R
import com.carlson.lyraime.data.db.ClipboardCategory
import com.carlson.lyraime.data.db.ClipboardHelper
import com.carlson.lyraime.data.db.DatabaseBean
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import com.carlson.lyraime.util.ignoreErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SearchClearButton
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Pin
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.icon.symbol.Unpin
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import kotlin.time.Duration.Companion.milliseconds

private val searchCategories = listOf(
    ClipboardCategory.All,
    ClipboardCategory.Favorites,
    ClipboardCategory.Local,
    ClipboardCategory.Remote,
)

@Composable
fun ClipSearchScreen(
    onCancel: () -> Unit,
    onCopy: (DatabaseBean) -> Unit,
    onEdit: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardPrefs = remember { AppPrefs.defaultInstance().clipboard }
    val maskSensitive by clipboardPrefs.clipboardMaskSensitive.rememberPreferenceValue()

    val textState = rememberTextFieldState("")
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val query = textState.text.toString()
    var debouncedQuery by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ClipboardCategory.All) }
    var regexMode by remember { mutableStateOf(false) }
    var regexResults by remember { mutableStateOf<List<DatabaseBean>>(emptyList()) }
    var regexLoading by remember { mutableStateOf(false) }
    var regexRevision by remember { mutableStateOf(0) }
    var actionEntry by remember { mutableStateOf<DatabaseBean?>(null) }
    var pendingDelete by remember { mutableStateOf<DatabaseBean?>(null) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            debouncedQuery = ""
            return@LaunchedEffect
        }
        delay(250.milliseconds)
        debouncedQuery = trimmed
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        regexRevision++
    }

    val pagingItems = remember(debouncedQuery, category, regexMode) {
        if (regexMode || debouncedQuery.isEmpty()) {
            flowOf(PagingData.empty<DatabaseBean>())
        } else {
            Pager(PagingConfig(pageSize = 20, enablePlaceholders = false)) {
                ClipboardHelper.searchEntriesPager(debouncedQuery, category)
            }.flow
        }
    }.collectAsLazyPagingItems()
    val isRefreshing = debouncedQuery.isNotEmpty() &&
        !regexMode &&
        pagingItems.loadState.refresh is LoadState.Loading

    val regexResult = remember(debouncedQuery, regexMode) {
        if (regexMode && debouncedQuery.isNotEmpty()) {
            runCatching { Regex(debouncedQuery, RegexOption.IGNORE_CASE) }
        } else {
            null
        }
    }
    val regex = regexResult?.getOrNull()
    val regexInvalid = regexResult?.isFailure == true

    LaunchedEffect(regexMode, debouncedQuery, category, regexRevision) {
        if (!regexMode) {
            regexResults = emptyList()
            regexLoading = false
            return@LaunchedEffect
        }
        if (debouncedQuery.isEmpty() || regex == null) {
            regexResults = emptyList()
            regexLoading = false
            return@LaunchedEffect
        }
        regexLoading = true
        regexResults = withContext(Dispatchers.Default) {
            val matches = mutableListOf<DatabaseBean>()
            ClipboardHelper.getSearchCandidates(category).forEach { entry ->
                currentCoroutineContext().ensureActive()
                if (regex.containsMatchIn(entry.text)) matches += entry
            }
            matches
        }
        regexLoading = false
    }

    val loading = if (regexMode) regexLoading else isRefreshing
    val resultCount = if (regexMode) regexResults.size else pagingItems.itemCount
    val maxResultsHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp
    val gridState = rememberLazyStaggeredGridState()
    LaunchedEffect(debouncedQuery, category, regexMode) {
        if (resultCount > 0) {
            gridState.scrollToItem(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextField(
                state = textState,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                label = stringResource(
                    if (regexMode) R.string.clipboard_search_regex_hint else R.string.clipboard_search_hint,
                ),
                useLabelAsPlaceholder = true,
                lineLimits = TextFieldLineLimits.SingleLine,
                leadingIcon = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Search),
                        contentDescription = null,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        SearchClearButton(
                            onClick = { textState.setTextAndPlaceCursorAtEnd("") },
                            contentDescription = stringResource(R.string.clipboard_search_clear),
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                },
            )
            IconButton(
                onClick = { regexMode = !regexMode },
                minWidth = 36.dp,
                minHeight = 36.dp,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_baseline_regex_24),
                    contentDescription = stringResource(R.string.clipboard_search_regex),
                    tint = if (regexMode) {
                        MiuixTheme.colorScheme.primary
                    } else {
                        MiuixTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(
                onClick = onCancel,
                minWidth = 36.dp,
                minHeight = 36.dp,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = stringResource(android.R.string.cancel),
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Box(modifier = Modifier.widthIn(max = 264.dp)) {
                TabRow(
                    tabs = searchCategories.map { stringResource(it.titleRes) },
                    selectedTabIndex = searchCategories.indexOf(category),
                    onTabSelected = { category = searchCategories[it] },
                    minWidth = 60.dp,
                    maxWidth = 60.dp,
                    itemSpacing = 8.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp, max = maxResultsHeight),
        ) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                state = gridState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalItemSpacing = 8.dp,
            ) {
                if (regexMode) {
                    items(
                        items = regexResults,
                        key = { it.id },
                        contentType = { "clipboard" },
                    ) { entry ->
                        ClipSearchEntryCard(
                            entry = entry,
                            query = "",
                            regex = regex,
                            maskSensitive = maskSensitive,
                            onClick = { onCopy(entry) },
                            onLongClick = {
                                keyboard?.hide()
                                actionEntry = entry
                            },
                        )
                    }
                } else {
                    items(
                        count = pagingItems.itemCount,
                        key = pagingItems.itemKey { it.id },
                        contentType = pagingItems.itemContentType { "clipboard" },
                    ) { index ->
                        val entry = pagingItems[index]
                        if (entry != null) {
                            ClipSearchEntryCard(
                                entry = entry,
                                query = debouncedQuery,
                                regex = null,
                                maskSensitive = maskSensitive,
                                onClick = { onCopy(entry) },
                                onLongClick = {
                                    keyboard?.hide()
                                    actionEntry = entry
                                },
                            )
                        }
                    }
                }
            }

            when {
                regexInvalid -> {
                    SearchHint(
                        text = stringResource(R.string.clipboard_search_invalid_regex),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                debouncedQuery.isEmpty() -> {
                    SearchHint(
                        text = stringResource(
                            if (regexMode) {
                                R.string.clipboard_search_regex_hint
                            } else {
                                R.string.clipboard_search_empty_hint
                            },
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                !loading && resultCount == 0 -> {
                    SearchHint(
                        text = stringResource(R.string.clipboard_search_no_results),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
        }
    }

    actionEntry?.let { entry ->
        ClipSearchActionSheet(
            entry = entry,
            onDismiss = { actionEntry = null },
            onCopy = {
                actionEntry = null
                onCopy(entry)
            },
            onTogglePin = {
                actionEntry = null
                scope.launch {
                    if (entry.pinned) {
                        ClipboardHelper.unpin(entry.id)
                    } else {
                        ClipboardHelper.pin(entry.id)
                    }
                    regexRevision++
                }
            },
            onEdit = {
                actionEntry = null
                onEdit(entry.id)
            },
            onShare = {
                actionEntry = null
                shareEntry(context, entry)
            },
            onDelete = {
                actionEntry = null
                pendingDelete = entry
            },
        )
    }

    pendingDelete?.let { entry ->
        DeleteConfirmSheet(
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                scope.launch {
                    ClipboardHelper.delete(entry.id)
                    regexRevision++
                    Toast.makeText(context, R.string.clipboard_search_deleted, Toast.LENGTH_SHORT).show()
                }
            },
        )
    }
}

@Composable
private fun ClipSearchEntryCard(
    entry: DatabaseBean,
    query: String,
    regex: Regex?,
    maskSensitive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val masked = entry.sensitive && maskSensitive
    val snippet = remember(entry.text, query, regex, masked) {
        if (regex != null) {
            buildSearchSnippet(entry.text, regex, masked)
        } else {
            buildSearchSnippet(entry.text, query, masked)
        }
    }
    val highlightColor = MiuixTheme.colorScheme.primary
    val highlightedText = remember(snippet, highlightColor) {
        buildAnnotatedString {
            append(snippet.text)
            snippet.highlights.forEach { range ->
                if (range.first >= 0 && range.last < length) {
                    addStyle(
                        SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold),
                        range.first,
                        range.last + 1,
                    )
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onLongPress = onLongClick,
        showIndication = true,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = highlightedText,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceContainer,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
            if (entry.pinned || masked) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (entry.pinned) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Pin),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (masked) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Lock),
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipSearchActionSheet(
    entry: DatabaseBean,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    WindowBottomSheet(
        show = true,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            BasicComponent(
                title = stringResource(android.R.string.copy),
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Copy) },
                onClick = onCopy,
            )
            BasicComponent(
                title = stringResource(
                    if (entry.pinned) R.string.remove_from_favorites else R.string.add_to_favorites,
                ),
                startAction = {
                    DialogRowIcon(if (entry.pinned) MiuixIcons.Symbol.Unpin else MiuixIcons.Symbol.Pin)
                },
                onClick = onTogglePin,
            )
            BasicComponent(
                title = stringResource(R.string.edit),
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Edit) },
                onClick = onEdit,
            )
            BasicComponent(
                title = stringResource(R.string.share),
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Share) },
                onClick = onShare,
            )
            BasicComponent(
                title = stringResource(R.string.delete),
                titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                startAction = {
                    DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error)
                },
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun DeleteConfirmSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    WindowBottomSheet(
        show = true,
        title = stringResource(R.string.delete),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = stringResource(R.string.clipboard_search_delete_confirm),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                )
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onConfirm,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun SearchHint(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.padding(24.dp),
        style = MiuixTheme.textStyles.body2,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        textAlign = TextAlign.Center,
    )
}

private fun shareEntry(
    context: Context,
    entry: DatabaseBean,
) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, entry.text)
    }
    ignoreErrors {
        context.startActivity(Intent.createChooser(send, null))
    }
}
