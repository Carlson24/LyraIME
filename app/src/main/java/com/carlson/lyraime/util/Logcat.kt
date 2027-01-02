/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

/*
 * Adapted from [fcitx5-android/Logcat.kt](https://github.com/fcitx5-android/fcitx5-android/blob/e44c1c7/app/src/main/java/org/fcitx/fcitx5/android/utils/Logcat.kt)
 */
package com.carlson.lyraime.util

import android.os.Process
import com.carlson.lyraime.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Substrings of log lines that are dropped from the in-app log viewer and from
 * exported logs.
 *
 * They belong to vendor framework instrumentation (ViewRootImpl / input /
 * HWUI), are unrelated to the app logic and would otherwise flood the log on
 * some devices.
 */
internal val EXCLUDED_LOG_LINE_PATTERNS = listOf(
    "InsetsSource",
    "ViewRootImplStubImpl",
    "MIUIInput",
    // Lenovo TB323FU (ZUI): one `E/HWUI` line for every scheduled frame
    "FrameScheduleFW",
    // Redmi 25102RKBEC (HyperOS): one `D/VRI[*]` line for every drag gesture
    "getMiuiFreeformStackInfo",
    // Redmi 25102RKBEC (HyperOS): framework FPS logging noise
    "FPS-BOOST",
    // Redmi 25102RKBEC (HyperOS): MIUI ContentCatcher reflection failure stack traces
    "SettingTrigger",
)

class Logcat(
    val pid: Int? = Process.myPid(),
) : CoroutineScope by CoroutineScope(Dispatchers.IO) {
    private var process: java.lang.Process? = null
    private var emittingJob: Job? = null

    private val flow: MutableSharedFlow<String> = MutableSharedFlow()

    /**
     * Subscribe to this flow to receive log in app
     * Nothing would be emitted until [initLogFlow] was called
     */
    val logFlow: SharedFlow<String> by lazy { flow.asSharedFlow() }

    /**
     * Get a snapshot of logcat
     */
    fun getLogAsync(): Deferred<Result<List<String>>> = async {
        runCatching {
            subprocess("logcat", pid?.let { "--pid=$it" } ?: "", "-d")
                .readLines()
                .filter { line -> EXCLUDED_LOG_LINE_PATTERNS.none { line.contains(it) } }
        }
    }

    /**
     * Clear logcat
     */
    fun clearLog(): Job = launch {
        ignoreErrors { subprocess("logcat", "--clear") }
    }

    /**
     * Create a process reading logcat, sending lines to [logFlow]
     */
    fun initLogFlow() = if (process != null) {
        errorState(R.string.exception_logcat_created)
    } else {
        launch {
            ignoreErrors {
                subprocess("logcat", pid?.let { "--pid=$it" } ?: "", "-v", "time")
                    .also { process = it }
                    .asFlow()
                    .filter { line -> EXCLUDED_LOG_LINE_PATTERNS.none { line.contains(it) } }
                    .collect { flow.emit(it) }
            }
        }.also { emittingJob = it }
    }

    /**
     * Destroy the reading process
     */
    fun shutdownLogFlow() {
        process?.destroy()
        emittingJob?.cancel()
    }

    companion object {
        val default by lazy { Logcat() }
    }
}
