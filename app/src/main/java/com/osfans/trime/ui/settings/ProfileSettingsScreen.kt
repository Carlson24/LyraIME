/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.osfans.trime.data.backup.BackupData
import com.osfans.trime.data.backup.BackupManager
import com.osfans.trime.data.backup.WebDavSync
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.packaging.BUILTIN_PACKAGE_ID
import com.osfans.trime.data.packaging.SchemaPackageManager
import com.osfans.trime.data.prefs.AppPrefs
import com.osfans.trime.data.stats.InputStatsRepository
import com.osfans.trime.ui.compose.components.DialogRowIcon
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.prefs.rememberPreferenceValue
import com.osfans.trime.ui.main.MainViewModel
import com.osfans.trime.util.ResourceUtils
import com.osfans.trime.util.getFileFromUri
import com.osfans.trime.util.openFolderInDocumentsUi
import com.osfans.trime.worker.BackgroundSyncWork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.NumberPicker
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.BackupData
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.Wlan
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import java.io.File
import java.util.Locale

@Composable
fun ProfileSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val prefs = AppPrefs.defaultInstance().profile
    val scope = rememberCoroutineScope()

    val periodicSync by prefs.periodicBackgroundSync.rememberPreferenceValue()
    val syncTime by prefs.periodicBackgroundSyncTime.rememberPreferenceValue()
    val lastSyncTime by prefs.lastBackgroundSyncTime.rememberPreferenceValue()
    val lastSyncStatus by prefs.lastBackgroundSyncStatus.rememberPreferenceValue()
    val webdavEnabled by prefs.webdavEnabled.rememberPreferenceValue()
    val webdavUrl by prefs.webdavUrl.rememberPreferenceValue()
    val webdavUsername by prefs.webdavUsername.rememberPreferenceValue()
    val webdavPassword by prefs.webdavPassword.rememberPreferenceValue()
    val webdavRemotePath by prefs.webdavRemotePath.rememberPreferenceValue()

    var editing by remember { mutableStateOf<TextEditTarget?>(null) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showSyncDirection by remember { mutableStateOf(false) }
    var showReset by remember { mutableStateOf(false) }
    var showBackupSelect by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<BackupData?>(null) }
    var pendingBackupFile by remember { mutableStateOf<File?>(null) }
    var loading by remember { mutableStateOf<String?>(null) }
    var restartPrompt by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun triggerFullSync() {
        scope.launch {
            BackgroundSyncWork.pullWebDavIfEnabled()
            InputStatsRepository.refreshExternalStats()
            withContext(Dispatchers.IO) { BackgroundSyncWork.backupSettingsToSyncDir() }
            viewModel.rime.runOnReady { syncUserData() }
            BackgroundSyncWork.pushWebDavIfEnabled()
        }
    }

    fun runWebDavAction(pull: Boolean, merge: Boolean, push: Boolean) {
        scope.launch {
            var downloaded = 0
            var uploaded = 0
            if (pull) {
                val result = withContext(Dispatchers.IO) { WebDavSync.pullFromServer() }
                result.fold(
                    onSuccess = { downloaded = it },
                    onFailure = {
                        toast(context.getString(R.string.webdav_sync_failure, it.message))
                        return@launch
                    },
                )
                InputStatsRepository.refreshExternalStats()
            }
            if (merge) {
                viewModel.rime.runOnReady { syncUserData() }
            }
            if (push) {
                val result = withContext(Dispatchers.IO) { WebDavSync.pushToServer() }
                result.fold(
                    onSuccess = { uploaded = it },
                    onFailure = {
                        toast(context.getString(R.string.webdav_sync_failure, it.message))
                        return@launch
                    },
                )
            }
            val detail = when {
                pull && push -> "$downloaded downloaded, $uploaded uploaded"
                pull -> "$downloaded files"
                else -> "$uploaded files"
            }
            toast(context.getString(R.string.webdav_sync_success) + " ($detail)")
        }
    }

    val backupSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val file = pendingBackupFile
        pendingBackupFile = null
        if (uri == null || file == null) {
            file?.delete()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        file.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Cannot open output")
                }.isSuccess
            }
            file.delete()
            toast(context.getString(if (ok) R.string.backup_success else R.string.backup_failure))
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loading = context.getString(R.string.restore)
            val file = withContext(Dispatchers.IO) { context.getFileFromUri(uri) }
            if (file == null || !file.exists()) {
                loading = null
                toast(context.getString(R.string.backup_file_invalid))
                return@launch
            }
            val data = withContext(Dispatchers.IO) { BackupManager.loadBackupFromFile(file).getOrNull() }
            loading = null
            if (data == null) {
                toast(context.getString(R.string.backup_file_invalid))
                return@launch
            }
            if (data.version > BackupData.CURRENT_VERSION) {
                toast(context.getString(R.string.backup_version_too_new))
                return@launch
            }
            pendingRestore = data
        }
    }

    fun performBackup(includePreferences: Boolean, includeClipboard: Boolean, includeTasks: Boolean, includeStats: Boolean) {
        scope.launch {
            loading = context.getString(R.string.backup)
            val file = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.cacheDir, "temp_backup.json").also { it.delete() }
                    val data = BackupManager.createBackup(
                        includePreferences = includePreferences,
                        includeClipboard = includeClipboard,
                        includeCustomTasks = includeTasks,
                        includeInputStats = includeStats,
                    )
                    BackupManager.saveBackupToFile(data, File(context.cacheDir, "temp_backup.json")).getOrThrow()
                    File(context.cacheDir, "temp_backup.json")
                }.getOrNull()
            }
            loading = null
            if (file == null) {
                toast(context.getString(R.string.backup_failure))
                return@launch
            }
            pendingBackupFile = file
            backupSaveLauncher.launch("trime_backup_${System.currentTimeMillis()}.json")
        }
    }

    fun restore(data: BackupData, prefs: Boolean, clipboard: Boolean, tasks: Boolean, stats: Boolean) {
        scope.launch {
            loading = context.getString(R.string.restore)
            val result = withContext(Dispatchers.IO) {
                BackupManager.restoreBackup(
                    data,
                    restorePreferences = prefs,
                    restoreClipboard = clipboard,
                    restoreCustomTasks = tasks,
                    restoreInputStats = stats,
                )
            }
            loading = null
            toast(context.getString(if (result.isSuccess) R.string.restore_success else R.string.restore_failure))
            if (result.isSuccess && prefs) restartPrompt = true
        }
    }

    val storageTitle = stringResource(R.string.storage)
    val syncTitle = stringResource(R.string.synchronization)
    val maintenanceTitle = stringResource(R.string.maintenance)
    val backupTitle = stringResource(R.string.backup_and_restore)

    SettingsPage(title = stringResource(R.string.profile_and_synchronization), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(title = storageTitle) {
                ArrowPreference(
                    title = stringResource(R.string.user_data_dir),
                    summary = DataManager.userDataBaseDir.absolutePath,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                    onClick = {
                        if (!context.openFolderInDocumentsUi(DataManager.userDataBaseDir)) {
                            toast(context.getString(R.string.file_manager_unavailable))
                        }
                    },
                )
            }
            settingsSection(title = syncTitle) {
                ArrowPreference(
                    title = stringResource(R.string.sync_user_data_immediately),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    onClick = { triggerFullSync() },
                )
                SwitchPreference(
                    title = stringResource(R.string.periodic_background_sync),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Schedule) },
                    summary = if (periodicSync) {
                        val time = if (lastSyncTime != 0L) {
                            com.osfans.trime.util.customFormatTimeInDefault("yyyy-MM-dd HH:mm", lastSyncTime)
                        } else {
                            "N/A"
                        }
                        val status = if (lastSyncTime != 0L) {
                            context.getString(if (lastSyncStatus) R.string.success else R.string.failure)
                        } else {
                            "N/A"
                        }
                        context.getString(R.string.periodic_background_sync_status, time, status)
                    } else {
                        null
                    },
                    checked = periodicSync,
                    onCheckedChange = {
                        prefs.periodicBackgroundSync.setValue(it)
                        BackgroundSyncWork.scheduleNext(context)
                        if (it) triggerFullSync()
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.periodic_background_sync_time),
                    summary = syncTime,
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Schedule) },
                    enabled = periodicSync,
                    onClick = { showTimePicker = true },
                )
                SwitchPreference(
                    title = stringResource(R.string.webdav_enabled),
                    summary = stringResource(R.string.webdav_sync_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.CloudFill) },
                    checked = webdavEnabled,
                    onCheckedChange = { prefs.webdavEnabled.setValue(it) },
                )
                WebdavTextRow(
                    title = stringResource(R.string.webdav_url),
                    value = webdavUrl,
                    symbol = MiuixIcons.Symbol.Link,
                    enabled = webdavEnabled,
                    onEdit = { editing = TextEditTarget.WebdavUrl },
                )
                WebdavTextRow(
                    title = stringResource(R.string.webdav_username),
                    value = webdavUsername,
                    symbol = MiuixIcons.Symbol.Profile,
                    enabled = webdavEnabled,
                    onEdit = { editing = TextEditTarget.WebdavUsername },
                )
                WebdavTextRow(
                    title = stringResource(R.string.webdav_password),
                    value = webdavPassword,
                    symbol = MiuixIcons.Symbol.Lock,
                    enabled = webdavEnabled,
                    password = true,
                    onEdit = { editing = TextEditTarget.WebdavPassword },
                )
                WebdavTextRow(
                    title = stringResource(R.string.webdav_remote_path),
                    value = webdavRemotePath,
                    symbol = MiuixIcons.Symbol.Folder,
                    enabled = webdavEnabled,
                    onEdit = { editing = TextEditTarget.WebdavRemotePath },
                )
                ArrowPreference(
                    title = stringResource(R.string.webdav_test_connection),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Wlan) },
                    enabled = webdavEnabled,
                    onClick = {
                        if (webdavUrl.isEmpty()) {
                            toast(context.getString(R.string.webdav_invalid_url))
                        } else {
                            scope.launch {
                                loading = context.getString(R.string.webdav_test_connection)
                                val result = withContext(Dispatchers.IO) { WebDavSync.testConnection() }
                                loading = null
                                toast(
                                    result.fold(
                                        onSuccess = { context.getString(R.string.webdav_test_success) },
                                        onFailure = { context.getString(R.string.webdav_test_failure, it.message) },
                                    ),
                                )
                            }
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.webdav_sync_now),
                    summary = stringResource(R.string.webdav_sync_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                    enabled = webdavEnabled,
                    onClick = {
                        if (webdavUrl.isEmpty()) {
                            toast(context.getString(R.string.webdav_invalid_url))
                        } else {
                            showSyncDirection = true
                        }
                    },
                )
            }
            settingsSection(title = maintenanceTitle) {
                ArrowPreference(
                    title = stringResource(R.string.reset),
                    summary = stringResource(R.string.reset_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Reset) },
                    onClick = { showReset = true },
                )
            }
            settingsSection(title = backupTitle) {
                ArrowPreference(
                    title = stringResource(R.string.backup),
                    summary = stringResource(R.string.backup_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Backup) },
                    onClick = { showBackupSelect = true },
                )
                ArrowPreference(
                    title = stringResource(R.string.restore),
                    summary = stringResource(R.string.restore_hint),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.BackupData) },
                    onClick = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                )
            }
        }
    }

    editing?.let { target ->
        val title = when (target) {
            TextEditTarget.WebdavUrl -> stringResource(R.string.webdav_url)
            TextEditTarget.WebdavUsername -> stringResource(R.string.webdav_username)
            TextEditTarget.WebdavPassword -> stringResource(R.string.webdav_password)
            TextEditTarget.WebdavRemotePath -> stringResource(R.string.webdav_remote_path)
        }
        val initial = when (target) {
            TextEditTarget.WebdavUrl -> webdavUrl
            TextEditTarget.WebdavUsername -> webdavUsername
            TextEditTarget.WebdavPassword -> webdavPassword
            TextEditTarget.WebdavRemotePath -> webdavRemotePath
        }
        TextInputDialog(
            title = title,
            initial = initial,
            onDismiss = { editing = null },
            onConfirm = {
                when (target) {
                    TextEditTarget.WebdavUrl -> prefs.webdavUrl.setValue(it)
                    TextEditTarget.WebdavUsername -> prefs.webdavUsername.setValue(it)
                    TextEditTarget.WebdavPassword -> prefs.webdavPassword.setValue(it)
                    TextEditTarget.WebdavRemotePath -> prefs.webdavRemotePath.setValue(it)
                }
                editing = null
            },
        )
    }

    if (showTimePicker) {
        TimePickerDialog(
            initial = syncTime,
            onDismiss = { showTimePicker = false },
            onConfirm = {
                prefs.periodicBackgroundSyncTime.setValue(it)
                showTimePicker = false
                if (prefs.periodicBackgroundSync.getValue()) BackgroundSyncWork.scheduleNext(context)
            },
        )
    }

    if (showSyncDirection) {
        SingleChoiceDialog(
            title = stringResource(R.string.webdav_sync_direction),
            items = listOf(
                stringResource(R.string.webdav_full_sync),
                stringResource(R.string.webdav_push),
                stringResource(R.string.webdav_pull),
            ),
            selectedIndex = -1,
            onDismiss = { showSyncDirection = false },
            onSelect = {
                showSyncDirection = false
                when (it) {
                    0 -> runWebDavAction(pull = true, merge = true, push = true)
                    1 -> runWebDavAction(pull = false, merge = false, push = true)
                    else -> runWebDavAction(pull = true, merge = true, push = false)
                }
            },
        )
    }

    if (showReset) {
        val pkgId = SchemaPackageManager.activePackageId
        val assetDir = if (pkgId == BUILTIN_PACKAGE_ID) "shared" else pkgId
        val assets = remember(showReset) { context.assets.list(assetDir)?.toList().orEmpty() }
        MultiChoiceDialog(
            title = stringResource(R.string.reset),
            items = assets,
            checked = BooleanArray(assets.size),
            onDismiss = { showReset = false },
            onConfirm = { checked ->
                showReset = false
                scope.launch {
                    loading = context.getString(R.string.reset)
                    val ok = withContext(Dispatchers.IO) {
                        assets.filterIndexed { index, _ -> checked.getOrElse(index) { false } }
                            .fold(true) { acc, asset ->
                                val dest = DataManager.sharedDataDir.resolve(asset).absolutePath
                                ResourceUtils.copyFile("$assetDir/$asset", dest).fold({ acc and true }, { acc and false })
                            }
                    }
                    loading = null
                    toast(context.getString(if (ok) R.string.reset_success else R.string.reset_failure))
                }
            },
        )
    }

    if (showBackupSelect) {
        val items = listOf(
            stringResource(R.string.preferences),
            stringResource(R.string.clipboard_data),
            stringResource(R.string.custom_tasks_data),
            stringResource(R.string.input_stats_data),
        )
        MultiChoiceDialog(
            title = stringResource(R.string.select_backup_items),
            items = items,
            checked = booleanArrayOf(true, true, true, true),
            onDismiss = { showBackupSelect = false },
            onConfirm = { checked ->
                showBackupSelect = false
                performBackup(checked[0], checked[1], checked[2], checked[3])
            },
        )
    }

    pendingRestore?.let { data ->
        val items = mutableListOf<String>()
        val flags = mutableListOf<Pair<Int, Boolean>>()
        if (data.preferences != null) {
            items.add(stringResource(R.string.preferences))
            flags.add(0 to true)
        }
        if (data.clipboard != null) {
            items.add(stringResource(R.string.clipboard_data))
            flags.add(1 to true)
        }
        if (data.customTasks != null) {
            items.add(stringResource(R.string.custom_tasks_data))
            flags.add(2 to true)
        }
        if (data.inputStats != null) {
            items.add(stringResource(R.string.input_stats_data))
            flags.add(3 to true)
        }
        MultiChoiceDialog(
            title = stringResource(R.string.select_restore_items),
            items = items,
            checked = BooleanArray(items.size) { true },
            onDismiss = { pendingRestore = null },
            onConfirm = { checked ->
                pendingRestore = null
                val selected = flags.mapIndexed { i, pair -> pair.first to checked[i] }.toMap()
                restore(
                    data,
                    selected[0] == true,
                    selected[1] == true,
                    selected[2] == true,
                    selected[3] == true,
                )
            },
        )
    }

    loading?.let { ProgressDialog(title = it, message = "", progress = null) }

    if (restartPrompt) {
        ConfirmDialog(
            title = stringResource(R.string.restart_app),
            message = stringResource(R.string.restart_app_hint),
            confirmText = stringResource(R.string.restart),
            onConfirm = {
                restartPrompt = false
                val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
                intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                context.startActivity(intent)
                android.os.Process.killProcess(android.os.Process.myPid())
            },
            onDismiss = { restartPrompt = false },
        )
    }
}

