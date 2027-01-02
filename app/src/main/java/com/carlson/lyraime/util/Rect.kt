/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.util

import android.graphics.RectF

inline fun RectF.any(predicate: (Float) -> Boolean): Boolean = predicate(left) || predicate(top) || predicate(right) || predicate(bottom)
