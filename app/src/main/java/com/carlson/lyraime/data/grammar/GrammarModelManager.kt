/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.grammar

import com.carlson.lyraime.data.ResourceUrls
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.util.FileDownloader
import com.carlson.lyraime.util.computeFileSha256
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException

data class RemoteGrammarModel(
    val downloadUrl: String,
    val sha256: String?,
    val size: Long,
)

data class GrammarModelState(
    val installed: Boolean,
    val localSize: Long,
    val remote: RemoteGrammarModel?,
    val updateAvailable: Boolean,
    /** Whether both the local and remote SHA-256 were available for comparison. */
    val hashChecked: Boolean,
)

object GrammarModelManager {
    private const val STORAGE_MARGIN_BYTES = 64L * 1024 * 1024
    private const val DEFAULT_REMOTE_BYTES = 450L * 1024 * 1024

    private data class CachedHash(
        val size: Long,
        val lastModified: Long,
        val sha256: String,
    )

    private val hashCache = ConcurrentHashMap<String, CachedHash>()

    fun localFile(model: GrammarModel): File = File(DataManager.sharedDataDir, model.fileName)

    /**
     * Fetch remote metadata for every model, or only for the given releases.
     *
     * A failed request for one repository does not discard results from the other.
     */
    suspend fun fetchRemote(
        releases: Set<GrammarRelease> = GrammarRelease.entries.toSet(),
    ): Map<GrammarModel, RemoteGrammarModel> = coroutineScope {
        GrammarModel.entries
            .filter { it.release in releases }
            .groupBy { it.release }
            .map { (release, models) ->
                async(Dispatchers.IO) {
                    try {
                        val assets = ResourceUrls.GitHubAssetCache.getReleaseAssets(release.apiUrl)
                        models.mapNotNull { model ->
                            assets[model.fileName]?.let { asset ->
                                model to RemoteGrammarModel(
                                    downloadUrl = asset.downloadUrl,
                                    sha256 = asset.sha256,
                                    size = asset.size,
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.w(e, "Failed to fetch grammar release ${release.apiUrl}")
                        emptyList()
                    }
                }
            }.awaitAll()
            .flatten()
            .toMap()
    }

    suspend fun fetchRemote(model: GrammarModel): RemoteGrammarModel? = fetchRemote(setOf(model.release))[model]

    /**
     * Inspect all models and compare the local SHA-256 with the remote digest.
     */
    suspend fun checkAll(): Map<GrammarModel, GrammarModelState> = coroutineScope {
        val remotes = fetchRemote()
        GrammarModel.entries.map { model ->
            async(Dispatchers.IO) {
                val file = localFile(model)
                val installed = file.isFile
                val localSha256 = if (installed) localSha256(file) else null
                val remote = remotes[model]
                val remoteSha256 = remote?.sha256
                val hashChecked = localSha256 != null && remoteSha256 != null
                model to GrammarModelState(
                    installed = installed,
                    localSize = if (installed) file.length() else 0L,
                    remote = remote,
                    updateAvailable = hashChecked &&
                        !localSha256.equals(remoteSha256, ignoreCase = true),
                    hashChecked = hashChecked,
                )
            }
        }.awaitAll().toMap()
    }

    private suspend fun localSha256(file: File): String? = withContext(Dispatchers.IO) {
        val size = file.length()
        val lastModified = file.lastModified()
        hashCache[file.absolutePath]
            ?.takeIf { it.size == size && it.lastModified == lastModified }
            ?.sha256
            ?: computeFileSha256(file)?.also {
                hashCache[file.absolutePath] = CachedHash(size, lastModified, it)
            }
    }

    /**
     * Download a model into the shared directory.
     *
     * The file is written next to its destination as `<name>.part` so the final
     * rename stays on the same filesystem. When [RemoteGrammarModel.sha256] is
     * present, [FileDownloader] verifies the download before it is installed.
     */
    suspend fun download(
        model: GrammarModel,
        remote: RemoteGrammarModel,
        onProgress: ((Float, Long, Long) -> Unit)? = null,
        isCancelled: () -> Boolean = { false },
    ) {
        val dest = localFile(model)
        val temp = File(dest.parentFile, "${dest.name}.part")
        try {
            withContext(Dispatchers.IO) {
                FileDownloader.download(
                    url = remote.downloadUrl,
                    destFile = temp,
                    expectedSha256 = remote.sha256,
                    onProgress = onProgress,
                    isCancelled = isCancelled,
                )
                if (!temp.renameTo(dest)) {
                    temp.copyTo(dest, overwrite = true)
                    temp.delete()
                }
                hashCache.remove(dest.absolutePath)
            }
        } finally {
            temp.delete()
            temp.parentFile?.listFiles()
                ?.filter { it.name.startsWith("${temp.name}.part") }
                ?.forEach { it.delete() }
        }
    }

    fun requiredFreeSpace(
        model: GrammarModel,
        remote: RemoteGrammarModel,
    ): Long {
        val remoteBytes = remote.size.takeIf { it > 0 } ?: DEFAULT_REMOTE_BYTES
        val existingBytes = localFile(model).takeIf { it.isFile }?.length() ?: 0L
        return remoteBytes + existingBytes + STORAGE_MARGIN_BYTES
    }

    fun hasEnoughSpace(requiredBytes: Long): Boolean = DataManager.sharedDataDir.usableSpace >= requiredBytes

    fun delete(model: GrammarModel): Boolean {
        val file = localFile(model)
        hashCache.remove(file.absolutePath)
        return !file.exists() || file.delete()
    }
}
