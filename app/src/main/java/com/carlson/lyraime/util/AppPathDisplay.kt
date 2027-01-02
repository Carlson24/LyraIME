/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.provider.AppDataDocumentId
import java.io.File

/**
 * Compact labels for paths owned by the app.
 *
 * The absolute path is replaced by `<package name without vendor prefix>/<root dir name>`, so
 * `/storage/emulated/0/Android/data/com.carlson.lyraime.debug/files/logs` becomes
 * `lyraime.debug/files/logs`. Paths outside [root] fall back to the absolute path.
 */
object AppPathDisplay {
    fun rootLabel(
        context: Context,
        root: File = DataManager.externalFilesDir,
    ): String = "${context.packageName.removePrefix("com.carlson.")}/${root.name}"

    fun label(
        context: Context,
        target: File?,
        root: File = DataManager.externalFilesDir,
    ): String {
        val base = rootLabel(context, root)
        if (target == null) return base
        val canonicalRoot = runCatching { root.canonicalFile }.getOrDefault(root)
        val canonicalTarget = runCatching { target.canonicalFile }.getOrDefault(target)
        return when {
            canonicalTarget == canonicalRoot -> base

            canonicalTarget.path.startsWith(canonicalRoot.path + File.separator) ->
                "$base/${canonicalTarget.relativeTo(canonicalRoot).path}"

            else -> canonicalTarget.absolutePath
        }
    }

    /**
     * Resolves a persisted SAF tree URI into a readable path.
     *
     * Returns `null` when [uriString] is not a content tree URI, so callers can fall back to the
     * raw value. Document ids are already decoded by [DocumentsContract], which keeps
     * `content://…/tree/files%2Fuser%2Fdicts` from leaking percent escapes into the UI.
     */
    fun labelForTreeUri(
        context: Context,
        uriString: String,
    ): String? {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return null
        if (uri.scheme != ContentResolver.SCHEME_CONTENT) return null
        val docId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return null
        // Debug and release builds use different provider authorities, while the persisted paths
        // are shared, so accept both ids of this app.
        val ownAuthorities = setOf(
            "${context.packageName}.provider",
            "${context.packageName.removeSuffix(".debug")}.provider",
        )
        val authority = uri.authority.orEmpty()
        return when {
            authority in ownAuthorities -> {
                val parsed = runCatching { AppDataDocumentId.parse(docId) }.getOrNull()
                when {
                    parsed == null -> docId

                    parsed.isNamespaced -> labelForAppData(context, parsed)

                    else -> {
                        val filesDir = context.getExternalFilesDir(null)
                        val base = filesDir?.parentFile
                        if (base == null) docId else label(context, File(base, parsed.relativePath))
                    }
                }
            }

            authority == "com.android.externalstorage.documents" -> {
                val volume = docId.substringBefore(':', "")
                val relative = docId.substringAfter(':', "")
                if (volume == "primary" && relative.isNotEmpty()) {
                    File(Environment.getExternalStorageDirectory(), relative).absolutePath
                } else {
                    docId
                }
            }

            else -> docId.substringAfter(':')
        }
    }

    private fun labelForAppData(
        context: Context,
        parsed: AppDataDocumentId.Parsed,
    ): String {
        val packageLabel = context.packageName.removePrefix("com.carlson.")
        val rootLabel = when (parsed.root) {
            AppDataDocumentId.Root.EXTERNAL -> "data"
            AppDataDocumentId.Root.INTERNAL -> "internal"
        }
        val base = "$packageLabel/$rootLabel"
        return if (parsed.relativePath.isEmpty()) base else "$base/${parsed.relativePath}"
    }
}
