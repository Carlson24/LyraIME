/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.settings

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.osfans.trime.daemon.launchOnReady
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.git.GitBranchInfo
import com.osfans.trime.data.git.GitChange
import com.osfans.trime.data.git.GitCommitInfo
import com.osfans.trime.data.git.GitCredentialStore
import com.osfans.trime.data.git.GitCredentials
import com.osfans.trime.data.git.GitManager
import com.osfans.trime.data.git.GitPrefs
import com.osfans.trime.data.git.GitPullMode
import com.osfans.trime.data.git.GitRepoStorage
import com.osfans.trime.data.git.GitSshSessionFactory
import com.osfans.trime.data.git.GitStatus
import com.osfans.trime.data.packaging.SchemaPackageManager
import com.osfans.trime.ui.compose.components.SettingsInfoRow
import com.osfans.trime.ui.compose.components.SettingsList
import com.osfans.trime.ui.compose.components.SettingsPage
import com.osfans.trime.ui.compose.components.settingsSection
import com.osfans.trime.ui.main.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Remove1
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.VariableSymbol
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun GitSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = owner)
    val scope = rememberCoroutineScope()
    val prefs = remember { GitPrefs(context) }
    val credentialStore = remember { GitCredentialStore(context) }
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }

    var repoPath by remember { mutableStateOf(prefs.repoPath.ifBlank { DataManager.userDataBaseDir.absolutePath }) }
    val repoDir = remember(repoPath) { File(repoPath) }
    var status by remember { mutableStateOf<GitStatus?>(null) }
    var changes by remember { mutableStateOf<List<GitChange>>(emptyList()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var hostKeyPrompt by remember { mutableStateOf<HostKeyRequest?>(null) }
    var showPathDialog by remember { mutableStateOf(false) }
    var showPackagePicker by remember { mutableStateOf(false) }
    var showCloneDialog by remember { mutableStateOf(false) }
    var showCommitDialog by remember { mutableStateOf(false) }
    var showPullDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showBranchesDialog by remember { mutableStateOf(false) }
    var showNewBranchDialog by remember { mutableStateOf(false) }
    var showRemoteDialog by remember { mutableStateOf(false) }
    var showHttpsDialog by remember { mutableStateOf(false) }
    var showSshPassphraseDialog by remember { mutableStateOf(false) }
    var showCommitText by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<GitCommitInfo>>(emptyList()) }
    var branches by remember { mutableStateOf<List<GitBranchInfo>>(emptyList()) }
    var discardTargets by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingSshKey by remember { mutableStateOf<ByteArray?>(null) }
    var authorName by remember { mutableStateOf(prefs.authorName.ifBlank { prefs.defaultAuthorName }) }
    var authorEmail by remember { mutableStateOf(prefs.authorEmail.ifBlank { prefs.defaultAuthorEmail }) }
    var editAuthorName by remember { mutableStateOf(false) }
    var editAuthorEmail by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    suspend fun refresh() {
        val st = withContext(Dispatchers.IO) { GitManager.status(repoDir) }
        status = st
        changes = if (st.isRepository) {
            withContext(Dispatchers.IO) { runCatching { GitManager.changes(repoDir) }.getOrDefault(emptyList()) }
        } else {
            emptyList()
        }
    }

    fun sshFactory(): GitSshSessionFactory? {
        val key = credentialStore.loadSshKey() ?: return null
        val passphrase = credentialStore.loadSshPassphrase()?.toByteArray()
        return GitSshSessionFactory(
            privateKey = key,
            passphrase = passphrase,
            knownHostsFile = GitSshSessionFactory.defaultKnownHostsFile(context.filesDir),
        ) { message ->
            val request = HostKeyRequest(message)
            Handler(Looper.getMainLooper()).post { hostKeyPrompt = request }
            request.latch.await(5, TimeUnit.MINUTES) && request.accepted.get()
        }
    }

    fun credentialsFor(url: String?): GitCredentials? {
        val parsed = url ?: return null
        if (!parsed.startsWith("http", ignoreCase = true)) return null
        return parsed.hostFromUrl()?.let(credentialStore::loadHttps)
    }

    fun handleError(error: Throwable) {
        val message = when (error) {
            is com.osfans.trime.data.git.GitConflictException ->
                context.getString(R.string.git_conflict_message) + "\n" + error.paths.joinToString("\n")

            is com.osfans.trime.data.git.GitUnstagedChangesException ->
                context.getString(R.string.git_unstaged_message) + "\n" + error.paths.joinToString("\n")

            else -> error.message ?: error.javaClass.simpleName
        }
        showCommitText = message
    }

    suspend fun runGit(
        label: Int,
        block: suspend () -> Unit,
    ) {
        busy = context.getString(label)
        try {
            withContext(Dispatchers.IO) { block() }
            refresh()
        } catch (e: Exception) {
            handleError(e)
        } finally {
            busy = null
        }
    }

    LaunchedEffect(repoDir) {
        GitManager.initialize(context)
        prefs.repoPath = repoDir.absolutePath
        refresh()
    }

    val sshKeyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes == null) {
            toast(R.string.git_ssh_key_unreadable)
        } else {
            pendingSshKey = bytes
            showSshPassphraseDialog = true
        }
    }

    val st = status
    val stageTitle = stringResource(R.string.git_stage)
    val historyTitle = stringResource(R.string.git_history)
    val credentialsTitle = stringResource(R.string.git_credentials_title)
    val advancedTitle = stringResource(R.string.git_advanced)
    val currentUrl = st?.remoteUrl
    val host = currentUrl?.hostFromUrl()
    val hasSshKey = credentialStore.hasSshKey()

    SettingsPage(title = stringResource(R.string.git_title), onBack = onBack, actions = {
        IconButton(onClick = { showPathDialog = true }) {
            Icon(
                painter = rememberSymbolPainter(MiuixIcons.Symbol.Folder),
                contentDescription = stringResource(R.string.git_select_repo),
                modifier = Modifier.size(20.dp),
            )
        }
    }) { padding ->
        SettingsList(padding) {
            settingsSection(key = "git-repo") {
                ArrowPreference(
                    title = stringResource(R.string.git_select_repo),
                    summary = repoPath,
                    onClick = { showPathDialog = true },
                )
                ArrowPreference(
                    title = stringResource(R.string.git_select_package),
                    onClick = { showPackagePicker = true },
                )
                if (st == null) {
                    SettingsInfoRow(title = stringResource(R.string.git_operation_running))
                } else if (!st.isRepository) {
                    ArrowPreference(
                        title = stringResource(R.string.git_init),
                        summary = stringResource(R.string.git_not_repo),
                        onClick = {
                            scope.launch {
                                runGit(R.string.git_init) {
                                    GitManager.init(repoDir, "master", null)
                                }
                                toast(R.string.git_init_success)
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_clone),
                        onClick = { showCloneDialog = true },
                    )
                } else {
                    SettingsInfoRow(
                        title = context.getString(R.string.git_branch, st.branch ?: context.getString(R.string.git_detached)),
                        summary = context.getString(R.string.git_sync_status, st.ahead, st.behind),
                    )
                    SettingsInfoRow(
                        title = context.getString(R.string.git_remote, st.remoteUrl ?: context.getString(R.string.git_no_remote)),
                    )
                    SettingsInfoRow(
                        title = context.getString(
                            R.string.git_changes_status,
                            st.staged,
                            st.modified,
                            st.untracked,
                        ),
                        summary = if (st.conflicting > 0) {
                            context.getString(R.string.git_conflicts_status, st.conflicting)
                        } else {
                            st.headSummary
                        },
                    )
                    st.error?.let { SettingsInfoRow(title = context.getString(R.string.git_status_error, it)) }
                    ArrowPreference(
                        title = stringResource(R.string.git_fetch),
                        onClick = {
                            scope.launch {
                                runGit(R.string.git_fetch) {
                                    GitManager.fetch(repoDir, credentialsFor(currentUrl), sshFactory(), null)
                                }
                                toast(R.string.git_fetch_done)
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_pull),
                        onClick = { showPullDialog = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_commit),
                        summary = if (changes.isEmpty()) {
                            stringResource(R.string.git_clean)
                        } else {
                            context.getString(R.string.git_changes_status, st.staged, st.modified, st.untracked)
                        },
                        onClick = {
                            if (changes.isEmpty()) toast(R.string.git_commit_nothing) else showCommitDialog = true
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_push),
                        onClick = {
                            scope.launch {
                                runGit(R.string.git_push) {
                                    val result = GitManager.push(repoDir, credentialsFor(currentUrl), sshFactory(), null)
                                    if (!result.successful) error(result.message ?: context.getString(R.string.git_push_failed))
                                }
                                toast(R.string.git_pushed)
                            }
                        },
                    )
                }
            }

            if (st?.isRepository == true) {
                settingsSection(title = stageTitle) {
                    if (changes.isEmpty()) {
                        SettingsInfoRow(title = stringResource(R.string.git_clean))
                    }
                    changes.forEach { change ->
                        ArrowPreference(
                            title = change.path,
                            summary = change.kind.name,
                            endActions = {
                                if (change.staged) {
                                    SmallIcon(MiuixIcons.Symbol.Remove1) {
                                        scope.launch {
                                            runGit(R.string.git_stage) {
                                                GitManager.unstage(repoDir, listOf(change.path))
                                            }
                                        }
                                    }
                                } else {
                                    SmallIcon(MiuixIcons.Symbol.Play) {
                                        scope.launch {
                                            runGit(R.string.git_stage) {
                                                GitManager.stage(repoDir, listOf(change.path))
                                            }
                                            toast(R.string.git_staged_done)
                                        }
                                    }
                                    SmallIcon(MiuixIcons.Symbol.Delete) {
                                        discardTargets = listOf(change.path)
                                    }
                                }
                            },
                        )
                    }
                }

                settingsSection(title = historyTitle) {
                    ArrowPreference(
                        title = stringResource(R.string.git_history_title),
                        onClick = {
                            scope.launch {
                                history = withContext(Dispatchers.IO) { GitManager.log(repoDir, 50) }
                                if (history.isEmpty()) {
                                    toast(R.string.git_history_empty)
                                } else {
                                    showHistoryDialog = true
                                }
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_branches),
                        onClick = {
                            scope.launch {
                                branches = withContext(Dispatchers.IO) { GitManager.branches(repoDir) }
                                if (branches.isEmpty()) toast(R.string.git_branch_empty) else showBranchesDialog = true
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_branch_new),
                        onClick = { showNewBranchDialog = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_remote_settings),
                        summary = currentUrl,
                        onClick = { showRemoteDialog = true },
                    )
                }

                settingsSection(title = credentialsTitle) {
                    ArrowPreference(
                        title = stringResource(R.string.git_https_credentials),
                        summary = host,
                        onClick = { showHttpsDialog = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_ssh_credentials),
                        summary = context.getString(if (hasSshKey) R.string.git_ssh_key_set else R.string.git_ssh_key_not_set),
                        onClick = { sshKeyLauncher.launch("*/*") },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_credentials_clear),
                        onClick = {
                            credentialStore.clear()
                            toast(R.string.git_credentials_cleared)
                        },
                    )
                }

                settingsSection(title = advancedTitle) {
                    ArrowPreference(
                        title = stringResource(R.string.git_author_name),
                        summary = authorName,
                        onClick = { editAuthorName = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_author_email),
                        summary = authorEmail,
                        onClick = { editAuthorEmail = true },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.git_auto_deploy),
                        checked = prefs.autoDeploy,
                        onCheckedChange = { prefs.autoDeploy = it },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_add_gitignore),
                        onClick = {
                            scope.launch {
                                val created = withContext(Dispatchers.IO) { GitManager.addRecommendedGitignore(repoDir) }
                                toast(if (created) R.string.git_gitignore_created else R.string.git_gitignore_exists)
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_discard_all),
                        onClick = { discardTargets = changes.map { it.path } },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_clean_untracked),
                        onClick = {
                            scope.launch {
                                runGit(R.string.git_clean_untracked) { GitManager.clean(repoDir) }
                                toast(R.string.git_clean_done)
                            }
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_deploy_now),
                        onClick = {
                            viewModel.rime.launchOnReady { it.deploy() }
                            toast(R.string.git_deployed)
                        },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_remove_repo),
                        onClick = {
                            File(repoDir, ".git").deleteRecursively()
                            toast(R.string.git_removed)
                            scope.launch { refresh() }
                        },
                    )
                }
            }
        }
    }

    if (showPathDialog) {
        GitDirectoryPickerDialog(
            initialPath = repoPath,
            onDismiss = { showPathDialog = false },
            onSelected = { selected ->
                repoPath = selected.absolutePath
                showPathDialog = false
            },
        )
    }

    if (showPackagePicker) {
        val packages = remember { SchemaPackageManager.discoverPackages().filter { GitRepoStorage.isAllowed(context, it.path) } }
        if (packages.isEmpty()) {
            toast(R.string.git_package_restricted)
            showPackagePicker = false
        } else {
            SingleChoiceDialog(
                title = stringResource(R.string.git_select_package),
                items = packages.map { "${it.name}\n${it.path.absolutePath}" },
                selectedIndex = -1,
                onDismiss = { showPackagePicker = false },
                onSelect = { index ->
                    packages.getOrNull(index)?.let {
                        repoPath = it.path.absolutePath
                    }
                    showPackagePicker = false
                },
            )
        }
    }

    if (showCloneDialog) {
        CloneDialog(
            initialTarget = repoPath,
            onDismiss = { showCloneDialog = false },
            onConfirm = { url, target, branch ->
                showCloneDialog = false
                repoPath = target
                scope.launch {
                    runGit(R.string.git_clone) {
                        status = GitManager.clone(
                            url,
                            File(target),
                            branch,
                            credentialsFor(url),
                            sshFactory(),
                            null,
                        )
                    }
                    toast(R.string.git_clone_success)
                }
            },
        )
    }

    if (showCommitDialog) {
        TextInputDialog(
            title = stringResource(R.string.git_commit_title),
            initial = "",
            multiline = true,
            onDismiss = { showCommitDialog = false },
            onConfirm = { message ->
                showCommitDialog = false
                if (message.isBlank()) {
                    toast(R.string.git_commit_message_required)
                } else {
                    scope.launch {
                        runGit(R.string.git_commit) {
                            GitManager.commit(
                                repoDir,
                                message,
                                authorName,
                                authorEmail,
                            )
                        }
                        toast(R.string.git_commit_success)
                        if (prefs.autoDeploy) viewModel.rime.launchOnReady { it.deploy() }
                    }
                }
            },
        )
    }

    if (showPullDialog) {
        val modes = listOf(
            stringResource(R.string.git_pull_fast_forward),
            stringResource(R.string.git_pull_merge),
            stringResource(R.string.git_pull_stash),
            stringResource(R.string.git_pull_reset),
            stringResource(R.string.git_pull_force),
        )
        SingleChoiceDialog(
            title = stringResource(R.string.git_pull),
            items = modes,
            selectedIndex = 1,
            onDismiss = { showPullDialog = false },
            onSelect = { index ->
                showPullDialog = false
                val mode = when (index) {
                    0 -> GitPullMode.FAST_FORWARD
                    1 -> GitPullMode.MERGE
                    2 -> GitPullMode.STASH
                    3 -> GitPullMode.RESET
                    else -> GitPullMode.FORCE_RESET
                }
                scope.launch {
                    if (mode == GitPullMode.RESET || mode == GitPullMode.FORCE_RESET) {
                        GitManager.resetHard(repoDir)
                    }
                    runGit(R.string.git_pull) {
                        val result = GitManager.pull(
                            repoDir,
                            credentialsFor(currentUrl),
                            sshFactory(),
                            mode,
                            null,
                        )
                        if (!result.successful) error(result.message ?: context.getString(R.string.git_pull_failed))
                    }
                    toast(R.string.git_pulled)
                }
            },
        )
    }

    if (showHistoryDialog) {
        SingleChoiceDialog(
            title = stringResource(R.string.git_history_title),
            items = history.map { "${it.shortId}  ${it.message.lineSequence().firstOrNull().orEmpty()}" },
            selectedIndex = -1,
            onDismiss = { showHistoryDialog = false },
            onSelect = { index ->
                showHistoryDialog = false
                history.getOrNull(index)?.let { commit ->
                    scope.launch {
                        val files = withContext(Dispatchers.IO) {
                            runCatching { GitManager.commitFiles(repoDir, commit.id) }.getOrDefault(emptyList())
                        }
                        val diff = withContext(Dispatchers.IO) {
                            runCatching { GitManager.commitDiff(repoDir, commit.id) }.getOrDefault("")
                        }
                        showCommitText = buildString {
                            append(commit.message)
                            append("\n\n")
                            append(commit.author)
                            append(" <")
                            append(commit.email)
                            append(">\n")
                            append(dateFormat.format(Date(commit.time)))
                            append("\n")
                            append(commit.id)
                            if (files.isNotEmpty()) {
                                append("\n\n")
                                append(context.getString(R.string.git_commit_files))
                                append(":\n")
                                files.forEach { append("${it.changeType}  ${it.path}\n") }
                            }
                            if (diff.isNotBlank()) {
                                append("\n\n")
                                append(diff)
                            }
                        }
                    }
                }
            },
        )
    }

    if (showBranchesDialog) {
        val localBranches = branches.filter { !it.remote }
        val remoteBranches = branches.filter { it.remote }
        val items = branches.map { branch ->
            buildString {
                append(branch.name)
                when {
                    branch.current -> append("  (${context.getString(R.string.git_branch_current)})")
                    branch.remote -> append("  (${context.getString(R.string.git_branch_track_confirm, branch.name)})")
                }
            }
        }
        SingleChoiceDialog(
            title = stringResource(R.string.git_branch_title),
            items = items,
            selectedIndex = branches.indexOfFirst { it.current },
            onDismiss = { showBranchesDialog = false },
            onSelect = { index ->
                showBranchesDialog = false
                branches.getOrNull(index)?.let { branch ->
                    scope.launch {
                        runGit(R.string.git_branch_title) {
                            if (branch.remote) GitManager.checkoutRemote(repoDir, branch.name) else GitManager.checkoutLocal(repoDir, branch.name)
                        }
                        toast(R.string.git_branch_checked_out)
                    }
                }
            },
        )
    }

    if (showNewBranchDialog) {
        TextInputDialog(
            title = stringResource(R.string.git_branch_new),
            initial = "",
            onDismiss = { showNewBranchDialog = false },
            onConfirm = { name ->
                showNewBranchDialog = false
                if (name.isNotBlank()) {
                    scope.launch {
                        runGit(R.string.git_branch_new) { GitManager.createBranch(repoDir, name) }
                        toast(R.string.git_branch_created)
                    }
                }
            },
        )
    }

    if (showRemoteDialog) {
        TextInputDialog(
            title = stringResource(R.string.git_remote_url),
            initial = currentUrl.orEmpty(),
            onDismiss = { showRemoteDialog = false },
            onConfirm = {
                showRemoteDialog = false
                scope.launch {
                    runGit(R.string.git_remote_settings) { GitManager.setRemoteUrl(repoDir, it) }
                    toast(R.string.git_remote_saved)
                }
            },
        )
    }

    if (showHttpsDialog) {
        val existing = host?.let(credentialStore::loadHttps)
        CredentialsDialog(
            initialUsername = existing?.username.orEmpty(),
            initialPassword = existing?.password.orEmpty(),
            onDismiss = { showHttpsDialog = false },
            onConfirm = { username, password ->
                showHttpsDialog = false
                val currentHost = host
                if (currentHost == null) {
                    toast(R.string.git_credentials_required)
                } else {
                    credentialStore.saveHttps(currentHost, username, password)
                    toast(R.string.git_credentials_saved)
                }
            },
        )
    }

    if (showSshPassphraseDialog) {
        TextInputDialog(
            title = stringResource(R.string.git_ssh_passphrase),
            initial = credentialStore.loadSshPassphrase().orEmpty(),
            onDismiss = {
                showSshPassphraseDialog = false
                pendingSshKey = null
            },
            onConfirm = { passphrase ->
                pendingSshKey?.let {
                    credentialStore.saveSshKey(it)
                    if (passphrase.isNotBlank()) credentialStore.saveSshPassphrase(passphrase)
                    toast(R.string.git_ssh_key_saved)
                }
                pendingSshKey = null
                showSshPassphraseDialog = false
            },
        )
    }

    discardTargets.takeIf { it.isNotEmpty() }?.let { paths ->
        ConfirmDialog(
            title = stringResource(R.string.git_discard),
            message = stringResource(R.string.git_discard_selected_confirm),
            onConfirm = {
                scope.launch {
                    runGit(R.string.git_discard) { GitManager.discardPaths(repoDir, paths) }
                    toast(R.string.git_discarded_done)
                }
                discardTargets = emptyList()
            },
            onDismiss = { discardTargets = emptyList() },
        )
    }

    if (editAuthorName) {
        TextInputDialog(
            title = stringResource(R.string.git_author_name),
            initial = authorName,
            onDismiss = { editAuthorName = false },
            onConfirm = {
                authorName = it.trim()
                prefs.authorName = authorName
                editAuthorName = false
            },
        )
    }
    if (editAuthorEmail) {
        TextInputDialog(
            title = stringResource(R.string.git_author_email),
            initial = authorEmail,
            onDismiss = { editAuthorEmail = false },
            onConfirm = {
                authorEmail = it.trim()
                prefs.authorEmail = authorEmail
                editAuthorEmail = false
            },
        )
    }

    showCommitText?.let { text ->
        TextContentDialog(title = stringResource(R.string.git_history_title), text = text) {
            showCommitText = null
        }
    }

    busy?.let { ProgressDialog(title = it, message = "", progress = null) }

    hostKeyPrompt?.let { request ->
        ConfirmDialog(
            title = stringResource(R.string.git_ssh_host_key_title),
            message = request.message,
            confirmText = stringResource(R.string.git_trust_host),
            onConfirm = {
                request.accepted.set(true)
                request.latch.countDown()
                hostKeyPrompt = null
            },
            onDismiss = {
                request.latch.countDown()
                hostKeyPrompt = null
            },
        )
    }
}

