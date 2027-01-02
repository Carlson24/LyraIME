/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Downloads and caches the plum recipe catalogs.
 *
 * The catalogs are plain TOML files hosted in the plum repository. They are cached
 * under `<filesDir>/plum/catalog` so that the list stays browsable while offline.
 */
object PlumCatalogRepository {
    private const val CACHE_TTL_MS = 12L * 60 * 60 * 1000

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    @Serializable
    private data class CacheMeta(
        val fetchedAt: Long = 0L,
    )

    data class Catalog(
        val recipes: List<PlumRecipe>,
        val fetchedAt: Long,
        val fromCache: Boolean,
    ) {
        fun recipe(id: String): PlumRecipe? = recipes.firstOrNull { it.id == id }

        fun recipe(
            id: String,
            kind: PlumCatalogKind,
        ): PlumRecipe? = recipes.firstOrNull { it.id == id && it.catalog == kind }
            ?: recipe(id)

        val categories: List<String>
            get() = recipes
                .map { it.category.substringBefore('/') }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
    }

    fun cacheDir(context: Context): File = File(context.filesDir, "plum/catalog").apply { mkdirs() }

    suspend fun load(
        context: Context,
        forceRefresh: Boolean = false,
    ): Catalog = withContext(Dispatchers.IO) {
        val dir = cacheDir(context)
        val meta = readMeta(dir)
        val hasCache = meta.fetchedAt > 0L && PlumCatalogKind.entries.all { File(dir, it.fileName).isFile }
        val expired = System.currentTimeMillis() - meta.fetchedAt > CACHE_TTL_MS
        if (!forceRefresh && hasCache && !expired) {
            return@withContext parseCache(dir, meta.fetchedAt, fromCache = true)
        }
        try {
            downloadAll(dir)
            val now = System.currentTimeMillis()
            writeMeta(dir, CacheMeta(now))
            parseCache(dir, now, fromCache = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.w(e, "Unable to refresh plum catalog")
            if (hasCache) {
                parseCache(dir, meta.fetchedAt, fromCache = true)
            } else {
                throw if (e is PlumCatalogException) e else PlumCatalogException(e.message ?: "network error", e)
            }
        }
    }

    private fun downloadAll(dir: File) {
        val downloaded = mutableListOf<File>()
        try {
            val key = System.currentTimeMillis()
            PlumCatalogKind.entries.forEach { kind ->
                val text = fetchText(kind.url)
                if (!text.contains("[recipes.")) {
                    throw PlumCatalogException("${kind.fileName}: unexpected content")
                }
                val temp = File(dir, "${kind.fileName}.$key.tmp")
                temp.writeText(text)
                downloaded += temp
            }
            downloaded.forEachIndexed { index, temp ->
                val kind = PlumCatalogKind.entries[index]
                val target = File(dir, kind.fileName)
                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
            }
        } finally {
            downloaded.filter { it.exists() }.forEach { it.delete() }
        }
    }

    private fun fetchText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "LyraIME")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw PlumCatalogException("HTTP ${response.code}: $url")
            }
            val body = response.body.string()
            if (body.isBlank()) throw PlumCatalogException("Empty response: $url")
            return body
        }
    }

    private fun parseCache(
        dir: File,
        fetchedAt: Long,
        fromCache: Boolean,
    ): Catalog {
        val recipes = PlumCatalogKind.entries.flatMap { kind ->
            val file = File(dir, kind.fileName)
            if (!file.isFile) return@flatMap emptyList()
            PlumCatalogParser.parse(file.readText(), kind)
        }
        if (recipes.isEmpty()) throw PlumCatalogException("Recipe catalog is empty")
        // The community catalog may re-declare official recipes; keep the official one.
        val deduped = recipes
            .groupBy { it.id }
            .map { (_, group) -> group.firstOrNull { it.catalog == PlumCatalogKind.OFFICIAL } ?: group.first() }
            .sortedWith(compareBy({ it.catalog != PlumCatalogKind.OFFICIAL }, { it.name }))
        return Catalog(recipes = deduped, fetchedAt = fetchedAt, fromCache = fromCache)
    }

    private fun metaFile(dir: File) = File(dir, "meta.json")

    private fun readMeta(dir: File): CacheMeta = runCatching {
        json.decodeFromString<CacheMeta>(metaFile(dir).readText())
    }.getOrDefault(CacheMeta())

    private fun writeMeta(
        dir: File,
        meta: CacheMeta,
    ) {
        runCatching { metaFile(dir).writeText(json.encodeToString(CacheMeta.serializer(), meta)) }
            .onFailure { Timber.w(it, "Unable to persist plum catalog metadata") }
    }
}
