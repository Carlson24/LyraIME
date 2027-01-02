/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import android.content.Context
import android.os.Build

class GitPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var repoPath: String
        get() = prefs.getString(KEY_REPO_PATH, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_REPO_PATH, value).apply()

    var authorName: String
        get() = prefs.getString(KEY_AUTHOR_NAME, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AUTHOR_NAME, value).apply()

    var authorEmail: String
        get() = prefs.getString(KEY_AUTHOR_EMAIL, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_AUTHOR_EMAIL, value).apply()

    var autoDeploy: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DEPLOY, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DEPLOY, value).apply()

    var rememberCredentials: Boolean
        get() = prefs.getBoolean(KEY_REMEMBER_CREDENTIALS, true)
        set(value) = prefs.edit().putBoolean(KEY_REMEMBER_CREDENTIALS, value).apply()

    /**
     * Legacy location of the SSH private key. New imports are copied into
     * [GitCredentialStore]; this is only kept for a one-time migration.
     */
    var sshKeyUri: String
        get() = prefs.getString(KEY_SSH_KEY_URI, "").orEmpty()
        set(value) = prefs.edit().putString(KEY_SSH_KEY_URI, value).apply()

    val defaultAuthorName: String
        get() = authorName.ifBlank { Build.MODEL?.takeIf { it.isNotBlank() } ?: "LyraIME" }

    val defaultAuthorEmail: String
        get() = authorEmail.ifBlank { "lyraime@localhost" }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREF_NAME = "git_prefs"
        private const val KEY_REPO_PATH = "repo_path"
        private const val KEY_AUTHOR_NAME = "author_name"
        private const val KEY_AUTHOR_EMAIL = "author_email"
        private const val KEY_AUTO_DEPLOY = "auto_deploy"
        private const val KEY_REMEMBER_CREDENTIALS = "remember_credentials"
        private const val KEY_SSH_KEY_URI = "ssh_key_uri"
    }
}
