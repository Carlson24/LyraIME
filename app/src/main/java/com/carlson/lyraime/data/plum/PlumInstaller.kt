/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import android.content.Context
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.git.CallbackProgressMonitor
import com.carlson.lyraime.data.git.GitManager
import com.carlson.lyraime.data.packaging.BUILTIN_PACKAGE_ID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

/** Progress events emitted while installing a recipe. */
sealed interface PlumProgress {
    data object Resolving : PlumProgress

    data class Cloning(
        val repository: String,
        val percent: Int,
    ) : PlumProgress

    data class Copying(
        val recipeName: String,
        val file: String,
    ) : PlumProgress

    data object Finishing : PlumProgress
}

data class PlumInstallResult(
    val packageId: String,
    val packageDir: File,
    val installed: Int,
    val updated: Int,
    val skipped: Int,
    val conflicts: List<String>,
)

class PlumInstallException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

class PlumUnsupportedException(
    val recipeIds: List<String>,
) : Exception("Recipes with unsupported steps: ${recipeIds.joinToString(", ")}")

@Serializable
data class PlumInstalledRecord(
    val packageId: String = "",
    val recipeId: String = "",
    val recipeName: String = "",
    val source: String = "",
    val branch: String = "",
    val commit: String = "",
    val installedAt: Long = 0L,
    val params: Map<String, String> = emptyMap(),
    val recipes: List<String> = emptyList(),
    val files: Map<String, String> = emptyMap(),
)

@Serializable
private data class PlumInstalledStore(
    val records: Map<String, PlumInstalledRecord> = emptyMap(),
)

/**
 * Installs plum recipes into `<user data dir>/<recipe id>`.
 *
 * Recipes are cloned into a shallow repository cache so that several packages can
 * share the same upstream repository, then plum's data files are copied into the
 * package directory. Every installed file is recorded with its hash so that later
 * updates can detect local modifications.
 */
object PlumInstaller {
    private const val CACHE_DEPTH = 1
    private val packageIdPattern = Regex("[A-Za-z0-9._-]+")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val lock = Any()

    fun packageDir(context: Context, packageId: String): File = File(DataManager.userDataBaseDir, packageId)

    fun repoCacheDir(context: Context): File = File(context.filesDir, "plum/repo").apply { mkdirs() }

    private fun storeFile(context: Context): File = File(context.filesDir, "plum/installed.json")

    fun record(
        context: Context,
        packageId: String,
    ): PlumInstalledRecord? = loadStore(context).records[packageId]

    fun records(context: Context): Map<String, PlumInstalledRecord> = loadStore(context).records

    fun forget(
        context: Context,
        packageId: String,
    ) {
        synchronized(lock) {
            val store = loadStore(context)
            if (!store.records.containsKey(packageId)) return
            saveStore(context, store.copy(records = store.records - packageId))
        }
    }

    suspend fun install(
        context: Context,
        catalog: PlumCatalogRepository.Catalog,
        recipeId: String,
        params: Map<String, String> = emptyMap(),
        overwriteConflicts: Boolean = false,
        onProgress: (PlumProgress) -> Unit = {},
    ): PlumInstallResult = withContext(Dispatchers.IO) {
        val job = currentCoroutineContext()[Job]
        val isCancelled = { job?.isActive == false }

        onProgress(PlumProgress.Resolving)
        val resolved = try {
            PlumResolver.resolve(catalog, recipeId, params)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Timber.w(e, "Unable to resolve plum recipe $recipeId")
            throw PlumInstallException(e.message ?: e.javaClass.simpleName, e)
        }
        val unsupported = resolved.filter { it.recipe.hasSteps }.map { it.recipe.id }
        if (unsupported.isNotEmpty()) throw PlumUnsupportedException(unsupported.distinct())

        val root = resolved.last()
        val packageId = root.recipe.id
        validatePackageId(packageId)

        val target = packageDir(context, packageId)
        target.mkdirs()

        val previous = record(context, packageId)
        val recordedFiles = linkedMapOf<String, String>()
        val conflicts = mutableListOf<String>()
        val sharedDir = DataManager.sharedDataDir
        var installed = 0
        var updated = 0
        var skipped = 0
        var rootBranch = ""
        var rootCommit = ""

        resolved.forEachIndexed { index, item ->
            currentCoroutineContext().ensureActive()
            val source = item.source ?: return@forEachIndexed
            val handle = ensureRepository(context, source, isCancelled) { repository, percent ->
                onProgress(PlumProgress.Cloning(repository, percent))
            }
            if (index == resolved.lastIndex) {
                rootBranch = handle.branch
                rootCommit = handle.commit
            }
            val result = PlumFileSync.sync(
                sourceDir = handle.dir,
                targetDir = target,
                sharedDir = sharedDir,
                previousFiles = previous?.files.orEmpty(),
                overwriteConflicts = overwriteConflicts,
            ) { relative ->
                if (job?.isActive == false) throw CancellationException("Installation cancelled")
                onProgress(PlumProgress.Copying(item.recipe.name.ifBlank { item.recipe.id }, relative))
            }
            installed += result.installed
            updated += result.updated
            skipped += result.skipped
            conflicts += result.conflicts
            result.files.forEach { (relative, hash) -> recordedFiles[relative] = hash }
        }

        onProgress(PlumProgress.Finishing)
        val record = PlumInstalledRecord(
            packageId = packageId,
            recipeId = recipeId,
            recipeName = root.recipe.name,
            source = root.source?.repository.orEmpty(),
            branch = rootBranch,
            commit = rootCommit,
            installedAt = System.currentTimeMillis(),
            params = params,
            recipes = resolved.map { it.recipe.id },
            files = recordedFiles,
        )
        saveRecord(context, record)

        Timber.d(
            "Installed plum recipe %s into %s (new=%d updated=%d skipped=%d conflicts=%d)",
            recipeId,
            target.absolutePath,
            installed,
            updated,
            skipped,
            conflicts.size,
        )
        PlumInstallResult(
            packageId = packageId,
            packageDir = target,
            installed = installed,
            updated = updated,
            skipped = skipped,
            conflicts = conflicts.distinct(),
        )
    }