private class HostKeyRequest(val message: String) {
    val latch = CountDownLatch(1)
    val accepted = AtomicBoolean(false)
}

@Composable
private fun SmallIcon(symbol: VariableSymbol, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

private fun String.hostFromUrl(): String? = runCatching {
    val normalized = if ("://" in this) this else "ssh://$this"
    java.net.URI(normalized).host ?: substringAfter("://").substringBefore('/')
}.getOrNull()?.takeIf { it.isNotBlank() }

@Composable
private fun GitDirectoryPickerDialog(
    initialPath: String,
    onDismiss: () -> Unit,
    onSelected: (File) -> Unit,
) {
    val context = LocalContext.current
    val root = remember { GitRepoStorage.root(context) }
    var current by remember {
        mutableStateOf(
            initialPath.takeIf { it.isNotBlank() }
                ?.let(::File)
                ?.takeIf { it.isDirectory && GitRepoStorage.isAllowed(context, it) }
                ?.canonicalFile
                ?: root,
        )
    }
    var showNewFolder by remember { mutableStateOf(false) }

    if (root == null) {
        ConfirmDialog(
            title = stringResource(R.string.git_storage_unavailable),
            onConfirm = onDismiss,
            onDismiss = onDismiss,
        )
        return
    }

    val entries = remember(current) {
        buildList {
            val dir = current
            if (dir != null && !GitRepoStorage.isRoot(root, dir)) {
                add(dir.parentFile?.canonicalFile ?: root)
            }
            dir?.let { GitRepoStorage.listSubdirectories(it).filter { child -> child.name != ".git" }.forEach(::add) }
        }
    }

    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_choose_dir_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(displayRepoPath(root, current))
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                items(entries, key = { it.absolutePath }) { dir ->
                    ArrowPreference(
                        title = if (dir == root) root.name else dir.name,
                        onClick = { current = dir.canonicalFile },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = stringResource(R.string.git_dir_new_folder),
                    onClick = { showNewFolder = true },
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                )
                TextButton(
                    text = stringResource(R.string.git_dir_use),
                    onClick = {
                        val dir = current
                        if (dir != null && GitRepoStorage.isAllowed(context, dir)) {
                            onSelected(dir)
                        }
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }

    if (showNewFolder) {
        TextInputDialog(
            title = stringResource(R.string.git_dir_new_folder),
            initial = "",
            onDismiss = { showNewFolder = false },
            onConfirm = { name ->
                showNewFolder = false
                val dir = current
                if (dir != null && name.isNotBlank() && !name.contains('/') && !name.contains('\\')) {
                    val target = File(dir, name)
                    if (target.exists()) {
                        Toast.makeText(context, R.string.git_dir_exists, Toast.LENGTH_SHORT).show()
                    } else if (target.mkdirs()) {
                        current = target.canonicalFile
                    } else {
                        Toast.makeText(context, R.string.git_dir_create_failed, Toast.LENGTH_SHORT).show()
                    }
                }
            },
        )
    }
}

private fun displayRepoPath(root: File, dir: File?): String {
    if (dir == null) return root.name
    return if (GitRepoStorage.isRoot(root, dir)) {
        root.name
    } else {
        root.name + "/" + dir.canonicalFile.relativeTo(root.canonicalFile).path
    }
}

@Composable
private fun CloneDialog(
    initialTarget: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    val urlState = rememberTextFieldState("")
    val targetState = rememberTextFieldState(initialTarget)
    val branchState = rememberTextFieldState("")
    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_clone_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(state = urlState, label = stringResource(R.string.git_repo_url))
            Spacer(Modifier.height(8.dp))
            TextField(state = targetState, label = stringResource(R.string.git_target_dir))
            Spacer(Modifier.height(8.dp))
            TextField(state = branchState, label = stringResource(R.string.git_branch_optional))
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
                    text = stringResource(R.string.git_clone),
                    onClick = {
                        onConfirm(
                            urlState.text.toString(),
                            targetState.text.toString(),
                            branchState.text.toString(),
                        )
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun CredentialsDialog(
    initialUsername: String,
    initialPassword: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    val username = rememberTextFieldState(initialUsername)
    val password = rememberTextFieldState(initialPassword)
    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_https_credentials),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TextField(state = username, label = stringResource(R.string.git_username))
            Spacer(Modifier.height(8.dp))
            TextField(state = password, label = stringResource(R.string.git_token))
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
                    text = stringResource(android.R.string.ok),
                    onClick = { onConfirm(username.text.toString(), password.text.toString()) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun TextContentDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit,
) {
    OverlayDialog(
        show = true,
        title = title,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(text, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
