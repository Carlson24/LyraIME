/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

data class GitStatus(
    val isRepository: Boolean,
    val workTree: String = "",
    val branch: String? = null,
    val detached: Boolean = false,
    val remoteUrl: String? = null,
    val upstream: String? = null,
    val ahead: Int = 0,
    val behind: Int = 0,
    val headId: String? = null,
    val headSummary: String? = null,
    val headTime: Long? = null,
    val staged: Int = 0,
    val modified: Int = 0,
    val untracked: Int = 0,
    val conflicting: Int = 0,
    val clean: Boolean = true,
    val error: String? = null,
)

enum class GitChangeKind {
    ADDED,
    MODIFIED,
    DELETED,
    RENAMED,
    CONFLICTING,
    UNTRACKED,
}

data class GitChange(
    val path: String,
    val kind: GitChangeKind,
    val staged: Boolean,
)

data class GitCommitInfo(
    val id: String,
    val shortId: String,
    val author: String,
    val email: String,
    val time: Long,
    val message: String,
)

data class GitDiffFile(
    val path: String,
    val changeType: String,
)

data class GitBranchInfo(
    val name: String,
    val remote: Boolean,
    val current: Boolean,
)

data class GitCredentials(
    val username: String,
    val password: String,
)

enum class GitPullMode {
    FAST_FORWARD,
    MERGE,
    STASH,
    RESET,
    FORCE_RESET,
}

data class GitPullOutcome(
    val successful: Boolean,
    val conflicts: List<String> = emptyList(),
    val message: String? = null,
    val stashRestoreFailed: Boolean = false,
)

enum class GitFailureReason {
    DETACHED_HEAD,
}

data class GitPushOutcome(
    val successful: Boolean,
    val message: String? = null,
    val failureReason: GitFailureReason? = null,
)

data class GitDiff(
    val text: String,
    val truncated: Boolean = false,
)