private enum class TextEditTarget {
    WebdavUrl,
    WebdavUsername,
    WebdavPassword,
    WebdavRemotePath,
}

@Composable
private fun WebdavTextRow(
    title: String,
    value: String,
    symbol: VariableSymbol,
    enabled: Boolean,
    password: Boolean = false,
    onEdit: () -> Unit,
) {
    ArrowPreference(
        title = title,
        summary = when {
            password -> if (value.isEmpty()) null else "••••••••"
            else -> value.ifEmpty { null }
        },
        startAction = { DialogRowIcon(symbol) },
        enabled = enabled,
        onClick = onEdit,
    )
}

@Composable
private fun TimePickerDialog(
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val parts = initial.split(":")
    var hour by remember { mutableIntStateOf(parts.getOrNull(0)?.toIntOrNull() ?: 2) }
    var minute by remember { mutableIntStateOf(parts.getOrNull(1)?.toIntOrNull() ?: 0) }
    OverlayDialog(
        show = true,
        title = stringResource(R.string.periodic_background_sync_time),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                NumberPicker(
                    value = hour,
                    onValueChange = { hour = it },
                    range = 0..23,
                    label = { String.format(Locale.ROOT, "%02d", it) },
                    modifier = Modifier.weight(1f),
                )
                NumberPicker(
                    value = minute,
                    onValueChange = { minute = it },
                    range = 0..59,
                    label = { String.format(Locale.ROOT, "%02d", it) },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                top.yukonga.miuix.kmp.basic.TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                top.yukonga.miuix.kmp.basic.TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = { onConfirm(String.format(Locale.ROOT, "%02d:%02d", hour, minute)) },
                    modifier = Modifier.weight(1f),
                    colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
