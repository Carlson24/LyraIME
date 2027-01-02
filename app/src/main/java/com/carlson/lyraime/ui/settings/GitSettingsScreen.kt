/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.R
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.git.CallbackProgressMonitor
import com.carlson.lyraime.data.git.GitBranchInfo
import com.carlson.lyraime.data.git.GitChange
import com.carlson.lyraime.data.git.GitChangeKind
import com.carlson.lyraime.data.git.GitCommitInfo
import com.carlson.lyraime.data.git.GitCredentialStore
import com.carlson.lyraime.data.git.GitCredentials
import com.carlson.lyraime.data.git.GitFailureReason
import com.carlson.lyraime.data.git.GitManager
import com.carlson.lyraime.data.git.GitPrefs
import com.carlson.lyraime.data.git.GitPullMode
import com.carlson.lyraime.data.git.GitRepoStorage
import com.carlson.lyraime.data.git.GitSshSessionFactory
import com.carlson.lyraime.data.git.GitStatus
import com.carlson.lyraime.data.git.GitTargetNotEmptyException
import com.carlson.lyraime.data.git.OpenPgpException
import com.carlson.lyraime.data.git.OpenPgpKey
import com.carlson.lyraime.data.git.OpenPgpPassphraseException
import com.carlson.lyraime.data.git.SshKeyInfo
import com.carlson.lyraime.data.git.SshKeyPassphraseException
import com.carlson.lyraime.data.git.SshKeyUtils
import com.carlson.lyraime.data.packaging.BUILTIN_PACKAGE_ID
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.ui.compose.components.SettingsInfoRow
import com.carlson.lyraime.ui.compose.components.SettingsList
import com.carlson.lyraime.ui.compose.components.SettingsPage
import com.carlson.lyraime.ui.compose.components.settingsSection
import com.carlson.lyraime.ui.main.MainViewModel
import com.carlson.lyraime.util.AppPathDisplay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.jgit.lib.Signer
import timber.log.Timber
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AuthenticityCheck
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.Blocklist
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Email
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Forward
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Merge
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Remove1
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Rocket
import top.yukonga.miuix.kmp.icon.symbol.Save
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreferenceDefaults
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
import java.util.concurrent.atomic.AtomicReference

private const val MAX_OPENPGP_KEY_BYTES = 2 * 1024 * 1024
private const val PARENT_DIR_LABEL = ".."

enum class GitSettingsSection(val titleRes: Int) {
    REPO(R.string.git_section_repo),
    HISTORY(R.string.git_section_history),
    CREDENTIALS(R.string.git_section_credentials),
    ADVANCED(R.string.git_section_advanced),
}

@Composable
fun GitHubScreen(
    onBack: () -> Unit,
    onOpenRepo: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenCredentials: () -> Unit,
    onOpenAdvanced: () -> Unit,
) {
    SettingsPage(title = stringResource(R.string.git_title), onBack = onBack) { padding ->
        SettingsList(padding) {
            settingsSection(key = "git-sections") {
                ArrowPreference(
                    title = stringResource(R.string.git_section_repo),
                    summary = stringResource(R.string.git_section_repo_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                    onClick = onOpenRepo,
                )
                ArrowPreference(
                    title = stringResource(R.string.git_section_history),
                    summary = stringResource(R.string.git_section_history_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Recent) },
                    onClick = onOpenHistory,
                )
                ArrowPreference(
                    title = stringResource(R.string.git_section_credentials),
                    summary = stringResource(R.string.git_section_credentials_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Lock) },
                    onClick = onOpenCredentials,
                )
                ArrowPreference(
                    title = stringResource(R.string.git_section_advanced),
                    summary = stringResource(R.string.git_section_advanced_summary),
                    startAction = { DialogRowIcon(MiuixIcons.Symbol.Rocket) },
                    onClick = onOpenAdvanced,
                )
            }
        }
    }
}

