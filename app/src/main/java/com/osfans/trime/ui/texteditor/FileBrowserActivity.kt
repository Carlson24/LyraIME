/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package com.osfans.trime.ui.texteditor

import android.content.Intent
import android.os.Bundle
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.osfans.trime.BuildConfig
import com.osfans.trime.R
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import com.osfans.trime.ui.settings.ConfirmDialog
import com.osfans.trime.ui.settings.TextInputDialog
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Rename
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import java.io.File

class FileBrowserActivity : AppCompatActivity() {
    data class Entry(
        val name: String,
        val isParent: Boolean,
        val isDirectory: Boolean,
        val file: File,
    )

    private lateinit var rootDir: File
    private var currentDir: File? = null
    private var uiEntries by mutableStateOf<List<Entry>>(emptyList())
    private var uiPath by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        rootDir = DataManager.externalFilesDir
        currentDir = rootDir
        setContent {
            TrimeComposeTheme {
                BackHandler { navigateUp() }
                FileBrowserScreen(
                    entries = uiEntries,
                    path = uiPath,
                    onBack = { navigateUp() },
                    onEntryClick = ::onEntryClick,
                    onRename = { entry, name -> renameEntry(entry, name) },
                    onDelete = { entry -> deleteEntry(entry) },
                    onNewFile = { name -> createFile(name) },
                    onNewFolder = { name -> createDirectory(name) },
                )
            }
        }
        navigateToNative(rootDir)
    }

    override fun onResume() {
        super.onResume()
        currentDir?.let(::navigateToNative)
    }

    private fun navigateUp() {
        val cur = currentDir ?: run {
            finish()
            return
        }
        if (cur.absolutePath == rootDir.absolutePath) {
            finish()
            return
        }
        navigateToNative(cur.parentFile ?: rootDir)
    }

    private fun navigateToNative(dir: File) {
        currentDir = dir
        uiPath = displayPath(dir)
        val children = dir.listFiles()?.toList() ?: emptyList()
        val sorted = children.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
        val result = mutableListOf<Entry>()
        if (dir.absolutePath != rootDir.absolutePath) {
            result.add(
                Entry(
                    getString(R.string.text_editor_parent_directory),
                    isParent = true,
                    isDirectory = true,
                    file = dir.parentFile ?: rootDir,
                ),
            )
        }
        sorted.mapTo(result) { Entry(it.name, isParent = false, isDirectory = it.isDirectory, file = it) }
        uiEntries = result
    }

    private fun displayRoot(): String {
        val packageLabel = packageName.removePrefix("com.carlson.")
        return "$packageLabel/${rootDir.name}"
    }

    private fun displayPath(dir: File): String = if (dir.absolutePath == rootDir.absolutePath) {
        displayRoot()
    } else {
        "${displayRoot()}/${dir.relativeTo(rootDir).path}"
    }

    private fun openNativeFile(file: File) {
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
        if (!TextFileSupport.isProbablyTextFileByExtension(file.name, mime)) {
            toast(getString(R.string.text_editor_binary_file_unsupported))
            return
        }
        if (file.length() > TextFileSupport.MAX_FILE_SIZE) {
            toast(getString(R.string.text_editor_file_too_large, formatSizeValue(file.length())))
            return
        }
        val uri = FileProvider.getUriForFile(this, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        startActivity(
            Intent(this, TextFileEditActivity::class.java).apply {
                data = uri
                putExtra(TextFileEditActivity.EXTRA_DISPLAY_NAME, file.name)
            },
        )
    }

    private fun onEntryClick(entry: Entry) {
        if (entry.isParent) {
            navigateUp()
            return
        }
        if (entry.isDirectory) {
            navigateToNative(entry.file)
        } else {
            openNativeFile(entry.file)
        }
    }

    private fun renameEntry(entry: Entry, newName: String) {
        val ok = runCatching { entry.file.renameTo(File(entry.file.parentFile, newName)) }.getOrDefault(false)
        toast(contextString(if (ok) R.string.text_editor_renamed else R.string.text_editor_rename_failed, newName))
        currentDir?.let(::navigateToNative)
    }

    private fun deleteEntry(entry: Entry) {
        val ok = runCatching { entry.file.deleteRecursively() }.getOrDefault(false)
        toast(contextString(if (ok) R.string.text_editor_deleted else R.string.text_editor_delete_failed, entry.name))
        currentDir?.let(::navigateToNative)
    }

    private fun createFile(name: String) {
        if (name.isBlank()) return
        val dir = currentDir ?: return
        val file = File(dir, name)
        if (file.exists()) {
            toast(contextString(R.string.text_editor_file_exists, name))
            return
        }
        val ok = runCatching { file.createNewFile() }.getOrDefault(false)
        toast(contextString(if (ok) R.string.text_editor_file_created else R.string.text_editor_error_save_file, name))
        navigateToNative(dir)
    }

    private fun createDirectory(name: String) {
        if (name.isBlank()) return
        val dir = currentDir ?: return
        val file = File(dir, name)
        if (file.exists()) {
            toast(contextString(R.string.text_editor_dir_exists, name))
            return
        }
        val ok = runCatching { file.mkdir() }.getOrDefault(false)
        toast(contextString(if (ok) R.string.text_editor_file_created else R.string.text_editor_error_save_file, name))
        navigateToNative(dir)
    }

    private fun contextString(res: Int, arg: String): String = getString(res, arg)
    private fun toast(msg: String) = android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
}

