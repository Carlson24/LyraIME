/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import com.jcraft.jsch.JSch
import com.jcraft.jsch.KeyPair
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.bouncycastle.crypto.generators.Ed25519KeyPairGenerator
import org.bouncycastle.crypto.params.Ed25519KeyGenerationParameters
import org.bouncycastle.crypto.util.OpenSSHPrivateKeyUtil
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Base64

class SshKeyUtilsTest :
    StringSpec({
        "inspect unencrypted Ed25519 key" {
            val bytes = generateEd25519Key()
            val info = SshKeyUtils.inspect(bytes)
            info.type.isNotBlank() shouldBe true
            info.fingerprint shouldContain "SHA256:"
            info.encrypted shouldBe false
            SshKeyUtils.inspect(bytes, unlock = true).fingerprint shouldBe info.fingerprint
        }

        "inspect RSA key" {
            val bytes = generateKey(KeyPair.RSA)
            val info = SshKeyUtils.inspect(bytes)
            info.type.isNotBlank() shouldBe true
            info.fingerprint shouldContain "SHA256:"
            info.encrypted shouldBe false
        }

        "encrypted key needs the correct passphrase" {
            val passphrase = "secret"
            val bytes = generateKey(KeyPair.RSA, passphrase.toByteArray())
            val info = SshKeyUtils.inspect(bytes)
            info.encrypted shouldBe true

            shouldThrow<SshKeyPassphraseException> {
                SshKeyUtils.inspect(bytes, "wrong".toByteArray(), unlock = true)
            }
            val unlocked = SshKeyUtils.inspect(bytes, passphrase.toByteArray(), unlock = true)
            unlocked.encrypted shouldBe true
            unlocked.fingerprint shouldContain "SHA256:"
        }

        "invalid data is rejected" {
            shouldThrow<SshKeyException> {
                SshKeyUtils.inspect("not a private key".toByteArray())
            }
        }
    })

private fun generateKey(
    type: Int,
    passphrase: ByteArray? = null,
): ByteArray {
    val keyPair = KeyPair.genKeyPair(JSch(), type, 2048)
    try {
        val out = ByteArrayOutputStream()
        if (passphrase == null) {
            keyPair.writePrivateKey(out)
        } else {
            keyPair.writePrivateKey(out, passphrase)
        }
        return out.toByteArray()
    } finally {
        keyPair.dispose()
    }
}

private fun generateEd25519Key(): ByteArray {
    val generator = Ed25519KeyPairGenerator()
    generator.init(Ed25519KeyGenerationParameters(SecureRandom()))
    val keyPair = generator.generateKeyPair()
    val blob = OpenSSHPrivateKeyUtil.encodePrivateKey(keyPair.private)
    val encoded = Base64.getEncoder().encodeToString(blob)
    return buildString {
        appendLine("-----BEGIN OPENSSH PRIVATE KEY-----")
        encoded.chunked(70).forEach { appendLine(it) }
        appendLine("-----END OPENSSH PRIVATE KEY-----")
    }.toByteArray()
}
