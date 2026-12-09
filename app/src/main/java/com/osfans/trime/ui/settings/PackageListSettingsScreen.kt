/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.osfans.trime.R
import com.osfans.trime.data.packaging.PackageStateManager
import com.osfans.trime.data.packaging.SchemaPackage
import com.osfans.trime.data.packaging.SchemaPackageManager
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.main.MainViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun PackageListSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<SchemaPackage?>(null) }
    var deleteTarget by remember { mutableStateOf<SchemaPackage?>(null) }
    var selectTarget by remember { mutableStateOf<SchemaPackage?>(null) }

    val packages = remember(version) { SchemaPackageManager.discoverPackages() }
    val enabledIds = remember(version) { SchemaPackageManager.getAllEnabledSchemaIds() }

    SettingsPage(title = stringResource(R.string.packages_title), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "packages") {
                packages.forEach { pkg ->
                    val enabled = enabledIds[pkg.id].orEmpty()
                    val selected = pkg.schemas.count { it.id in enabled }
                    ArrowPreference(
                        title = pkg.name,
                        summary = "$selected/${pkg.schemas.size}",
                        onClick = { selectTarget = pkg },
                        endActions = {
                            Row(modifier = Modifier.padding(end = 4.dp)) {
                                IconButton(onClick = { renameTarget = pkg }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Edit),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                IconButton(onClick = { deleteTarget = pkg }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    renameTarget?.let { pkg ->
        TextInputDialog(
            title = stringResource(R.string.package_rename),
            initial = pkg.name,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                PackageStateManager.setCustomName(pkg.id, newName.trim())
                renameTarget = null
                version++
            },
        )
    }

    deleteTarget?.let { pkg ->
        ConfirmDialog(
            title = stringResource(R.string.delete),
            message = context.getString(R.string.package_confirm_delete, pkg.name),
            onConfirm = {
                SchemaPackageManager.deletePackage(pkg.id)
                deleteTarget = null
                version++
            },
            onDismiss = { deleteTarget = null },
        )
    }

    selectTarget?.let { pkg ->
        val ids = pkg.schemas.map { it.id }
        val checked = pkg.schemas.map { it.id in enabledIds[pkg.id].orEmpty() }.toBooleanArray()
        MultiChoiceDialog(
            title = "${pkg.name} — ${stringResource(R.string.select_schemata)}",
            items = pkg.schemas.map { it.name.ifEmpty { it.id } },
            checked = checked,
            onDismiss = { selectTarget = null },
            onConfirm = { selected ->
                val selectedIds = ids.filterIndexed { index, _ -> selected.getOrElse(index) { false } }
                if (selectedIds.isNotEmpty()) {
                    scope.launch {
                        viewModel.rime.runOnReady {
                            selectSchemaCrossPackage(selectedIds.first())
                            setEnabledSchemata(selectedIds.toTypedArray())
                            selectSchema(selectedIds.first())
                        }
                    }
                }
                selectTarget = null
                version++
            },
        )
    }
}