@Composable
private fun FileBrowserScreen(
    entries: List<FileBrowserActivity.Entry>,
    path: String,
    onBack: () -> Unit,
    onEntryClick: (FileBrowserActivity.Entry) -> Unit,
    onRename: (FileBrowserActivity.Entry, String) -> Unit,
    onDelete: (FileBrowserActivity.Entry) -> Unit,
    onNewFile: (String) -> Unit,
    onNewFolder: (String) -> Unit,
) {
    var actionEntry by remember { mutableStateOf<FileBrowserActivity.Entry?>(null) }
    var renameEntry by remember { mutableStateOf<FileBrowserActivity.Entry?>(null) }
    var deleteEntry by remember { mutableStateOf<FileBrowserActivity.Entry?>(null) }
    var showNewFile by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    val pathTitle = stringResource(R.string.text_editor_edit_user_files)

    SettingsPage(
        title = pathTitle,
        onBack = onBack,
        actions = {
            IconButton(onClick = { showNewFile = true }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                    contentDescription = stringResource(R.string.text_editor_new_file),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = { showNewFolder = true }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Folder),
                    contentDescription = stringResource(R.string.text_editor_new_folder),
                    modifier = Modifier.size(20.dp),
                )
            }
        },
    ) { padding ->
        SettingsList(padding) {
            settingsSection(key = "path") {
                BasicComponent(title = path)
            }
            settingsSection(key = "entries") {
                if (entries.isEmpty()) {
                    ArrowPreference(title = stringResource(R.string.text_editor_empty_directory), enabled = false)
                }
                entries.forEach { entry ->
                    ArrowPreference(
                        title = entry.name,
                        summary = if (entry.isDirectory) null else formatSizeValue(entry.file.length()),
                        startAction = {
                            Icon(
                                painter = rememberSymbolPainter(
                                    if (entry.isDirectory) MiuixIcons.Symbol.Folder else MiuixIcons.Symbol.File,
                                ),
                                contentDescription = null,
                                modifier = Modifier.padding(end = 16.dp).size(24.dp),
                            )
                        },
                        onClick = { onEntryClick(entry) },
                        endActions = {
                            if (!entry.isParent) {
                                IconButton(onClick = { actionEntry = entry }) {
                                    Icon(
                                        painter = rememberSymbolPainter(MiuixIcons.Symbol.More),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    actionEntry?.let { entry ->
        FileActionDialog(
            title = entry.name,
            onRename = {
                actionEntry = null
                renameEntry = entry
            },
            onDelete = {
                actionEntry = null
                deleteEntry = entry
            },
            onDismiss = { actionEntry = null },
        )
    }
    renameEntry?.let { entry ->
        TextInputDialog(
            title = stringResource(R.string.text_editor_rename),
            initial = entry.name,
            onDismiss = { renameEntry = null },
            onConfirm = {
                onRename(entry, it)
                renameEntry = null
            },
        )
    }
    deleteEntry?.let { entry ->
        ConfirmDialog(
            title = stringResource(R.string.text_editor_delete),
            message = stringResource(R.string.text_editor_confirm_delete, entry.name),
            onConfirm = {
                onDelete(entry)
                deleteEntry = null
            },
            onDismiss = { deleteEntry = null },
        )
    }
    if (showNewFile) {
        TextInputDialog(
            title = stringResource(R.string.text_editor_new_file),
            initial = "",
            onDismiss = { showNewFile = false },
            onConfirm = {
                onNewFile(it)
                showNewFile = false
            },
        )
    }
    if (showNewFolder) {
        TextInputDialog(
            title = stringResource(R.string.text_editor_new_folder),
            initial = "",
            onDismiss = { showNewFolder = false },
            onConfirm = {
                onNewFolder(it)
                showNewFolder = false
            },
        )
    }
}

@Composable
private fun FileActionDialog(
    title: String,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ArrowPreference(
                title = stringResource(R.string.text_editor_rename),
                startAction = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Rename),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 16.dp).size(24.dp),
                    )
                },
                onClick = onRename,
            )
            ArrowPreference(
                title = stringResource(R.string.text_editor_delete),
                startAction = {
                    Icon(
                        painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                        contentDescription = null,
                        modifier = Modifier.padding(end = 16.dp).size(24.dp),
                    )
                },
                onClick = onDelete,
            )
        }
    }
}

private fun formatSizeValue(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    return "%.1f MB".format(kb / 1024.0)
}
