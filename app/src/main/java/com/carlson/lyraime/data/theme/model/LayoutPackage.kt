/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme.model

import kotlinx.serialization.Serializable

/**
 * Keys/layout definitions loaded independently from the visual theme.
 * Layout packages live under `<externalFilesDir>/themes/layouts/<id>/layouts.jsonnet`
 * (or the built-in `themes/layouts/<id>/layouts.jsonnet` asset directory), with
 * independent cache files under `<externalFilesDir>/themes/build/`.
 */
@Serializable
data class LayoutPackage(
    val name: String = "",
    val version: String = "",
    val author: String = "",
    val keyboards: Map<String, TextKeyboard> = emptyMap(),
)
