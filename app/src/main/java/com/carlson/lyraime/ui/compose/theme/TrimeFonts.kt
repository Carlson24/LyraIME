/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.compose.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.carlson.lyraime.R
import top.yukonga.miuix.kmp.theme.TextStyles

/**
 * The default UI font of LyraIME. It is a monospace font, so it is also used for
 * monospaced content such as the log viewer and rule editors.
 */
val TrimeUiFontFamily: FontFamily = FontFamily(
    Font(R.font.neo_xihei_code, weight = FontWeight.Normal),
)

/**
 * Returns a copy of these [TextStyles] using [family] as the font family.
 */
fun TextStyles.withTrimeFont(family: FontFamily = TrimeUiFontFamily): TextStyles = copy(
    main = main.copy(fontFamily = family),
    paragraph = paragraph.copy(fontFamily = family),
    body1 = body1.copy(fontFamily = family),
    body2 = body2.copy(fontFamily = family),
    button = button.copy(fontFamily = family),
    footnote1 = footnote1.copy(fontFamily = family),
    footnote2 = footnote2.copy(fontFamily = family),
    headline1 = headline1.copy(fontFamily = family),
    headline2 = headline2.copy(fontFamily = family),
    subtitle = subtitle.copy(fontFamily = family),
    title1 = title1.copy(fontFamily = family),
    title2 = title2.copy(fontFamily = family),
    title3 = title3.copy(fontFamily = family),
    title4 = title4.copy(fontFamily = family),
)
