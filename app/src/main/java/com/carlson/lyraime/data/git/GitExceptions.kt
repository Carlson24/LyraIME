/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

/**
 * The pull produced real merge conflicts that must be resolved manually.
 */
class GitConflictException(
    val paths: List<String>,
) : Exception("Merge conflicts: ${paths.joinToString()}")

/**
 * Local working tree changes prevent pull/checkout from overwriting files.
 */
class GitUnstagedChangesException(
    val paths: List<String>,
) : Exception("Unstaged changes: ${paths.joinToString()}")

/**
 * The remote branch history was rewritten, so a fast-forward pull is impossible.
 */
class GitNonFastForwardException : Exception("Remote history diverged from the local branch")

/**
 * The clone target directory already exists and is not empty.
 */
class GitTargetNotEmptyException : Exception("Target directory is not empty")
