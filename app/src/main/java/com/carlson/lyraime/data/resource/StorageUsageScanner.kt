/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.resource

import java.io.File
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

internal data class StoragePathRule(
    val category: StorageCategory,
    val path: String,
    val exact: Boolean,
)

internal data class StorageScanResult(
    val totalBytes: Long,
    val categoryBytes: Map<StorageCategory, Long>,
    val skippedCount: Int,
)

internal class StorageUsageScanner(
    private val scanRoots: List<File>,
    rules: List<StoragePathRule>,
) {
    private val rules = rules
        .map { it.copy(path = normalizeResourcePath(it.path)) }
        .sortedByDescending { it.path.length }

    fun scan(): StorageScanResult {
        val categoryBytes = mutableMapOf<StorageCategory, Long>()
        var totalBytes = 0L
        var skippedCount = 0

        for (root in normalizeScanRoots(scanRoots)) {
            val rootPath = root.toPath()
            if (!Files.exists(rootPath, LinkOption.NOFOLLOW_LINKS) ||
                Files.isSymbolicLink(rootPath) ||
                !Files.isDirectory(rootPath, LinkOption.NOFOLLOW_LINKS)
            ) {
                continue
            }
            runCatching {
                Files.walkFileTree(
                    rootPath,
                    object : SimpleFileVisitor<Path>() {
                        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                            if (!attrs.isRegularFile) return FileVisitResult.CONTINUE
                            val size = attrs.size().coerceAtLeast(0L)
                            val category = classify(normalizeResourcePath(file.toString()))
                            categoryBytes[category] = (categoryBytes[category] ?: 0L) + size
                            totalBytes += size
                            return FileVisitResult.CONTINUE
                        }

                        override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                            skippedCount++
                            return FileVisitResult.CONTINUE
                        }
                    },
                )
            }.onFailure {
                skippedCount++
            }
        }

        return StorageScanResult(
            totalBytes = totalBytes,
            categoryBytes = categoryBytes.toMap(),
            skippedCount = skippedCount,
        )
    }

    private fun classify(path: String): StorageCategory {
        for (rule in rules) {
            if (rule.exact) {
                if (path == rule.path) return rule.category
            } else if (path == rule.path || path.startsWith("${rule.path}/")) {
                return rule.category
            }
        }
        return StorageCategory.OTHER
    }

    private fun normalizeScanRoots(roots: List<File>): List<File> {
        val selected = mutableListOf<String>()
        for (path in roots.map { normalizeResourcePath(it.absolutePath) }.distinct().sortedBy { it.length }) {
            if (selected.none { path == it || path.startsWith("$it/") }) {
                selected.add(path)
            }
        }
        return selected.map(::File)
    }
}
