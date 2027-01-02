/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags
import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPPrivateKey
import org.bouncycastle.openpgp.PGPPublicKey
import org.bouncycastle.openpgp.PGPSecretKey
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSecretKeyRingCollection
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.operator.bc.BcKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyDecryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Locale

class OpenPgpException(message: String, cause: Throwable? = null) : Exception(message, cause)

class OpenPgpPassphraseException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * An imported OpenPGP signing key.
 *
 * Parsing and signing use the BouncyCastle lightweight API so that no JCA
 * provider registration is needed on Android.
 */
class OpenPgpKey private constructor(
    private val ring: PGPSecretKeyRing,
    private val secretKey: PGPSecretKey,
    val fingerprint: String,
    val userId: String?,
    val algorithm: String,
) {
    val displayFingerprint: String
        get() = fingerprint.chunked(4).joinToString(" ")

    /**
     * ASCII-armored public certificate (primary key, UIDs and subkeys),
     * suitable for uploading to GitHub or GitLab.
     */
    fun publicKeyArmored(): String {
        val out = ByteArrayOutputStream()
        ArmoredOutputStream(out).use { armored ->
            ring.toCertificate().encode(armored)
        }
        return out.toString(Charsets.US_ASCII.name())
    }

    /**
     * ASCII-armored secret key, used to normalize imported keys before they
     * are persisted (the source file may be binary or armored).
     */
    fun secretKeyArmored(): String {
        val out = ByteArrayOutputStream()
        ArmoredOutputStream(out).use { armored ->
            ring.encode(armored)
        }
        return out.toString(Charsets.US_ASCII.name())
    }

    fun signer(passphrase: String? = null): OpenPgpSigner = OpenPgpSigner(this, passphrase)

    fun privateKey(passphrase: String?): PGPPrivateKey {
        val passphraseChars = passphrase?.toCharArray() ?: CharArray(0)
        try {
            val decryptor = BcPBESecretKeyDecryptorBuilder(BcPGPDigestCalculatorProvider())
                .build(passphraseChars)
            return secretKey.extractPrivateKey(decryptor)
        } catch (e: PGPException) {
            throw OpenPgpPassphraseException("Unable to decrypt OpenPGP private key", e)
        } finally {
            passphraseChars.fill('\u0000')
        }
    }

    internal val keyAlgorithm: Int
        get() = secretKey.publicKey.algorithm

    internal val publicKey: PGPPublicKey
        get() = secretKey.publicKey

    companion object {
        fun parse(input: ByteArray): OpenPgpKey {
            try {
                PGPUtil.getDecoderStream(ByteArrayInputStream(input)).use { decoder ->
                    val collection = PGPSecretKeyRingCollection(decoder, BcKeyFingerprintCalculator())
                    val rings = collection.keyRings
                    while (rings.hasNext()) {
                        val ring = rings.next()
                        val keys = ring.secretKeys
                        while (keys.hasNext()) {
                            val key = keys.next()
                            if (key.isSigningKey && !key.isPrivateKeyEmpty) {
                                return from(ring, key)
                            }
                        }
                    }
                }
            } catch (e: OpenPgpException) {
                throw e
            } catch (e: PGPException) {
                throw OpenPgpException("Unable to parse OpenPGP private key", e)
            } catch (e: IOException) {
                throw OpenPgpException("Unable to parse OpenPGP private key", e)
            } catch (e: RuntimeException) {
                throw OpenPgpException("Unable to parse OpenPGP private key", e)
            }
            throw OpenPgpException("No OpenPGP signing key found")
        }

        private fun from(
            ring: PGPSecretKeyRing,
            key: PGPSecretKey,
        ): OpenPgpKey {
            val publicKey = key.publicKey
            return OpenPgpKey(
                ring = ring,
                secretKey = key,
                fingerprint = publicKey.fingerprint.toHex(),
                userId = runCatching {
                    ring.publicKey.userIDs.asSequence().firstOrNull()
                }.getOrNull(),
                algorithm = algorithmName(publicKey.algorithm),
            )
        }

        private fun ByteArray.toHex(): String = joinToString("") { "%02X".format(it) }

        @Suppress("DEPRECATION")
        private fun algorithmName(algorithm: Int): String = when (algorithm) {
            PublicKeyAlgorithmTags.RSA_GENERAL,
            PublicKeyAlgorithmTags.RSA_ENCRYPT,
            PublicKeyAlgorithmTags.RSA_SIGN,
            -> "RSA"

            PublicKeyAlgorithmTags.DSA -> "DSA"

            PublicKeyAlgorithmTags.ECDSA -> "ECDSA"

            PublicKeyAlgorithmTags.ECDH -> "ECDH"

            PublicKeyAlgorithmTags.EDDSA,
            PublicKeyAlgorithmTags.EDDSA_LEGACY,
            -> "EdDSA"

            PublicKeyAlgorithmTags.Ed25519 -> "Ed25519"

            PublicKeyAlgorithmTags.Ed448 -> "Ed448"

            PublicKeyAlgorithmTags.X25519 -> "X25519"

            PublicKeyAlgorithmTags.X448 -> "X448"

            else -> String.format(Locale.US, "Algorithm %d", algorithm)
        }
    }
}
