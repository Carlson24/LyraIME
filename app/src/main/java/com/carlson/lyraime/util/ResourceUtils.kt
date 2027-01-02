/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import timber.log.Timber
import java.io.File

object ResourceUtils {
    /** Copy files from assets */
    fun copyFile(
        path: String,
        dest: String,
    ): Result<Long> = runCatching {
        val assets = appContext.assets.list(path)
        if (!assets.isNullOrEmpty()) {
            assets.fold(0L) { acc, asset ->
                acc + copyFile("$path/$asset", "$dest/$asset").getOrDefault(0L)
            }
        } else {
            appContext.assets.open(path).use { i ->
                File(dest)
                    .also { it.parentFile?.mkdirs() }
                    .outputStream()
                    .use { o -> i.copyTo(o) }
            }
        }
    }.onFailure { Timber.e(it, "Caught a error in copying assets") }
}
