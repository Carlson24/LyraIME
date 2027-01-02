/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import org.eclipse.jgit.lib.ProgressMonitor

class CallbackProgressMonitor(
    private val onProgress: (title: String, percent: Int) -> Unit,
    private val cancelled: () -> Boolean,
) : ProgressMonitor {
    private var title: String = ""
    private var total: Int = 0
    private var done: Int = 0

    override fun start(totalTasks: Int) {
        onProgress("", -1)
    }

    override fun beginTask(
        title: String,
        totalWork: Int,
    ) {
        this.title = title
        total = totalWork
        done = 0
        onProgress(title, if (totalWork > 0) 0 else -1)
    }

    override fun update(completed: Int) {
        done += completed
        val percent = if (total > 0) (done * 100 / total).coerceIn(0, 100) else -1
        onProgress(title, percent)
    }

    override fun endTask() {
        onProgress(title, 100)
    }

    override fun isCancelled(): Boolean = cancelled()

    override fun showDuration(enabled: Boolean) = Unit
}
