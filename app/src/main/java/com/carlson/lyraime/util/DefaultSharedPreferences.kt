/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.util

import android.content.Context
import android.content.SharedPreferences

/** Same name and mode as the removed `PreferenceManager.getDefaultSharedPreferences`. */
fun Context.defaultSharedPreferences(): SharedPreferences = getSharedPreferences("${packageName}_preferences", Context.MODE_PRIVATE)
