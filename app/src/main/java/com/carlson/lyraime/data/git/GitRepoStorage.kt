/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import android.content.Context
import java.io.File

/**
 * Git repositories are restricted to the app's external files directory so
 * that JGit can work on real filesystem paths without broad storage access.
 */
object GitRepoStorage {
    fun root(context: Context): File? = context.getExternalFilesDir(null)?.canonicalFile

    fun isRoot(
        root: File,
        dir: File,
    ): Boolean = runCatching {
        dir.canonicalFile == root.canonicalFile
    }.getOrDefault(false)

    fun isAllowed(
        root: File,
        dir: File,
    ): Boolean = runCatching {
        val rootPath = root.canonicalFile
        val target = dir.canonicalFile
        target != rootPath && target.path.startsWith(rootPath.path + File.separator)
    }.getOrDefault(false)

    fun isAllowed(
        context: Context,
        dir: File,
    ): Boolean = root(context)?.let { isAllowed(it, dir) } ?: false

    fun listSubdirectories(dir: File): List<File> = dir.listFiles()
        ?.filter { it.isDirectory }
        ?.sortedBy { it.name.lowercase() }
        .orEmpty()
}
