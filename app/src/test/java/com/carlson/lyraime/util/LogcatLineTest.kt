/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe

class LogcatLineTest :
    StringSpec({
        "parses rime source from its native log tag" {
            val info = parseLogLineInfo("12-22 12:34:56.789 I/rime.lyraime( 1234): hello")
            info shouldBe LogLineInfo(LogLevel.Info, LogSource.Rime)
        }

        "parses app source from a padded logcat tag" {
            val info = parseLogLineInfo("12-22 12:34:56.789 W/MyTag   (  42): something happened")
            info shouldBe LogLineInfo(LogLevel.Warn, LogSource.App)
        }

        "parses all supported priorities" {
            LogLevel.entries.forEach { level ->
                val info = parseLogLineInfo("12-22 12:34:56.789 ${level.priorityChar}/App( 1): msg")
                info shouldBe LogLineInfo(level, LogSource.App)
            }
        }

        "returns null for lines without a logcat header" {
            parseLogLineInfo("--------- beginning of main") shouldBe null
            parseLogLineInfo("    at com.example.Foo.bar(Foo.kt:12)") shouldBe null
            parseLogLineInfo("plain crash trace") shouldBe null
        }

        "applies minimum level matching" {
            val info = LogLineInfo(LogLevel.Warn, LogSource.Rime)
            info.matches(LogLevelFilter.All, LogSourceFilter.All) shouldBe true
            info.matches(LogLevelFilter.Warn, LogSourceFilter.All) shouldBe true
            info.matches(LogLevelFilter.Error, LogSourceFilter.All) shouldBe false
            info.matches(LogLevelFilter.Info, LogSourceFilter.All) shouldBe true
        }

        "matches source filter" {
            val rime = LogLineInfo(LogLevel.Info, LogSource.Rime)
            val app = LogLineInfo(LogLevel.Error, LogSource.App)
            rime.matches(LogLevelFilter.All, LogSourceFilter.Rime) shouldBe true
            rime.matches(LogLevelFilter.All, LogSourceFilter.App) shouldBe false
            app.matches(LogLevelFilter.All, LogSourceFilter.App) shouldBe true
            app.matches(LogLevelFilter.Fatal, LogSourceFilter.All) shouldBe false
        }
    })
