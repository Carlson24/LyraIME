/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.util

import android.content.Context
import com.osfans.trime.data.base.DataManager
import java.io.File

/**
 * Compact labels for paths owned by the app.
 *
 * The absolute path is replaced by `<package name without vendor prefix>/<root dir name>`, so
 * `/storage/emulated/0/Android/data/com.carlson.lyraime.debug/files/logs` becomes
 * `lyraime.debug/files/logs`. Paths outside [root] fall back to the absolute path.
 */
object AppPathDisplay {
    fun rootLabel(
        context: Context,
        root: File = DataManager.externalFilesDir,
    ): String = "${context.packageName.removePrefix("com.carlson.")}/${root.name}"

    fun label(
        context: Context,
        target: File?,
        root: File = DataManager.externalFilesDir,
    ): String {
        val base = rootLabel(context, root)
        if (target == null) return base
        val canonicalRoot = runCatching { root.canonicalFile }.getOrDefault(root)
        val canonicalTarget = runCatching { target.canonicalFile }.getOrDefault(target)
        return when {
            canonicalTarget == canonicalRoot -> base

            canonicalTarget.path.startsWith(canonicalRoot.path + File.separator) ->
                "$base/${canonicalTarget.relativeTo(canonicalRoot).path}"

            else -> canonicalTarget.absolutePath
        }
    }
}
