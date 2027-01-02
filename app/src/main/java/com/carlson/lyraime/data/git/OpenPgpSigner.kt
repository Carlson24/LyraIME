/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.openpgp.PGPException
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureGenerator
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder
import org.eclipse.jgit.lib.GpgConfig
import org.eclipse.jgit.lib.GpgSignature
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.Signer
import org.eclipse.jgit.transport.CredentialsProvider
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.SecureRandom

/**
 * JGit [Signer] backed by an imported OpenPGP secret key.
 *
 * JGit asks for an ASCII-armored detached signature over the canonical commit
 * payload; the signature is written into the `gpgsig` header.
 */
class OpenPgpSigner(
    private val key: OpenPgpKey,
    private val passphrase: String?,
) : Signer {
    override fun sign(
        repository: Repository,
        config: GpgConfig,
        data: ByteArray,
        committer: PersonIdent,
        signingKey: String?,
        credentialsProvider: CredentialsProvider?,
    ): GpgSignature {
        val privateKey = key.privateKey(passphrase)
        return try {
            val generator = PGPSignatureGenerator(
                BcPGPContentSignerBuilder(key.keyAlgorithm, HashAlgorithmTags.SHA256)
                    .setSecureRandom(SecureRandom()),
                key.publicKey,
            )
            generator.init(PGPSignature.BINARY_DOCUMENT, privateKey)
            generator.update(data)
            val signature = generator.generate()
            val out = ByteArrayOutputStream()
            ArmoredOutputStream(out).use { armored ->
                signature.encode(armored)
            }
            GpgSignature(out.toByteArray())
        } catch (e: PGPException) {
            throw IOException("Unable to create OpenPGP signature", e)
        }
    }

    override fun canLocateSigningKey(
        repository: Repository,
        config: GpgConfig,
        committer: PersonIdent,
        signingKey: String?,
        credentialsProvider: CredentialsProvider?,
    ): Boolean = true
}
