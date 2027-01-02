/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.bouncycastle.bcpg.ArmoredOutputStream
import org.bouncycastle.bcpg.HashAlgorithmTags
import org.bouncycastle.bcpg.PublicKeyAlgorithmTags
import org.bouncycastle.bcpg.SymmetricKeyAlgorithmTags
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openpgp.PGPObjectFactory
import org.bouncycastle.openpgp.PGPSecretKey
import org.bouncycastle.openpgp.PGPSecretKeyRing
import org.bouncycastle.openpgp.PGPSignature
import org.bouncycastle.openpgp.PGPSignatureList
import org.bouncycastle.openpgp.PGPUtil
import org.bouncycastle.openpgp.operator.bc.BcKeyFingerprintCalculator
import org.bouncycastle.openpgp.operator.bc.BcPBESecretKeyEncryptorBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPContentSignerBuilder
import org.bouncycastle.openpgp.operator.bc.BcPGPContentVerifierBuilderProvider
import org.bouncycastle.openpgp.operator.bc.BcPGPDigestCalculatorProvider
import org.bouncycastle.openpgp.operator.jcajce.JcaPGPKeyPair
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.GpgConfig
import org.eclipse.jgit.lib.GpgSignature
import org.eclipse.jgit.lib.ObjectId
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.lib.Signer
import org.eclipse.jgit.transport.CredentialsProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.Security
import java.util.Date

class OpenPgpSigningTest :
    StringSpec({
        beforeSpec {
            if (Security.getProvider("BC") == null) {
                Security.addProvider(BouncyCastleProvider())
            }
        }

        "sign a commit with an RSA key and verify the signature" {
            val armored = generateKey("RSA")
            signAndVerify(armored, null)
        }

        "sign a commit with an Ed25519 key and verify the signature" {
            val armored = generateKey("Ed25519")
            signAndVerify(armored, null)
        }

        "encrypted key needs the correct passphrase" {
            val armored = generateKey("RSA", "secret")
            val key = OpenPgpKey.parse(armored.toByteArray(StandardCharsets.US_ASCII))
            shouldThrow<OpenPgpPassphraseException> {
                key.privateKey("wrong")
            }
            signAndVerify(armored, "secret")
        }

        "binary secret key can be imported" {
            val armored = generateKey("RSA")
            val decoder = PGPUtil.getDecoderStream(
                ByteArrayInputStream(armored.toByteArray(StandardCharsets.US_ASCII)),
            )
            val binary = PGPSecretKeyRing(decoder, BcKeyFingerprintCalculator()).encoded
            val parsed = OpenPgpKey.parse(binary)
            parsed.algorithm shouldBe "RSA"
            parsed.fingerprint.length shouldBe 40
            parsed.publicKeyArmored() shouldContain "BEGIN PGP PUBLIC KEY BLOCK"
            parsed.secretKeyArmored() shouldContain "BEGIN PGP PRIVATE KEY BLOCK"
        }

        "commit without a signer has no gpgsig header" {
            val dir = Files.createTempDirectory("lyra-openpgp-plain").toFile()
            try {
                GitManager.init(dir, "master", null)
                File(dir, "a.txt").writeText("hello\n")
                GitManager.stage(dir, listOf("a.txt"))
                val commit = GitManager.commit(dir, "unsigned", "Test User", "test@example.com")
                val raw = rawCommit(dir, commit.id)
                raw shouldNotContain "gpgsig"
            } finally {
                dir.deleteRecursively()
            }
        }
    })

private fun signAndVerify(
    armoredKey: String,
    passphrase: String?,
) {
    val dir = Files.createTempDirectory("lyra-openpgp-sign").toFile()
    try {
        GitManager.init(dir, "master", null)
        File(dir, "a.txt").writeText("hello\n")
        GitManager.stage(dir, listOf("a.txt"))

        val key = OpenPgpKey.parse(armoredKey.toByteArray(StandardCharsets.US_ASCII))
        val recorder = RecordingSigner(key.signer(passphrase))
        val commit = GitManager.commit(
            dir,
            "signed",
            "Test User",
            "test@example.com",
            recorder,
        )

        val raw = rawCommit(dir, commit.id)
        raw shouldContain "gpgsig"
        val payload = recorder.payload ?: error("signer was not called")
        val signature = parseSignature(extractArmoredSignature(raw))
        signature.init(BcPGPContentVerifierBuilderProvider(), key.publicKey)
        signature.update(payload)
        signature.verify() shouldBe true
    } finally {
        dir.deleteRecursively()
    }
}

