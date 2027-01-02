/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import java.io.File
import java.nio.file.Paths

internal fun normalizeResourcePath(path: String): String {
    val normalized = runCatching {
        Paths.get(path).toAbsolutePath().normalize().toString()
    }.getOrDefault(path)
    return if (normalized.length > 1) normalized.trimEnd('/') else normalized
}

internal fun resourcePathVariants(file: File): List<String> = buildList {
    add(file.absolutePath)
    runCatching { file.canonicalPath }.getOrNull()?.let(::add)
}.map(::normalizeResourcePath).distinct()
