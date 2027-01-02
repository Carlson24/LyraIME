/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import android.content.Context
import com.carlson.lyraime.util.ignoreErrors
import org.eclipse.jgit.api.CreateBranchCommand
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.ListBranchCommand
import org.eclipse.jgit.api.MergeCommand
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.api.ResetCommand
import org.eclipse.jgit.api.TransportConfigCallback
import org.eclipse.jgit.api.errors.CheckoutConflictException
import org.eclipse.jgit.diff.DiffFormatter
import org.eclipse.jgit.lib.BranchTrackingStatus
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.ProgressMonitor
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.RepositoryState
import org.eclipse.jgit.lib.Signer
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.transport.CredentialsProvider
import org.eclipse.jgit.transport.RefSpec
import org.eclipse.jgit.transport.RemoteRefUpdate
import org.eclipse.jgit.transport.SshTransport
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.eclipse.jgit.treewalk.AbstractTreeIterator
import org.eclipse.jgit.treewalk.CanonicalTreeParser
import org.eclipse.jgit.treewalk.EmptyTreeIterator
import org.eclipse.jgit.treewalk.filter.PathFilter
import org.eclipse.jgit.util.FS
import org.eclipse.jgit.util.io.DisabledOutputStream
import timber.log.Timber
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Thin, Android-friendly wrapper around JGit.
 *
 * All functions are blocking and must be called from a background thread.
 * Repository configuration is adjusted for Android external storage:
 * executable bits and symlinks are ignored, line endings are kept verbatim.
 */
object GitManager {
    private const val ORIGIN = "origin"
    private const val MAX_DIFF_BYTES = 512 * 1024
    private const val TRANSPORT_TIMEOUT_SECONDS = 60

    private const val RECOMMENDED_GITIGNORE = """
        # Rime 生成的构建产物与数据库
        build/
        *.userdb/
        *.userdb
        sync/
        user.yaml
        installation.yaml
        *.log
    """

