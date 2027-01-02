/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.R
import com.carlson.lyraime.core.SchemaItem
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun SchemaListSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val scope = rememberCoroutineScope()

    val items = remember { mutableStateListOf<SchemaItem>() }
    var allSchemas by remember { mutableStateOf<List<SchemaItem>>(emptyList()) }
    var editMode by remember { mutableStateOf(false) }
    val selected = remember { mutableStateListOf<String>() }
    var loaded by remember { mutableStateOf(false) }
    var persistVersion by remember { mutableIntStateOf(0) }
    var showAdd by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val available = viewModel.rime.runOnReady { availableSchemata().toList() }
            .map { it.copy(name = SchemaPackageManager.getSchemaDisplayName(it.id, it.name)) }
        val enabled = viewModel.rime.runOnReady { enabledSchemata().map { it.id }.toSet() }
        allSchemas = available
        items.clear()
        items.addAll(available.filter { it.id in enabled })
        loaded = true
    }

    LaunchedEffect(persistVersion) {
        if (!loaded || persistVersion == 0) return@LaunchedEffect
        viewModel.rime.runOnReady { setEnabledSchemata(items.map { it.id }.toTypedArray()) }
        withContext(Dispatchers.IO) { viewModel.rime.runOnReady { deploy() } }
    }

    SettingsPage(
        title = stringResource(R.string.schemata),
        onBack = {
            if (editMode) {
                editMode = false
                selected.clear()
            } else {
                onBack()
            }
        },
        actions = {
            if (items.isNotEmpty()) {
                if (editMode) {
                    IconButton(
                        onClick = {
                            val removed = items.filter { it.id in selected }
                            items.removeAll(removed)
                            selected.clear()
                            editMode = false
                            persistVersion++
                        },
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            editMode = true
                            selected.clear()
                        },
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        },
    ) { padding ->
        SettingsList(padding) {
            settingsSection(key = "schema-add") {
                ArrowPreference(
                    title = stringResource(R.string.enable_schemata),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Add) },
                    onClick = { showAdd = true },
                )
            }
            settingsSection(key = "schema-list") {
                items.forEach { item ->
                    if (editMode) {
                        CheckboxPreference(
                            title = item.name.ifBlank { item.id },
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Translate) },
                            checked = item.id in selected,
                            onCheckedChange = { checked ->
                                if (checked) selected.add(item.id) else selected.remove(item.id)
                            },
                        )
                    } else {
                        ArrowPreference(
                            title = item.name.ifBlank { item.id },
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Translate) },
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        val available = allSchemas.filter { schema -> items.none { it.id == schema.id } }
        MultiChoiceDialog(
            title = stringResource(R.string.enable_schemata),
            items = available.map { it.name.ifBlank { it.id } },
            checked = BooleanArray(available.size),
            onDismiss = { showAdd = false },
            onConfirm = { checked ->
                val toAdd = available.filterIndexed { index, _ -> checked.getOrElse(index) { false } }
                if (toAdd.isNotEmpty()) {
                    items.addAll(toAdd)
                    persistVersion++
                }
                showAdd = false
            },
        )
    }
}
