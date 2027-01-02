/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import android.util.Base64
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
    val publicKey: String,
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
            val publicKey = runCatching {
                val blob = keyPair.publicKeyBlob ?: return@runCatching ""
                val encoded = Base64.encodeToString(blob, Base64.NO_WRAP)
                val comment = keyPair.publicKeyComment?.takeIf { it.isNotBlank() }
                if (comment == null) "$type $encoded" else "$type $encoded $comment"
            }.getOrDefault("")
            return SshKeyInfo(type, fingerprint, encrypted, publicKey)
        } finally {
            keyPair.dispose()
        }
    }
}