    private class RepositoryHandle(
        val dir: File,
        val branch: String,
        val commit: String,
    )

    private fun ensureRepository(
        context: Context,
        source: PlumSource,
        isCancelled: () -> Boolean,
        onProgress: (String, Int) -> Unit,
    ): RepositoryHandle {
        val dir = File(repoCacheDir(context), source.cacheKey)
        val monitor = CallbackProgressMonitor(
            onProgress = { _, percent -> onProgress(source.repository, percent) },
            cancelled = isCancelled,
        )
        try {
            if (GitManager.isRepository(dir)) {
                val branch = source.branch.ifBlank { GitManager.status(dir).branch ?: "master" }
                val commit = GitManager.fetchAndResetToBranch(dir, branch, null, null, monitor, CACHE_DEPTH)
                return RepositoryHandle(dir, branch, commit)
            }
            if (dir.exists()) dir.deleteRecursively()
            dir.parentFile?.mkdirs()
            val status = try {
                GitManager.clone(source.url, dir, source.branch, null, null, monitor, CACHE_DEPTH)
            } catch (e: Exception) {
                if (isCancelled()) throw CancellationException("Recipe fetch cancelled")
                // Some remotes/servers do not support shallow requests; retry with a full clone.
                Timber.w(e, "Shallow clone of ${source.url} failed, retrying without depth")
                dir.deleteRecursively()
                dir.mkdirs()
                GitManager.clone(source.url, dir, source.branch, null, null, monitor, 0)
            }
            val branch = source.branch.ifBlank { status.branch.orEmpty() }
            val commit = GitManager.headCommit(dir).orEmpty()
            return RepositoryHandle(dir, branch, commit)
        } catch (e: Exception) {
            if (isCancelled()) throw CancellationException("Recipe fetch cancelled")
            throw PlumInstallException("Unable to fetch ${source.url}: ${e.message}", e)
        }
    }

    private fun validatePackageId(packageId: String) {
        if (packageId.isBlank() || packageId.equals(BUILTIN_PACKAGE_ID, ignoreCase = true)) {
            throw PlumInstallException("Reserved package name: $packageId")
        }
        if (!packageId.matches(packageIdPattern)) {
            throw PlumInstallException("Invalid package name: $packageId")
        }
    }

    private fun loadStore(context: Context): PlumInstalledStore = synchronized(lock) {
        val file = storeFile(context)
        if (!file.isFile) return PlumInstalledStore()
        runCatching { json.decodeFromString<PlumInstalledStore>(file.readText()) }
            .getOrElse {
                Timber.w(it, "Unable to read plum install records")
                PlumInstalledStore()
            }
    }

    private fun saveRecord(
        context: Context,
        record: PlumInstalledRecord,
    ) {
        synchronized(lock) {
            val store = loadStore(context)
            saveStore(context, store.copy(records = store.records + (record.packageId to record)))
        }
    }

    private fun saveStore(
        context: Context,
        store: PlumInstalledStore,
    ) {
        val file = storeFile(context)
        file.parentFile?.mkdirs()
        runCatching {
            file.writeText(json.encodeToString(PlumInstalledStore.serializer(), store))
        }.onFailure {
            Timber.w(it, "Unable to persist plum install records")
        }
    }
}
