/*
 * SPDX-FileCopyrightText: 2026 Rime community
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

    private fun rootDir(): File = File(appContext.filesDir, "qnn")

    private fun libDir(variant: String): File = File(rootDir(), variant)

    /** QNN runtime variant matching this device, or null when unsupported. */
    fun deviceVariant(): String? {
        if (!BuildConfig.QNN_SUPPORTED) return null
        if (Build.SUPPORTED_ABIS.firstOrNull() != "arm64-v8a") return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return QnnSocMatcher.variantForSoc(Build.SOC_MODEL)
    }

    fun isDeviceSupported(): Boolean = deviceVariant() != null

    private fun DspLibs.allFiles(): List<File> = listOf(stub, skel, htp, system, prepare)

    /**
     * Android 17 rejects System.load() of writable files for apps targeting API 37+.
     * Runtime libraries are immutable once installed, so clear all write bits and
     * verify the check that the platform loader performs.
     */
    private fun requireReadOnly(files: Collection<File>) {
        for (file in files) {
            if (file.canWrite()) {
                file.setReadOnly()
            }
            check(!file.canWrite()) {
                "QNN runtime library is still writable: ${file.absolutePath}"
            }
        }
    }

    private fun dspLibsInDir(
        variant: String,
        dir: File,
    ): DspLibs? {
        val version = variant.removePrefix("v")
        val libs =
            DspLibs(
                stub = File(dir, "libQnnHtpV${version}Stub.so"),
                skel = File(dir, "libQnnHtpV${version}Skel.so"),
                htp = File(dir, "libQnnHtp.so"),
                system = File(dir, "libQnnSystem.so"),
                prepare = File(dir, "libQnnHtpPrepare.so"),
            )
        val files = listOf(libs.stub, libs.skel, libs.htp, libs.system, libs.prepare)
        return libs.takeIf { files.all { it.isFile } }
    }

    fun getLibs(): DspLibs? {
        val variant = deviceVariant() ?: return null
        return dspLibsInDir(variant, libDir(variant))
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
            val tempDir = File(rootDir(), ".tmp-$variant")
            try {
                val asset =
                    ResourceUrls.findQnnLibAsset(variant)
                        ?: error("No QNN runtime asset for $variant in qnnlib release")
                val expectedSha256 = asset.sha256 ?: error("QNN runtime asset has no SHA256 digest")

                withContext(Dispatchers.IO) {
                    rootDir().mkdirs()
                    tempDir.deleteRecursively()
                    cleanupArchive(archive)
                    FileDownloader.download(
                        url = asset.downloadUrl,
                        destFile = archive,
                        expectedSha256 = expectedSha256,
                        onProgress = onProgress,
                        isCancelled = isCancelled,
                    )
                    extractZip(archive, tempDir)
                }

                val tempLibs =
                    dspLibsInDir(variant, tempDir)
                        ?: error("Downloaded QNN runtime package for $variant is incomplete")
                requireReadOnly(tempLibs.allFiles())

                val finalDir = libDir(variant)
                val backupDir = File(rootDir(), ".backup-$variant")
                backupDir.deleteRecursively()
                if (finalDir.exists() && !finalDir.renameTo(backupDir)) {
                    error("Failed to back up existing QNN runtime for $variant")
                }
                if (!tempDir.renameTo(finalDir)) {
                    backupDir.renameTo(finalDir)
                    error("Failed to move QNN runtime into place for $variant")
                }
                backupDir.deleteRecursively()

                val libs = dspLibsInDir(variant, finalDir)
                    ?: error("Installed QNN runtime for $variant is incomplete")
                requireReadOnly(libs.allFiles())
                Timber.i("QNN runtime $variant ${if (force) "reinstalled" else "installed"}")
                libs
            } catch (e: CancellationException) {
                tempDir.deleteRecursively()
                throw e
            } catch (e: Throwable) {
                tempDir.deleteRecursively()
                Timber.e(e, "Failed to install QNN runtime for $variant")
                null
            } finally {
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
        requireReadOnly(dsp.allFiles())
        System.load(dsp.stub.absolutePath)
        System.load(dsp.htp.absolutePath)
        System.load(dsp.system.absolutePath)
        System.load(dsp.prepare.absolutePath)
    }
}
