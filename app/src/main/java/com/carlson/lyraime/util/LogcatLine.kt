/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

/** Logcat importance levels ordered from least to most severe. */
internal enum class LogLevel(val priorityChar: Char) {
    Verbose('V'),
    Debug('D'),
    Info('I'),
    Warn('W'),
    Error('E'),
    Fatal('F'),
    ;

    companion object {
        fun fromPriority(priority: Char): LogLevel? = entries.firstOrNull { it.priorityChar == priority }
    }
}

internal enum class LogSource {
    Rime,
    App,
}

/** Minimum importance level to display; [All] disables level filtering. */
internal enum class LogLevelFilter(val minLevel: LogLevel?) {
    All(null),
    Verbose(LogLevel.Verbose),
    Debug(LogLevel.Debug),
    Info(LogLevel.Info),
    Warn(LogLevel.Warn),
    Error(LogLevel.Error),
    Fatal(LogLevel.Fatal),
}

/** Log source to display; [All] disables source filtering. */
internal enum class LogSourceFilter(val source: LogSource?) {
    All(null),
    Rime(LogSource.Rime),
    App(LogSource.App),
}

internal data class LogLineInfo(
    val level: LogLevel,
    val source: LogSource,
) {
    fun matches(
        levelFilter: LogLevelFilter,
        sourceFilter: LogSourceFilter,
    ): Boolean {
        val minLevel = levelFilter.minLevel
        if (minLevel != null && level.ordinal < minLevel.ordinal) return false
        val wantedSource = sourceFilter.source
        if (wantedSource != null && source != wantedSource) return false
        return true
    }
}

/**
 * Tag used by librime's logcat sink; must match `traits.app_name` in
 * `app/src/main/jni/librime_jni/rime_jni.cc`.
 */
internal const val RIME_LOG_TAG = "rime.lyraime"

/**
 * Matches the header produced by `logcat -v time`:
 * `MM-DD HH:MM:SS.mmm P/Tag     ( pid): message`
 */
private val LOGCAT_TIME_HEADER_REGEX = Regex(
    """^\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3}\s+([VDIWEFS])/(.*?)\(\s*\d+\):\s?.*$""",
)

/**
 * Parse the priority and source of a `logcat -v time` line.
 *
 * Returns null when the line has no recognizable logcat header, such as a
 * stack trace continuation line or a crash trace.
 */
internal fun parseLogLineInfo(line: String): LogLineInfo? {
    val match = LOGCAT_TIME_HEADER_REGEX.matchEntire(line) ?: return null
    val level = LogLevel.fromPriority(match.groupValues[1][0]) ?: return null
    val tag = match.groupValues[2].trimEnd()
    val source = if (tag == RIME_LOG_TAG) LogSource.Rime else LogSource.App
    return LogLineInfo(level, source)
}
