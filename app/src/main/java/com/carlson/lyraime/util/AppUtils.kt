/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import android.content.Context
import android.content.Intent
import android.util.SparseArray
import android.view.KeyEvent
import com.carlson.lyraime.ui.main.ClipEditActivity
import com.carlson.lyraime.ui.main.ClipSearchActivity
import com.carlson.lyraime.ui.main.LogActivity
import com.carlson.lyraime.ui.main.MainActivity
import com.carlson.lyraime.ui.main.NavigationRoute
import timber.log.Timber

object AppUtils {
    private val applicationLaunchKeyCategories =
        SparseArray<String>().apply {
            append(KeyEvent.KEYCODE_EXPLORER, Intent.CATEGORY_APP_BROWSER)
            append(KeyEvent.KEYCODE_ENVELOPE, Intent.CATEGORY_APP_EMAIL)
            append(KeyEvent.KEYCODE_CONTACTS, Intent.CATEGORY_APP_CONTACTS)
            append(KeyEvent.KEYCODE_CALENDAR, Intent.CATEGORY_APP_CALENDAR)
            append(KeyEvent.KEYCODE_MUSIC, Intent.CATEGORY_APP_MUSIC)
            append(KeyEvent.KEYCODE_CALCULATOR, Intent.CATEGORY_APP_CALCULATOR)
        }

    fun launchKeyCategory(
        context: Context,
        keyCode: Int,
    ): Boolean = applicationLaunchKeyCategories[keyCode]?.let {
        Timber.d("launchKeyCategory: $it")
        try {
            context.startActivity(
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, it).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_HISTORY)
                },
            )
            true
        } catch (_: Exception) {
            false
        }
    } ?: false

    fun launchMainActivity(context: Context) {
        context.startActivity<MainActivity> {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        }
    }

    private fun launchMainToDest(
        context: Context,
        route: NavigationRoute,
    ) {
        context.startActivity<MainActivity> {
            action = Intent.ACTION_RUN
            putExtra(MainActivity.EXTRA_SETTINGS_ROUTE, route)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        }
    }

    fun launchMainToSchemaList(context: Context) = launchMainToDest(context, NavigationRoute.SchemaList)

    fun launchMainToKeyboard(context: Context) = launchMainToDest(context, NavigationRoute.VirtualKeyboard)

    fun launchLogActivity(context: Context) {
        context.startActivity<LogActivity>()
    }

    fun launchClipEdit(
        context: Context,
        id: Int,
    ) {
        context.startActivity<ClipEditActivity> {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(ClipEditActivity.BEAN_ID, id)
        }
    }

    fun launchClipSearch(context: Context) {
        context.startActivity<ClipSearchActivity> {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
