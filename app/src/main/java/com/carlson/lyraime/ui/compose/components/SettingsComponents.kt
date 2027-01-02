/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.compose.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.ExpandLess
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

@Composable
fun SettingsPage(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            TopAppBar(
                title = title,
                expandable = false,
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                                contentDescription = null,
                            )
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        content(padding)
    }
    MiuixPopupHost()
}

@Composable
fun HomePage(
    title: String,
    subtitle: String,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues, ScrollBehavior) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    Scaffold(
        topBar = {
            TopAppBar(
                title = title,
                subtitle = subtitle,
                actions = actions,
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        content(padding, scrollBehavior)
    }
    MiuixPopupHost()
}

@Composable
fun SettingsList(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior? = null,
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (scrollBehavior != null) {
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                } else {
                    Modifier
                },
            ),
        state = state,
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        content = content,
    )
}

fun LazyListScope.settingsSection(
    title: String? = null,
    key: String = title ?: "section",
    collapsible: Boolean = false,
    expanded: Boolean = true,
    onToggle: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (title != null) {
        item(key = "title:$key") {
            if (collapsible) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle?.invoke() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SmallTitle(
                        text = title,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        painter = rememberSymbolPainter(
                            if (expanded) MiuixIcons.Symbol.ExpandLess else MiuixIcons.Symbol.ExpandMore1,
                        ),
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onBackgroundVariant,
                        modifier = Modifier.padding(end = 16.dp).size(18.dp),
                    )
                }
            } else {
                SmallTitle(text = title)
            }
        }
    }
    if (!collapsible || expanded) {
        item(key = "card:$key") {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth(), content = content)
            }
        }
    }
}

@Composable
fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp),
        color = MiuixTheme.colorScheme.dividerLine,
    )
}

/** Leading icon for a settings list or dialog action row. */
@Composable
fun DialogRowIcon(
    symbol: VariableSymbol,
    tint: Color = MiuixTheme.colorScheme.onSurface,
) {
    Icon(
        painter = rememberSymbolPainter(symbol),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.padding(end = 16.dp).size(24.dp),
    )
}

@Composable
fun SettingsInfoRow(
    title: String,
    summary: String? = null,
    modifier: Modifier = Modifier,
    startAction: @Composable (() -> Unit)? = null,
) {
    BasicComponent(
        modifier = modifier,
        title = title,
        summary = summary,
        startAction = startAction,
    )
}

/** Clickable settings row showing the current value on the right without a trailing arrow. */
@Composable
fun SettingsValueRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    startAction: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    holdDownState: Boolean = false,
    enabled: Boolean = true,
) {
    val valueColor = if (enabled) {
        MiuixTheme.colorScheme.onSurfaceVariantActions
    } else {
        MiuixTheme.colorScheme.disabledOnSecondaryVariant
    }
    BasicComponent(
        modifier = modifier,
        title = title,
        startAction = startAction,
        endActions = {
            Text(
                text = value,
                modifier = Modifier.weight(1f, fill = false),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = valueColor,
                textAlign = TextAlign.End,
                overflow = TextOverflow.Ellipsis,
            )
        },
        onClick = onClick,
        holdDownState = holdDownState,
        enabled = enabled,
    )
}
