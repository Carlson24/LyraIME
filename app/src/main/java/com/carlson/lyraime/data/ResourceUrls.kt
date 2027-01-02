/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

object ResourceUrls {
    const val USER_AGENT = "Mozilla/5.0"

    // ---- Voice Model (punctuation always enabled) ----
    const val VOICE_MODEL_QNN_RELEASE_BASE =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models-qnn"

    fun buildQnnVoiceModelUrl(chunkMs: Int): String = "$VOICE_MODEL_QNN_RELEASE_BASE/sherpa-onnx-qnn-x-asr-streaming-zipformer-transducer-zh-en-punct-2026-06-05-chunk-size-${chunkMs}ms-android-aarch64.tar.bz2"

    /** CPU-only (fp32) variant of the same X-ASR streaming punct model. */
    const val VOICE_MODEL_CPU_RELEASE_BASE =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models"

    fun buildCpuVoiceModelUrl(chunkMs: Int): String = "$VOICE_MODEL_CPU_RELEASE_BASE/sherpa-onnx-x-asr-${chunkMs}ms-streaming-zipformer-transducer-zh-en-punct-2026-06-05.tar.bz2"

    // ---- GitHub Release API URLs ----
    private const val RELEASE_API_K2FSA_SHERPA_ONNX =
        "https://api.github.com/repos/k2-fsa/sherpa-onnx/releases/tags"

    const val VOICE_MODEL_QNN_RELEASE_API =
        "$RELEASE_API_K2FSA_SHERPA_ONNX/asr-models-qnn"

    const val VOICE_MODEL_CPU_RELEASE_API =
        "$RELEASE_API_K2FSA_SHERPA_ONNX/asr-models"

    // ---- QNN runtime libraries ----
    const val QNN_LIB_RELEASE_API =
        "https://api.github.com/repos/Carlson24/LyraIME/releases/tags/qnnlib"

    private val qnnLibVersionPattern = Regex("^\\d+(?:\\.\\d+)*$")

    private fun parseQnnLibVersion(name: String, variant: String): String? {
        val prefix = "lyraime-qnn-$variant-"
        if (!name.startsWith(prefix) || !name.endsWith(".zip")) return null
        val version = name.removePrefix(prefix).removeSuffix(".zip")
        return version.takeIf { qnnLibVersionPattern.matches(it) }
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.split('.').map { it.toLongOrNull() ?: 0L }
        val right = b.split('.').map { it.toLongOrNull() ?: 0L }
        for (i in 0 until maxOf(left.size, right.size)) {
            val result = (left.getOrNull(i) ?: 0L).compareTo(right.getOrNull(i) ?: 0L)
            if (result != 0) return result
        }
        return 0
    }

    /** Select the newest `lyraime-qnn-<variant>-<sdkVersion>.zip` release asset. */
    internal fun selectQnnLibAsset(
        variant: String,
        assets: Collection<GitHubAssetCache.AssetInfo>,
    ): GitHubAssetCache.AssetInfo? = assets
        .mapNotNull { asset ->
            parseQnnLibVersion(asset.name, variant)?.let { version -> asset to version }
        }.maxWithOrNull { (_, leftVersion), (_, rightVersion) ->
            compareVersions(leftVersion, rightVersion)
        }?.first

    suspend fun findQnnLibAsset(variant: String): GitHubAssetCache.AssetInfo? = selectQnnLibAsset(variant, GitHubAssetCache.getReleaseAssets(QNN_LIB_RELEASE_API).values)

    // ---- Grammar model (octagram) releases ----
    const val GRAMMAR_WANXIANG_RELEASE_API =
        "https://api.github.com/repos/amzxyz/rime-wanxiang-data/releases/tags/LTS"

    const val GRAMMAR_OCTAGRAM_RELEASE_API =
        "https://api.github.com/repos/lotem/rime-octagram-data/releases/latest"

    // ---- SHA256 / size cache (fetched from GitHub release API) ----
    object GitHubAssetCache {
        data class AssetInfo(
            val name: String,
            val downloadUrl: String,
            val sha256: String?,
            val size: Long,
        )

        private val cache = ConcurrentHashMap<String, String>()
        private val sizeCache = ConcurrentHashMap<String, Long>()
        private val client = OkHttpClient()

        private suspend fun fetchReleaseAssets(releaseApiUrl: String): List<AssetInfo> {
            val request = Request.Builder()
                .url(releaseApiUrl)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            val content = withContext(Dispatchers.IO) {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Timber.w("GitHubAssetCache: fetch failed ${response.code}")
                        return@withContext null
                    }
                    response.body.string()
                }
            } ?: return emptyList()
            val json = JSONObject(content)
            val assets = json.optJSONArray("assets") ?: return emptyList()
            val result = mutableListOf<AssetInfo>()
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val name = asset.optString("name", "")
                val url = asset.optString("browser_download_url", "")
                val digest = asset.optString("digest", "")
                val size = asset.optLong("size", 0L)
                val sha256 = digest.removePrefix("sha256:").takeIf { digest.startsWith("sha256:") }
                if (url.isNotEmpty() && sha256 != null) {
                    cache[url] = sha256
                }
                if (url.isNotEmpty() && size > 0) {
                    sizeCache[url] = size
                }
                if (name.isNotEmpty() && url.isNotEmpty()) {
                    result += AssetInfo(name, url, sha256, size)
                }
            }
            return result
        }

        /**
         * Fetch a release and return its assets keyed by asset name.
         *
         * This always hits the network so update checks see republished tags
         * (e.g. the moving `LTS` tag of the Wanxiang data repository).
         */
        suspend fun getReleaseAssets(releaseApiUrl: String): Map<String, AssetInfo> = fetchReleaseAssets(releaseApiUrl).associateBy { it.name }

        suspend fun getSha256(downloadUrl: String, releaseApiUrl: String): String? {
            cache[downloadUrl]?.let { return it }
            fetchReleaseAssets(releaseApiUrl)
            return cache[downloadUrl]
        }

        suspend fun getAssetSize(downloadUrl: String, releaseApiUrl: String): Long? {
            sizeCache[downloadUrl]?.let { return it }
            fetchReleaseAssets(releaseApiUrl)
            return sizeCache[downloadUrl]
        }

        suspend fun getAllKnownSha256s(vararg releaseApiUrls: String): List<String> {
            for (apiUrl in releaseApiUrls) {
                fetchReleaseAssets(apiUrl)
            }
            return cache.values.toList()
        }

        fun isCached(downloadUrl: String): Boolean = cache.containsKey(downloadUrl)
    }
}
