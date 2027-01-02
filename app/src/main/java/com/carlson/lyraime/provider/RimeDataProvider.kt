/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.provider

import android.content.res.AssetFileDescriptor
import android.database.MatrixCursor
import android.graphics.Point
import android.os.Build
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import com.carlson.lyraime.R
import com.carlson.lyraime.provider.AppDataDocumentStore.DataRoot
import com.carlson.lyraime.provider.AppDataDocumentStore.DocumentNode
import java.io.File
import java.io.FileNotFoundException
import com.carlson.lyraime.provider.AppDataDocumentId.Root as DataRootType

class RimeDataProvider : DocumentsProvider() {
    companion object {
        private const val MIME_TYPE_WILDCARD = "*/*"
        private const val MIME_TYPE_TEXT = "text/plain"
        private const val MIME_TYPE_BIN = "application/octet-stream"

        private val TEXT_EXTENSIONS =
            arrayOf(
                "lua",
                "yml",
                "yaml",
            )

        // path relative to the external files dir that should be recognized as text files
        private val TEXT_FILES = emptyArray<String>()

        // The default columns to return information about a root if no specific
        // columns are requested in a query.
        private val DEFAULT_ROOT_PROJECTION =
            arrayOf(
                Root.COLUMN_ROOT_ID,
                Root.COLUMN_FLAGS,
                Root.COLUMN_ICON,
                Root.COLUMN_TITLE,
                Root.COLUMN_SUMMARY,
                Root.COLUMN_DOCUMENT_ID,
                Root.COLUMN_MIME_TYPES,
            )

        // The default columns to return information about a document if no specific
        // columns are requested in a query.
        private val DEFAULT_DOCUMENT_PROJECTION =
            arrayOf(
                Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_MIME_TYPE,
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_LAST_MODIFIED,
                Document.COLUMN_FLAGS,
                Document.COLUMN_SIZE,
            )
    }

