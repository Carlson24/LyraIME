/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.R
import com.carlson.lyraime.data.packaging.BUILTIN_PACKAGE_ID
import com.carlson.lyraime.data.packaging.PackageStateManager
import com.carlson.lyraime.data.packaging.SchemaPackage
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.compose.prefs.rememberPreferenceValue
import com.carlson.lyraime.ui.main.MainViewModel
import com.carlson.lyraime.util.FeatureSupport
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Store
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PackageListSettingsScreen(
    onBack: () -> Unit,
    onOpenPlum: () -> Unit = {},
) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val scope = rememberCoroutineScope()
    var version by remember { mutableIntStateOf(0) }
    var renameTarget by remember { mutableStateOf<SchemaPackage?>(null) }
    var deleteTarget by remember { mutableStateOf<SchemaPackage?>(null) }
    var selectTarget by remember { mutableStateOf<SchemaPackage?>(null) }
    var currentSchemaId by remember { mutableStateOf("") }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }

    val packages = remember(version) { SchemaPackageManager.discoverPackages() }
    val enabledIds = remember(version) { SchemaPackageManager.getAllEnabledSchemaIds() }
    val activePackageId by AppPrefs.defaultInstance().profile.activePackageId.rememberPreferenceValue()
    val effectiveActiveId = SchemaPackageManager.resolvePackageId(activePackageId)

    LaunchedEffect(version) {
        currentSchemaId = runCatching {
            viewModel.rime.runOnReady { selectedSchemaId() }
        }.getOrDefault("")
    }

    SettingsPage(
        title = stringResource(R.string.packages_title),
        onBack = onBack,
        actions = {
            if (FeatureSupport.gitAndPlum) {
                IconButton(onClick = onOpenPlum) {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Store),
                        contentDescription = stringResource(R.string.plum_title),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        },
    ) { padding ->
        SettingsList(padding) {
            settingsSection(key = "packages") {
                packages.forEach { pkg ->
                    val enabled = enabledIds[pkg.id].orEmpty()
                    val selected = pkg.schemas.count { it.id in enabled }
                    val isActive = pkg.id == effectiveActiveId
                    val activeSchemaName = if (isActive && pkg.schemas.size > 1) {
                        pkg.schemas.find { it.id == currentSchemaId }?.name?.ifBlank { currentSchemaId }
                    } else {
                        null
                    }
                    val summary = when {
                        isActive && activeSchemaName != null ->
                            "$selected/${pkg.schemas.size} · ${stringResource(R.string.package_in_use_summary, activeSchemaName)}"

                        isActive -> "$selected/${pkg.schemas.size} · ${stringResource(R.string.package_in_use)}"

                        else -> "$selected/${pkg.schemas.size}"
                    }
                    val highlightColor = MiuixTheme.colorScheme.primary
                    val normalIconColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    ArrowPreference(
                        title = pkg.name,
                        summary = summary,
                        titleColor = BasicComponentDefaults.titleColor(
                            color = if (isActive) highlightColor else MiuixTheme.colorScheme.onBackground,
                        ),
                        summaryColor = BasicComponentDefaults.summaryColor(
                            color = if (isActive) highlightColor else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        ),
                        startAction = {
                            Icon(
                                painter = rememberSymbolPainter(MiuixIcons.Symbol.Layers),
                                contentDescription = null,
                                tint = if (isActive) highlightColor else normalIconColor,
                                modifier = Modifier.padding(end = 16.dp).size(24.dp),
                            )
                        },
                        modifier = if (isActive) {
                            Modifier.background(MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.15f))
                        } else {
                            Modifier
                        },
                        onClick = { selectTarget = pkg },
                        endActions = {
                            if (pkg.id != BUILTIN_PACKAGE_ID) {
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
        val highlightIndex = if (pkg.id == effectiveActiveId && pkg.schemas.size > 1) {
            pkg.schemas.indexOfFirst { it.id == currentSchemaId }
        } else {
            -1
        }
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
                            val activePackage = SchemaPackageManager.activePackageId
                            val preferredSchemaId = if (pkg.id == activePackage) {
                                selectedSchemaId()
                            } else {
                                PackageStateManager.getState(pkg.id).lastSchemaId
                            }
                            val targetSchemaId = SchemaPackageManager.resolveSchemaId(
                                packageSchemaIds = ids,
                                enabledIds = selectedIds,
                                preferredSchemaId = preferredSchemaId,
                            ) ?: selectedIds.first()
                            if (pkg.id != activePackage) {
                                selectSchemaCrossPackage(targetSchemaId)
                                setEnabledSchemata(selectedIds.toTypedArray())
                            } else {
                                setEnabledSchemata(selectedIds.toTypedArray())
                                if (targetSchemaId != preferredSchemaId) {
                                    selectSchema(targetSchemaId)
                                }
                            }
                        }
                        currentSchemaId = runCatching {
                            viewModel.rime.runOnReady { selectedSchemaId() }
                        }.getOrDefault("")
                        version++
                    }
                }
                selectTarget = null
            },
            highlightedIndices = if (highlightIndex >= 0) setOf(highlightIndex) else emptySet(),
            highlightLabel = if (highlightIndex >= 0) stringResource(R.string.package_in_use) else null,
        )
    }
}
