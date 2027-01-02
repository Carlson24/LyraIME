/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.backup

import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.prefs.AppPrefs
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import timber.log.Timber
import java.io.File
import java.io.FileOutputStream
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.concurrent.withLock

object WebDavSync {
    private const val DEFAULT_REMOTE_FOLDER = "Rime"
    private const val SETTINGS_BACKUP_FILENAME = "trime_settings_backup.json"
    private const val MAX_DOWNLOAD_DEPTH = 5
    private const val MAX_DOWNLOAD_FILE_SIZE = 32L * 1024 * 1024

    private val prefs get() = AppPrefs.defaultInstance().profile
    private val lock = ReentrantLock()

    private val client: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(
                    chain: Array<X509Certificate>,
                    authType: String,
                ) {
                }

                override fun checkServerTrusted(
                    chain: Array<X509Certificate>,
                    authType: String,
                ) {
                }

                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            },
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAllCerts, SecureRandom())
        }
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .sslSocketFactory(sslContext.socketFactory, trustAllCerts[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .addInterceptor { chain ->
                val authHeader = Credentials.basic(
                    prefs.webdavUsername.getValue(),
                    prefs.webdavPassword.getValue(),
                )
                chain.proceed(chain.request().newBuilder().header("Authorization", authHeader).build())
            }
            .build()
    }

    private fun baseUrl(): HttpUrl {
        val url = prefs.webdavUrl.getValue().trim()
        if (url.isEmpty()) throw IllegalStateException("WebDAV URL not configured")
        return url.toHttpUrlOrNull() ?: throw IllegalStateException("Invalid WebDAV URL: $url")
    }

    private fun remotePathSegments(): List<String> = prefs.webdavRemotePath.getValue()
        .split('/')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .ifEmpty { listOf(DEFAULT_REMOTE_FOLDER) }

    private fun remoteRootUrl(): HttpUrl = appendDirectories(baseUrl(), remotePathSegments())

    private fun remoteOwnDirUrl(): HttpUrl = appendDirectories(remoteRootUrl(), listOf(installationId()))

    private fun installationId(): String = InstallationId.read()

    private fun appendDirectories(
        base: HttpUrl,
        segments: List<String>,
    ): HttpUrl {
        var url = base.withTrailingSlash()
        for (segment in segments) {
            url = url.appendDirectory(segment)
        }
        return url
    }

    private fun HttpUrl.withTrailingSlash(): HttpUrl = if (encodedPath.endsWith("/")) {
        this
    } else {
        newBuilder().addPathSegment("").build()
    }

    private fun HttpUrl.appendDirectory(segment: String): HttpUrl = newBuilder().addPathSegment(segment).addPathSegment("").build()

    private fun appendRelativePath(
        base: HttpUrl,
        relativePath: String,
    ): HttpUrl {
        var url = base
        for (segment in relativePath.split('/')) {
            if (segment.isEmpty()) continue
            url = url.newBuilder().addPathSegment(segment).build()
        }
        return url
    }

    private fun newRequest(
        url: HttpUrl,
        method: String,
    ): Request.Builder = Request.Builder().url(url).method(method, null)

    fun testConnection(): Result<String> = runCatching {
        val baseUrl = baseUrl().withTrailingSlash()
        var lastError: String? = null

        for (method in listOf("PROPFIND", "OPTIONS", "GET")) {
            try {
                val request = newRequest(baseUrl, method).apply {
                    if (method == "PROPFIND") {
                        header("Depth", "0")
                    }
                }.build()
                client.newCall(request).execute().use { response ->
                    return@runCatching "OK (HTTP ${response.code})"
                }
            } catch (e: Exception) {
                lastError = e.message
            }
        }
        throw Exception(lastError ?: "Unknown error")
    }

    /**
     * Downloads every directory under the configured remote path into the local
     * `sync/` directory, keeping the remote relative structure.
     *
     * Nothing is deleted, neither locally nor remotely.
     */
    fun pullFromServer(): Result<Int> = runCatching {
        lock.withLock {
            val localRoot = syncRootDir().apply { mkdirs() }
            var count = 0
            downloadCollection(remoteRootUrl(), localRoot, 0) { count++ }
            count
        }
    }

    /**
     * Uploads this installation's sync directory to `<remote path>/<installation id>/`.
     */
    fun pushToServer(): Result<Int> = runCatching {
        lock.withLock {
            val ownDir = ownSyncDir()
            if (!ownDir.exists() || !ownDir.isDirectory) {
                throw IllegalStateException("Sync directory not found")
            }

            ensureRemoteDirectories(remotePathSegments() + installationId())
            val remoteBase = remoteOwnDirUrl()
            val ensuredDirs = hashSetOf<String>()

            var count = 0
            ownDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val relativePath = file.relativeTo(ownDir).invariantSeparatorsPath
                try {
                    val parentSegments = relativePath.split('/').dropLast(1)
                    if (parentSegments.isNotEmpty() &&
                        ensuredDirs.add(parentSegments.joinToString("/"))
                    ) {
                        ensureRemoteDirectories(
                            remotePathSegments() + installationId() + parentSegments,
                        )
                    }
                    uploadFile(file, appendRelativePath(remoteBase, relativePath))
                    count++
                } catch (e: Exception) {
                    Timber.e(e, "Failed to upload: $relativePath")
                }
            }

            count
        }
    }

    private fun ensureRemoteDirectories(segments: List<String>) {
        var current = baseUrl().withTrailingSlash()
        for (segment in segments) {
            current = current.appendDirectory(segment)
            if (!probeDir(current)) {
                createDir(current)
            }
        }
    }

    private fun probeDir(url: HttpUrl): Boolean = try {
        val request = newRequest(url, "PROPFIND").apply {
            header("Depth", "0")
        }.build()
        client.newCall(request).execute().use { it.isSuccessful }
    } catch (e: Exception) {
        Timber.d(e, "PROPFIND not supported for $url")
        false
    }

    private fun createDir(url: HttpUrl): Boolean {
        if (tryRequest("MKCOL", url)) return true
        Timber.w("Failed to create directory: $url")
        return false
    }

    private fun tryRequest(
        method: String,
        url: HttpUrl,
    ): Boolean = try {
        val request = newRequest(url, method).build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                Timber.i("$method $url -> HTTP ${response.code}")
                true
            } else {
                Timber.w("$method $url -> HTTP ${response.code}")
                false
            }
        }
    } catch (e: Exception) {
        Timber.e(e, "$method $url failed")
        false
    }

    private fun downloadCollection(
        url: HttpUrl,
        localDir: File,
        depth: Int,
        onFile: () -> Unit,
    ) {
        if (depth > MAX_DOWNLOAD_DEPTH) {
            Timber.w("Skip directory deeper than $MAX_DOWNLOAD_DEPTH: $url")
            return
        }
        for (item in listCollection(url)) {
            val childUrl = childUrl(url, item)
            if (item.isCollection) {
                val subDir = localDir.resolve(item.name)
                if (!subDir.isDirectory && !subDir.mkdirs()) {
                    Timber.w("Failed to create local directory: ${subDir.absolutePath}")
                    continue
                }
                downloadCollection(childUrl, subDir, depth + 1, onFile)
            } else {
                if (item.name == SETTINGS_BACKUP_FILENAME) {
                    Timber.d("Skip remote settings backup: $childUrl")
                    continue
                }
                if (downloadFile(childUrl, localDir.resolve(item.name))) {
                    onFile()
                }
            }
        }
    }

    private fun childUrl(
        parent: HttpUrl,
        item: DavItem,
    ): HttpUrl = parent.newBuilder()
        .addPathSegment(item.name)
        .apply { if (item.isCollection) addPathSegment("") }
        .build()

    private fun listCollection(url: HttpUrl): List<DavItem> = try {
        val request = newRequest(url, "PROPFIND").apply {
            header("Depth", "1")
        }.build()
        client.newCall(request).execute().use { response ->
            if (response.isSuccessful) {
                parsePropfind(response.body.string(), url)
            } else {
                Timber.w("PROPFIND $url -> HTTP ${response.code}")
                emptyList()
            }
        }
    } catch (e: Exception) {
        Timber.w(e, "PROPFIND failed for $url")
        emptyList()
    }

    private fun uploadFile(
        localFile: File,
        remoteUrl: HttpUrl,
    ) {
        val request = Request.Builder()
            .url(remoteUrl)
            .put(localFile.asRequestBody("application/octet-stream".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("Upload failed: HTTP ${response.code} for $remoteUrl")
            }
            Timber.i("Uploaded: $remoteUrl")
        }
    }

    private fun downloadFile(
        remoteUrl: HttpUrl,
        localFile: File,
    ): Boolean = try {
        val request = Request.Builder().url(remoteUrl).get().build()
        client.newCall(request).execute().use { response ->
            when {
                !response.isSuccessful -> {
                    Timber.e("Download failed: HTTP ${response.code} for $remoteUrl")
                    false
                }

                response.body.contentLength() > MAX_DOWNLOAD_FILE_SIZE -> {
                    Timber.w("Skip remote file larger than limit: $remoteUrl")
                    false
                }

                else -> {
                    localFile.parentFile?.mkdirs()
                    FileOutputStream(localFile).use { output ->
                        response.body.byteStream().copyTo(output)
                    }
                    Timber.i("Downloaded: $remoteUrl -> ${localFile.absolutePath}")
                    true
                }
            }
        }
    } catch (e: Exception) {
        Timber.e(e, "Download failed: $remoteUrl")
        false
    }

    private fun syncRootDir(): File = File(DataManager.userDataDir, "sync")

    private fun ownSyncDir(): File = syncRootDir().resolve(installationId())
}
