/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.provider

import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.Locale

/**
 * Resolves provider document IDs to files under the configured app data roots and performs all
 * file mutations with root containment checks.
 */
class AppDataDocumentStore(
    roots: List<DataRoot>,
) {
    data class DataRoot(
        val id: String,
        val type: AppDataDocumentId.Root,
        val dir: File,
    )

    data class DocumentNode(
        val root: DataRoot,
        val relativePath: String,
        val file: File,
    ) {
        val isRoot: Boolean get() = relativePath.isEmpty()
        val docId: String get() = AppDataDocumentId.encode(root.type, relativePath)
    }

    companion object {
        const val ROOT_ID_EXTERNAL = "external_data"
        const val ROOT_ID_INTERNAL = "internal_data"
        const val LEGACY_ROOT_ID_FILES = "files"
        const val SEARCH_RESULTS_LIMIT = 50
    }

    val roots: List<DataRoot> =
        roots.map { root ->
            root.copy(dir = runCatching { root.dir.canonicalFile }.getOrElse { root.dir })
        }

    fun rootDocumentId(root: DataRoot): String = AppDataDocumentId.encode(root.type, "")

    fun resolveExisting(docId: String): DocumentNode {
        val node = resolveNode(docId)
        if (!node.file.exists()) {
            throw FileNotFoundException("File(path=${node.file.absolutePath}) not found")
        }
        return node
    }

    fun children(parentDocumentId: String): List<DocumentNode> {
        val parent = resolveExisting(parentDocumentId)
        if (!parent.file.isDirectory) {
            throw FileNotFoundException("Document id=$parentDocumentId is not a directory")
        }
        val entries = parent.file.listFiles() ?: return emptyList()
        return entries
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .mapNotNull { child ->
                val relativePath = appendRelative(parent.relativePath, child.name)
                runCatching { makeNode(parent.root, relativePath) }
                    .getOrNull()
                    ?.takeIf { it.file.exists() }
            }
    }

    fun parentOf(node: DocumentNode): DocumentNode? {
        if (node.isRoot) return null
        val parentRelative = node.relativePath.substringBeforeLast('/', missingDelimiterValue = "")
        return makeNode(node.root, parentRelative)
    }

    fun create(
        parentDocumentId: String,
        isDirectory: Boolean,
        displayName: String,
    ): DocumentNode {
        val parent = resolveExisting(parentDocumentId)
        if (!parent.file.isDirectory) {
            throw FileNotFoundException("Parent id=$parentDocumentId is not a directory")
        }
        validateNameOrThrow(displayName)
        val target = uniqueChild(parent, displayName)
        try {
            val ok = if (isDirectory) target.mkdir() else target.createNewFile()
            if (!ok) {
                throw FileNotFoundException("createDocument id=${target.absolutePath} failed")
            }
        } catch (e: IOException) {
            throw FileNotFoundException("createDocument id=${target.absolutePath} failed: ${e.message}")
        }
        return makeNode(parent.root, appendRelative(parent.relativePath, target.name))
    }

    fun delete(documentId: String) {
        val node = resolveExisting(documentId)
        requireNotRoot(node)
        try {
            if (node.file.isDirectory) {
                deleteTree(node.file.toPath())
            } else {
                Files.delete(node.file.toPath())
            }
        } catch (e: IOException) {
            throw FileNotFoundException("deleteDocument id=$documentId failed: ${e.message}")
        }
    }

    fun rename(
        documentId: String,
        displayName: String,
    ): DocumentNode {
        val node = resolveExisting(documentId)
        requireNotRoot(node)
        validateNameOrThrow(displayName)
        if (node.file.name == displayName) return node
        val target = File(node.file.parentFile, displayName)
        if (target.exists()) {
            throw FileNotFoundException("renameDocument id=$documentId to $displayName failed: target exists")
        }
        if (!node.file.renameTo(target)) {
            throw FileNotFoundException("renameDocument id=$documentId to $displayName failed")
        }
        return makeNode(node.root, appendRelative(node.parentOfRelativePath(), target.name))
    }

    fun copy(
        sourceDocumentId: String,
        targetParentDocumentId: String,
    ): DocumentNode {
        val source = resolveExisting(sourceDocumentId)
        requireNotRoot(source)
        val targetParent = resolveExisting(targetParentDocumentId)
        requireDirectory(targetParent, targetParentDocumentId)
        if (source.file.isDirectory && targetParent.file.toPath().startsWith(source.file.toPath())) {
            throw FileNotFoundException("Cannot copy directory $sourceDocumentId into itself")
        }
        val target = uniqueChild(targetParent, source.file.name)
        copyTree(source.file, target)
        return makeNode(targetParent.root, appendRelative(targetParent.relativePath, target.name))
    }

    fun move(
        sourceDocumentId: String,
        sourceParentDocumentId: String?,
        targetParentDocumentId: String,
    ): DocumentNode {
        val source = resolveExisting(sourceDocumentId)
        requireNotRoot(source)
        if (sourceParentDocumentId != null) {
            val declaredParent = resolveExisting(sourceParentDocumentId)
            if (declaredParent.root.type != source.root.type || declaredParent.file != source.file.parentFile) {
                throw FileNotFoundException("Source id=$sourceDocumentId is not under parent $sourceParentDocumentId")
            }
        }
        val targetParent = resolveExisting(targetParentDocumentId)
        requireDirectory(targetParent, targetParentDocumentId)
        if (targetParent.root.type == source.root.type && targetParent.file == source.file.parentFile) {
            return source
        }
        if (source.file.isDirectory && targetParent.file.toPath().startsWith(source.file.toPath())) {
            throw FileNotFoundException("Cannot move directory $sourceDocumentId into itself")
        }

        val target = uniqueChild(targetParent, source.file.name)
        if (source.file.renameTo(target)) {
            return makeNode(targetParent.root, appendRelative(targetParent.relativePath, target.name))
        }

        copyTree(source.file, target)
        try {
            if (source.file.isDirectory) {
                deleteTree(source.file.toPath())
            } else {
                Files.delete(source.file.toPath())
            }
        } catch (e: IOException) {
            try {
                if (target.isDirectory) deleteTree(target.toPath()) else Files.delete(target.toPath())
            } catch (_: IOException) {
                // Best-effort rollback; the move failure is reported below.
            }
            throw FileNotFoundException("moveDocument id=$sourceDocumentId failed: ${e.message}")
        }
        return makeNode(targetParent.root, appendRelative(targetParent.relativePath, target.name))
    }

    fun search(
        rootId: String,
        query: String,
        limit: Int = SEARCH_RESULTS_LIMIT,
    ): List<DocumentNode> {
        if (limit <= 0) return emptyList()
        val root = findRoot(rootId) ?: return emptyList()
        if (!root.dir.exists()) return emptyList()
        val needle = query.lowercase(Locale.ROOT)
        val results = mutableListOf<DocumentNode>()

        fun visit(
            dir: File,
            relativePath: String,
        ) {
            val entries = dir.listFiles() ?: return
            for (child in entries.sortedBy { it.name.lowercase(Locale.ROOT) }) {
                if (results.size >= limit) return
                if (Files.isSymbolicLink(child.toPath())) continue
                val childRelative = appendRelative(relativePath, child.name)
                val node =
                    runCatching { makeNode(root, childRelative) }
                        .getOrNull()
                        ?.takeIf { it.file.exists() } ?: continue
                if (node.file.name.lowercase(Locale.ROOT).contains(needle)) {
                    results += node
                    if (results.size >= limit) return
                }
                if (node.file.isDirectory) {
                    visit(node.file, childRelative)
                }
            }
        }

        visit(root.dir, "")
        return results
    }

    fun isChildDocument(
        parentDocumentId: String,
        documentId: String,
    ): Boolean = runCatching {
        val parent = resolveExisting(parentDocumentId)
        val child = resolveExisting(documentId)
        if (parent.root.type != child.root.type || parent.relativePath == child.relativePath) {
            return false
        }
        parent.relativePath.isEmpty() || child.relativePath.startsWith("${parent.relativePath}/")
    }.getOrDefault(false)

    private fun resolveNode(docId: String): DocumentNode {
        val parsed =
            try {
                AppDataDocumentId.parse(docId)
            } catch (e: IllegalArgumentException) {
                throw FileNotFoundException("Invalid document id=$docId: ${e.message}")
            }
        val root =
            roots.firstOrNull { it.type == parsed.root }
                ?: throw FileNotFoundException("Document root for id=$docId is unavailable")
        return makeNode(root, parsed.relativePath)
    }

    private fun makeNode(
        root: DataRoot,
        relativePath: String,
    ): DocumentNode {
        try {
            AppDataDocumentId.validateRelativePath(relativePath)
        } catch (e: IllegalArgumentException) {
            throw FileNotFoundException("Invalid document path=$relativePath: ${e.message}")
        }
        val candidate =
            if (relativePath.isEmpty()) {
                root.dir
            } else {
                relativePath.split('/').fold(root.dir) { current, segment -> File(current, segment) }
            }
        val canonical =
            try {
                candidate.canonicalFile
            } catch (e: IOException) {
                throw FileNotFoundException("Cannot resolve path=${candidate.absolutePath}: ${e.message}")
            }
        if (canonical != candidate.absoluteFile || !canonical.toPath().startsWith(root.dir.toPath())) {
            throw FileNotFoundException("Path escapes its root: ${candidate.absolutePath}")
        }
        return DocumentNode(root, relativePath, canonical)
    }

    private fun findRoot(rootId: String): DataRoot? {
        roots.firstOrNull { it.id == rootId }?.let { return it }
        return if (rootId == LEGACY_ROOT_ID_FILES) {
            roots.firstOrNull { it.type == AppDataDocumentId.Root.EXTERNAL }
        } else {
            null
        }
    }

    private fun requireNotRoot(node: DocumentNode) {
        if (node.isRoot) {
            throw FileNotFoundException("Root document ${node.docId} cannot be modified")
        }
    }

    private fun requireDirectory(
        node: DocumentNode,
        documentId: String,
    ) {
        if (!node.file.isDirectory) {
            throw FileNotFoundException("Document id=$documentId is not a directory")
        }
    }

    private fun uniqueChild(
        parent: DocumentNode,
        displayName: String,
    ): File {
        var candidate = File(parent.file, displayName)
        var noConflictId = 2
        while (candidate.exists()) {
            candidate = File(parent.file, "$displayName ($noConflictId)")
            noConflictId += 1
        }
        return candidate
    }

    private fun validateNameOrThrow(displayName: String) {
        try {
            AppDataDocumentId.validateName(displayName)
        } catch (e: IllegalArgumentException) {
            throw FileNotFoundException("Invalid display name=$displayName: ${e.message}")
        }
    }

    private fun DocumentNode.parentOfRelativePath(): String = relativePath.substringBeforeLast('/', missingDelimiterValue = "")

    private fun appendRelative(
        parent: String,
        name: String,
    ): String = if (parent.isEmpty()) name else "$parent/$name"

    private fun copyTree(
        source: File,
        target: File,
    ) {
        try {
            if (!source.isDirectory) {
                Files.copy(source.toPath(), target.toPath())
                return
            }
            val sourcePath = source.toPath()
            val targetPath = target.toPath()
            Files.walkFileTree(
                sourcePath,
                object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(
                        dir: Path,
                        attrs: BasicFileAttributes,
                    ): FileVisitResult {
                        if (attrs.isSymbolicLink) {
                            throw IOException("Symbolic links are not supported")
                        }
                        val destination = targetPath.resolve(sourcePath.relativize(dir).toString())
                        Files.createDirectory(destination)
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(
                        file: Path,
                        attrs: BasicFileAttributes,
                    ): FileVisitResult {
                        if (attrs.isSymbolicLink) {
                            throw IOException("Symbolic links are not supported")
                        }
                        val destination = targetPath.resolve(sourcePath.relativize(file).toString())
                        Files.copy(file, destination)
                        return FileVisitResult.CONTINUE
                    }
                },
            )
        } catch (e: IOException) {
            try {
                if (target.exists()) deleteTree(target.toPath())
            } catch (_: IOException) {
                // Best-effort cleanup; the copy failure is reported below.
            }
            throw FileNotFoundException("Copy to ${target.absolutePath} failed: ${e.message}")
        }
    }

    private fun deleteTree(root: Path) {
        Files.walkFileTree(
            root,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    Files.delete(file)
                    return FileVisitResult.CONTINUE
                }

                override fun postVisitDirectory(
                    dir: Path,
                    exc: IOException?,
                ): FileVisitResult {
                    if (exc != null) throw exc
                    Files.delete(dir)
                    return FileVisitResult.CONTINUE
                }
            },
        )
    }
}
