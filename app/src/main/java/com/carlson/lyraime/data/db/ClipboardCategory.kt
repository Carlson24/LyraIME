/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.db

import androidx.annotation.StringRes
import com.carlson.lyraime.R

enum class ClipboardCategory(@field:StringRes val titleRes: Int) {
    All(R.string.clipboard_category_all),
    Favorites(R.string.clipboard_category_favorites),
    Local(R.string.clipboard_category_local),
    Media(R.string.clipboard_category_media),
    Remote(R.string.clipboard_category_remote),
}