private fun generateKey(
    algorithm: String,
    passphrase: String? = null,
): String {
    val generator = KeyPairGenerator.getInstance(algorithm, "BC")
    if (algorithm == "RSA") generator.initialize(2048)
    val keyPair = generator.generateKeyPair()
    val pgpAlgorithm = if (algorithm == "RSA") {
        PublicKeyAlgorithmTags.RSA_GENERAL
    } else {
        PublicKeyAlgorithmTags.EDDSA_LEGACY
    }
    val pgpKeyPair = JcaPGPKeyPair(4, pgpAlgorithm, keyPair, Date())
    val digestCalculator = BcPGPDigestCalculatorProvider().get(HashAlgorithmTags.SHA1)
    val encryptor = passphrase?.let {
        BcPBESecretKeyEncryptorBuilder(
            SymmetricKeyAlgorithmTags.AES_256,
            digestCalculator,
        ).setSecureRandom(SecureRandom()).build(it.toCharArray())
    }
    val secretKey = PGPSecretKey(
        PGPSignature.DEFAULT_CERTIFICATION,
        pgpKeyPair,
        "Test User <test@example.com>",
        digestCalculator,
        null,
        null,
        BcPGPContentSignerBuilder(
            pgpAlgorithm,
            HashAlgorithmTags.SHA256,
        ).setSecureRandom(SecureRandom()),
        encryptor,
    )
    val ring = PGPSecretKeyRing(listOf(secretKey))
    val out = ByteArrayOutputStream()
    ArmoredOutputStream(out).use { ring.encode(it) }
    return out.toString(StandardCharsets.US_ASCII.name())
}

private fun rawCommit(
    dir: File,
    commitId: String,
): String = Git.open(dir).use { git ->
    val loader = git.repository.open(ObjectId.fromString(commitId))
    String(loader.bytes, StandardCharsets.US_ASCII)
}

private fun extractArmoredSignature(raw: String): String {
    val lines = raw.split('\n')
    val start = lines.indexOfFirst { it.startsWith("gpgsig ") }
    check(start >= 0) { "gpgsig header not found" }
    val signature = mutableListOf(lines[start].removePrefix("gpgsig "))
    for (index in start + 1 until lines.size) {
        val line = lines[index]
        if (!line.startsWith(" ")) break
        signature += line.substring(1)
    }
    return signature.joinToString("\n")
}

private fun parseSignature(armored: String): PGPSignature {
    val decoder = PGPUtil.getDecoderStream(
        ByteArrayInputStream(armored.toByteArray(StandardCharsets.US_ASCII)),
    )
    val factory = PGPObjectFactory(decoder, BcKeyFingerprintCalculator())
    return when (val obj = factory.nextObject()) {
        is PGPSignature -> obj
        is PGPSignatureList -> obj[0]
        else -> error("Unexpected OpenPGP object: ${obj?.javaClass}")
    }
}

private class RecordingSigner(
    private val delegate: Signer,
) : Signer {
    var payload: ByteArray? = null
        private set

    override fun sign(
        repository: Repository,
        config: GpgConfig,
        data: ByteArray,
        committer: PersonIdent,
        signingKey: String?,
        credentialsProvider: CredentialsProvider?,
    ): GpgSignature {
        payload = data
        return delegate.sign(repository, config, data, committer, signingKey, credentialsProvider)
    }

    override fun canLocateSigningKey(
        repository: Repository,
        config: GpgConfig,
        committer: PersonIdent,
        signingKey: String?,
        credentialsProvider: CredentialsProvider?,
    ): Boolean = delegate.canLocateSigningKey(repository, config, committer, signingKey, credentialsProvider)
}
