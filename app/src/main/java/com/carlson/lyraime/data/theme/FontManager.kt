/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.res.ResourcesCompat
import com.carlson.lyraime.R
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.util.appContext
import timber.log.Timber
import java.io.File

object FontManager {
    private val fontDir get() = DataManager.fontsDir

    private var typeface: Typeface? = null
    private var defaultTypeface: Typeface? = null
    private val fontFamilyCache = mutableMapOf<String, FontFamily>()

    fun resetCache() {
        typeface = null
        fontFamilyCache.clear()
    }

    /**
     * The bundled UI font, used when the Rime theme does not provide its own fonts.
     */
    fun getDefaultTypeface(): Typeface {
        defaultTypeface?.let { return it }
        return (ResourcesCompat.getFont(appContext, R.font.neo_xihei_code) ?: Typeface.DEFAULT)
            .also { defaultTypeface = it }
    }

    @JvmStatic
    fun getTypeface(): Typeface {
        typeface?.let { return it }
        Timber.d("getTypeface()")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fontFamilies = getFontFamilies()
            if (fontFamilies.isEmpty()) {
                typeface = getDefaultTypeface()
                return typeface!!
            }
            buildTypeface(fontFamilies).let {
                typeface = it
                return it
            }
        }
        getTypefaceOrDefault().let {
            typeface = it
            return it
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun buildTypeface(fontFamilies: List<FontFamily>): Typeface {
        if (fontFamilies.isEmpty()) return getDefaultTypeface()
        val builder = Typeface.CustomFallbackBuilder(fontFamilies[0])
        for (i in 1 until fontFamilies.size) {
            builder.addCustomFallback(fontFamilies[i])
        }
        return builder.setSystemFallback("sans-serif").build()
    }

    private fun getTypefaceOrDefault(): Typeface = getConfiguredFonts()
        .firstNotNullOfOrNull { handler(it) } ?: getDefaultTypeface()

    private fun handler(fontName: String): Typeface? {
        val fontFile = File(fontDir, fontName)
        if (fontFile.exists()) {
            return Typeface.createFromFile(fontFile)
        }
        Timber.w("font %s not found", fontFile)
        return null
    }

    private fun getConfiguredFonts(): List<String> = ThemeFontList.enabledFiles(
        ThemeManager.prefs.themeFontList.getValue(),
    )

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun getFontFamily(fontName: String): FontFamily? {
        if (fontFamilyCache.containsKey(fontName)) {
            return fontFamilyCache[fontName]!!
        }
        val fontFile = File(fontDir, fontName)
        if (fontFile.exists()) {
            return FontFamily.Builder(Font.Builder(fontFile).build()).build()
        }
        Timber.w("font %s not found", fontFile)
        return null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun getFontFamilies(): List<FontFamily> = getConfiguredFonts().mapNotNull { getFontFamily(it) }
}
