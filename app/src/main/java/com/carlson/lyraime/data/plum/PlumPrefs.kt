/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import android.content.Context

class PlumPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    var autoDeploy: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DEPLOY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_DEPLOY, value).apply()

    private companion object {
        const val PREF_NAME = "plum_prefs"
        const val KEY_AUTO_DEPLOY = "auto_deploy"
    }
}