@Composable
fun GitSectionScreen(
    section: GitSettingsSection,
    onBack: () -> Unit,
) {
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
    var busyProgress by remember { mutableStateOf("") }
    var busyCancelling by remember { mutableStateOf(false) }
    var gitJob by remember { mutableStateOf<Job?>(null) }
    val gitCancelFlag = remember { AtomicBoolean(false) }
    val hostKeyRequestRef = remember { AtomicReference<HostKeyRequest?>(null) }
    var hostKeyPrompt by remember { mutableStateOf<HostKeyRequest?>(null) }
    var showPathDialog by remember { mutableStateOf(false) }
    var showPackagePicker by remember { mutableStateOf(false) }
    var showCloneDialog by remember { mutableStateOf(false) }
    var showCommitDialog by remember { mutableStateOf(false) }
    var showPullDialog by remember { mutableStateOf(false) }
    var showPullResetConfirm by remember { mutableStateOf(false) }
    var showPullForceConfirm by remember { mutableStateOf(false) }
    var pullMode by remember { mutableStateOf(GitPullMode.FAST_FORWARD) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var workspaceExpanded by remember { mutableStateOf(true) }
    var showBranchesDialog by remember { mutableStateOf(false) }
    var showNewBranchDialog by remember { mutableStateOf(false) }
    var showRemoteDialog by remember { mutableStateOf(false) }
    var showHttpsDialog by remember { mutableStateOf(false) }
    var showSshPassphraseDialog by remember { mutableStateOf(false) }
    var showCommitText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<GitCommitInfo>>(emptyList()) }
    var branches by remember { mutableStateOf<List<GitBranchInfo>>(emptyList()) }
    var discardTargets by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingSshKey by remember { mutableStateOf<ByteArray?>(null) }
    var authorName by remember { mutableStateOf(prefs.authorName.ifBlank { prefs.defaultAuthorName }) }
    var authorEmail by remember { mutableStateOf(prefs.authorEmail.ifBlank { prefs.defaultAuthorEmail }) }
    var editAuthorName by remember { mutableStateOf(false) }
    var editAuthorEmail by remember { mutableStateOf(false) }
    var showOpenPgpDialog by remember { mutableStateOf(false) }
    var showOpenPgpPassphraseDialog by remember { mutableStateOf(false) }
    var showClearCredentials by remember { mutableStateOf(false) }
    var pendingOpenPgpKey by remember { mutableStateOf<OpenPgpKey?>(null) }
    var pendingOpenPgpArmored by remember { mutableStateOf<String?>(null) }
    var openPgpKey by remember {
        mutableStateOf(credentialStore.loadOpenPgpKey()?.let(::parseOpenPgpKey))
    }
    var showSshDialog by remember { mutableStateOf(false) }
    var sshKeyInfo by remember {
        mutableStateOf(
            credentialStore.loadSshKey()?.let {
                parseSshKeyInfo(it, credentialStore.loadSshPassphrase().orEmpty())
            },
        )
    }
    var showGitignoreConfirm by remember { mutableStateOf(false) }
    var showDiscardAllConfirm by remember { mutableStateOf(false) }
    var showCleanConfirm by remember { mutableStateOf(false) }
    var showRemoveRepoConfirm by remember { mutableStateOf(false) }
    var deleteBranchTarget by remember { mutableStateOf<GitBranchInfo?>(null) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    fun sshKeyHeader(info: SshKeyInfo): String = info.type + " · " + context.getString(
        if (info.encrypted) R.string.git_ssh_passphrase_set else R.string.git_ssh_passphrase_unset,
    )

    fun sshKeyStatus(info: SshKeyInfo?): String = if (info == null) {
        context.getString(R.string.git_ssh_key_not_set)
    } else {
        context.getString(R.string.git_ssh_key_info, sshKeyHeader(info), info.fingerprint)
    }

    fun sshKeySummary(info: SshKeyInfo?): String = if (info == null) {
        context.getString(R.string.git_ssh_key_not_set)
    } else {
        sshKeyHeader(info)
    }

    fun shareSshPublicKey(publicKey: String?) {
        if (publicKey.isNullOrBlank()) {
            toast(R.string.git_ssh_key_not_set)
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.git_ssh_share_title))
            putExtra(Intent.EXTRA_TEXT, publicKey)
        }
        try {
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.git_ssh_export_public)),
            )
        } catch (e: Throwable) {
            Timber.w(e, "Unable to share SSH public key")
        }
    }

    fun openPgpKeyStatus(key: OpenPgpKey?): String = if (key == null) {
        context.getString(R.string.git_openpgp_key_not_set)
    } else {
        context.getString(
            R.string.git_openpgp_key_info,
            key.algorithm,
            key.userId ?: context.getString(R.string.git_openpgp_no_uid),
            key.displayFingerprint,
        )
    }

    fun openPgpKeySummary(key: OpenPgpKey?): String = if (key == null) {
        context.getString(R.string.git_openpgp_key_not_set)
    } else {
        key.algorithm + " · " + (key.userId ?: context.getString(R.string.git_openpgp_no_uid))
    }

    fun openPgpSigner(): Signer? {
        val armored = credentialStore.loadOpenPgpKey() ?: return null
        val passphrase = credentialStore.loadOpenPgpPassphrase().orEmpty()
        return try {
            OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII)).signer(passphrase)
        } catch (e: OpenPgpPassphraseException) {
            throw IllegalStateException(context.getString(R.string.git_openpgp_passphrase_error), e)
        } catch (e: OpenPgpException) {
            throw IllegalStateException(context.getString(R.string.git_openpgp_key_unreadable), e)
        }
    }

    fun shareOpenPgpPublicKey(armored: String?) {
        if (armored.isNullOrBlank()) {
            toast(R.string.git_openpgp_key_not_set)
            return
        }
        val publicKey = runCatching {
            OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII)).publicKeyArmored()
        }.getOrElse {
            toast(R.string.git_openpgp_key_unreadable)
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.git_openpgp_share_title))
            putExtra(Intent.EXTRA_TEXT, publicKey)
        }
        try {
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.git_openpgp_export_public)),
            )
        } catch (e: Throwable) {
            Timber.w(e, "Unable to share OpenPGP public key")
        }
    }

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
            if (gitCancelFlag.get()) {
                false
            } else {
                val request = HostKeyRequest(message)
                hostKeyRequestRef.set(request)
                if (gitCancelFlag.get()) {
                    request.latch.countDown()
                    hostKeyRequestRef.compareAndSet(request, null)
                    false
                } else {
                    Handler(Looper.getMainLooper()).post {
                        if (gitCancelFlag.get() || hostKeyRequestRef.get() !== request) {
                            request.latch.countDown()
                            hostKeyRequestRef.compareAndSet(request, null)
                        } else {
                            hostKeyPrompt = request
                        }
                    }
                    val accepted = request.latch.await(5, TimeUnit.MINUTES) &&
                        request.accepted.get() &&
                        !gitCancelFlag.get()
                    hostKeyRequestRef.compareAndSet(request, null)
                    Handler(Looper.getMainLooper()).post {
                        if (hostKeyPrompt === request) hostKeyPrompt = null
                    }
                    accepted
                }
            }
        }
    }

    fun credentialsFor(url: String?): GitCredentials? {
        val parsed = url ?: return null
        if (!parsed.startsWith("http", ignoreCase = true)) return null
        return parsed.hostFromUrl()?.let(credentialStore::loadHttps)
    }

    fun handleError(error: Throwable) {
        val message = when (error) {
            is com.carlson.lyraime.data.git.GitConflictException ->
                context.getString(R.string.git_conflict_message) + "\n" + error.paths.joinToString("\n")

            is com.carlson.lyraime.data.git.GitUnstagedChangesException ->
                context.getString(R.string.git_unstaged_message) + "\n" + error.paths.joinToString("\n")

            is GitTargetNotEmptyException ->
                context.getString(R.string.git_clone_target_not_empty)

            else -> error.message ?: error.javaClass.simpleName
        }
        errorText = message
    }

    fun runGit(
        label: Int,
        onSuccess: suspend () -> Unit = {},
        block: (CallbackProgressMonitor) -> Unit,
    ) {
        if (gitJob?.isActive == true) return
        gitCancelFlag.set(false)
        busy = context.getString(label)
        busyProgress = ""
        busyCancelling = false
        val monitor = CallbackProgressMonitor(
            onProgress = { title, percent ->
                Handler(Looper.getMainLooper()).post {
                    if (busy != null) {
                        busyProgress = when {
                            title.isBlank() && percent < 0 -> ""
                            percent >= 0 -> "$title $percent%"
                            else -> title
                        }
                    }
                }
            },
            cancelled = { gitCancelFlag.get() },
        )
        gitJob = scope.launch {
            var outcome = GitRunOutcome.SUCCESS
            try {
                withContext(Dispatchers.IO) { block(monitor) }
                if (gitCancelFlag.get()) outcome = GitRunOutcome.CANCELLED
            } catch (e: CancellationException) {
                outcome = GitRunOutcome.CANCELLED
            } catch (e: Exception) {
                if (gitCancelFlag.get()) {
                    outcome = GitRunOutcome.CANCELLED
                } else {
                    outcome = GitRunOutcome.FAILED
                    handleError(e)
                }
            }
            withContext(NonCancellable) {
                try {
                    when (outcome) {
                        GitRunOutcome.SUCCESS -> {
                            refresh()
                            onSuccess()
                        }

                        GitRunOutcome.CANCELLED -> {
                            toast(R.string.git_cancelled)
                            runCatching { refresh() }
                                .onFailure { Timber.w(it, "Failed to refresh git status after cancel") }
                        }

                        GitRunOutcome.FAILED -> {
                            runCatching { refresh() }
                                .onFailure { Timber.w(it, "Failed to refresh git status after error") }
                        }
                    }
                } catch (e: Exception) {
                    handleError(e)
                } finally {
                    busy = null
                    busyProgress = ""
                    busyCancelling = false
                    gitJob = null
                }
            }
        }
    }

    fun cancelGitOperation() {
        if (busy == null) return
        busyCancelling = true
        gitCancelFlag.set(true)
        hostKeyRequestRef.get()?.let { request ->
            request.accepted.set(false)
            request.latch.countDown()
            hostKeyRequestRef.compareAndSet(request, null)
        }
        hostKeyPrompt = null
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

    val openPgpKeyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            }
            if (bytes == null || bytes.size > MAX_OPENPGP_KEY_BYTES) {
                toast(R.string.git_openpgp_key_unreadable)
                return@launch
            }
            val parsed = withContext(Dispatchers.IO) { runCatching { OpenPgpKey.parse(bytes) }.getOrNull() }
            val armored = parsed?.let {
                withContext(Dispatchers.IO) { runCatching { it.secretKeyArmored() }.getOrNull() }
            }
            if (parsed == null || armored == null) {
                toast(R.string.git_openpgp_key_unreadable)
                return@launch
            }
            pendingOpenPgpKey = parsed
            pendingOpenPgpArmored = armored
            showOpenPgpPassphraseDialog = true
        }
    }

    val st = status
    val stageTitle = stringResource(R.string.git_workspace)
    val historyTitle = stringResource(R.string.git_history)
    val credentialsTitle = stringResource(R.string.git_credentials_title)
    val advancedTitle = stringResource(R.string.git_advanced)
    val currentUrl = st?.remoteUrl
    val host = currentUrl
        ?.takeIf { it.startsWith("http", ignoreCase = true) }
        ?.hostFromUrl()
    val hasSshKey = credentialStore.hasSshKey()

    fun runPull(mode: GitPullMode) {
        runGit(
            label = R.string.git_pull,
            onSuccess = { toast(R.string.git_pulled) },
        ) { monitor ->
            if (mode == GitPullMode.RESET || mode == GitPullMode.FORCE_RESET) {
                GitManager.resetHard(repoDir)
            }
            val result = GitManager.pull(
                repoDir,
                credentialsFor(currentUrl),
                sshFactory(),
                mode,
                monitor,
            )
            if (result.conflicts.isNotEmpty()) {
                throw com.carlson.lyraime.data.git.GitConflictException(result.conflicts)
            }
            if (!result.successful) {
                val failure = buildList {
                    result.message?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (result.stashRestoreFailed) {
                        add(context.getString(R.string.git_stash_restore_failed))
                    }
                }.joinToString(" / ")
                error(failure.ifEmpty { context.getString(R.string.git_pull_failed) })
            }
        }
    }

    val pageTitle = stringResource(section.titleRes)
    SettingsPage(title = pageTitle, onBack = onBack, actions = {
        if (section == GitSettingsSection.REPO) {
            IconButton(onClick = { showPathDialog = true }) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Folder),
                    contentDescription = stringResource(R.string.git_select_repo),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }) { padding ->
        SettingsList(padding) {
            if (section == GitSettingsSection.REPO) {
                settingsSection(key = "git-repo") {
                    ArrowPreference(
                        title = stringResource(R.string.git_select_repo),
                        summary = AppPathDisplay.label(context, repoDir),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Folder) },
                        onClick = { showPathDialog = true },
                    )
                    ArrowPreference(
                        title = stringResource(R.string.git_select_package),
                        startAction = { DialogRowIcon(MiuixIcons.Symbol.Layers) },
                        onClick = { showPackagePicker = true },
                    )
                    if (st == null) {
                        SettingsInfoRow(title = stringResource(R.string.git_operation_running))
                    } else if (!st.isRepository) {
                        ArrowPreference(
                            title = stringResource(R.string.git_init),
                            summary = stringResource(R.string.git_not_repo),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Add) },
                            onClick = {
                                runGit(
                                    label = R.string.git_init,
                                    onSuccess = { toast(R.string.git_init_success) },
                                ) {
                                    GitManager.init(repoDir, "master", null)
                                }
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_clone),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Download) },
                            onClick = { showCloneDialog = true },
                        )
                    } else {
                        SettingsInfoRow(
                            title = context.getString(R.string.git_branch, st.branch ?: context.getString(R.string.git_detached)),
                            summary = context.getString(R.string.git_sync_status, st.ahead, st.behind),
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
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                            onClick = {
                                runGit(
                                    label = R.string.git_fetch,
                                    onSuccess = { toast(R.string.git_fetch_done) },
                                ) { monitor ->
                                    GitManager.fetch(repoDir, credentialsFor(currentUrl), sshFactory(), monitor)
                                }
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_pull),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Download) },
                            onClick = { showPullDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_commit),
                            summary = if (changes.isEmpty()) {
                                stringResource(R.string.git_clean)
                            } else {
                                context.getString(R.string.git_changes_status, st.staged, st.modified, st.untracked)
                            },
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Save) },
                            onClick = {
                                if (changes.isEmpty()) toast(R.string.git_commit_nothing) else showCommitDialog = true
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_push),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.UploadCloud) },
                            onClick = {
                                runGit(
                                    label = R.string.git_push,
                                    onSuccess = { toast(R.string.git_pushed) },
                                ) { monitor ->
                                    val result = GitManager.push(repoDir, credentialsFor(currentUrl), sshFactory(), monitor)
                                    if (!result.successful) {
                                        val fallback = when (result.failureReason) {
                                            GitFailureReason.DETACHED_HEAD -> context.getString(R.string.git_detached_head)
                                            null -> context.getString(R.string.git_push_failed)
                                        }
                                        error(result.message ?: fallback)
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (section != GitSettingsSection.REPO && st?.isRepository != true) {
                settingsSection(key = "git-section-status") {
                    SettingsInfoRow(
                        title = stringResource(
                            if (st == null) R.string.git_operation_running else R.string.git_not_repo,
                        ),
                    )
                }
            }

            if (st?.isRepository == true) {
                if (section == GitSettingsSection.REPO) {
                    settingsSection(
                        title = stageTitle,
                        key = "workspace",
                        collapsible = true,
                        expanded = workspaceExpanded,
                        onToggle = { workspaceExpanded = !workspaceExpanded },
                    ) {
                        if (changes.isEmpty()) {
                            SettingsInfoRow(title = stringResource(R.string.git_clean))
                        }
                        changes.forEach { change ->
                            ArrowPreference(
                                title = change.path,
                                summary = change.kind.name,
                                startAction = { DialogRowIcon(MiuixIcons.Symbol.File) },
                                endActions = {
                                    if (change.staged) {
                                        SmallIcon(MiuixIcons.Symbol.Remove1) {
                                            runGit(R.string.git_stage) {
                                                GitManager.unstage(repoDir, listOf(change.path))
                                            }
                                        }
                                    } else {
                                        SmallIcon(MiuixIcons.Symbol.Play) {
                                            runGit(
                                                label = R.string.git_stage,
                                                onSuccess = { toast(R.string.git_staged_done) },
                                            ) {
                                                GitManager.stage(repoDir, listOf(change.path))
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
                }
                if (section == GitSettingsSection.HISTORY) {
                    settingsSection(title = historyTitle) {
                        ArrowPreference(
                            title = stringResource(R.string.git_history_title),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Recent) },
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
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Merge) },
                            onClick = {
                                scope.launch {
                                    branches = withContext(Dispatchers.IO) { GitManager.branches(repoDir) }
                                    if (branches.isEmpty()) toast(R.string.git_branch_empty) else showBranchesDialog = true
                                }
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_branch_new),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Add) },
                            onClick = { showNewBranchDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_remote_address),
                            summary = currentUrl,
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Link) },
                            onClick = { showRemoteDialog = true },
                        )
                    }
                }
                if (section == GitSettingsSection.CREDENTIALS) {
                    settingsSection(title = credentialsTitle) {
                        ArrowPreference(
                            title = stringResource(R.string.git_https_credentials),
                            summary = host ?: stringResource(R.string.git_https_not_applicable),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Lock) },
                            enabled = host != null,
                            onClick = { showHttpsDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_ssh_credentials),
                            summary = sshKeySummary(sshKeyInfo),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Key) },
                            onClick = { showSshDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_openpgp_signing),
                            summary = openPgpKeySummary(openPgpKey),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.AuthenticityCheck) },
                            onClick = { showOpenPgpDialog = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_credentials_clear),
                            titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                            startAction = {
                                DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error)
                            },
                            onClick = { showClearCredentials = true },
                        )
                    }
                }
                if (section == GitSettingsSection.ADVANCED) {
                    settingsSection(title = advancedTitle) {
                        ArrowPreference(
                            title = stringResource(R.string.git_author_name),
                            summary = authorName,
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Profile) },
                            onClick = { editAuthorName = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_author_email),
                            summary = authorEmail,
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Email) },
                            onClick = { editAuthorEmail = true },
                        )
                        SwitchPreference(
                            title = stringResource(R.string.git_auto_deploy),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Refresh) },
                            checked = prefs.autoDeploy,
                            onCheckedChange = { prefs.autoDeploy = it },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_add_gitignore),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Blocklist) },
                            onClick = { showGitignoreConfirm = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_discard_all),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Undo) },
                            onClick = {
                                if (changes.none { it.kind != GitChangeKind.UNTRACKED }) {
                                    toast(R.string.git_clean)
                                } else {
                                    showDiscardAllConfirm = true
                                }
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_clean_untracked),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete) },
                            onClick = { showCleanConfirm = true },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_deploy_now),
                            startAction = { DialogRowIcon(MiuixIcons.Symbol.Rocket) },
                            onClick = {
                                viewModel.rime.launchOnReady { it.deploy() }
                                toast(R.string.git_deployed)
                            },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.git_remove_repo),
                            titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                            startAction = {
                                DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error)
                            },
                            onClick = { showRemoveRepoConfirm = true },
                        )
                    }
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
        val packages = remember { SchemaPackageManager.discoverPackages().filter { it.id != BUILTIN_PACKAGE_ID && GitRepoStorage.isAllowed(context, it.path) } }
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
                val targetDir = File(target)
                val existedBefore = targetDir.exists()
                runGit(
                    label = R.string.git_clone,
                    onSuccess = {
                        repoPath = target
                        toast(R.string.git_clone_success)
                    },
                ) { monitor ->
                    try {
                        status = GitManager.clone(
                            url,
                            targetDir,
                            branch,
                            credentialsFor(url),
                            sshFactory(),
                            monitor,
                        )
                        if (gitCancelFlag.get()) throw CancellationException("Cancelled")
                    } catch (e: Exception) {
                        if (gitCancelFlag.get() && !existedBefore) {
                            targetDir.deleteRecursively()
                        }
                        throw e
                    }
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
                    val signer = try {
                        openPgpSigner()
                    } catch (e: Exception) {
                        handleError(e)
                        return@TextInputDialog
                    }
                    runGit(
                        label = R.string.git_commit,
                        onSuccess = {
                            toast(if (signer != null) R.string.git_openpgp_signed else R.string.git_commit_success)
                            if (prefs.autoDeploy) viewModel.rime.launchOnReady { it.deploy() }
                        },
                    ) {
                        GitManager.commit(
                            repoDir,
                            message,
                            authorName,
                            authorEmail,
                            signer,
                        )
                    }
                }
            },
        )
    }

    if (showPullDialog) {
        PullModeDialog(
            selected = pullMode,
            onDismiss = { showPullDialog = false },
            onSelect = { mode ->
                showPullDialog = false
                pullMode = mode
                when (mode) {
                    GitPullMode.RESET -> showPullResetConfirm = true
                    GitPullMode.FORCE_RESET -> showPullForceConfirm = true
                    else -> runPull(mode)
                }
            },
        )
    }

    if (showPullResetConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_pull_reset),
            message = stringResource(R.string.git_pull_confirm_reset),
            onConfirm = { runPull(GitPullMode.RESET) },
            onDismiss = { showPullResetConfirm = false },
        )
    }

    if (showPullForceConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_pull_force),
            message = stringResource(R.string.git_pull_confirm_force),
            onConfirm = { runPull(GitPullMode.FORCE_RESET) },
            onDismiss = { showPullForceConfirm = false },
        )
    }

    if (showHistoryDialog) {
        GitHistoryDialog(
            commits = history,
            onDismiss = { showHistoryDialog = false },
            onSelect = { commit ->
                showHistoryDialog = false
                scope.launch {
                    val files = withContext(Dispatchers.IO) {
                        runCatching { GitManager.commitFiles(repoDir, commit.id) }.getOrDefault(emptyList())
                    }
                    val diff = withContext(Dispatchers.IO) {
                        runCatching { GitManager.commitDiff(repoDir, commit.id) }.getOrNull()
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
                        if (diff != null && diff.text.isNotBlank()) {
                            append("\n\n")
                            append(diff.text)
                            if (diff.truncated) {
                                append("\n\n")
                                append(context.getString(R.string.git_diff_truncated))
                            }
                        }
                    }
                }
            },
        )
    }

    if (showBranchesDialog) {
        GitBranchDialog(
            branches = branches,
            onDismiss = { showBranchesDialog = false },
            onDelete = { branch -> deleteBranchTarget = branch },
            onSelect = { branch ->
                showBranchesDialog = false
                runGit(
                    label = R.string.git_branch_title,
                    onSuccess = { toast(R.string.git_branch_checked_out) },
                ) {
                    if (branch.remote) {
                        GitManager.checkoutRemote(repoDir, branch.name)
                    } else {
                        GitManager.checkoutLocal(repoDir, branch.name)
                    }
                }
            },
        )
    }

    deleteBranchTarget?.let { branch ->
        ConfirmDialog(
            title = stringResource(R.string.git_branch_delete),
            message = stringResource(R.string.git_branch_delete_confirm, branch.name),
            onConfirm = {
                runGit(
                    label = R.string.git_branch_delete,
                    onSuccess = { toast(R.string.git_branch_deleted) },
                ) {
                    GitManager.deleteBranch(repoDir, branch.name)
                }
                deleteBranchTarget = null
            },
            onDismiss = { deleteBranchTarget = null },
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
                    runGit(
                        label = R.string.git_branch_new,
                        onSuccess = { toast(R.string.git_branch_created) },
                    ) {
                        GitManager.createBranch(repoDir, name)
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
            onConfirm = { remoteUrl ->
                showRemoteDialog = false
                runGit(
                    label = R.string.git_remote_settings,
                    onSuccess = { toast(R.string.git_remote_saved) },
                ) {
                    GitManager.setRemoteUrl(repoDir, remoteUrl)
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
        val importing = pendingSshKey != null
        TextInputDialog(
            title = stringResource(R.string.git_ssh_passphrase),
            initial = if (importing) "" else credentialStore.loadSshPassphrase().orEmpty(),
            keyboardType = KeyboardType.Password,
            onDismiss = {
                showSshPassphraseDialog = false
                pendingSshKey = null
            },
            onConfirm = { passphrase ->
                val pending = pendingSshKey
                val stored = if (pending == null) credentialStore.loadSshKey() else null
                showSshPassphraseDialog = false
                pendingSshKey = null
                val bytes = pending ?: stored
                if (bytes == null) {
                    toast(R.string.git_ssh_key_not_set)
                    return@TextInputDialog
                }
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching { parseSshKeyInfo(bytes, passphrase) }
                    }
                    result.onSuccess { info ->
                        credentialStore.saveSshKey(bytes)
                        credentialStore.saveSshPassphrase(passphrase)
                        sshKeyInfo = info
                        toast(R.string.git_ssh_key_saved)
                    }.onFailure { error ->
                        toast(
                            if (error is SshKeyPassphraseException) {
                                R.string.git_ssh_passphrase_error
                            } else {
                                R.string.git_ssh_key_unreadable
                            },
                        )
                    }
                }
            },
        )
    }

    if (showSshDialog) {
        KeySettingsDialog(
            title = stringResource(R.string.git_ssh_settings),
            status = sshKeyStatus(sshKeyInfo),
            hint = stringResource(R.string.git_ssh_key_hint),
            hasKey = sshKeyInfo != null,
            importTitle = stringResource(R.string.git_ssh_choose_key),
            passphraseTitle = stringResource(R.string.git_ssh_passphrase),
            exportTitle = stringResource(R.string.git_ssh_export_public),
            removeTitle = stringResource(R.string.git_ssh_remove_key),
            removeConfirmMessage = stringResource(R.string.git_ssh_remove_confirm),
            onImport = { sshKeyLauncher.launch("*/*") },
            onSetPassphrase = { showSshPassphraseDialog = true },
            onExport = { shareSshPublicKey(sshKeyInfo?.publicKey) },
            onRemove = {
                credentialStore.removeSshKey()
                sshKeyInfo = null
                toast(R.string.git_ssh_key_removed)
            },
            onDismiss = { showSshDialog = false },
        )
    }

    if (showOpenPgpDialog) {
        KeySettingsDialog(
            title = stringResource(R.string.git_openpgp_signing),
            status = openPgpKeyStatus(openPgpKey),
            hint = stringResource(R.string.git_openpgp_hint),
            hasKey = openPgpKey != null,
            importTitle = stringResource(R.string.git_openpgp_choose_key),
            passphraseTitle = stringResource(R.string.git_openpgp_passphrase),
            exportTitle = stringResource(R.string.git_openpgp_export_public),
            removeTitle = stringResource(R.string.git_openpgp_remove_key),
            removeConfirmMessage = stringResource(R.string.git_openpgp_remove_confirm),
            onImport = { openPgpKeyLauncher.launch("*/*") },
            onSetPassphrase = { showOpenPgpPassphraseDialog = true },
            onExport = { shareOpenPgpPublicKey(credentialStore.loadOpenPgpKey()) },
            onRemove = {
                credentialStore.removeOpenPgpKey()
                openPgpKey = null
                toast(R.string.git_openpgp_key_removed)
            },
            onDismiss = { showOpenPgpDialog = false },
        )
    }

    if (showOpenPgpPassphraseDialog) {
        val importing = pendingOpenPgpArmored != null
        TextInputDialog(
            title = stringResource(R.string.git_openpgp_passphrase),
            initial = if (importing) "" else credentialStore.loadOpenPgpPassphrase().orEmpty(),
            keyboardType = KeyboardType.Password,
            onDismiss = {
                showOpenPgpPassphraseDialog = false
                pendingOpenPgpKey = null
                pendingOpenPgpArmored = null
            },
            onConfirm = { passphrase ->
                val armored = pendingOpenPgpArmored
                    ?: credentialStore.loadOpenPgpKey()
                val parsed = pendingOpenPgpKey ?: armored?.let(::parseOpenPgpKey)
                showOpenPgpPassphraseDialog = false
                pendingOpenPgpKey = null
                pendingOpenPgpArmored = null
                if (armored == null || parsed == null) {
                    toast(R.string.git_openpgp_key_not_set)
                    return@TextInputDialog
                }
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            parsed.privateKey(passphrase)
                            true
                        }
                    }
                    result.onSuccess {
                        credentialStore.saveOpenPgpKey(armored)
                        credentialStore.saveOpenPgpPassphrase(passphrase)
                        openPgpKey = parsed
                        toast(R.string.git_openpgp_key_saved)
                    }.onFailure { error ->
                        toast(
                            if (error is OpenPgpPassphraseException) {
                                R.string.git_openpgp_passphrase_error
                            } else {
                                R.string.git_openpgp_key_unreadable
                            },
                        )
                    }
                }
            },
        )
    }

    if (showClearCredentials) {
        ConfirmDialog(
            title = stringResource(R.string.git_credentials_clear),
            message = stringResource(R.string.git_credentials_clear_confirm),
            onConfirm = {
                credentialStore.clear()
                openPgpKey = null
                sshKeyInfo = null
                toast(R.string.git_credentials_cleared)
            },
            onDismiss = { showClearCredentials = false },
        )
    }

    if (showGitignoreConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_add_gitignore),
            message = stringResource(R.string.git_gitignore_confirm),
            onConfirm = {
                scope.launch {
                    val created = withContext(Dispatchers.IO) { GitManager.addRecommendedGitignore(repoDir) }
                    toast(if (created) R.string.git_gitignore_created else R.string.git_gitignore_exists)
                }
            },
            onDismiss = { showGitignoreConfirm = false },
        )
    }

    if (showDiscardAllConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_discard_all),
            message = stringResource(R.string.git_discard_all_confirm),
            onConfirm = {
                val tracked = changes
                    .filter { it.kind != GitChangeKind.UNTRACKED }
                    .map { it.path }
                runGit(
                    label = R.string.git_discard,
                    onSuccess = { toast(R.string.git_discarded_done) },
                ) {
                    GitManager.discardPaths(repoDir, tracked)
                }
            },
            onDismiss = { showDiscardAllConfirm = false },
        )
    }

    if (showCleanConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_clean_untracked),
            message = stringResource(R.string.git_clean_confirm),
            onConfirm = {
                runGit(
                    label = R.string.git_clean_untracked,
                    onSuccess = { toast(R.string.git_clean_done) },
                ) {
                    GitManager.clean(repoDir)
                }
            },
            onDismiss = { showCleanConfirm = false },
        )
    }

    if (showRemoveRepoConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.git_remove_repo),
            message = stringResource(R.string.git_remove_repo_confirm),
            onConfirm = {
                File(repoDir, ".git").deleteRecursively()
                toast(R.string.git_removed)
                scope.launch { refresh() }
            },
            onDismiss = { showRemoveRepoConfirm = false },
        )
    }

    discardTargets.takeIf { it.isNotEmpty() }?.let { paths ->
        ConfirmDialog(
            title = stringResource(R.string.git_discard),
            message = stringResource(R.string.git_discard_selected_confirm),
            onConfirm = {
                runGit(
                    label = R.string.git_discard,
                    onSuccess = { toast(R.string.git_discarded_done) },
                ) {
                    GitManager.discardPaths(repoDir, paths)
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

    errorText?.let { text ->
        TextContentDialog(title = stringResource(R.string.git_operation_failed), text = text) {
            errorText = null
        }
    }

    busy?.let {
        ProgressDialog(
            title = it,
            message = busyProgress,
            progress = null,
            onCancel = { cancelGitOperation() },
            cancelling = busyCancelling,
        )
    }

    hostKeyPrompt?.let { request ->
        ConfirmDialog(
            title = stringResource(R.string.git_ssh_host_key_title),
            message = request.message,
            confirmText = stringResource(R.string.git_trust_host),
            onConfirm = {
                request.accepted.set(true)
                request.latch.countDown()
                hostKeyRequestRef.compareAndSet(request, null)
                hostKeyPrompt = null
            },
            onDismiss = {
                request.accepted.set(false)
                request.latch.countDown()
                hostKeyRequestRef.compareAndSet(request, null)
                hostKeyPrompt = null
            },
        )
    }
}

private enum class GitRunOutcome {
    SUCCESS,
    CANCELLED,
    FAILED,
}

private class HostKeyRequest(val message: String) {
    val latch = CountDownLatch(1)
    val accepted = AtomicBoolean(false)
}

private fun parseOpenPgpKey(armored: String): OpenPgpKey? = runCatching {
    OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII))
}.getOrNull()

private fun parseSshKeyInfo(
    privateKey: ByteArray,
    passphrase: String,
): SshKeyInfo = SshKeyUtils.inspect(
    privateKey = privateKey,
    passphrase = passphrase.toByteArray(Charsets.UTF_8),
    unlock = true,
)

@Composable
private fun GitBranchDialog(
    branches: List<GitBranchInfo>,
    onDismiss: () -> Unit,
    onSelect: (GitBranchInfo) -> Unit,
    onDelete: (GitBranchInfo) -> Unit,
) {
    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_branch_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(branches, key = { it.name + if (it.remote) "@remote" else "" }) { branch ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(branch) }
                            .padding(horizontal = 4.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.padding(end = 8.dp).size(18.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (branch.current) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Ok),
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = branch.name,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                fontWeight = if (branch.current) FontWeight.Bold else FontWeight.Normal,
                                color = if (branch.current) {
                                    MiuixTheme.colorScheme.primary
                                } else {
                                    MiuixTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (branch.remote) {
                                Text(
                                    text = stringResource(R.string.git_branch_track_confirm, branch.name),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        if (!branch.remote && !branch.current) {
                            IconButton(onClick = { onDelete(branch) }) {
                                Icon(
                                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                                    contentDescription = stringResource(R.string.git_branch_delete),
                                    tint = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GitHistoryDialog(
    commits: List<GitCommitInfo>,
    onDismiss: () -> Unit,
    onSelect: (GitCommitInfo) -> Unit,
) {
    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_history_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                items(commits, key = { it.id }) { commit ->
                    Text(
                        text = commit.shortId + "  " + commit.message.lineSequence().firstOrNull().orEmpty(),
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Start,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(commit) }
                            .padding(horizontal = 4.dp, vertical = 5.dp),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = stringResource(android.R.string.cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun PullModeDialog(
    selected: GitPullMode,
    onDismiss: () -> Unit,
    onSelect: (GitPullMode) -> Unit,
) {
    val modes = listOf(
        Triple(GitPullMode.FAST_FORWARD, R.string.git_pull_fast_forward, MiuixIcons.Symbol.Forward),
        Triple(GitPullMode.MERGE, R.string.git_pull_merge, MiuixIcons.Symbol.Merge),
        Triple(GitPullMode.STASH, R.string.git_pull_stash, MiuixIcons.Symbol.Backup),
        Triple(GitPullMode.RESET, R.string.git_pull_reset, MiuixIcons.Symbol.Refresh),
        Triple(GitPullMode.FORCE_RESET, R.string.git_pull_force, MiuixIcons.Symbol.Reset),
    )
    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_pull),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            modes.forEach { (mode, labelRes, symbol) ->
                val destructive = mode == GitPullMode.FORCE_RESET
                RadioButtonPreference(
                    title = stringResource(labelRes),
                    selected = mode == selected,
                    colors = if (destructive) {
                        RadioButtonPreferenceDefaults.radioButtonPreferenceColors(
                            titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                            selectedTitleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                        )
                    } else {
                        RadioButtonPreferenceDefaults.radioButtonPreferenceColors()
                    },
                    startAction = {
                        DialogRowIcon(
                            symbol = symbol,
                            tint = if (destructive) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = { onSelect(mode) },
                )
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
            }
        }
    }
}

@Composable
private fun KeySettingsDialog(
    title: String,
    status: String,
    hint: String,
    hasKey: Boolean,
    importTitle: String,
    passphraseTitle: String,
    exportTitle: String,
    removeTitle: String,
    removeConfirmMessage: String,
    onImport: () -> Unit,
    onSetPassphrase: () -> Unit,
    onExport: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var showRemoveConfirm by remember { mutableStateOf(false) }
    OverlayDialog(
        show = true,
        title = title,
        summary = status,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ArrowPreference(
                title = importTitle,
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Key) },
                onClick = onImport,
            )
            ArrowPreference(
                title = passphraseTitle,
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Key) },
                enabled = hasKey,
                onClick = onSetPassphrase,
            )
            ArrowPreference(
                title = exportTitle,
                startAction = { DialogRowIcon(MiuixIcons.Symbol.UploadCloud) },
                enabled = hasKey,
                onClick = onExport,
            )
            ArrowPreference(
                title = removeTitle,
                titleColor = BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.error),
                startAction = { DialogRowIcon(MiuixIcons.Symbol.Delete, tint = MiuixTheme.colorScheme.error) },
                enabled = hasKey,
                onClick = { showRemoveConfirm = true },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = hint,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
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
            }
        }
    }
    if (showRemoveConfirm) {
        ConfirmDialog(
            title = removeTitle,
            message = removeConfirmMessage,
            onConfirm = {
                showRemoveConfirm = false
                onRemove()
            },
            onDismiss = { showRemoveConfirm = false },
        )
    }
}

@Composable
private fun DialogRowIcon(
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
private fun SmallIcon(symbol: VariableSymbol, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            painter = rememberSymbolPainter(symbol),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}

private val SCP_LIKE_URL = Regex("""^[^@/]+@([^:/]+):""")

private fun String.hostFromUrl(): String? {
    val url = trim()
    if (url.isEmpty()) return null
    // scp-style SSH remote, e.g. git@github.com:owner/repo.git
    SCP_LIKE_URL.find(url)?.let { return it.groupValues[1] }
    return runCatching {
        java.net.URI(if ("://" in url) url else "ssh://$url").host
    }.getOrNull()?.takeIf { it.isNotBlank() }
}

private data class PickerEntry(
    val dir: File,
    val isParent: Boolean,
)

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
                add(PickerEntry(dir.parentFile?.canonicalFile ?: root, isParent = true))
            }
            dir?.let {
                GitRepoStorage.listSubdirectories(it)
                    .filter { child -> child.name != ".git" }
                    .forEach { child -> add(PickerEntry(child, isParent = false)) }
            }
        }
    }

    OverlayDialog(
        show = true,
        title = stringResource(R.string.git_choose_dir_title),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(AppPathDisplay.label(context, current, root))
            Spacer(Modifier.height(8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                items(entries, key = { it.dir.absolutePath }) { entry ->
                    ArrowPreference(
                        title = if (entry.isParent) PARENT_DIR_LABEL else entry.dir.name,
                        startAction = {
                            DialogRowIcon(
                                if (entry.isParent) MiuixIcons.Symbol.Back else MiuixIcons.Symbol.Folder,
                            )
                        },
                        onClick = { current = entry.dir.canonicalFile },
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
