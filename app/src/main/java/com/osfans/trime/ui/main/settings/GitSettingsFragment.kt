/*
 * SPDX-FileCopyrightText: 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ui.main.settings

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.lifecycleScope
import com.osfans.trime.R
import com.osfans.trime.daemon.launchOnReady
import com.osfans.trime.data.git.CallbackProgressMonitor
import com.osfans.trime.data.git.GitBranchInfo
import com.osfans.trime.data.git.GitChangeKind
import com.osfans.trime.data.git.GitCommitInfo
import com.osfans.trime.data.git.GitConflictException
import com.osfans.trime.data.git.GitCredentialStore
import com.osfans.trime.data.git.GitCredentials
import com.osfans.trime.data.git.GitManager
import com.osfans.trime.data.git.GitNonFastForwardException
import com.osfans.trime.data.git.GitPrefs
import com.osfans.trime.data.git.GitPullMode
import com.osfans.trime.data.git.GitPushOutcome
import com.osfans.trime.data.git.GitRepoStorage
import com.osfans.trime.data.git.GitSshSessionFactory
import com.osfans.trime.data.git.GitStatus
import com.osfans.trime.data.git.GitUnstagedChangesException
import com.osfans.trime.data.git.OpenPgpException
import com.osfans.trime.data.git.OpenPgpKey
import com.osfans.trime.data.git.OpenPgpPassphraseException
import com.osfans.trime.data.git.SshKeyPassphraseException
import com.osfans.trime.data.git.SshKeyUtils
import com.osfans.trime.data.packaging.SchemaPackageManager
import com.osfans.trime.ui.common.buildDialog
import com.osfans.trime.ui.common.confirmDialog
import com.osfans.trime.ui.common.progressDialog
import com.osfans.trime.ui.texteditor.FileBrowserActivity
import com.osfans.trime.util.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.eclipse.jgit.lib.Signer
import timber.log.Timber
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val MAX_OPENPGP_KEY_BYTES = 2 * 1024 * 1024
private const val MAX_SSH_KEY_BYTES = 1024 * 1024

private data class RepoDirEntry(
    val label: String,
    val dir: File,
    val iconRes: Int,
)

class GitSettingsFragment : ProgressFragment() {
    private lateinit var prefs: GitPrefs
    private lateinit var credentialStore: GitCredentialStore

    private var repoDir: File? = null
    private var status: GitStatus? = null
    private var busy = false
    private var cancelRequested = false
    private var operationJob: Job? = null
    private var refreshJob: Job? = null
    private var sshKeyCallback: ((Uri) -> Unit)? = null
    private var openPgpKeyCallback: ((Uri) -> Unit)? = null

    private lateinit var tvPath: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvHead: TextView

    private lateinit var btnClone: Button
    private lateinit var btnInit: Button
    private lateinit var btnPull: Button
    private lateinit var btnCommit: Button
    private lateinit var btnPush: Button
    private lateinit var btnDeploy: Button
    private lateinit var btnHistory: Button
    private lateinit var btnBranches: Button
    private lateinit var btnRemote: Button
    private lateinit var btnAdvanced: Button
    private lateinit var btnReset: Button
    private lateinit var btnClean: Button
    private lateinit var btnRemove: Button

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    private val pickSshKey = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        sshKeyCallback?.invoke(uri)
        sshKeyCallback = null
    }

    private val pickOpenPgpKey = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        openPgpKeyCallback?.invoke(uri)
        openPgpKeyCallback = null
    }

    override suspend fun initialize(): View {
        val ctx = requireContext()
        GitManager.initialize(ctx)
        prefs = GitPrefs(ctx)
        credentialStore = GitCredentialStore(ctx)
        withContext(Dispatchers.IO) { migrateLegacySshKey() }
        val storedRepoPath = prefs.repoPath
        repoDir = storedRepoPath
            .takeIf { it.isNotBlank() }
            ?.let(::File)
            ?.takeIf { it.isDirectory && GitRepoStorage.isAllowed(ctx, it) }
        if (storedRepoPath.isNotBlank() && repoDir == null) {
            prefs.repoPath = ""
            ctx.toast(R.string.git_repo_path_restricted)
        }

        val scroll = ScrollView(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(32))
        }
        scroll.addView(root)

        root.addView(secondaryText(getString(R.string.git_desc)))

        tvPath = bodyText("")
        root.addView(tvPath)
        root.addView(
            row(
                button(R.string.git_select_repo) { showRepoDirectoryPicker() },
                button(R.string.git_select_package) { showPackagePicker() },
            ),
        )

        tvStatus = bodyText("")
        tvHead = secondaryText("")
        root.addView(tvStatus)
        root.addView(tvHead)

        btnPull = button(R.string.git_pull) { showPullDialog() }
        btnCommit = button(R.string.git_commit) { showCommitDialog() }
        btnPush = button(R.string.git_push) { pushInternal() }
        btnDeploy = button(R.string.git_deploy_now) { deployRime() }
        root.addView(row(btnPull, btnCommit, btnPush))
        root.addView(row(btnDeploy))

        btnClone = button(R.string.git_clone) { showCloneDialog() }
        btnInit = button(R.string.git_init) { showInitDialog() }
        root.addView(row(btnClone, btnInit))

        root.addView(sectionLabel(getString(R.string.git_history)))
        btnHistory = button(R.string.git_history) { showHistoryDialog() }
        btnBranches = button(R.string.git_branches) { showBranchesDialog() }
        root.addView(row(btnHistory, btnBranches))
        btnRemote = button(R.string.git_remote_settings) { showRemoteSettings() }
        btnAdvanced = button(R.string.git_advanced) { showAdvancedDialog() }
        root.addView(row(btnRemote, btnAdvanced))

        root.addView(sectionLabel(getString(R.string.git_danger)))
        btnReset = dangerButton(R.string.git_discard_all) { confirmReset() }
        btnClean = dangerButton(R.string.git_clean_untracked) { confirmClean() }
        btnRemove = dangerButton(R.string.git_remove_repo, strong = true) { confirmRemoveRepo() }
        root.addView(row(btnReset, btnClean))
        root.addView(row(btnRemove))

        refreshStatus()
        return scroll
    }

    override fun onResume() {
        super.onResume()
        if (::prefs.isInitialized && !busy) {
            refreshStatus()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        operationJob?.cancel()
        refreshJob?.cancel()
    }

    // ---- UI helpers ----

    private fun dp(value: Int): Int = (value * requireContext().resources.displayMetrics.density).toInt()

    private fun sectionLabel(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 17f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun bodyText(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 14f
        setTextIsSelectable(true)
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun secondaryText(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 12f
        setTextColor(ContextCompat.getColor(requireContext(), R.color.text))
        alpha = 0.7f
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun createButton(
        textRes: Int,
        onClick: () -> Unit,
    ): Button = Button(requireContext()).apply {
        text = getString(textRes)
        textSize = 14f
        isAllCaps = false
        minHeight = dp(44)
        minimumHeight = dp(44)
        setPadding(dp(10), dp(10), dp(10), dp(10))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            marginEnd = dp(4)
            topMargin = dp(4)
        }
    }

    private fun button(
        textRes: Int,
        onClick: () -> Unit,
    ): Button = createButton(textRes, onClick)

    private fun dangerButton(
        textRes: Int,
        strong: Boolean = false,
        onClick: () -> Unit,
    ): Button {
        val ctx = requireContext()
        val maroon = ContextCompat.getColor(ctx, R.color.maroon)
        val tint = if (strong) {
            maroon
        } else {
            ColorUtils.blendARGB(
                ContextCompat.getColor(ctx, R.color.surface0),
                maroon,
                0.16f,
            )
        }
        return createButton(textRes, onClick).apply {
            setTextColor(
                if (strong) ContextCompat.getColor(ctx, R.color.base) else maroon,
            )
            if (strong) setTypeface(typeface, Typeface.BOLD)
            backgroundTintList = ColorStateList.valueOf(tint)
        }
    }

    private fun dialogTextButton(
        textRes: Int,
        onClick: () -> Unit,
    ): Button = Button(requireContext(), null, android.R.attr.borderlessButtonStyle).apply {
        text = getString(textRes)
        textSize = 14f
        isAllCaps = false
        minWidth = 0
        minimumWidth = 0
        setPadding(dp(12), dp(8), dp(12), dp(8))
        setTextColor(ContextCompat.getColor(requireContext(), R.color.blue))
        setOnClickListener { onClick() }
    }

    private fun row(vararg views: View): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )
        views.forEach { addView(it) }
    }

    private fun paddedInput(view: View): View = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), 0)
        addView(
            view,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
    }

    private fun setButtonEnabled(button: Button, enabled: Boolean) {
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else 0.5f
    }

    private fun updateButtons() {
        val repo = status?.isRepository == true
        val idle = !busy
        setButtonEnabled(btnPull, repo && idle)
        setButtonEnabled(btnCommit, repo && idle)
        setButtonEnabled(btnPush, repo && idle)
        setButtonEnabled(btnDeploy, repo && idle)
        setButtonEnabled(btnHistory, repo && idle)
        setButtonEnabled(btnBranches, repo && idle)
        setButtonEnabled(btnRemote, repo && idle)
        setButtonEnabled(btnAdvanced, idle)
        setButtonEnabled(btnReset, repo && idle)
        setButtonEnabled(btnClean, repo && idle)
        setButtonEnabled(btnRemove, repo && idle)
        setButtonEnabled(btnClone, idle)
        setButtonEnabled(btnInit, idle)
    }

    // ---- Status ----

    private fun selectRepo(dir: File) {
        if (!GitRepoStorage.isAllowed(requireContext(), dir)) {
            requireContext().toast(R.string.git_path_unsupported)
            return
        }
        repoDir = dir
        prefs.repoPath = dir.absolutePath
        refreshStatus()
    }

    private fun displayRepoPath(path: String): String {
        val root = GitRepoStorage.root(requireContext()) ?: return path
        val rootPath = root.absolutePath
        return when {
            path == rootPath -> root.name

            path.startsWith(rootPath + File.separator) ->
                root.name + "/" + path.removePrefix(rootPath + File.separator)

            else -> path
        }
    }

    private fun refreshStatus() {
        refreshJob?.cancel()
        val dir = repoDir
        if (dir == null) {
            status = null
            tvPath.text = getString(R.string.git_no_repo_selected)
            tvStatus.text = getString(R.string.git_no_repo_selected)
            tvHead.text = ""
            updateButtons()
            return
        }
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            val newStatus = withContext(Dispatchers.IO) { GitManager.status(dir) }
            status = newStatus
            render(newStatus)
        }
    }

    private fun render(newStatus: GitStatus) {
        tvPath.text = displayRepoPath(
            newStatus.workTree.ifBlank { repoDir?.absolutePath.orEmpty() },
        )
        if (!newStatus.isRepository) {
            tvStatus.text = getString(R.string.git_not_repo)
            tvHead.text = ""
            updateButtons()
            return
        }
        if (newStatus.error != null) {
            tvStatus.text = getString(R.string.git_status_error, newStatus.error)
            tvHead.text = ""
            updateButtons()
            return
        }
        val lines = mutableListOf<String>()
        lines += getString(
            R.string.git_branch,
            newStatus.branch ?: getString(R.string.git_detached),
        )
        lines += getString(
            R.string.git_remote,
            newStatus.remoteUrl ?: getString(R.string.git_no_remote),
        )
        lines += getString(R.string.git_sync_status, newStatus.ahead, newStatus.behind)
        lines += if (newStatus.clean) {
            getString(R.string.git_clean)
        } else {
            getString(
                R.string.git_changes_status,
                newStatus.staged,
                newStatus.modified,
                newStatus.untracked,
            )
        }
        if (newStatus.conflicting > 0) {
            lines += getString(R.string.git_conflicts_status, newStatus.conflicting)
        }
        tvStatus.text = lines.joinToString("\n")
        tvHead.text = buildString {
            if (newStatus.headSummary != null) {
                append(
                    getString(
                        R.string.git_head,
                        newStatus.headId?.take(7).orEmpty(),
                        newStatus.headSummary,
                    ),
                )
                newStatus.headTime?.let {
                    append("\n")
                    append(getString(R.string.git_head_time, dateFormat.format(Date(it))))
                }
            }
        }
        updateButtons()
    }

    // ---- Operation runner ----

    private fun runGitOperation(
        titleRes: Int,
        cancellable: Boolean = false,
        operation: suspend (CallbackProgressMonitor) -> Unit,
        onSuccess: suspend () -> Unit = {},
    ) {
        if (busy) return
        busy = true
        cancelRequested = false
        updateButtons()

        val dialog = requireContext().progressDialog(
            title = titleRes,
            message = getString(R.string.git_operation_running),
            cancelable = cancellable,
            onCancel = { cancelRequested = true },
        )
        dialog.show()

        operationJob = viewLifecycleOwner.lifecycleScope.launch {
            var failure: Throwable? = null
            try {
                withContext(Dispatchers.IO) {
                    val monitor = CallbackProgressMonitor(
                        onProgress = { text, percent ->
                            view?.post {
                                if (dialog.isShowing) {
                                    dialog.text = when {
                                        percent >= 0 -> if (text.isBlank()) "$percent%" else "$text $percent%"
                                        text.isBlank() -> getString(R.string.git_operation_running)
                                        else -> text
                                    }
                                    dialog.progress = percent
                                }
                            }
                        },
                        cancelled = { cancelRequested },
                    )
                    operation(monitor)
                }
                withContext(Dispatchers.Main) { onSuccess() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e
            } finally {
                dialog.dismiss()
                if (isAdded) {
                    busy = false
                    updateButtons()
                    val error = failure
                    when {
                        cancelRequested -> requireContext().toast(R.string.git_cancelled)

                        error is GitNonFastForwardException -> {
                            val dir = repoDir
                            if (dir != null) {
                                showNonFastForwardDialog(dir)
                            } else {
                                showError(error)
                            }
                        }

                        error is GitConflictException -> showConflictDialog(error.paths)

                        error is GitUnstagedChangesException -> {
                            val dir = repoDir
                            if (dir != null) {
                                showUnstagedDialog(dir, error.paths)
                            } else {
                                showError(error)
                            }
                        }

                        error != null -> showError(error)
                    }
                    refreshStatus()
                }
            }
        }
    }

    private fun showError(error: Throwable) {
        Timber.w(error, "Git operation failed")
        val message = when {
            error is org.eclipse.jgit.api.errors.CheckoutConflictException -> buildString {
                append(getString(R.string.git_checkout_conflict_message))
                val paths = error.conflictingPaths
                if (paths.isNotEmpty()) {
                    append("\n\n")
                    append(paths.joinToString("\n"))
                }
            }

            error is org.eclipse.jgit.api.errors.CanceledException ->
                getString(R.string.git_cancelled)

            error.message?.contains("not authorized", ignoreCase = true) == true ->
                getString(R.string.git_error_auth)

            error.message?.contains("Authentication is required", ignoreCase = true) == true ->
                getString(R.string.git_error_auth)

            else -> error.message ?: error.javaClass.simpleName
        }
        requireContext().buildDialog(R.string.git_error_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    // ---- Directory / package selection ----

    private fun showRepoDirectoryPicker(onSelected: ((File) -> Unit)? = null) {
        val ctx = requireContext()
        val root = GitRepoStorage.root(ctx)
        if (root == null) {
            ctx.toast(R.string.git_storage_unavailable)
            return
        }
        var current = repoDir
            ?.takeIf { it.isDirectory && GitRepoStorage.isAllowed(ctx, it) }
            ?.canonicalFile
            ?: root

        val pathView = TextView(ctx).apply {
            textSize = 12f
            alpha = 0.8f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(0, dp(4), 0, dp(8))
        }
        val listView = ListView(ctx)
        val entries = mutableListOf<RepoDirEntry>()
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = entries.size

            override fun getItem(position: Int): RepoDirEntry = entries[position]

            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(
                position: Int,
                convertView: View?,
                parent: ViewGroup,
            ): View {
                val view = convertView ?: LayoutInflater.from(ctx)
                    .inflate(R.layout.item_repo_directory, parent, false)
                val entry = entries[position]
                view.findViewById<ImageView>(R.id.repo_dir_icon).apply {
                    setImageResource(entry.iconRes)
                    setColorFilter(ContextCompat.getColor(ctx, R.color.text))
                }
                view.findViewById<TextView>(android.R.id.text1).text = entry.label
                return view
            }
        }
        listView.adapter = adapter

        fun refresh() {
            pathView.text = displayRepoPath(current.absolutePath)
            entries.clear()
            if (!GitRepoStorage.isRoot(root, current)) {
                entries += RepoDirEntry(
                    getString(R.string.git_dir_parent),
                    current.parentFile?.canonicalFile ?: root,
                    R.drawable.ic_baseline_keyboard_arrow_up_24,
                )
            }
            GitRepoStorage.listSubdirectories(current).forEach {
                entries += RepoDirEntry(
                    it.name,
                    it,
                    R.drawable.ic_baseline_folder_24,
                )
            }
            adapter.notifyDataSetChanged()
        }

        listView.setOnItemClickListener { _, _, position, _ ->
            val target = entries.getOrNull(position)?.dir ?: return@setOnItemClickListener
            if (GitRepoStorage.isRoot(root, target) || GitRepoStorage.isAllowed(root, target)) {
                current = target.canonicalFile
                refresh()
            }
        }
        refresh()

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(pathView)
            addView(
                listView,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(300),
                ),
            )
        }
        val dialog = ctx.buildDialog(R.string.git_choose_dir_title)
            .setView(content)
            .setPositiveButton(R.string.git_dir_use, null)
            .setNeutralButton(R.string.git_dir_new_folder, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (GitRepoStorage.isRoot(root, current)) {
                    ctx.toast(R.string.git_dir_select_subdir)
                    return@setOnClickListener
                }
                dialog.dismiss()
                if (onSelected != null) {
                    onSelected(current)
                } else {
                    selectRepo(current)
                }
            }
            dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                showNewRepoDirectoryDialog(current) { created ->
                    current = created
                    refresh()
                }
            }
        }
        dialog.show()
    }

    private fun showNewRepoDirectoryDialog(
        parent: File,
        onCreated: (File) -> Unit,
    ) {
        val ctx = requireContext()
        val input = EditText(ctx).apply { hint = getString(R.string.git_dir_name) }
        ctx.buildDialog(R.string.git_dir_new_folder)
            .setView(paddedInput(input))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isEmpty() ||
                    name == "." ||
                    name == ".." ||
                    name.contains('/') ||
                    name.contains('\\')
                ) {
                    ctx.toast(R.string.git_dir_invalid_name)
                    return@setPositiveButton
                }
                val dir = File(parent, name)
                when {
                    dir.exists() -> ctx.toast(R.string.git_dir_exists)
                    dir.mkdirs() -> onCreated(dir.canonicalFile)
                    else -> ctx.toast(R.string.git_dir_create_failed)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showPackagePicker() {
        val ctx = requireContext()
        val packages = SchemaPackageManager.discoverPackages()
            .filter { GitRepoStorage.isAllowed(ctx, it.path) }
        if (packages.isEmpty()) {
            ctx.toast(R.string.git_package_restricted)
            return
        }
        val labels = packages.map { "${it.name}\n${it.path.absolutePath}" }.toTypedArray()
        ctx.buildDialog(R.string.git_choose_package)
            .setItems(labels) { _, which ->
                selectRepo(packages[which].path)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- Clone / init ----

    private fun repoNameFromUrl(url: String): String {
        val normalized = url.trim().trimEnd('/')
        val last = normalized.substringAfterLast('/').substringAfterLast(':')
        return last.removeSuffix(".git").ifBlank { "repo" }
    }

    private fun hostFromUrl(url: String): String? {
        runCatching { URI(url).host }.getOrNull()?.let { return it }
        val afterAt = url.substringAfter('@', "")
        if (afterAt.isNotEmpty()) {
            return afterAt.substringBefore(':').ifBlank { null }
        }
        return null
    }

    private fun showCloneDialog() {
        val ctx = requireContext()
        val urlInput = EditText(ctx).apply {
            hint = getString(R.string.git_repo_url)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        val targetInput = EditText(ctx).apply {
            hint = getString(R.string.git_target_dir)
        }
        val targetRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                targetInput,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            addView(
                dialogTextButton(R.string.git_browse) {
                    showRepoDirectoryPicker { dir ->
                        targetInput.setText(dir.absolutePath)
                    }
                },
            )
        }
        val branchInput = EditText(ctx).apply {
            hint = getString(R.string.git_branch_optional)
        }
        val httpsRadio = RadioButton(ctx).apply {
            id = View.generateViewId()
            text = getString(R.string.git_auth_https)
            isChecked = true
        }
        val sshRadio = RadioButton(ctx).apply {
            id = View.generateViewId()
            text = getString(R.string.git_auth_ssh)
        }
        val radioGroup = RadioGroup(ctx).apply {
            orientation = RadioGroup.HORIZONTAL
            addView(httpsRadio)
            addView(sshRadio)
        }
        val usernameInput = EditText(ctx).apply { hint = getString(R.string.git_username) }
        val tokenInput = EditText(ctx).apply {
            hint = getString(R.string.git_token)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val httpsGroup = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(usernameInput)
            addView(tokenInput)
        }
        val sshLabel = TextView(ctx).apply {
            text = sshKeySummaryText()
            textSize = 12f
            setPadding(0, dp(4), 0, dp(4))
        }
        val sshGroup = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(sshLabel)
            addView(
                button(R.string.git_ssh_settings) {
                    showSshCredentialsDialog {
                        sshLabel.text = sshKeySummaryText()
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
        }
        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            val ssh = checkedId == sshRadio.id
            httpsGroup.visibility = if (ssh) View.GONE else View.VISIBLE
            sshGroup.visibility = if (ssh) View.VISIBLE else View.GONE
        }

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(urlInput)
            addView(targetRow)
            addView(branchInput)
            addView(radioGroup)
            addView(httpsGroup)
            addView(sshGroup)
        }
        val dialog = ctx.buildDialog(R.string.git_clone_title)
            .setView(content)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = urlInput.text.toString().trim()
                if (url.isBlank()) {
                    ctx.toast(R.string.git_clone_url_required)
                    return@setOnClickListener
                }
                val storageRoot = GitRepoStorage.root(ctx)
                if (storageRoot == null) {
                    ctx.toast(R.string.git_storage_unavailable)
                    return@setOnClickListener
                }
                val defaultTarget = repoDir
                    ?.takeIf {
                        it.isDirectory &&
                            it.listFiles().isNullOrEmpty() &&
                            GitRepoStorage.isAllowed(ctx, it)
                    }
                    ?: File(storageRoot, repoNameFromUrl(url))
                val target = targetInput.text.toString().trim()
                    .takeIf { it.isNotBlank() }
                    ?.let(::File)
                    ?: defaultTarget
                if (!GitRepoStorage.isAllowed(ctx, target)) {
                    ctx.toast(R.string.git_clone_target_restricted)
                    return@setOnClickListener
                }
                if (target.exists() && target.listFiles()?.isNotEmpty() == true) {
                    ctx.toast(R.string.git_clone_target_not_empty)
                    return@setOnClickListener
                }
                val useSsh = sshRadio.isChecked
                if (useSsh && !credentialStore.hasSshKey()) {
                    ctx.toast(R.string.git_ssh_key_not_set)
                    return@setOnClickListener
                }
                val credentials = if (!useSsh) {
                    val user = usernameInput.text.toString().trim()
                    val token = tokenInput.text.toString()
                    if (user.isNotBlank() || token.isNotBlank()) GitCredentials(user, token) else null
                } else {
                    null
                }
                val sshFactory = if (useSsh) buildSshFactory() else null
                if (useSsh && sshFactory == null) return@setOnClickListener
                val branch = branchInput.text.toString().trim()
                dialog.dismiss()
                if (credentials != null && prefs.rememberCredentials) {
                    hostFromUrl(url)?.let { credentialStore.saveHttps(it, credentials.username, credentials.password) }
                }
                runGitOperation(R.string.git_clone, cancellable = true, operation = { monitor ->
                    val result = GitManager.clone(url, target, branch, credentials, sshFactory, monitor)
                    withContext(Dispatchers.Main) {
                        if (result.error != null) {
                            ctx.toast(getString(R.string.git_status_error, result.error))
                        }
                    }
                }, onSuccess = {
                    selectRepo(target)
                    ctx.toast(R.string.git_clone_success)
                    maybePromptPackage(target)
                })
            }
        }
        dialog.show()
    }

    private fun showInitDialog() {
        val dir = repoDir
        if (dir == null) {
            requireContext().toast(R.string.git_no_repo_selected)
            return
        }
        val ctx = requireContext()
        val remoteInput = EditText(ctx).apply { hint = getString(R.string.git_remote_url) }
        val branchInput = EditText(ctx).apply {
            setText("master")
            hint = getString(R.string.git_branch_name)
        }
        val gitignoreCheck = CheckBox(ctx).apply {
            text = getString(R.string.git_add_gitignore)
            isChecked = true
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(remoteInput)
            addView(branchInput)
            addView(gitignoreCheck)
        }
        requireContext().buildDialog(R.string.git_init)
            .setView(content)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val remote = remoteInput.text.toString().trim()
                val branch = branchInput.text.toString().trim()
                val createGitignore = gitignoreCheck.isChecked
                runGitOperation(
                    titleRes = R.string.git_init,
                    operation = {
                        GitManager.init(dir, branch, remote.ifBlank { null })
                        if (createGitignore) {
                            GitManager.addRecommendedGitignore(dir)
                        }
                    },
                    onSuccess = {
                        refreshStatus()
                        if (createGitignore) {
                            ctx.toast(R.string.git_gitignore_created)
                        }
                    },
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- Pull / commit / push ----

    private fun showPullDialog() {
        val dir = repoDir ?: return
        if (status?.remoteUrl.isNullOrBlank()) {
            requireContext().toast(R.string.git_no_remote)
            return
        }
        val modes = arrayOf(
            getString(R.string.git_fetch),
            getString(R.string.git_pull_fast_forward),
            getString(R.string.git_pull_merge),
            getString(R.string.git_pull_stash),
            getString(R.string.git_pull_reset),
            getString(R.string.git_pull_force),
        )
        requireContext().buildDialog(R.string.git_pull)
            .setItems(modes) { _, which ->
                when (which) {
                    0 -> fetchOnly(dir)

                    1 -> pull(dir, GitPullMode.FAST_FORWARD)

                    2 -> pull(dir, GitPullMode.MERGE)

                    3 -> pull(dir, GitPullMode.STASH)

                    4 -> requireContext().confirmDialog(
                        title = R.string.git_pull,
                        message = R.string.git_pull_confirm_reset,
                        onConfirm = { pull(dir, GitPullMode.RESET) },
                    )

                    else -> confirmForcePull(dir)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun fetchOnly(dir: File) {
        runGitOperation(
            titleRes = R.string.git_fetch,
            cancellable = true,
            operation = { monitor ->
                GitManager.fetch(
                    dir,
                    httpsCredentialsFor(dir),
                    sshFactoryFor(dir),
                    monitor,
                )
            },
            onSuccess = {
                requireContext().toast(R.string.git_fetch_done)
            },
        )
    }

    private fun pull(
        dir: File,
        mode: GitPullMode,
    ) {
        val credentials = httpsCredentialsFor(dir)
        val sshFactory = sshFactoryFor(dir)
        runGitOperation(R.string.git_pull, cancellable = true, operation = { monitor ->
            val outcome = GitManager.pull(dir, credentials, sshFactory, mode, monitor)
            if (outcome.conflicts.isNotEmpty()) {
                throw GitConflictException(outcome.conflicts)
            }
            if (!outcome.successful) {
                throw IllegalStateException(outcome.message ?: getString(R.string.git_pull_failed))
            }
        }, onSuccess = {
            requireContext().toast(R.string.git_pulled)
            if (prefs.autoDeploy) deployRime()
        })
    }

    private fun confirmForcePull(dir: File) {
        requireContext().confirmDialog(
            title = R.string.git_pull,
            message = R.string.git_pull_confirm_force,
            positiveText = R.string.git_pull_force_action,
            onConfirm = { pull(dir, GitPullMode.FORCE_RESET) },
        )
    }

    private fun showNonFastForwardDialog(dir: File) {
        requireContext().confirmDialog(
            title = R.string.git_non_fast_forward_title,
            message = R.string.git_non_fast_forward_message,
            positiveText = R.string.git_pull_force_action,
            onConfirm = { pull(dir, GitPullMode.FORCE_RESET) },
        )
    }

    private fun showCommitDialog() {
        val dir = repoDir ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val changes = runCatching { withContext(Dispatchers.IO) { GitManager.changes(dir) } }
                .getOrElse {
                    showError(it)
                    return@launch
                }
            val conflicts = changes
                .filter { it.kind == GitChangeKind.CONFLICTING }
                .map { it.path }
            if (conflicts.isNotEmpty()) {
                showConflictDialog(conflicts)
                return@launch
            }
            if (changes.isEmpty()) {
                requireContext().toast(R.string.git_commit_nothing)
                return@launch
            }
            val rows = changes.groupBy { it.path }.map { (path, list) ->
                ChangeRow(
                    path = path,
                    staged = list.any { it.staged },
                    kind = list.maxByOrNull { kindPriority(it.kind) }?.kind ?: GitChangeKind.MODIFIED,
                )
            }.sortedBy { it.path }

            val ctx = requireContext()
            val checks = mutableListOf<CheckBox>()
            val listLayout = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
            }
            rows.forEach { row ->
                val check = CheckBox(ctx).apply {
                    text = "${kindLabel(row.kind)}  ${row.path}${
                        if (row.staged) "  [${getString(R.string.git_staged_marker)}]" else ""
                    }"
                    isChecked = true
                }
                checks += check
                listLayout.addView(check)
            }
            val messageInput = EditText(ctx).apply {
                hint = getString(R.string.git_commit_message)
                minLines = 3
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            }
            val pushAfter = CheckBox(ctx).apply {
                text = getString(R.string.git_commit_push_after)
            }
            val content = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(8), dp(20), 0)
                addView(
                    ScrollView(ctx).apply {
                        addView(listLayout)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(180),
                        )
                    },
                )
                addView(messageInput)
                addView(pushAfter)
            }
            val dialog = ctx.buildDialog(R.string.git_commit_title)
                .setView(content)
                .setPositiveButton(android.R.string.ok, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create()
            dialog.setOnShowListener {
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val message = messageInput.text.toString().trim()
                    if (message.isBlank()) {
                        ctx.toast(R.string.git_commit_message_required)
                        return@setOnClickListener
                    }
                    val selected = rows.filterIndexed { index, _ -> checks[index].isChecked }.map { it.path }
                    if (selected.isEmpty()) {
                        ctx.toast(R.string.git_commit_nothing)
                        return@setOnClickListener
                    }
                    val unstagePaths = rows.filter { it.staged && it.path !in selected }.map { it.path }
                    dialog.dismiss()
                    val push = pushAfter.isChecked
                    runGitOperation(R.string.git_commit, operation = {
                        val signer = openPgpSigner()
                        GitManager.stage(dir, selected)
                        if (unstagePaths.isNotEmpty()) GitManager.unstage(dir, unstagePaths)
                        try {
                            GitManager.commit(
                                dir,
                                message,
                                prefs.defaultAuthorName,
                                prefs.defaultAuthorEmail,
                                signer,
                            )
                        } catch (e: OpenPgpPassphraseException) {
                            throw IllegalStateException(
                                getString(R.string.git_openpgp_passphrase_error),
                                e,
                            )
                        }
                        if (push) {
                            val outcome = GitManager.push(
                                dir,
                                httpsCredentialsFor(dir),
                                sshFactoryFor(dir),
                                null,
                            )
                            if (!outcome.successful) {
                                throw IllegalStateException(outcome.message ?: getString(R.string.git_push_failed))
                            }
                        }
                    }, onSuccess = {
                        val signed = credentialStore.loadOpenPgpKey() != null
                        ctx.toast(
                            if (signed) R.string.git_openpgp_signed else R.string.git_commit_success,
                        )
                    })
                }
            }
            dialog.show()
        }
    }

    private fun pushInternal() {
        val dir = repoDir ?: return
        val remote = status?.remoteUrl
        if (remote.isNullOrBlank()) {
            requireContext().toast(R.string.git_no_remote)
            return
        }
        if (remote.startsWith("http", ignoreCase = true) && httpsCredentialsFor(dir) == null) {
            requireContext().confirmDialog(
                title = R.string.git_credentials_title,
                message = getString(R.string.git_credentials_required),
                positiveText = R.string.git_remote_settings,
                onConfirm = { showRemoteSettings() },
            )
            return
        }
        runGitOperation(R.string.git_push, cancellable = true, operation = { monitor ->
            val outcome: GitPushOutcome = GitManager.push(
                dir,
                httpsCredentialsFor(dir),
                sshFactoryFor(dir),
                monitor,
            )
            if (!outcome.successful) {
                throw IllegalStateException(outcome.message ?: getString(R.string.git_push_failed))
            }
        }, onSuccess = {
            requireContext().toast(R.string.git_pushed)
        })
    }

    private fun httpsCredentialsFor(dir: File): GitCredentials? {
        val url = GitManager.remoteUrl(dir) ?: return null
        if (!url.startsWith("http", ignoreCase = true)) return null
        val host = hostFromUrl(url) ?: return null
        return credentialStore.loadHttps(host)
    }

    private fun sshFactoryFor(dir: File): GitSshSessionFactory? {
        val url = GitManager.remoteUrl(dir) ?: return null
        val isSsh = url.startsWith("ssh", ignoreCase = true) || !url.contains("://")
        if (!isSsh) return null
        return buildSshFactory()
    }

    private fun buildSshFactory(): GitSshSessionFactory? {
        val key = credentialStore.loadSshKey()
        if (key == null) {
            requireContext().toast(R.string.git_ssh_key_not_set)
            return null
        }
        val passphrase = credentialStore.loadSshPassphrase()?.toByteArray(Charsets.UTF_8)
        val knownHosts = GitSshSessionFactory.defaultKnownHostsFile(requireContext().filesDir)
        return GitSshSessionFactory(key, passphrase, knownHosts) { message ->
            confirmHostKeyBlocking(message)
        }
    }

    private fun readSshKey(uriString: String): ByteArray? {
        val uri = Uri.parse(uriString)
        runCatching {
            requireContext().contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()?.let { return it }
        return runCatching {
            uri.path?.let { File(it).takeIf(File::isFile)?.readBytes() }
        }.getOrNull()
    }

    private fun confirmHostKeyBlocking(message: String): Boolean {
        val activity = activity ?: return false
        if (!isAdded) return false
        val latch = CountDownLatch(1)
        val accepted = AtomicBoolean(false)
        activity.runOnUiThread {
            runCatching {
                requireContext().buildDialog(R.string.git_ssh_host_key_title)
                    .setMessage(message)
                    .setPositiveButton(R.string.git_trust_host) { _, _ ->
                        accepted.set(true)
                        latch.countDown()
                    }
                    .setNegativeButton(android.R.string.cancel) { _, _ -> latch.countDown() }
                    .setOnCancelListener { latch.countDown() }
                    .show()
            }.onFailure {
                latch.countDown()
            }
        }
        return latch.await(5, TimeUnit.MINUTES) && accepted.get()
    }

    // ---- History ----

    private fun showHistoryDialog() {
        val dir = repoDir ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val commits = runCatching { withContext(Dispatchers.IO) { GitManager.log(dir, 100) } }
                .getOrElse {
                    showError(it)
                    return@launch
                }
            if (commits.isEmpty()) {
                requireContext().toast(R.string.git_history_empty)
                return@launch
            }
            val labels = commits.map { commit ->
                "${commit.shortId}  ${commit.message.lineSequence().firstOrNull().orEmpty()}\n" +
                    "${commit.author} · ${dateFormat.format(Date(commit.time))}"
            }.toTypedArray()
            requireContext().buildDialog(R.string.git_history_title)
                .setItems(labels) { _, which -> showCommitDetail(dir, commits[which]) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun showCommitDetail(
        dir: File,
        commit: GitCommitInfo,
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            val files = runCatching { withContext(Dispatchers.IO) { GitManager.commitFiles(dir, commit.id) } }
                .getOrElse {
                    showError(it)
                    return@launch
                }
            val header = buildString {
                append(commit.message)
                append("\n\n")
                append(commit.author)
                append(" <")
                append(commit.email)
                append(">\n")
                append(dateFormat.format(Date(commit.time)))
                append("\n")
                append(commit.id)
            }
            fun showCommitInfo() {
                requireContext().buildDialog(R.string.git_commit_message)
                    .setMessage(header)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
            }

            if (files.isEmpty()) {
                requireContext().buildDialog(R.string.git_commit_files)
                    .setMessage(header)
                    .setPositiveButton(android.R.string.ok, null)
                    .show()
                return@launch
            }
            val labels = files.map { "${it.changeType}  ${it.path}" }.toTypedArray()
            requireContext().buildDialog(R.string.git_commit_files)
                .setTitle("${commit.shortId}  ${commit.message.lineSequence().firstOrNull().orEmpty()}")
                .setItems(labels) { _, which ->
                    showDiff(
                        "${commit.shortId} · ${files[which].path}",
                        dir,
                        commit.id,
                        files[which].path,
                    )
                }
                .setNeutralButton(R.string.git_commit_message) { _, _ -> showCommitInfo() }
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun showDiff(
        title: String,
        dir: File,
        commitId: String,
        path: String?,
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            val diff = runCatching {
                withContext(Dispatchers.IO) { GitManager.commitDiff(dir, commitId, path) }
            }.getOrElse {
                showError(it)
                return@launch
            }
            val text = if (diff.isBlank()) getString(R.string.git_diff_empty) else diff
            val ctx = requireContext()
            val viewer = TextView(ctx).apply {
                this.text = text
                textSize = 11f
                typeface = android.graphics.Typeface.MONOSPACE
                setTextIsSelectable(true)
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
            val scroll = HorizontalScrollView(ctx).apply {
                addView(viewer)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(360),
                )
            }
            ctx.buildDialog(R.string.git_diff_title)
                .setTitle(title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    // ---- Branches ----

    private fun showBranchesDialog() {
        val dir = repoDir ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val branches = runCatching { withContext(Dispatchers.IO) { GitManager.branches(dir) } }
                .getOrElse {
                    showError(it)
                    return@launch
                }
            if (branches.isEmpty()) {
                requireContext().toast(R.string.git_branch_empty)
                return@launch
            }
            val labels = branches.map { branch ->
                buildString {
                    if (branch.current) append("✓ ") else append("  ")
                    append(if (branch.remote) "远程  " else "本地  ")
                    append(branch.name)
                }
            }.toTypedArray()
            requireContext().buildDialog(R.string.git_branch_title)
                .setItems(labels) { _, which ->
                    val branch = branches[which]
                    if (branch.current) {
                        requireContext().toast(R.string.git_branch_current)
                        return@setItems
                    }
                    if (branch.remote) {
                        requireContext().confirmDialog(
                            title = R.string.git_branch_title,
                            message = getString(R.string.git_branch_track_confirm, branch.name),
                            onConfirm = { checkoutBranch(dir, branch) },
                        )
                    } else {
                        requireContext().confirmDialog(
                            title = R.string.git_branch_title,
                            message = getString(R.string.git_branch_checkout_confirm, branch.name),
                            onConfirm = { checkoutBranch(dir, branch) },
                        )
                    }
                }
                .setNeutralButton(R.string.git_branch_new) { _, _ -> showNewBranchDialog(dir) }
                .setPositiveButton(R.string.git_branch_delete) { _, _ -> showDeleteBranchDialog(dir, branches) }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun checkoutBranch(
        dir: File,
        branch: GitBranchInfo,
    ) {
        runGitOperation(R.string.git_branch_title, operation = {
            if (branch.remote) {
                GitManager.checkoutRemote(dir, branch.name)
            } else {
                GitManager.checkoutLocal(dir, branch.name)
            }
        }, onSuccess = {
            requireContext().toast(R.string.git_branch_checked_out)
            if (prefs.autoDeploy) deployRime()
        })
    }

    private fun showNewBranchDialog(dir: File) {
        val input = EditText(requireContext()).apply { hint = getString(R.string.git_branch_name) }
        requireContext().buildDialog(R.string.git_branch_new)
            .setView(paddedInput(input))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isBlank()) return@setPositiveButton
                runGitOperation(
                    titleRes = R.string.git_branch_new,
                    operation = {
                        GitManager.createBranch(dir, name)
                    },
                    onSuccess = {
                        requireContext().toast(R.string.git_branch_created)
                    },
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDeleteBranchDialog(
        dir: File,
        branches: List<GitBranchInfo>,
    ) {
        val deletable = branches.filter { !it.remote && !it.current }
        if (deletable.isEmpty()) {
            requireContext().toast(R.string.git_branch_no_local)
            return
        }
        val names = deletable.map { it.name }.toTypedArray()
        requireContext().buildDialog(R.string.git_branch_delete)
            .setItems(names) { _, which ->
                val name = names[which]
                requireContext().confirmDialog(
                    title = R.string.git_branch_delete,
                    message = getString(R.string.git_branch_delete_confirm, name),
                    onConfirm = {
                        runGitOperation(
                            titleRes = R.string.git_branch_delete,
                            operation = {
                                GitManager.deleteBranch(dir, name)
                            },
                            onSuccess = {
                                requireContext().toast(R.string.git_branch_deleted)
                            },
                        )
                    },
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- Remote / credentials / advanced ----

    private fun showRemoteSettings() {
        val dir = repoDir ?: return
        val items = arrayOf(
            getString(R.string.git_remote_address),
            getString(R.string.git_https_credentials),
            getString(R.string.git_ssh_credentials),
            getString(R.string.git_openpgp_signing),
            getString(R.string.git_credentials_clear),
        )
        requireContext().buildDialog(R.string.git_remote_settings)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> showRemoteAddressDialog(dir)
                    1 -> showHttpsCredentialsDialog(dir)
                    2 -> showSshCredentialsDialog()
                    3 -> showOpenPgpSigningDialog()
                    else -> confirmClearCredentials()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showRemoteAddressDialog(dir: File) {
        val input = EditText(requireContext()).apply {
            setText(GitManager.remoteUrl(dir).orEmpty())
            hint = getString(R.string.git_remote_url)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        requireContext().buildDialog(R.string.git_remote_address)
            .setView(paddedInput(input))
            .setPositiveButton(android.R.string.ok) { _, _ ->
                val url = input.text.toString().trim()
                if (url.isBlank()) return@setPositiveButton
                runGitOperation(
                    titleRes = R.string.git_remote_address,
                    operation = {
                        GitManager.setRemoteUrl(dir, url)
                    },
                    onSuccess = {
                        requireContext().toast(R.string.git_remote_saved)
                    },
                )
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showHttpsCredentialsDialog(dir: File) {
        val remote = GitManager.remoteUrl(dir)
        val host = remote?.let(::hostFromUrl)
        if (host == null) {
            requireContext().toast(R.string.git_no_remote)
            return
        }
        val saved = credentialStore.loadHttps(host)
        val usernameInput = EditText(requireContext()).apply {
            setText(saved?.username.orEmpty())
            hint = getString(R.string.git_username)
        }
        val tokenInput = EditText(requireContext()).apply {
            setText(saved?.password.orEmpty())
            hint = getString(R.string.git_token)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(usernameInput)
            addView(tokenInput)
        }
        requireContext().buildDialog(R.string.git_https_credentials)
            .setView(content)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                credentialStore.saveHttps(
                    host,
                    usernameInput.text.toString().trim(),
                    tokenInput.text.toString(),
                )
                requireContext().toast(R.string.git_credentials_saved)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showSshCredentialsDialog(onChanged: (() -> Unit)? = null) {
        val ctx = requireContext()
        val storedPassphrase = credentialStore.loadSshPassphrase().orEmpty()
        var pendingKey: ByteArray? = credentialStore.loadSshKey()
        val statusView = TextView(ctx).apply {
            text = sshKeyStatusText(pendingKey, storedPassphrase)
            textSize = 12f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(0, dp(4), 0, dp(8))
        }
        val passphraseInput = EditText(ctx).apply {
            setText(storedPassphrase)
            hint = getString(R.string.git_ssh_passphrase)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val hintView = TextView(ctx).apply {
            text = getString(R.string.git_ssh_key_hint)
            textSize = 12f
            alpha = 0.7f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(0, dp(8), 0, 0)
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(statusView)
            addView(
                button(R.string.git_choose_ssh_key) {
                    sshKeyCallback = { uri ->
                        importSshKey(uri) { bytes ->
                            pendingKey = bytes
                            statusView.text = sshKeyStatusText(bytes, passphraseInput.text.toString())
                        }
                    }
                    pickSshKey.launch(arrayOf("*/*"))
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
            addView(passphraseInput)
            addView(hintView)
            addView(
                button(R.string.git_ssh_remove_key) {
                    ctx.confirmDialog(
                        title = R.string.git_ssh_remove_key,
                        message = R.string.git_ssh_remove_confirm,
                        onConfirm = {
                            credentialStore.removeSshKey()
                            pendingKey = null
                            passphraseInput.setText("")
                            statusView.text = getString(R.string.git_ssh_key_not_set)
                            ctx.toast(R.string.git_ssh_key_removed)
                            onChanged?.invoke()
                        },
                    )
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
        }
        val dialog = ctx.buildDialog(R.string.git_ssh_credentials)
            .setView(content)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val key = pendingKey
                if (key == null) {
                    ctx.toast(R.string.git_ssh_key_not_set)
                    return@setOnClickListener
                }
                val passphrase = passphraseInput.text.toString()
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            SshKeyUtils.inspect(
                                key,
                                passphrase.toByteArray(Charsets.UTF_8),
                                unlock = true,
                            )
                        }
                    }
                    result.onSuccess {
                        credentialStore.saveSshKey(key)
                        credentialStore.saveSshPassphrase(passphrase)
                        ctx.toast(R.string.git_ssh_key_saved)
                        dialog.dismiss()
                        onChanged?.invoke()
                    }.onFailure { error ->
                        ctx.toast(
                            if (error is SshKeyPassphraseException) {
                                R.string.git_ssh_passphrase_error
                            } else {
                                R.string.git_ssh_key_unreadable
                            },
                        )
                    }
                }
            }
        }
        dialog.show()
    }

    private fun importSshKey(
        uri: Uri,
        onImported: (ByteArray) -> Unit,
    ) {
        val ctx = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes == null || bytes.size > MAX_SSH_KEY_BYTES) {
                ctx.toast(R.string.git_ssh_key_unreadable)
                return@launch
            }
            val valid = withContext(Dispatchers.IO) {
                runCatching { SshKeyUtils.inspect(bytes) }.isSuccess
            }
            if (!valid) {
                ctx.toast(R.string.git_ssh_key_unreadable)
                return@launch
            }
            onImported(bytes)
        }
    }

    private fun sshKeyStatusText(
        key: ByteArray?,
        passphrase: String,
    ): String {
        if (key == null) return getString(R.string.git_ssh_key_not_set)
        val info = runCatching {
            SshKeyUtils.inspect(key, passphrase.toByteArray(Charsets.UTF_8))
        }.getOrNull() ?: return getString(R.string.git_ssh_key_set)
        if (info.fingerprint.isBlank()) return info.type
        return getString(R.string.git_ssh_key_info, info.type, info.fingerprint)
    }

    private fun sshKeySummaryText(): String = getString(
        if (credentialStore.hasSshKey()) R.string.git_ssh_key_set else R.string.git_ssh_key_not_set,
    )

    private fun migrateLegacySshKey() {
        val uri = prefs.sshKeyUri
        if (uri.isBlank()) return
        try {
            if (!credentialStore.hasSshKey()) {
                val bytes = readSshKey(uri)
                if (bytes != null && runCatching { SshKeyUtils.inspect(bytes) }.isSuccess) {
                    credentialStore.saveSshKey(bytes)
                    credentialStore.loadLegacySshPassphrase(uri)
                        ?.let(credentialStore::saveSshPassphrase)
                }
            }
        } finally {
            prefs.sshKeyUri = ""
        }
    }

    private fun showOpenPgpSigningDialog() {
        val ctx = requireContext()
        val storedKey = credentialStore.loadOpenPgpKey()
        var pendingKey: String? = storedKey
        val statusView = TextView(ctx).apply {
            text = openPgpKeyStatus(storedKey?.let(::parseOpenPgpKey))
            textSize = 13f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(0, dp(4), 0, dp(8))
        }
        val passphraseInput = EditText(ctx).apply {
            setText(credentialStore.loadOpenPgpPassphrase().orEmpty())
            hint = getString(R.string.git_openpgp_passphrase)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val hintView = TextView(ctx).apply {
            text = getString(R.string.git_openpgp_hint)
            textSize = 12f
            alpha = 0.7f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(0, dp(8), 0, 0)
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(statusView)
            addView(
                button(R.string.git_openpgp_choose_key) {
                    openPgpKeyCallback = { uri ->
                        importOpenPgpKey(uri) { parsed, armored ->
                            pendingKey = armored
                            statusView.text = openPgpKeyStatus(parsed)
                        }
                    }
                    pickOpenPgpKey.launch(arrayOf("*/*"))
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
            addView(passphraseInput)
            addView(
                button(R.string.git_openpgp_export_public) {
                    shareOpenPgpPublicKey(pendingKey)
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
            addView(hintView)
            addView(
                button(R.string.git_openpgp_remove_key) {
                    ctx.confirmDialog(
                        title = R.string.git_openpgp_remove_key,
                        message = R.string.git_openpgp_remove_confirm,
                        onConfirm = {
                            credentialStore.removeOpenPgpKey()
                            pendingKey = null
                            passphraseInput.setText("")
                            statusView.text = openPgpKeyStatus(null)
                            ctx.toast(R.string.git_openpgp_key_removed)
                        },
                    )
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
        }
        val dialog = ctx.buildDialog(R.string.git_openpgp_signing)
            .setView(content)
            .setPositiveButton(android.R.string.ok, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val armored = pendingKey
                if (armored == null) {
                    ctx.toast(R.string.git_openpgp_key_not_set)
                    return@setOnClickListener
                }
                val passphrase = passphraseInput.text.toString()
                viewLifecycleOwner.lifecycleScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val parsed = OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII))
                            parsed.privateKey(passphrase)
                            parsed
                        }
                    }
                    result.onSuccess {
                        credentialStore.saveOpenPgpKey(armored)
                        credentialStore.saveOpenPgpPassphrase(passphrase)
                        ctx.toast(R.string.git_openpgp_key_saved)
                        dialog.dismiss()
                    }.onFailure { error ->
                        ctx.toast(
                            if (error is OpenPgpPassphraseException) {
                                R.string.git_openpgp_passphrase_error
                            } else {
                                R.string.git_openpgp_key_unreadable
                            },
                        )
                    }
                }
            }
        }
        dialog.show()
    }

    private fun importOpenPgpKey(
        uri: Uri,
        onImported: (OpenPgpKey, String) -> Unit,
    ) {
        val ctx = requireContext()
        viewLifecycleOwner.lifecycleScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes == null || bytes.size > MAX_OPENPGP_KEY_BYTES) {
                ctx.toast(R.string.git_openpgp_key_unreadable)
                return@launch
            }
            val parsed = withContext(Dispatchers.IO) {
                runCatching { OpenPgpKey.parse(bytes) }.getOrNull()
            }
            if (parsed == null) {
                ctx.toast(R.string.git_openpgp_key_unreadable)
                return@launch
            }
            val armored = withContext(Dispatchers.IO) {
                runCatching { parsed.secretKeyArmored() }.getOrNull()
            }
            if (armored == null) {
                ctx.toast(R.string.git_openpgp_key_unreadable)
                return@launch
            }
            onImported(parsed, armored)
        }
    }

    private fun parseOpenPgpKey(armored: String): OpenPgpKey? = runCatching {
        OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII))
    }.getOrNull()

    private fun openPgpKeyStatus(key: OpenPgpKey?): String = if (key == null) {
        getString(R.string.git_openpgp_key_not_set)
    } else {
        getString(
            R.string.git_openpgp_key_info,
            key.algorithm,
            key.userId ?: getString(R.string.git_openpgp_no_uid),
            key.displayFingerprint,
        )
    }

    private fun shareOpenPgpPublicKey(armored: String?) {
        if (armored.isNullOrBlank()) {
            requireContext().toast(R.string.git_openpgp_key_not_set)
            return
        }
        val publicKey = runCatching {
            OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII)).publicKeyArmored()
        }.getOrElse {
            requireContext().toast(R.string.git_openpgp_key_unreadable)
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.git_openpgp_share_title))
            putExtra(Intent.EXTRA_TEXT, publicKey)
        }
        runCatching {
            startActivity(Intent.createChooser(intent, getString(R.string.git_openpgp_export_public)))
        }.onFailure { Timber.w(it, "Unable to share OpenPGP public key") }
    }

    private fun openPgpSigner(): Signer? {
        val armored = credentialStore.loadOpenPgpKey() ?: return null
        val passphrase = credentialStore.loadOpenPgpPassphrase().orEmpty()
        return try {
            OpenPgpKey.parse(armored.toByteArray(Charsets.US_ASCII)).signer(passphrase)
        } catch (e: OpenPgpPassphraseException) {
            throw IllegalStateException(getString(R.string.git_openpgp_passphrase_error), e)
        } catch (e: OpenPgpException) {
            throw IllegalStateException(getString(R.string.git_openpgp_key_unreadable), e)
        }
    }

    private fun confirmClearCredentials() {
        requireContext().confirmDialog(
            title = R.string.git_credentials_clear,
            message = R.string.git_credentials_clear_confirm,
            onConfirm = {
                credentialStore.clear()
                prefs.sshKeyUri = ""
                requireContext().toast(R.string.git_credentials_cleared)
            },
        )
    }

    private fun showAdvancedDialog() {
        val ctx = requireContext()
        val nameInput = EditText(ctx).apply {
            setText(prefs.authorName)
            hint = getString(R.string.git_author_name)
        }
        val emailInput = EditText(ctx).apply {
            setText(prefs.authorEmail)
            hint = getString(R.string.git_author_email)
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val autoDeployCheck = CheckBox(ctx).apply {
            text = getString(R.string.git_auto_deploy)
            isChecked = prefs.autoDeploy
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(nameInput)
            addView(emailInput)
            addView(autoDeployCheck)
            addView(
                button(R.string.git_add_gitignore) {
                    repoDir?.let { dir ->
                        if (GitManager.addRecommendedGitignore(dir)) {
                            ctx.toast(R.string.git_gitignore_created)
                        } else {
                            ctx.toast(R.string.git_gitignore_exists)
                        }
                    }
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
            addView(
                button(R.string.git_clear_settings) {
                    requireContext().confirmDialog(
                        title = R.string.git_clear_settings,
                        message = R.string.git_clear_settings_confirm,
                        onConfirm = {
                            prefs.clear()
                            credentialStore.clear()
                            repoDir = null
                            status = null
                            ctx.toast(R.string.git_clear_settings_done)
                            refreshStatus()
                        },
                    )
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(44),
                    )
                },
            )
        }
        requireContext().buildDialog(R.string.git_advanced)
            .setView(content)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                prefs.authorName = nameInput.text.toString().trim()
                prefs.authorEmail = emailInput.text.toString().trim()
                prefs.autoDeploy = autoDeployCheck.isChecked
                ctx.toast(R.string.git_settings_saved)
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---- Danger ----

    private fun confirmReset() {
        val dir = repoDir ?: return
        requireContext().confirmDialog(
            title = R.string.git_discard_all,
            message = R.string.git_reset_confirm,
            onConfirm = {
                runGitOperation(
                    titleRes = R.string.git_discard_all,
                    operation = {
                        GitManager.resetHard(dir)
                    },
                    onSuccess = {
                        requireContext().toast(R.string.git_reset_done)
                        if (prefs.autoDeploy) deployRime()
                    },
                )
            },
        )
    }

    private fun confirmClean() {
        val dir = repoDir ?: return
        requireContext().confirmDialog(
            title = R.string.git_clean_untracked,
            message = R.string.git_clean_confirm,
            onConfirm = {
                runGitOperation(
                    titleRes = R.string.git_clean_untracked,
                    operation = {
                        GitManager.clean(dir)
                    },
                    onSuccess = {
                        requireContext().toast(R.string.git_clean_done)
                    },
                )
            },
        )
    }

    private fun confirmRemoveRepo() {
        val dir = repoDir ?: return
        requireContext().confirmDialog(
            title = R.string.git_remove_repo,
            message = R.string.git_remove_repo_confirm,
            onConfirm = {
                requireContext().confirmDialog(
                    title = R.string.git_remove_repo,
                    message = getString(R.string.git_remove_repo_confirm2, dir.absolutePath),
                    onConfirm = {
                        runCatching { File(dir, ".git").deleteRecursively() }
                        requireContext().toast(R.string.git_removed)
                        refreshStatus()
                    },
                )
            },
        )
    }

    // ---- Conflict / package / deploy ----

    private fun showUnstagedDialog(
        dir: File,
        paths: List<String>,
    ) {
        val ctx = requireContext()
        var dialog: androidx.appcompat.app.AlertDialog? = null
        val messageView = TextView(ctx).apply {
            text = buildString {
                append(getString(R.string.git_unstaged_message))
                if (paths.isNotEmpty()) {
                    append("\n\n")
                    append(paths.joinToString("\n"))
                }
            }
            textSize = 14f
            setTextColor(ContextCompat.getColor(ctx, R.color.text))
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        val actionRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(dp(8), 0, dp(8), dp(4))
            addView(
                dialogTextButton(android.R.string.cancel) {
                    dialog?.dismiss()
                },
            )
            addView(
                dialogTextButton(R.string.git_stage) {
                    dialog?.dismiss()
                    viewLifecycleOwner.lifecycleScope.launch {
                        runCatching {
                            withContext(Dispatchers.IO) { GitManager.stage(dir, paths) }
                        }.onSuccess {
                            ctx.toast(R.string.git_staged_done)
                            refreshStatus()
                        }.onFailure {
                            showError(it)
                        }
                    }
                },
            )
            addView(
                dialogTextButton(R.string.git_discard) {
                    dialog?.dismiss()
                    ctx.confirmDialog(
                        title = R.string.git_discard,
                        message = R.string.git_discard_selected_confirm,
                        onConfirm = {
                            viewLifecycleOwner.lifecycleScope.launch {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        GitManager.discardPaths(dir, paths)
                                    }
                                }.onSuccess {
                                    ctx.toast(R.string.git_discarded_done)
                                    refreshStatus()
                                }.onFailure {
                                    showError(it)
                                }
                            }
                        },
                    )
                },
            )
            addView(
                dialogTextButton(R.string.git_commit) {
                    dialog?.dismiss()
                    showCommitDialog()
                },
            )
        }
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(messageView)
            addView(actionRow)
            setPadding(0, 0, 0, dp(4))
        }
        dialog = ctx.buildDialog(R.string.git_unstaged_title)
            .setView(content)
            .create()
        dialog.show()
    }

    private fun showConflictDialog(paths: List<String>) {
        val message = buildString {
            append(getString(R.string.git_conflict_message))
            if (paths.isNotEmpty()) {
                append("\n\n")
                append(paths.joinToString("\n"))
            }
        }
        requireContext().buildDialog(R.string.git_conflict_title)
            .setMessage(message)
            .setPositiveButton(R.string.git_open_editor) { _, _ ->
                startActivity(Intent(requireContext(), FileBrowserActivity::class.java))
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun maybePromptPackage(dir: File) {
        val pkg = SchemaPackageManager.discoverPackages().find {
            runCatching { it.path.canonicalPath == dir.canonicalPath }.getOrDefault(false)
        } ?: return
        requireContext().buildDialog(R.string.git_package_found_title)
            .setMessage(getString(R.string.git_package_found_message, pkg.name))
            .setPositiveButton(R.string.git_enable_package) { _, _ ->
                rime.launchOnReady {
                    val ok = it.switchPackage(pkg.id)
                    view?.post {
                        requireContext().toast(
                            if (ok) {
                                getString(R.string.git_package_enabled, pkg.name)
                            } else {
                                getString(R.string.git_package_enable_failed)
                            },
                        )
                    }
                }
            }
            .setNegativeButton(R.string.git_later, null)
            .show()
    }

    private fun deployRime() {
        rime.launchOnReady { it.deploy() }
        requireContext().toast(R.string.git_deployed)
    }

    // ---- Helpers ----

    private data class ChangeRow(
        val path: String,
        val staged: Boolean,
        val kind: GitChangeKind,
    )

    private fun kindPriority(kind: GitChangeKind): Int = when (kind) {
        GitChangeKind.CONFLICTING -> 6
        GitChangeKind.UNTRACKED -> 5
        GitChangeKind.DELETED -> 4
        GitChangeKind.ADDED -> 3
        GitChangeKind.MODIFIED -> 2
        GitChangeKind.RENAMED -> 1
    }

    private fun kindLabel(kind: GitChangeKind): String = when (kind) {
        GitChangeKind.ADDED -> "A"
        GitChangeKind.MODIFIED -> "M"
        GitChangeKind.DELETED -> "D"
        GitChangeKind.RENAMED -> "R"
        GitChangeKind.CONFLICTING -> "!"
        GitChangeKind.UNTRACKED -> "U"
    }
}
