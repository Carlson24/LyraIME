/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import android.icu.text.DateFormat
import android.icu.util.Calendar
import android.icu.util.ULocale
import android.os.Build
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Date
import java.util.Locale
import java.util.TimeZone

fun formatDateTime(timeMillis: Long? = null): String = SimpleDateFormat.getDateTimeInstance().format(timeMillis?.let { Date(it) } ?: Date())

private val iso8601DateFormat by lazy {
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
}

fun iso8601UTCDateTime(timeMillis: Long? = null): String = iso8601DateFormat.format(timeMillis?.let { Date(it) } ?: Date())

fun customFormatTimeInDefault(
    pattern: String,
    timeMillis: Long? = null,
): String = SimpleDateFormat(pattern, Locale.getDefault()).format(timeMillis?.let { Date(it) } ?: Date())

fun customFormatDateTime(
    pattern: String,
    timeMillis: Long? = null,
): String {
    val (locale, option) =
        if ("@" in pattern) {
            val parts = pattern.split(" ", limit = 2)
            when (parts.size) {
                2 -> if ("@" in parts[0]) parts[0] to parts[1] else parts[0] to ""
                1 -> parts[0] to ""
                else -> "" to ""
            }
        } else {
            "" to pattern
        }
    val date = timeMillis?.let { Date(it) } ?: Date()
    val loc =
        if (locale.isEmpty()) {
            Locale.getDefault()
        } else {
            Locale.forLanguageTag(locale.replace('_', '-'))
        }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        if (option.isEmpty()) {
            DateFormat.getDateInstance(DateFormat.LONG, loc).format(date)
        } else {
            val cal = Calendar.getInstance(ULocale(locale))
            android.icu.text
                .SimpleDateFormat(option, loc)
                .format(cal)
        }
    } else {
        SimpleDateFormat(option, loc).format(date)
    }
}

fun formatUpdatedAt(isoTimestamp: String): String {
    if (isoTimestamp.isEmpty()) return ""
    return try {
        val parsed = ZonedDateTime.parse(isoTimestamp)
        val formatter = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
            .withLocale(Locale.getDefault())
            .withZone(ZoneId.of("Asia/Shanghai"))
        formatter.format(parsed)
    } catch (_: Exception) {
        isoTimestamp
    }
}
