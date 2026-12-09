/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.osfans.trime.R
import com.osfans.trime.data.userdict.UserDictManager
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun UserDictSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dicts = remember { mutableStateListOf<String>().apply { addAll(UserDictManager.getUserDictList()) } }

    var actionTarget by remember { mutableStateOf<String?>(null) }
    var pendingImportDict by remember { mutableStateOf<String?>(null) }
    var pendingExportDict by remember { mutableStateOf<String?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun importFromUri(uri: Uri, merge: Boolean) {
        scope.launch {
            val fileName = context.contentResolver.queryFileName(uri) ?: return@launch
            try {
                if (merge) {
                    val result = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)!!.use {
                            UserDictManager.restoreUserDict(it, fileName)
                        }
                    }
                    if (result.isSuccess) {
                        toast(context.getString(R.string.restored_from_x, fileName))
                        dicts.clear()
                        dicts.addAll(UserDictManager.getUserDictList())
                    }
                } else {
                    val dictName = pendingImportDict ?: return@launch
                    pendingImportDict = null
                    val count = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)!!.use {
                            UserDictManager.importUserDict(it, dictName, fileName).getOrThrow()
                        }
                    }
                    toast(context.getString(R.string.import_n_entries, count))
                }
            } catch (e: Exception) {
                toast(e.localizedMessage ?: e.toString())
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { importFromUri(it, merge = true) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { importFromUri(it, merge = false) }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        val dictName = pendingExportDict ?: return@rememberLauncherForActivityResult
        pendingExportDict = null
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val fileName = context.contentResolver.queryFileName(uri) ?: return@launch
            try {
                val count = withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)!!.use {
                        UserDictManager.exportUserDict(it, dictName, fileName).getOrThrow()
                    }
                }
                toast(context.getString(R.string.exported_n_entries, count))
            } catch (e: Exception) {
                toast(e.localizedMessage ?: e.toString())
            }
        }
    }

    SettingsPage(title = stringResource(R.string.user_dictionary), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "userdict-import") {
                ArrowPreference(
                    title = stringResource(R.string.import_),
                    onClick = { restoreLauncher.launch("text/plain") },
                )
            }
            settingsSection(key = "userdict-list") {
                dicts.forEach { name ->
                    ArrowPreference(
                        title = name,
                        endActions = {
                            IconButton(onClick = { actionTarget = name }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    actionTarget?.let { name ->
        val actions = listOf(
            stringResource(R.string.backup),
            stringResource(R.string.import_),
            stringResource(R.string.export),
        )
        SingleChoiceDialog(
            title = name,
            items = actions,
            selectedIndex = -1,
            onDismiss = { actionTarget = null },
            onSelect = { index ->
                when (index) {
                    0 -> scope.launch {
                        val ok = withContext(Dispatchers.IO) { UserDictManager.backupUserDict(name) }
                        if (ok) toast(context.getString(R.string.backed_up_x_to_sync_dir, name))
                    }

                    1 -> {
                        pendingImportDict = name
                        importLauncher.launch("text/plain")
                    }

                    2 -> {
                        pendingExportDict = name
                        exportLauncher.launch("$name.txt")
                    }
                }
                actionTarget = null
            },
        )
    }
}

private fun android.content.ContentResolver.queryFileName(uri: Uri): String? = query(uri, null, null, null, null)?.use {
    val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    it.moveToFirst()
    if (index >= 0) it.getString(index) else null
}
