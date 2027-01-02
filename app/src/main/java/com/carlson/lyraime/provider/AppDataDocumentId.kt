/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.provider

/**
 * Document ID format used by [RimeDataProvider].
 *
 * New IDs are namespaced by root so that both the external app data directory and the internal
 * app data directory can be served by the same provider. IDs without a known namespace are
 * treated as legacy IDs relative to the external data root, preserving previously persisted SAF
 * tree URIs.
 */
object AppDataDocumentId {
    const val EXTERNAL_PREFIX = "ext:"
    const val INTERNAL_PREFIX = "int:"

    enum class Root(
        val prefix: String,
    ) {
        EXTERNAL(EXTERNAL_PREFIX),
        INTERNAL(INTERNAL_PREFIX),
    }

    data class Parsed(
        val root: Root,
        val relativePath: String,
        val isNamespaced: Boolean,
    )

    fun encode(
        root: Root,
        relativePath: String,
    ): String {
        validateRelativePath(relativePath)
        return root.prefix + relativePath
    }

    fun parse(docId: String): Parsed {
        val namespaced =
            Root.entries.firstOrNull { docId.startsWith(it.prefix) }
        val parsed =
            if (namespaced != null) {
                Parsed(namespaced, docId.removePrefix(namespaced.prefix), true)
            } else {
                Parsed(Root.EXTERNAL, docId, false)
            }
        validateRelativePath(parsed.relativePath)
        return parsed
    }

    fun validateRelativePath(relativePath: String) {
        if (relativePath.isEmpty()) return
        require(!relativePath.startsWith('/')) { "Absolute document paths are not allowed" }
        relativePath.split('/').forEach(::validateSegment)
    }

    fun validateName(name: String) {
        require(name.isNotEmpty()) { "Name must not be empty" }
        validateSegment(name)
    }

    private fun validateSegment(segment: String) {
        require(segment.isNotEmpty()) { "Empty path segment" }
        require(segment != "." && segment != "..") { "Relative path segments are not allowed" }
        require('/' !in segment) { "Path separators are not allowed" }
        require('\u0000' !in segment) { "NUL characters are not allowed" }
    }
}
