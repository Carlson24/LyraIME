/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.R
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.plum.PlumCatalogKind
import com.carlson.lyraime.data.plum.PlumCatalogRepository
import com.carlson.lyraime.data.plum.PlumCatalogVisibility
import com.carlson.lyraime.data.plum.PlumInstaller
import com.carlson.lyraime.data.plum.PlumParam
import com.carlson.lyraime.data.plum.PlumPrefs
import com.carlson.lyraime.data.plum.PlumProgress
import com.carlson.lyraime.data.plum.PlumRecipe
import com.carlson.lyraime.data.plum.PlumUnsupportedException
import com.carlson.lyraime.ui.compose.components.DialogRowIcon
import com.carlson.lyraime.ui.compose.components.SettingsInfoRow
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private enum class PlumStandardFilter { ALL, OFFICIAL, COMMUNITY, INSTALLED }

private sealed interface PlumFilterOption {
    data class Standard(val kind: PlumStandardFilter) : PlumFilterOption

    data class Category(val name: String) : PlumFilterOption
}

private data class PlumPendingConflict(
    val recipeId: String,
    val values: Map<String, String>,
    val conflicts: List<String>,
)

private data class PlumPendingInstall(
    val recipeId: String,
    val values: Map<String, String>,
)

@Composable
fun PlumSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val scope = rememberCoroutineScope()
    val prefs = remember { PlumPrefs(context) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    var catalog by remember { mutableStateOf<PlumCatalogRepository.Catalog?>(null) }
    var loading by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var reloadToken by remember { mutableIntStateOf(0) }
    var forceRefresh by remember { mutableStateOf(false) }

    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf<PlumFilterOption>(PlumFilterOption.Standard(PlumStandardFilter.ALL)) }
    var showFilterDialog by remember { mutableStateOf(false) }

    var installedIds by remember { mutableStateOf(PlumInstaller.records(context).keys) }
    var version by remember { mutableIntStateOf(0) }
    var autoDeploy by remember { mutableStateOf(prefs.autoDeploy) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    var detailRecipe by remember { mutableStateOf<PlumRecipe?>(null) }
    var detailValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var editingParam by remember { mutableStateOf<PlumParam?>(null) }

    val progressFlow = remember { MutableStateFlow<PlumProgress?>(null) }
    val progress by progressFlow.collectAsState()
    var installJob by remember { mutableStateOf<Job?>(null) }
    var installCancelling by remember { mutableStateOf(false) }
    var installingRecipe by remember { mutableStateOf<PlumRecipe?>(null) }
    var pendingConflict by remember { mutableStateOf<PlumPendingConflict?>(null) }
    var pendingInstall by remember { mutableStateOf<PlumPendingInstall?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    LaunchedEffect(reloadToken) {
        loading = true
        loadError = null
        try {
            catalog = PlumCatalogRepository.load(context, forceRefresh)
            loadError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Unable to load plum catalog")
            loadError = e.message ?: e.javaClass.simpleName
        } finally {
            loading = false
            forceRefresh = false
        }
    }

    LaunchedEffect(version) {
        installedIds = PlumInstaller.records(context).keys
    }

    fun requestInstall(
        recipe: PlumRecipe,
        values: Map<String, String>,
    ) {
        if (installJob?.isActive == true) {
            toast(context.getString(R.string.plum_busy))
            return
        }
        pendingInstall = PlumPendingInstall(recipe.id, values)
    }

    fun startInstall(
        recipe: PlumRecipe,
        values: Map<String, String>,
        overwriteConflicts: Boolean = false,
    ) {
        val current = catalog ?: return
        if (installJob?.isActive == true) {
            toast(context.getString(R.string.plum_busy))
            return
        }
        detailRecipe = null
        pendingConflict = null
        installingRecipe = recipe
        installCancelling = false
        progressFlow.value = PlumProgress.Resolving
        installJob = scope.launch {
            try {
                val result = PlumInstaller.install(
                    context = context,
                    catalog = current,
                    recipeId = recipe.id,
                    params = values,
                    overwriteConflicts = overwriteConflicts,
                ) { update -> progressFlow.value = update }
                version++
                if (result.conflicts.isNotEmpty()) {
                    pendingConflict = PlumPendingConflict(recipe.id, values, result.conflicts)
                } else if (result.installed == 0 && result.updated == 0) {
                    toast(context.getString(R.string.plum_nothing_to_update, recipe.name))
                } else {
                    toast(context.getString(R.string.plum_install_done, recipe.name))
                    if (prefs.autoDeploy) {
                        launch {
                            viewModel.rime.launchOnReady { it.deploy() }
                            toast(context.getString(R.string.plum_deployed))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: PlumUnsupportedException) {
                errorText = context.getString(
                    R.string.plum_unsupported_message,
                    e.recipeIds.joinToString(", "),
                )
            } catch (e: Throwable) {
                Timber.w(e, "Unable to install plum recipe ${recipe.id}")
                errorText = context.getString(
                    R.string.plum_install_failed,
                    e.message ?: e.javaClass.simpleName,
                )
            } finally {
                installingRecipe = null
                installCancelling = false
                progressFlow.value = null
            }
        }
    }

    val recipes = catalog?.recipes.orEmpty()
    val categories = catalog?.categories.orEmpty()
    val allLabel = stringResource(R.string.plum_filter_all)
    val officialLabel = stringResource(R.string.plum_filter_official)
    val communityLabel = stringResource(R.string.plum_filter_community)
    val installedLabel = stringResource(R.string.plum_filter_installed)
    val filterOptions = remember(categories) {
        buildList {
            add(PlumFilterOption.Standard(PlumStandardFilter.ALL))
            add(PlumFilterOption.Standard(PlumStandardFilter.OFFICIAL))
            add(PlumFilterOption.Standard(PlumStandardFilter.COMMUNITY))
            add(PlumFilterOption.Standard(PlumStandardFilter.INSTALLED))
            categories.forEach { add(PlumFilterOption.Category(it)) }
        }
    }

    fun filterLabel(option: PlumFilterOption): String = when (option) {
        is PlumFilterOption.Standard -> when (option.kind) {
            PlumStandardFilter.ALL -> allLabel
            PlumStandardFilter.OFFICIAL -> officialLabel
            PlumStandardFilter.COMMUNITY -> communityLabel
            PlumStandardFilter.INSTALLED -> installedLabel
        }

        is PlumFilterOption.Category -> option.name
    }

    val filtered = remember(recipes, query, filter, installedIds) {
        val keyword = query.trim().lowercase()
        val matched = recipes.filter { recipe ->
            if (!PlumCatalogVisibility.isBrowsable(recipe)) return@filter false
            val matchesQuery = keyword.isEmpty() ||
                recipe.id.lowercase().contains(keyword) ||
                recipe.name.lowercase().contains(keyword) ||
                recipe.description.lowercase().contains(keyword) ||
                recipe.source.orEmpty().lowercase().contains(keyword) ||
                recipe.provides.any { it.lowercase().contains(keyword) }
            if (!matchesQuery) return@filter false
            when (val current = filter) {
                is PlumFilterOption.Standard -> when (current.kind) {
                    PlumStandardFilter.ALL -> true
                    PlumStandardFilter.OFFICIAL -> recipe.catalog == PlumCatalogKind.OFFICIAL
                    PlumStandardFilter.COMMUNITY -> recipe.catalog == PlumCatalogKind.COMMUNITY
                    PlumStandardFilter.INSTALLED -> recipe.id in installedIds
                }

                is PlumFilterOption.Category -> recipe.category.substringBefore('/') == current.name
            }
        }
        // Installed recipes float to the top while keeping the catalog order within each group.
        val (installedRecipes, others) = matched.partition { it.id in installedIds }
        installedRecipes + others
    }

    val collectionRecipes = remember(filtered) { filtered.filter { it.isMeta } }
    val dataRecipes = remember(filtered) { filtered.filter { !it.isMeta } }

    val collectionsTitle = stringResource(R.string.plum_collections)
    val recipesTitle = stringResource(R.string.plum_recipes)

    SettingsPage(
        title = stringResource(R.string.plum_title),
        onBack = onBack,
        actions = {
            IconButton(
                onClick = {
                    forceRefresh = true
                    reloadToken++
                },
                enabled = !loading,
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
                    contentDescription = stringResource(R.string.plum_refresh),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) { padding ->
        SettingsList(padding) {
            settingsSection(key = "plum-search") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    InputField(
                        query = query,
                        onQueryChange = { query = it },
                        onSearch = { query = it },
                        expanded = query.isNotEmpty(),
                        onExpandedChange = {},
                        label = stringResource(R.string.plum_search),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                ArrowPreference(
                    title = stringResource(R.string.plum_filter),
                    summary = filterLabel(filter),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Filter) },
                    onClick = { showFilterDialog = true },
                )
                SwitchPreference(
                    title = stringResource(R.string.plum_auto_deploy),
                    summary = stringResource(R.string.plum_auto_deploy_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    checked = autoDeploy,
                    onCheckedChange = {
                        autoDeploy = it
                        prefs.autoDeploy = it
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.plum_clear_cache),
                    summary = PlumInstaller.repoCacheDir(context).absolutePath,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete) },
                    enabled = installJob?.isActive != true,
                    onClick = { showClearCacheConfirm = true },
                )
                when {
                    loading -> SettingsInfoRow(
                        title = stringResource(R.string.plum_loading),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Schedule) },
                    )

                    loadError != null -> ArrowPreference(
                        title = stringResource(R.string.plum_fetch_failed, loadError.orEmpty()),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                        onClick = {
                            forceRefresh = true
                            reloadToken++
                        },
                    )

                    catalog != null -> {
                        val current = catalog!!
                        val stamp = dateFormat.format(Date(current.fetchedAt))
                        SettingsInfoRow(
                            title = if (current.fromCache) {
                                stringResource(R.string.plum_catalog_cached, stamp)
                            } else {
                                stringResource(R.string.plum_catalog_updated, stamp)
                            },
                            summary = context.getString(R.string.plum_recipe_target, DataManager.userDataBaseDir.absolutePath),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Schedule) },
                        )
                    }
                }
            }

            if (collectionRecipes.isNotEmpty()) {
                settingsSection(title = collectionsTitle, key = "plum-collections") {
                    PlumRecipeRows(
                        recipes = collectionRecipes,
                        installedIds = installedIds,
                        enabled = installJob?.isActive != true,
                        onOpen = { recipe ->
                            detailValues = emptyMap()
                            detailRecipe = recipe
                        },
                        onInstall = { recipe -> requestInstall(recipe, emptyMap()) },
                    )
                }
            }

            if (dataRecipes.isNotEmpty()) {
                settingsSection(title = recipesTitle, key = "plum-recipes") {
                    PlumRecipeRows(
                        recipes = dataRecipes,
                        installedIds = installedIds,
                        enabled = installJob?.isActive != true,
                        onOpen = { recipe ->
                            detailValues = emptyMap()
                            detailRecipe = recipe
                        },
                        onInstall = { recipe -> requestInstall(recipe, emptyMap()) },
                    )
                }
            }

            if (collectionRecipes.isEmpty() && dataRecipes.isEmpty() && !loading && loadError == null) {
                settingsSection(key = "plum-empty") {
                    SettingsInfoRow(
                        title = stringResource(R.string.plum_catalog_empty),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Search) },
                    )
                }
            }
        }
    }

    if (showFilterDialog) {
        val selected = filterOptions.indexOf(filter)
        SingleChoiceDialog(
            title = stringResource(R.string.plum_filter),
            items = filterOptions.map(::filterLabel),
            selectedIndex = selected,
            onDismiss = { showFilterDialog = false },
            onSelect = { index ->
                filterOptions.getOrNull(index)?.let { filter = it }
                showFilterDialog = false
            },
        )
    }

    detailRecipe?.let { recipe ->
        PlumRecipeDialog(
            recipe = recipe,
            installed = recipe.id in installedIds,
            packageDir = PlumInstaller.packageDir(context, recipe.id),
            values = detailValues,
            onEditParam = { editingParam = it },
            onInstall = {
                requestInstall(recipe, detailValues)
                detailRecipe = null
            },
            onDismiss = { detailRecipe = null },
        )
    }

    editingParam?.let { param ->
        val recipe = detailRecipe
        val current = detailValues[param.name] ?: param.defaultValue
        val title = param.description.ifBlank { param.name }
        if (param.values.isNotEmpty()) {
            SingleChoiceDialog(
                title = title,
                items = param.values,
                selectedIndex = param.values.indexOf(current),
                onDismiss = { editingParam = null },
                onSelect = { index ->
                    param.values.getOrNull(index)?.let {
                        detailValues = detailValues + (param.name to it)
                    }
                    editingParam = null
                },
            )
        } else if (recipe != null) {
            TextInputDialog(
                title = title,
                initial = current.orEmpty(),
                onDismiss = { editingParam = null },
                onConfirm = { value ->
                    detailValues = detailValues + (param.name to value.trim())
                    editingParam = null
                },
            )
        }
    }

    pendingInstall?.let { pending ->
        val recipe = catalog?.recipe(pending.recipeId)
        if (recipe == null) {
            pendingInstall = null
        } else {
            val installed = recipe.id in installedIds
            ConfirmDialog(
                title = stringResource(
                    if (installed) R.string.plum_update_title else R.string.plum_install_title,
                    recipe.name,
                ),
                message = context.getString(
                    if (installed) {
                        R.string.plum_confirm_update_message
                    } else {
                        R.string.plum_confirm_install_message
                    },
                    recipe.name,
                    PlumInstaller.packageDir(context, recipe.id).absolutePath,
                ),
                onConfirm = {
                    startInstall(recipe, pending.values)
                    pendingInstall = null
                },
                onDismiss = { pendingInstall = null },
            )
        }
    }

    pendingConflict?.let { conflict ->
        val recipe = catalog?.recipe(conflict.recipeId)
        ConfirmDialog(
            title = stringResource(R.string.plum_conflict_title),
            message = context.getString(
                R.string.plum_conflict_message,
                conflict.conflicts.size,
                conflict.conflicts.take(12).joinToString("\n"),
            ),
            confirmText = stringResource(R.string.plum_conflict_overwrite),
            onConfirm = {
                val target = recipe
                if (target != null) startInstall(target, conflict.values, overwriteConflicts = true)
                pendingConflict = null
            },
            onDismiss = { pendingConflict = null },
        )
    }

    if (showClearCacheConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.plum_clear_cache),
            message = stringResource(R.string.plum_clear_cache_confirm),
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching { PlumInstaller.repoCacheDir(context).deleteRecursively() }
                    }
                    toast(context.getString(R.string.plum_clear_cache_done))
                }
                showClearCacheConfirm = false
            },
            onDismiss = { showClearCacheConfirm = false },
        )
    }

    installingRecipe?.let { recipe ->
        val installed = recipe.id in installedIds
        ProgressDialog(
            title = context.getString(
                if (installed) R.string.plum_update_title else R.string.plum_install_title,
                recipe.name,
            ),
            message = progressMessage(progress),
            progress = (progress as? PlumProgress.Cloning)?.takeIf { it.percent >= 0 }?.let { it.percent / 100f },
            onCancel = {
                installCancelling = true
                installJob?.cancel()
            },
            cancelling = installCancelling,
        )
    }

    errorText?.let { text ->
        PlumMessageDialog(
            title = stringResource(R.string.plum_error_title),
            message = text,
            onDismiss = { errorText = null },
        )
    }
}

