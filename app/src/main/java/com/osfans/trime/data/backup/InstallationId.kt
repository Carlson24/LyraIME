/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.backup

import com.osfans.trime.data.base.DataManager
import timber.log.Timber
import java.io.File

internal object InstallationId {
    private const val UNKNOWN = "unknown"
    private val regex = Regex("""installation_id:\s*["']?([^"'\n\r]+)""")

    fun read(): String {
        val file = File(DataManager.userDataDir, "installation.yaml")
        if (!file.exists()) return UNKNOWN
        return try {
            regex.find(file.readText())
                ?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
                ?: UNKNOWN
        } catch (e: Exception) {
            Timber.w(e, "Failed to read installation id")
            UNKNOWN
        }
    }
}
