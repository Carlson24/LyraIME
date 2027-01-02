/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.link

import android.os.Build
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.data.ResourceUrls
import com.carlson.lyraime.util.FileDownloader
import com.carlson.lyraime.util.appContext
import com.carlson.lyraime.util.extractZip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

object QnnDspManager {
    data class DspLibs(
        val stub: File,
        val skel: File,
        val htp: File,
        val system: File,
        val prepare: File,
    )

    private val installMutex = Mutex()
    private val storeLock = Any()

    private fun rootDir(): File = File(appContext.filesDir, "qnn")

    private fun workDir(): File = File(appContext.cacheDir, "qnn-work")

    private fun storeFor(variant: String): QnnRuntimeStore = QnnRuntimeStore(variant, rootDir(), workDir())

    private fun QnnRuntimeStore.Libs.toDspLibs(): DspLibs = DspLibs(
        stub = stub,
        skel = skel,
        htp = htp,
        system = system,
        prepare = prepare,
    )

    private fun DspLibs.allFiles(): List<File> = listOf(stub, skel, htp, system, prepare)

    /** QNN runtime variant matching this device, or null when unsupported. */
    fun deviceVariant(): String? {
        if (!BuildConfig.QNN_SUPPORTED) return null
        if (Build.SUPPORTED_ABIS.firstOrNull() != "arm64-v8a") return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return QnnSocMatcher.variantForSoc(Build.SOC_MODEL)
    }

    fun isDeviceSupported(): Boolean = deviceVariant() != null

    fun getLibs(): DspLibs? {
        val variant = deviceVariant() ?: return null
        return synchronized(storeLock) {
            storeFor(variant).getInstalledLibs()?.toDspLibs()
        }
    }

    fun isInstalled(): Boolean = getLibs() != null

    /** True when runtime libraries are downloaded and ready for this device. */
    fun isReady(): Boolean = isDeviceSupported() && isInstalled()

    /**
     * Download and install the QNN runtime package for the current device from
     * the `qnnlib` GitHub Release. Must only be called from explicit user action.
     */
    suspend fun downloadAndInstall(
        onProgress: ((Float, Long, Long) -> Unit)? = null,
        isCancelled: () -> Boolean = { false },
        force: Boolean = false,
    ): DspLibs? {
        val variant = deviceVariant() ?: return null
        return installMutex.withLock {
            if (!force) {
                getLibs()?.let { return@withLock it }
            }

            val archive = File(appContext.cacheDir, "qnn-runtime-$variant.zip")
            val stageDir = File(workDir(), "stage")
            val store = storeFor(variant)
            try {
                val asset =
                    ResourceUrls.findQnnLibAsset(variant)
                        ?: error("No QNN runtime asset for $variant in qnnlib release")
                val expectedSha256 = asset.sha256 ?: error("QNN runtime asset has no SHA256 digest")

                withContext(Dispatchers.IO) {
                    stageDir.deleteRecursively()
                    cleanupArchive(archive)
                    FileDownloader.download(
                        url = asset.downloadUrl,
                        destFile = archive,
                        expectedSha256 = expectedSha256,
                        onProgress = onProgress,
                        isCancelled = isCancelled,
                    )
                    extractZip(archive, stageDir)
                }

                val libs =
                    synchronized(storeLock) {
                        store.installFrom(stageDir)
                    }
                Timber.i("QNN runtime $variant ${if (force) "reinstalled" else "installed"}")
                libs.toDspLibs()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Timber.e(e, "Failed to install QNN runtime for $variant")
                null
            } finally {
                stageDir.deleteRecursively()
                cleanupArchive(archive)
            }
        }
    }

    private fun cleanupArchive(archive: File) {
        val parent = archive.parentFile ?: return
        archive.delete()
        parent.listFiles()
            ?.filter { it.name.startsWith("${archive.name}.part") }
            ?.forEach { it.delete() }
    }

    fun loadDsp(dsp: DspLibs) {
        // Also migrates installations created before files were made read-only.
        requireQnnFilesReadOnly(dsp.allFiles())
        System.load(dsp.stub.absolutePath)
        System.load(dsp.htp.absolutePath)
        System.load(dsp.system.absolutePath)
        System.load(dsp.prepare.absolutePath)
    }
}
