/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.git

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair

class SshKeyException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

class SshKeyPassphraseException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class SshKeyInfo(
    val type: String,
    val fingerprint: String,
    val encrypted: Boolean,
)

/**
 * Parses and validates SSH private keys with the same JSch implementation
 * used for the actual transport.
 */
object SshKeyUtils {
    fun inspect(
        privateKey: ByteArray,
        passphrase: ByteArray? = null,
        unlock: Boolean = false,
    ): SshKeyInfo {
        val keyPair = try {
            KeyPair.load(JSch(), privateKey, null)
        } catch (e: Exception) {
            throw SshKeyException("Unable to read SSH private key", e)
        }
        try {
            val encrypted = keyPair.isEncrypted
            if (encrypted && (unlock || passphrase?.isNotEmpty() == true)) {
                val decrypted = try {
                    keyPair.decrypt(passphrase ?: ByteArray(0))
                } catch (e: Exception) {
                    if (unlock) {
                        throw SshKeyPassphraseException("Unable to decrypt SSH private key", e)
                    }
                    false
                }
                if (!decrypted && unlock) {
                    throw SshKeyPassphraseException("Unable to decrypt SSH private key")
                }
            }
            val type = runCatching { keyPair.keyTypeString }
                .getOrNull()
                .orEmpty()
                .ifBlank { "SSH" }
            val fingerprint = runCatching { keyPair.fingerPrint }
                .getOrNull()
                .orEmpty()
            return SshKeyInfo(type, fingerprint, encrypted)
        } finally {
            keyPair.dispose()
        }
    }
}
