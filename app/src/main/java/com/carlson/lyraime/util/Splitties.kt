/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import android.content.Context
import android.util.TypedValue
import android.view.View
import androidx.annotation.AttrRes
import androidx.fragment.app.Fragment
import splitties.experimental.InternalSplittiesApi
import splitties.resources.withResolvedThemeAttribute

@OptIn(InternalSplittiesApi::class)
fun Context.styledFloat(
    @AttrRes attrRes: Int,
) = withResolvedThemeAttribute(attrRes) {
    when (type) {
        TypedValue.TYPE_FLOAT -> float
        else -> throw IllegalArgumentException("float attribute expected")
    }
}

@Suppress("NOTHING_TO_INLINE")
inline fun View.styledFloat(
    @AttrRes attrRes: Int,
) = context.styledFloat(attrRes)

@Suppress("NOTHING_TO_INLINE")
inline fun Fragment.styledFloat(
    @AttrRes attrRes: Int,
) = context!!.styledFloat(attrRes)
