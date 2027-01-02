/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import timber.log.Timber
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores Git credentials encrypted with a key kept in the Android Keystore.
 * Secrets are never written to disk in plain text.
 */
class GitCredentialStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun saveHttps(
        host: String,
        username: String,
        password: String,
    ) {
        val key = hostKey(host)
        prefs.edit()
            .putString("$key.user", encrypt(username))
            .putString("$key.pass", encrypt(password))
            .apply()
    }

    fun loadHttps(host: String): GitCredentials? {
        val key = hostKey(host)
        val username = prefs.getString("$key.user", null)?.let(::decrypt) ?: return null
        val password = prefs.getString("$key.pass", null)?.let(::decrypt) ?: return null
        return GitCredentials(username, password)
    }

    fun removeHttps(host: String) {
        val key = hostKey(host)
        prefs.edit()
            .remove("$key.user")
            .remove("$key.pass")
            .apply()
    }

    fun saveSshKey(privateKey: ByteArray) {
        val encoded = Base64.encodeToString(privateKey, Base64.NO_WRAP)
        prefs.edit().putString(KEY_SSH_KEY, encrypt(encoded)).apply()
    }

    fun loadSshKey(): ByteArray? {
        val encoded = prefs.getString(KEY_SSH_KEY, null)?.let(::decrypt) ?: return null
        return runCatching {
            Base64.decode(encoded, Base64.NO_WRAP)
        }.onFailure {
            Timber.w(it, "Failed to decode SSH private key")
        }.getOrNull()
    }

    fun hasSshKey(): Boolean = prefs.contains(KEY_SSH_KEY)

    fun saveSshPassphrase(passphrase: String) {
        prefs.edit().putString(KEY_SSH_PASSPHRASE, encrypt(passphrase)).apply()
    }

    fun loadSshPassphrase(): String? = prefs.getString(KEY_SSH_PASSPHRASE, null)?.let(::decrypt)

    fun loadLegacySshPassphrase(keyUri: String): String? = prefs.getString(sshKey(sshKeyName(keyUri)), null)?.let(::decrypt)

    fun removeSshKey() {
        prefs.edit()
            .remove(KEY_SSH_KEY)
            .remove(KEY_SSH_PASSPHRASE)
            .apply()
    }

    fun saveOpenPgpKey(armored: String) {
        prefs.edit().putString(KEY_OPENPGP_KEY, encrypt(armored)).apply()
    }

    fun loadOpenPgpKey(): String? = prefs.getString(KEY_OPENPGP_KEY, null)?.let(::decrypt)

    fun saveOpenPgpPassphrase(passphrase: String) {
        prefs.edit().putString(KEY_OPENPGP_PASSPHRASE, encrypt(passphrase)).apply()
    }

    fun loadOpenPgpPassphrase(): String? = prefs.getString(KEY_OPENPGP_PASSPHRASE, null)?.let(::decrypt)

    fun removeOpenPgpKey() {
        prefs.edit()
            .remove(KEY_OPENPGP_KEY)
            .remove(KEY_OPENPGP_PASSPHRASE)
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun hostKey(host: String): String = "https.${sha256(host)}"

    private fun sshKey(name: String): String = "ssh.$name"

    private fun sshKeyName(keyUri: String): String = sha256(keyUri)

    private fun encrypt(value: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val payload = cipher.iv + cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(payload, Base64.NO_WRAP)
    }.onFailure {
        Timber.w(it, "Failed to encrypt Git credential")
    }.getOrNull()

    private fun decrypt(value: String): String? = runCatching {
        val payload = Base64.decode(value, Base64.NO_WRAP)
        if (payload.size <= IV_LENGTH) return null
        val iv = payload.copyOfRange(0, IV_LENGTH)
        val body = payload.copyOfRange(IV_LENGTH, payload.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(body), Charsets.UTF_8)
    }.onFailure {
        Timber.w(it, "Failed to decrypt Git credential")
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

    companion object {
        private const val PREF_NAME = "git_credentials"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "lyraime.git.credentials"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_LENGTH = 12
        private const val KEY_SSH_KEY = "ssh.key"
        private const val KEY_SSH_PASSPHRASE = "ssh.passphrase"
        private const val KEY_OPENPGP_KEY = "openpgp.key"
        private const val KEY_OPENPGP_PASSPHRASE = "openpgp.passphrase"
    }
}
