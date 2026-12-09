/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.main

import android.content.ClipData
import android.os.Bundle
import android.view.Gravity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.osfans.trime.R
import com.osfans.trime.data.db.ClipboardHelper
import com.osfans.trime.data.db.DatabaseBean
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import splitties.systemservices.clipboardManager
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Duration.Companion.milliseconds

class ClipSearchActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes.gravity = Gravity.TOP
        setContent {
            TrimeComposeTheme {
                ClipSearchScreen(
                    onCancel = { finish() },
                    onSelect = { entry ->
                        clipboardManager.setPrimaryClip(ClipData.newPlainText(null, entry.text))
                        finish()
                    },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        finish()
    }
}

@Composable
private fun ClipSearchScreen(
    onCancel: () -> Unit,
    onSelect: (DatabaseBean) -> Unit,
) {
    val state = rememberTextFieldState("")
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { query = it }
    }
    LaunchedEffect(query) {
        delay(300.milliseconds)
        debouncedQuery = query.trim()
    }
    val pagingItems = remember(debouncedQuery) {
        if (debouncedQuery.isEmpty()) {
            flowOf(PagingData.empty<DatabaseBean>())
        } else {
            Pager(PagingConfig(pageSize = 16, enablePlaceholders = false)) {
                ClipboardHelper.searchEntriesPager(debouncedQuery)
            }.flow
        }
    }.collectAsLazyPagingItems()

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        TextField(
            state = state,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            label = stringResource(R.string.clipboard_search_hint),
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalItemSpacing = 8.dp,
            ) {
                items(
                    count = pagingItems.itemCount,
                    key = pagingItems.itemKey { it.id },
                    contentType = pagingItems.itemContentType { "clipboard" },
                ) { index ->
                    pagingItems[index]?.let { entry ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onSelect(entry) },
                        ) {
                            Text(
                                text = displayText(entry),
                                color = MiuixTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
            if (debouncedQuery.isNotEmpty() && pagingItems.itemCount == 0) {
                Text(
                    text = stringResource(R.string.clipboard_search_no_results),
                    modifier = Modifier.align(Alignment.Center),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = onCancel,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

private fun displayText(entry: DatabaseBean): String {
    if (entry.isUriEntry()) {
        val uri = runCatching { android.net.Uri.parse(entry.text) }.getOrNull()
        val name = uri?.lastPathSegment?.let { android.net.Uri.decode(it) }
        return name ?: "file"
    }
    return entry.text.take(160)
}