    @Volatile
    private var initialized = false

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        runCatching {
            val home = File(context.filesDir, "jgit-home").apply { mkdirs() }
            FS.DETECTED.setUserHome(home)
            val systemConfig = File(home, "gitconfig").apply {
                if (!exists()) writeText("")
            }
            FS.DETECTED.setGitSystemConfig(systemConfig)
            // Avoid blocking repository opens while timestamps are measured.
            FS.FileStoreAttributes.setBackground(true)
        }.onFailure {
            Timber.w(it, "Failed to initialize JGit")
        }
    }

    fun isRepository(dir: File): Boolean {
        if (!dir.isDirectory) return false
        if (!File(dir, ".git").exists()) return false
        return runCatching { Git.open(dir).use { true } }.getOrDefault(false)
    }

    fun status(dir: File): GitStatus {
        if (!isRepository(dir)) {
            return GitStatus(isRepository = false, workTree = dir.absolutePath)
        }
        return runCatching {
            Git.open(dir).use { git ->
                val repo = git.repository
                configureRepository(repo)
                val status = git.status().call()
                val branch = runCatching { repo.branch }.getOrNull()
                val detached = repo.exactRef(Constants.HEAD)?.isSymbolic == false
                val headId = repo.resolve(Constants.HEAD)
                var headSummary: String? = null
                var headTime: Long? = null
                if (headId != null) {
                    ignoreErrors {
                        RevWalk(repo).use { walk ->
                            val commit = walk.parseCommit(headId)
                            headSummary = commit.shortMessage
                            headTime = commit.commitTime.toLong() * 1000L
                        }
                    }
                }
                val tracking = branch?.let {
                    runCatching { BranchTrackingStatus.of(repo, it) }.getOrNull()
                }
                GitStatus(
                    isRepository = true,
                    workTree = dir.absolutePath,
                    branch = branch,
                    detached = detached,
                    remoteUrl = repo.config.getString("remote", ORIGIN, "url"),
                    upstream = tracking?.remoteTrackingBranch,
                    ahead = tracking?.aheadCount ?: 0,
                    behind = tracking?.behindCount ?: 0,
                    headId = headId?.name,
                    headSummary = headSummary,
                    headTime = headTime,
                    staged = status.added.size + status.changed.size + status.removed.size,
                    modified = status.modified.size + status.missing.size,
                    untracked = status.untracked.size,
                    conflicting = status.conflicting.size,
                    clean = status.isClean,
                )
            }
        }.getOrElse { error ->
            Timber.w(error, "Git status failed")
            GitStatus(
                isRepository = true,
                workTree = dir.absolutePath,
                error = error.message ?: error.javaClass.simpleName,
            )
        }
    }

    fun changes(dir: File): List<GitChange> {
        Git.open(dir).use { git ->
            val status = git.status().call()
            val result = mutableListOf<GitChange>()
            status.added.forEach { result += GitChange(it, GitChangeKind.ADDED, staged = true) }
            status.changed.forEach { result += GitChange(it, GitChangeKind.MODIFIED, staged = true) }
            status.removed.forEach { result += GitChange(it, GitChangeKind.DELETED, staged = true) }
            status.modified.forEach { result += GitChange(it, GitChangeKind.MODIFIED, staged = false) }
            status.missing.forEach { result += GitChange(it, GitChangeKind.DELETED, staged = false) }
            status.conflicting.forEach { result += GitChange(it, GitChangeKind.CONFLICTING, staged = false) }
            status.untracked.forEach { result += GitChange(it, GitChangeKind.UNTRACKED, staged = false) }
            return result.sortedWith(compareBy({ it.path }, { it.staged }))
        }
    }

    fun stage(
        dir: File,
        paths: Collection<String>,
    ) {
        if (paths.isEmpty()) return
        Git.open(dir).use { git ->
            for (path in paths) {
                val file = File(dir, path)
                if (file.exists()) {
                    git.add().addFilepattern(path).call()
                } else {
                    runCatching { git.rm().addFilepattern(path).call() }
                        .onFailure { Timber.w(it, "Failed to stage removed file $path") }
                }
            }
        }
    }

    fun unstage(
        dir: File,
        paths: Collection<String>,
    ) {
        if (paths.isEmpty()) return
        Git.open(dir).use { git ->
            for (path in paths) {
                git.reset().addPath(path).call()
            }
        }
    }

    fun discardPaths(
        dir: File,
        paths: Collection<String>,
    ) {
        if (paths.isEmpty()) return
        Git.open(dir).use { git ->
            val status = git.status().call()
            val untracked = buildSet {
                status.untracked.forEach { add(it.removeSuffix("/")) }
                status.untrackedFolders.forEach { add(it.removeSuffix("/")) }
            }
            val root = dir.canonicalFile
            for (path in paths) {
                val normalized = path.removeSuffix("/")
                val isUntracked = normalized in untracked ||
                    untracked.any { it.startsWith("$normalized/") }
                if (isUntracked) {
                    runCatching {
                        val target = File(dir, normalized).canonicalFile
                        if (target != root && target.path.startsWith(root.path + File.separator)) {
                            target.deleteRecursively()
                        }
                    }.onFailure { Timber.w(it, "Failed to delete untracked path $path") }
                } else {
                    runCatching { git.checkout().addPath(path).call() }
                        .onFailure { Timber.w(it, "Failed to discard changes in $path") }
                }
            }
        }
    }

    fun commit(
        dir: File,
        message: String,
        authorName: String,
        authorEmail: String,
        signer: Signer? = null,
    ): GitCommitInfo {
        require(message.isNotBlank()) { "Commit message is empty" }
        Git.open(dir).use { git ->
            val ident = PersonIdent(authorName, authorEmail)
            val command = git.commit()
                .setMessage(message)
                .setAuthor(ident)
                .setCommitter(ident)
            if (signer == null) {
                command.setSign(false)
            } else {
                command.setSign(true).setSigner(signer)
            }
            return command.call().toInfo()
        }
    }

    fun log(
        dir: File,
        limit: Int = 100,
        skip: Int = 0,
    ): List<GitCommitInfo> {
        Git.open(dir).use { git ->
            if (git.repository.resolve(Constants.HEAD) == null) return emptyList()
            return git.log()
                .setMaxCount(limit)
                .setSkip(skip)
                .call()
                .map { it.toInfo() }
        }
    }

    fun commitFiles(
        dir: File,
        commitId: String,
    ): List<GitDiffFile> {
        Git.open(dir).use { git ->
            val repo = git.repository
            RevWalk(repo).use { walk ->
                val commit = walk.parseCommit(ObjectId.fromString(commitId))
                val oldTree = if (commit.parentCount > 0) {
                    walk.parseCommit(commit.getParent(0)).tree
                } else {
                    null
                }
                repo.newObjectReader().use { reader ->
                    val oldIter: AbstractTreeIterator = if (oldTree != null) {
                        CanonicalTreeParser().apply { reset(reader, oldTree) }
                    } else {
                        EmptyTreeIterator()
                    }
                    val newIter = CanonicalTreeParser().apply { reset(reader, commit.tree) }
                    DiffFormatter(DisabledOutputStream.INSTANCE).use { formatter ->
                        formatter.setRepository(repo)
                        return formatter.scan(oldIter, newIter)
                            .map {
                                val newPath = it.newPath ?: ""
                                val oldPath = it.oldPath ?: ""
                                GitDiffFile(newPath.ifBlank { oldPath }, it.changeType.name)
                            }
                    }
                }
            }
        }
    }

    fun commitDiff(
        dir: File,
        commitId: String,
        path: String? = null,
    ): GitDiff {
        Git.open(dir).use { git ->
            val repo = git.repository
            RevWalk(repo).use { walk ->
                val commit = walk.parseCommit(ObjectId.fromString(commitId))
                val oldTree = if (commit.parentCount > 0) {
                    walk.parseCommit(commit.getParent(0)).tree
                } else {
                    null
                }
                repo.newObjectReader().use { reader ->
                    val oldIter: AbstractTreeIterator = if (oldTree != null) {
                        CanonicalTreeParser().apply { reset(reader, oldTree) }
                    } else {
                        EmptyTreeIterator()
                    }
                    val newIter = CanonicalTreeParser().apply { reset(reader, commit.tree) }
                    val out = ByteArrayOutputStream()
                    DiffFormatter(out).use { formatter ->
                        formatter.setRepository(repo)
                        formatter.setContext(3)
                        if (!path.isNullOrBlank()) {
                            formatter.setPathFilter(PathFilter.create(path))
                        }
                        formatter.format(formatter.scan(oldIter, newIter))
                    }
                    return limitDiff(out.toString(StandardCharsets.UTF_8.name()))
                }
            }
        }
    }

    fun workingDiff(
        dir: File,
        path: String,
        staged: Boolean,
    ): GitDiff {
        Git.open(dir).use { git ->
            val out = ByteArrayOutputStream()
            git.diff()
                .setCached(staged)
                .setPathFilter(PathFilter.create(path))
                .setOutputStream(out)
                .setContextLines(3)
                .call()
            var text = out.toString(StandardCharsets.UTF_8.name())
            if (text.isBlank() && !staged) {
                val file = File(dir, path)
                if (file.isFile && file.length() <= MAX_DIFF_BYTES) {
                    text = file.readText()
                }
            }
            return limitDiff(text)
        }
    }

    fun branches(dir: File): List<GitBranchInfo> {
        Git.open(dir).use { git ->
            val current = runCatching { git.repository.branch }.getOrNull()
            val refs = git.branchList().setListMode(ListBranchCommand.ListMode.ALL).call()
            return refs.map { ref ->
                val short = Repository.shortenRefName(ref.name)
                val remote = ref.name.startsWith(Constants.R_REMOTES)
                GitBranchInfo(
                    name = short,
                    remote = remote,
                    current = !remote && short == current,
                )
            }.sortedWith(compareBy({ it.remote }, { it.name }))
        }
    }

    fun checkoutLocal(
        dir: File,
        name: String,
    ) {
        Git.open(dir).use { git ->
            git.checkout().setName(name).call()
        }
    }

    fun checkoutRemote(
        dir: File,
        remoteName: String,
    ) {
        Git.open(dir).use { git ->
            val localName = remoteName.substringAfter('/', remoteName)
            val localBranches = git.branchList().call()
                .map { Repository.shortenRefName(it.name) }
                .toSet()
            if (localName in localBranches) {
                git.checkout().setName(localName).call()
            } else {
                git.checkout()
                    .setName(localName)
                    .setCreateBranch(true)
                    .setStartPoint("refs/remotes/$remoteName")
                    .setUpstreamMode(CreateBranchCommand.SetupUpstreamMode.TRACK)
                    .call()
            }
        }
    }

    fun createBranch(
        dir: File,
        name: String,
        startPoint: String? = null,
    ) {
        Git.open(dir).use { git ->
            git.branchCreate()
                .setName(name)
                .apply { startPoint?.let { setStartPoint(it) } }
                .call()
        }
    }

    fun deleteBranch(
        dir: File,
        name: String,
    ) {
        Git.open(dir).use { git ->
            git.branchDelete()
                .setBranchNames(name)
                .setForce(true)
                .call()
        }
    }

    fun fetch(
        dir: File,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
    ) {
        Git.open(dir).use { git ->
            git.fetch()
                .setRemote(ORIGIN)
                .setRefSpecs(RefSpec("+refs/heads/*:refs/remotes/$ORIGIN/*"))
                .setRemoveDeletedRefs(true)
                .setForceUpdate(true)
                .applyTransport(credentials, sshFactory, monitor)
                .call()
        }
    }

    fun pull(
        dir: File,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        mode: GitPullMode,
        monitor: ProgressMonitor?,
    ): GitPullOutcome {
        Git.open(dir).use { git ->
            if (mode == GitPullMode.FORCE_RESET) {
                return forceResetToRemote(git, credentials, sshFactory, monitor)
            }
            var stashed: RevCommit? = null
            if (mode == GitPullMode.STASH) {
                if (!git.status().call().isClean) {
                    stashed = git.stashCreate().setIncludeUntracked(true).call()
                }
            }
            if (mode == GitPullMode.RESET) {
                git.reset().setMode(ResetCommand.ResetType.HARD).call()
            }
            try {
                val result = git.pull()
                    .setRemote(ORIGIN)
                    .setRebase(false)
                    .setFastForward(
                        if (mode == GitPullMode.FAST_FORWARD) {
                            MergeCommand.FastForwardMode.FF_ONLY
                        } else {
                            MergeCommand.FastForwardMode.FF
                        },
                    )
                    .applyTransport(credentials, sshFactory, monitor)
                    .call()

                val conflicts = mutableListOf<String>()
                result.mergeResult?.conflicts?.keys?.let(conflicts::addAll)
                result.mergeResult?.checkoutConflicts?.let(conflicts::addAll)

                var message = result.mergeResult?.mergeStatus?.name
                var stashRestoreFailed = false
                if (stashed != null) {
                    val applied = runCatching { git.stashApply().call() }
                    if (applied.isSuccess) {
                        ignoreErrors { git.stashDrop().setStashRef(0).call() }
                    } else {
                        stashRestoreFailed = true
                    }
                }
                if (mode == GitPullMode.FAST_FORWARD &&
                    result.mergeResult?.mergeStatus == MergeResult.MergeStatus.ABORTED
                ) {
                    throw GitNonFastForwardException()
                }
                if (conflicts.isEmpty() &&
                    !result.isSuccessful &&
                    (mode == GitPullMode.FAST_FORWARD || mode == GitPullMode.MERGE)
                ) {
                    val status = runCatching { git.status().call() }.getOrNull()
                    if (status != null) {
                        if (status.conflicting.isNotEmpty()) {
                            conflicts += status.conflicting
                        } else {
                            val unstaged = buildSet {
                                status.modified.forEach { add(it) }
                                status.missing.forEach { add(it) }
                                status.untracked.forEach { add(it) }
                            }.sorted()
                            if (unstaged.isNotEmpty()) {
                                throw GitUnstagedChangesException(unstaged)
                            }
                        }
                    }
                }
                return GitPullOutcome(
                    successful = result.isSuccessful && conflicts.isEmpty(),
                    conflicts = conflicts.distinct(),
                    message = message,
                    stashRestoreFailed = stashRestoreFailed,
                )
            } catch (error: CheckoutConflictException) {
                if (stashed != null) {
                    ignoreErrors { git.stashApply().call() }
                }
                throw classifyPullConflict(git, error)
            } catch (error: Exception) {
                if (stashed != null) {
                    ignoreErrors { git.stashApply().call() }
                }
                throw error
            }
        }
    }

    private fun forceResetToRemote(
        git: Git,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
    ): GitPullOutcome {
        val repo = git.repository
        val branch = repo.branch ?: throw IllegalStateException("Detached HEAD is not supported")
        git.fetch()
            .setRemote(ORIGIN)
            .setRefSpecs(RefSpec("+refs/heads/*:refs/remotes/$ORIGIN/*"))
            .setRemoveDeletedRefs(true)
            .setForceUpdate(true)
            .applyTransport(credentials, sshFactory, monitor)
            .call()
        val mergeRef = repo.config.getString("branch", branch, "merge")
        val remoteBranch = mergeRef?.let { Repository.shortenRefName(it) } ?: branch
        val target = repo.resolve("refs/remotes/$ORIGIN/$remoteBranch")
            ?: throw IllegalStateException("Remote branch not found: $remoteBranch")
        git.reset()
            .setMode(ResetCommand.ResetType.HARD)
            .setRef(target.name)
            .call()
        return GitPullOutcome(successful = true)
    }

    private fun classifyPullConflict(
        git: Git,
        error: CheckoutConflictException,
    ): Exception {
        val status = runCatching { git.status().call() }.getOrNull()
        val conflictPaths = status?.conflicting.orEmpty()
        if (conflictPaths.isNotEmpty() || git.repository.repositoryState == RepositoryState.MERGING) {
            return GitConflictException(
                (conflictPaths + error.conflictingPaths).distinct().sorted(),
            )
        }
        val paths = buildSet {
            status?.modified?.forEach { add(it) }
            status?.missing?.forEach { add(it) }
            status?.untracked?.forEach { add(it) }
            error.conflictingPaths.forEach { add(it) }
        }.sorted()
        return GitUnstagedChangesException(paths)
    }

    fun push(
        dir: File,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
    ): GitPushOutcome {
        Git.open(dir).use { git ->
            val repo = git.repository
            val branch = repo.branch
                ?: return GitPushOutcome(
                    successful = false,
                    failureReason = GitFailureReason.DETACHED_HEAD,
                )
            val results = git.push()
                .setRemote(ORIGIN)
                .setRefSpecs(RefSpec("refs/heads/$branch:refs/heads/$branch"))
                .applyTransport(credentials, sshFactory, monitor)
                .call()
            val updates = results.flatMap { it.remoteUpdates }
            val rejected = updates.filter {
                it.status == RemoteRefUpdate.Status.REJECTED_NONFASTFORWARD ||
                    it.status == RemoteRefUpdate.Status.REJECTED_REMOTE_CHANGED ||
                    it.status == RemoteRefUpdate.Status.REJECTED_OTHER_REASON ||
                    it.status == RemoteRefUpdate.Status.NON_EXISTING
            }
            if (rejected.isNotEmpty()) {
                return GitPushOutcome(
                    successful = false,
                    message = rejected.joinToString("\n") { "${it.status}: ${it.message.orEmpty()}" },
                )
            }
            val config = repo.config
            if (config.getString("branch", branch, "remote") == null) {
                config.setString("branch", branch, "remote", ORIGIN)
                config.setString("branch", branch, "merge", "refs/heads/$branch")
                ignoreErrors { config.save() }
            }
            return GitPushOutcome(true, null)
        }
    }

    fun setRemoteUrl(
        dir: File,
        url: String,
    ) {
        Git.open(dir).use { git ->
            setRemote(git.repository, url)
        }
    }

    private fun setRemote(
        repo: Repository,
        url: String,
    ) {
        val config = repo.config
        config.setString("remote", ORIGIN, "url", url)
        config.save()
    }

    fun remoteUrl(dir: File): String? = runCatching {
        Git.open(dir).use { it.repository.config.getString("remote", ORIGIN, "url") }
    }.getOrNull()

    fun clone(
        url: String,
        dir: File,
        branch: String,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
        depth: Int = 0,
    ): GitStatus {
        if (dir.exists() && dir.listFiles()?.isNotEmpty() == true) {
            throw GitTargetNotEmptyException()
        }
        dir.mkdirs()
        Git.cloneRepository()
            .setURI(url)
            .setDirectory(dir)
            .setCloneAllBranches(depth <= 0)
            .apply {
                if (branch.isNotBlank()) setBranch(branch)
                if (depth > 0) setDepth(depth)
            }
            .setCredentialsProvider(credentials?.toProvider())
            .setTransportConfigCallback(transportConfig(sshFactory))
            .setProgressMonitor(monitor)
            .setTimeout(TRANSPORT_TIMEOUT_SECONDS)
            .call()
            .use { git -> configureRepository(git.repository) }
        return status(dir)
    }

    /**
     * Fetches [branch] from origin and hard-resets the work tree to its tip.
     * Used for disposable shallow cache repos (e.g. plum recipe sources).
     */
    fun fetchAndResetToBranch(
        dir: File,
        branch: String,
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
        depth: Int = 0,
    ): String {
        Git.open(dir).use { git ->
            val repo = git.repository
            val refSpec = RefSpec("+refs/heads/$branch:refs/remotes/$ORIGIN/$branch")
            fun runFetch(withDepth: Boolean) {
                git.fetch()
                    .setRemote(ORIGIN)
                    .setRefSpecs(refSpec)
                    .setRemoveDeletedRefs(true)
                    .setForceUpdate(true)
                    .apply { if (withDepth && depth > 0) setDepth(depth) }
                    .setCredentialsProvider(credentials?.toProvider())
                    .setTransportConfigCallback(transportConfig(sshFactory))
                    .setProgressMonitor(monitor)
                    .setTimeout(TRANSPORT_TIMEOUT_SECONDS)
                    .call()
            }
            try {
                runFetch(true)
            } catch (error: Exception) {
                if (depth <= 0 || monitor?.isCancelled == true) throw error
                runFetch(false)
            }
            val target = repo.resolve("refs/remotes/$ORIGIN/$branch")
                ?: throw IllegalStateException("Remote branch not found: $branch")
            git.reset()
                .setMode(ResetCommand.ResetType.HARD)
                .setRef(target.name)
                .call()
            git.clean()
                .setCleanDirectories(true)
                .setForce(true)
                .call()
            return repo.resolve(Constants.HEAD)?.name
                ?: throw IllegalStateException("Unable to resolve HEAD")
        }
    }

    fun headCommit(dir: File): String? = runCatching {
        Git.open(dir).use { it.repository.resolve(Constants.HEAD)?.name }
    }.getOrNull()

    fun init(
        dir: File,
        initialBranch: String,
        remoteUrl: String?,
    ): GitStatus {
        dir.mkdirs()
        Git.init()
            .setDirectory(dir)
            .setInitialBranch(initialBranch.ifBlank { "master" })
            .call()
            .use { git ->
                configureRepository(git.repository)
                if (!remoteUrl.isNullOrBlank()) {
                    setRemote(git.repository, remoteUrl)
                }
            }
        return status(dir)
    }

    fun resetHard(dir: File) {
        Git.open(dir).use { git ->
            git.reset().setMode(ResetCommand.ResetType.HARD).call()
        }
    }

    fun clean(dir: File) {
        Git.open(dir).use { git ->
            git.clean()
                .setCleanDirectories(true)
                .setForce(true)
                .call()
        }
    }

    fun addRecommendedGitignore(dir: File): Boolean {
        val file = File(dir, ".gitignore")
        if (file.exists()) return false
        file.writeText(RECOMMENDED_GITIGNORE.trimIndent() + "\n")
        return true
    }

    private fun <T : org.eclipse.jgit.api.TransportCommand<T, *>> T.applyTransport(
        credentials: GitCredentials?,
        sshFactory: GitSshSessionFactory?,
        monitor: ProgressMonitor?,
    ): T {
        setCredentialsProvider(credentials?.toProvider())
        setTransportConfigCallback(transportConfig(sshFactory))
        if (monitor != null) {
            when (this) {
                is org.eclipse.jgit.api.FetchCommand -> setProgressMonitor(monitor)
                is org.eclipse.jgit.api.PullCommand -> setProgressMonitor(monitor)
                is org.eclipse.jgit.api.PushCommand -> setProgressMonitor(monitor)
                else -> Unit
            }
        }
        setTimeout(TRANSPORT_TIMEOUT_SECONDS)
        return this
    }

    private fun transportConfig(sshFactory: GitSshSessionFactory?): TransportConfigCallback = TransportConfigCallback { transport ->
        transport.setTimeout(TRANSPORT_TIMEOUT_SECONDS)
        if (sshFactory != null && transport is SshTransport) {
            transport.setSshSessionFactory(sshFactory)
        }
    }

    private fun GitCredentials.toProvider(): CredentialsProvider = UsernamePasswordCredentialsProvider(username, password)

    private fun configureRepository(repo: Repository) {
        val config = repo.config
        var changed = false

        fun ensureBoolean(
            section: String,
            name: String,
            value: Boolean,
        ) {
            val current = runCatching {
                config.getBoolean(section, null, name, !value)
            }.getOrNull()
            if (current != value) {
                config.setBoolean(section, null, name, value)
                changed = true
            }
        }

        ensureBoolean("core", "fileMode", false)
        ensureBoolean("core", "symlinks", false)
        ensureBoolean("core", "autocrlf", false)
        ensureBoolean("core", "logAllRefUpdates", true)
        if (changed) {
            runCatching { config.save() }
                .onFailure { Timber.w(it, "Failed to save Git config") }
        }
    }

    private fun RevCommit.toInfo(): GitCommitInfo {
        val author = authorIdent
        return GitCommitInfo(
            id = name,
            shortId = name.take(7),
            author = author.name,
            email = author.emailAddress,
            time = commitTime.toLong() * 1000L,
            message = fullMessage.trim(),
        )
    }

    private fun limitDiff(text: String): GitDiff = if (text.length > MAX_DIFF_BYTES) {
        GitDiff(text.take(MAX_DIFF_BYTES), truncated = true)
    } else {
        GitDiff(text)
    }
}