    private lateinit var store: AppDataDocumentStore
    private var textFilePaths: Array<String> = emptyArray()

    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        val externalFilesDir = ctx.getExternalFilesDir(null)
        val roots =
            buildList {
                externalFilesDir?.parentFile?.let { externalDataDir ->
                    add(DataRoot(AppDataDocumentStore.ROOT_ID_EXTERNAL, DataRootType.EXTERNAL, externalDataDir))
                }
                add(
                    DataRoot(
                        AppDataDocumentStore.ROOT_ID_INTERNAL,
                        DataRootType.INTERNAL,
                        File(ctx.applicationInfo.dataDir),
                    ),
                )
            }
        store = AppDataDocumentStore(roots)
        textFilePaths =
            if (externalFilesDir == null) {
                emptyArray()
            } else {
                Array(TEXT_FILES.size) { externalFilesDir.resolve(TEXT_FILES[it]).absolutePath }
            }
        return store.roots.isNotEmpty()
    }

    override fun queryRoots(projection: Array<String>?): MatrixCursor = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION).apply {
        store.roots.forEach { root ->
            newRow().apply {
                add(Root.COLUMN_ROOT_ID, root.id)
                add(
                    Root.COLUMN_FLAGS,
                    Root.FLAG_SUPPORTS_CREATE or
                        Root.FLAG_LOCAL_ONLY or
                        Root.FLAG_SUPPORTS_SEARCH or
                        Root.FLAG_SUPPORTS_IS_CHILD,
                )
                add(Root.COLUMN_ICON, R.mipmap.ic_app_icon)
                add(Root.COLUMN_TITLE, rootTitle(root))
                add(Root.COLUMN_SUMMARY, root.dir.absolutePath)
                add(Root.COLUMN_DOCUMENT_ID, store.rootDocumentId(root))
                add(Root.COLUMN_MIME_TYPES, MIME_TYPE_WILDCARD)
            }
        }
    }

    override fun queryDocument(
        documentId: String,
        projection: Array<out String>?,
    ): MatrixCursor = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION).apply {
        newRowFromNode(store.resolveExisting(documentId))
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<String>?,
        sortOrder: String?,
    ): MatrixCursor = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION).apply {
        store.children(parentDocumentId).forEach { newRowFromNode(it) }
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?,
    ): ParcelFileDescriptor = ParcelFileDescriptor.open(
        store.resolveExisting(documentId).file,
        ParcelFileDescriptor.parseMode(mode),
    )

    @Throws(FileNotFoundException::class)
    override fun openDocumentThumbnail(
        documentId: String,
        sizeHint: Point,
        signal: CancellationSignal?,
    ): AssetFileDescriptor {
        val file = store.resolveExisting(documentId).file
        val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, file.length())
    }

    @Throws(FileNotFoundException::class)
    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String,
    ): String {
        val parent = store.resolveExisting(parentDocumentId)
        val node = store.create(parentDocumentId, mimeType == Document.MIME_TYPE_DIR, displayName)
        notifyChanged(parent)
        notifyRoot(node.root)
        return node.docId
    }

    @Throws(FileNotFoundException::class)
    override fun deleteDocument(documentId: String) {
        val node = store.resolveExisting(documentId)
        val parent = store.parentOf(node)
        store.delete(documentId)
        notifyChanged(parent)
        notifyRoot(node.root)
    }

    override fun getDocumentType(documentId: String): String = store.resolveExisting(documentId).file.mimeType

    override fun isChildDocument(
        parentDocumentId: String,
        documentId: String,
    ): Boolean = store.isChildDocument(parentDocumentId, documentId)

    @Throws(FileNotFoundException::class)
    override fun copyDocument(
        sourceDocumentId: String,
        targetParentDocumentId: String,
    ): String {
        val targetParent = store.resolveExisting(targetParentDocumentId)
        val node = store.copy(sourceDocumentId, targetParentDocumentId)
        notifyChanged(targetParent)
        notifyRoot(node.root)
        return node.docId
    }

    @Throws(FileNotFoundException::class)
    override fun renameDocument(
        documentId: String,
        displayName: String,
    ): String {
        val oldNode = store.resolveExisting(documentId)
        val parent = store.parentOf(oldNode)
        val newNode = store.rename(documentId, displayName)
        notifyChanged(parent)
        notifyRoot(oldNode.root)
        return newNode.docId
    }

    @Throws(FileNotFoundException::class)
    override fun moveDocument(
        sourceDocumentId: String,
        sourceParentDocumentId: String,
        targetParentDocumentId: String,
    ): String {
        val oldNode = store.resolveExisting(sourceDocumentId)
        val oldParent = store.parentOf(oldNode)
        val targetParent = store.resolveExisting(targetParentDocumentId)
        val newNode = store.move(sourceDocumentId, sourceParentDocumentId, targetParentDocumentId)
        notifyChanged(oldParent, targetParent)
        notifyRoot(oldNode.root, newNode.root)
        return newNode.docId
    }

    @Throws(FileNotFoundException::class)
    override fun querySearchDocuments(
        rootId: String,
        query: String,
        projection: Array<out String>?,
    ): MatrixCursor = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION).apply {
        store.search(rootId, query).forEach { newRowFromNode(it) }
    }

    private fun rootShortTitle(type: DataRootType): String = context!!.getString(
        when (type) {
            DataRootType.EXTERNAL -> R.string.data_provider_root_external_title
            DataRootType.INTERNAL -> R.string.data_provider_root_internal_title
        },
    )

    private fun rootTitle(root: DataRoot): String = "${context!!.getString(R.string.trime_app_name)} · ${rootShortTitle(root.type)}"

    private fun notifyChanged(
        vararg nodes: DocumentNode?,
    ) {
        val ctx = context ?: return
        val resolver = ctx.contentResolver
        val authority = "${ctx.packageName}.provider"
        nodes.filterNotNull().forEach { node ->
            resolver.notifyChange(DocumentsContract.buildDocumentUri(authority, node.docId), null)
        }
    }

    private fun notifyRoot(
        vararg roots: DataRoot?,
    ) {
        val ctx = context ?: return
        val resolver = ctx.contentResolver
        val authority = "${ctx.packageName}.provider"
        roots.filterNotNull().forEach { root ->
            resolver.notifyChange(DocumentsContract.buildRootUri(authority, root.id), null)
        }
    }

    private val File.mimeType: String
        get() =
            when {
                isDirectory -> Document.MIME_TYPE_DIR
                TEXT_EXTENSIONS.contains(extension) -> MIME_TYPE_TEXT
                textFilePaths.contains(absolutePath) -> MIME_TYPE_TEXT
                else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: MIME_TYPE_BIN
            }

    @Throws(FileNotFoundException::class)
    private fun MatrixCursor.newRowFromNode(node: DocumentNode) {
        val file = node.file
        if (!file.exists()) {
            throw FileNotFoundException("File(path=${file.absolutePath}) not found")
        }

        val mimeType = file.mimeType
        var flags = 0
        if (!node.isRoot && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            flags = flags or Document.FLAG_SUPPORTS_COPY
        }
        if (file.canWrite()) {
            flags = flags or
                if (file.isDirectory) {
                    Document.FLAG_DIR_SUPPORTS_CREATE
                } else {
                    Document.FLAG_SUPPORTS_WRITE
                }
        }
        if (!node.isRoot && file.parentFile?.canWrite() == true) {
            flags = flags or
                Document.FLAG_SUPPORTS_DELETE or
                Document.FLAG_SUPPORTS_RENAME
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                flags = flags or Document.FLAG_SUPPORTS_MOVE
            }
        }
        if (mimeType.startsWith("image/")) {
            flags = flags or Document.FLAG_SUPPORTS_THUMBNAIL
        }

        newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, node.docId)
            add(Document.COLUMN_MIME_TYPE, mimeType)
            add(Document.COLUMN_DISPLAY_NAME, if (node.isRoot) rootShortTitle(node.root.type) else file.name)
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
            add(Document.COLUMN_SIZE, file.length())
        }
    }
}
