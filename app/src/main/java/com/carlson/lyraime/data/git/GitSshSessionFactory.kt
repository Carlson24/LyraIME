/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.UserInfo
import org.eclipse.jgit.transport.ssh.jsch.JschConfigSessionFactory
import org.eclipse.jgit.transport.ssh.jsch.OpenSshConfig
import timber.log.Timber
import java.io.File

/**
 * JGit SSH factory backed by the maintained JSch fork.
 *
 * @param privateKey OpenSSH/PEM private key bytes. Null for HTTPS-only usage.
 * @param passphrase private key passphrase. Null for unencrypted keys.
 * @param knownHostsFile app-private known_hosts file.
 * @param confirmHostKey called on the transport thread when a host key needs
 *        confirmation. Implementations must block until the user answers.
 */
class GitSshSessionFactory(
    private val privateKey: ByteArray?,
    private val passphrase: ByteArray?,
    private val knownHostsFile: File,
    private val confirmHostKey: (String) -> Boolean,
) : JschConfigSessionFactory() {
    override fun configureJSch(jsch: JSch) {
        try {
            if (!knownHostsFile.exists()) {
                knownHostsFile.parentFile?.mkdirs()
                knownHostsFile.createNewFile()
            }
            jsch.setKnownHosts(knownHostsFile.absolutePath)
        } catch (e: Exception) {
            Timber.w(e, "Failed to load known_hosts")
        }
        val key = privateKey ?: return
        try {
            jsch.addIdentity(
                "lyraime",
                key,
                null,
                passphrase ?: ByteArray(0),
            )
        } catch (e: Exception) {
            Timber.w(e, "Failed to load SSH private key")
            throw e
        }
    }

    override fun configure(
        host: OpenSshConfig.Host,
        session: Session,
    ) {
        session.setConfig("StrictHostKeyChecking", "ask")
        session.setConfig("PreferredAuthentications", "publickey")
        session.userInfo = object : UserInfo {
            override fun getPassphrase(): String? = null

            override fun getPassword(): String? = null

            override fun promptPassword(message: String?): Boolean = false

            override fun promptPassphrase(message: String?): Boolean = false

            override fun promptYesNo(message: String?): Boolean = confirmHostKey(message.orEmpty())

            override fun showMessage(message: String?) {
                Timber.d("SSH: $message")
            }
        }
    }

    companion object {
        fun defaultKnownHostsFile(filesDir: File): File = File(File(filesDir, "git"), "known_hosts")
    }
}