@Composable
private fun PlumRecipeRows(
    recipes: List<PlumRecipe>,
    installedIds: Set<String>,
    enabled: Boolean,
    onOpen: (PlumRecipe) -> Unit,
    onInstall: (PlumRecipe) -> Unit,
) {
    recipes.forEach { recipe ->
        PlumRecipeRow(
            recipe = recipe,
            installed = recipe.id in installedIds,
            enabled = enabled,
            onClick = { onOpen(recipe) },
            onInstall = { onInstall(recipe) },
        )
    }
}

@Composable
private fun PlumRecipeRow(
    recipe: PlumRecipe,
    installed: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onInstall: () -> Unit,
) {
    val summary = buildList {
        add(recipe.id)
        recipe.source?.let { add(it) }
        if (recipe.schemaCount > 0) add(stringResource(R.string.plum_recipe_schemas, recipe.schemaCount))
        if (installed) add(stringResource(R.string.plum_installed))
    }.joinToString(" · ")
    ArrowPreference(
        title = recipe.name,
        summary = summary,
        startAction = {
            DialogRowIcon(
                if (recipe.isMeta) MiuixIcons.Symbol.Layers else MiuixIcons.Symbol.Translate,
            )
        },
        endActions = {
            val tint = if (installed) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
            IconButton(
                onClick = onInstall,
                enabled = enabled && !recipe.hasSteps,
            ) {
                Icon(
                    painter = rememberSymbolPainter(
                        if (installed) MiuixIcons.Symbol.Refresh else MiuixIcons.Symbol.Download,
                    ),
                    contentDescription = stringResource(
                        if (installed) R.string.plum_update else R.string.plum_install,
                    ),
                    tint = tint,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun PlumRecipeDialog(
    recipe: PlumRecipe,
    installed: Boolean,
    packageDir: File,
    values: Map<String, String>,
    onEditParam: (PlumParam) -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = recipe.name,
        summary = recipe.description.ifBlank { recipe.id },
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                recipe.source?.let { PlumInfoLine(stringResource(R.string.plum_recipe_source, it)) }
                if (recipe.schemaCount > 0) {
                    PlumInfoLine(stringResource(R.string.plum_recipe_schemas, recipe.schemaCount))
                }
                if (recipe.dependencies.isNotEmpty()) {
                    PlumInfoLine(
                        stringResource(
                            R.string.plum_recipe_dependencies,
                            recipe.dependencies.joinToString(", "),
                        ),
                    )
                }
                PlumInfoLine(stringResource(R.string.plum_recipe_target, packageDir.absolutePath))
                if (recipe.hasSteps) {
                    PlumInfoLine(
                        text = stringResource(R.string.plum_recipe_unsupported),
                        color = MiuixTheme.colorScheme.error,
                    )
                }
                if (recipe.params.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.plum_options),
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    recipe.params.forEach { param ->
                        ArrowPreference(
                            title = if (param.required) "${param.name} *" else param.name,
                            summary = values[param.name]
                                ?: param.defaultValue
                                ?: stringResource(R.string.plum_option_missing),
                            onClick = { onEditParam(param) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = stringResource(if (installed) R.string.plum_update else R.string.plum_install),
                    enabled = !recipe.hasSteps,
                    onClick = onInstall,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun PlumInfoLine(
    text: String,
    color: androidx.compose.ui.graphics.Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    Text(
        text = text,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    )
}

@Composable
private fun PlumMessageDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = message,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            )
            Spacer(Modifier.height(12.dp))
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun progressMessage(progress: PlumProgress?): String = when (progress) {
    null, PlumProgress.Resolving -> stringResource(R.string.plum_progress_resolving)

    is PlumProgress.Cloning -> if (progress.percent < 0) {
        stringResource(R.string.plum_progress_cloning_indeterminate, progress.repository)
    } else {
        stringResource(R.string.plum_progress_cloning, progress.repository, progress.percent)
    }

    is PlumProgress.Copying -> stringResource(
        R.string.plum_progress_copying,
        "${progress.recipeName} · ${progress.file}",
    )

    PlumProgress.Finishing -> stringResource(R.string.plum_progress_finishing)
}
