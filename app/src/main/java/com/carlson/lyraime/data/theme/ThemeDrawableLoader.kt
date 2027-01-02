/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.NinePatch
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.NinePatchDrawable
import androidx.collection.LruCache
import androidx.core.graphics.drawable.toDrawable
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.util.ColorUtils
import com.carlson.lyraime.util.NinePatchBitmapFactory
import com.caverock.androidsvg.SVG
import timber.log.Timber
import java.io.File
import java.io.FileInputStream

internal class ThemeDrawableLoader {
    private var bitmapCache: LruCache<String, Bitmap>? = null
    private var gradientDrawableCache: LruCache<Int, GradientDrawable>? = null

    fun init() {
        val maxMemory = Runtime.getRuntime().maxMemory() / 1024
        val cacheSize = maxMemory / 8
        bitmapCache =
            object : LruCache<String, Bitmap>(cacheSize.toInt()) {
                override fun sizeOf(
                    key: String,
                    value: Bitmap,
                ): Int = value.byteCount / 1024
            }
        gradientDrawableCache = LruCache(32)
    }

    fun evictAll() {
        bitmapCache?.evictAll()
        gradientDrawableCache?.evictAll()
    }

    fun stats(): ColorManager.BitmapCacheStats? {
        val cache = bitmapCache ?: return null
        return ColorManager.BitmapCacheStats(
            bytes = cache.size().toLong().coerceAtLeast(0L) * 1024L,
            entryCount = cache.snapshot().size,
        )
    }

    fun resolveDrawable(
        resolver: ColorResolver,
        themeId: String,
        backgroundFolder: String,
        key: String,
    ): Drawable? = try {
        parseDrawable(resolver.resolveTarget(key), themeId, backgroundFolder)
    } catch (_: IllegalArgumentException) {
        parseDrawable(key, themeId, backgroundFolder)
    }

    private fun parseDrawable(
        value: String,
        themeId: String,
        backgroundFolder: String,
    ): Drawable? {
        if (value.isEmpty()) return null
        if (SUPPORTED_IMAGE_FORMATS.any { value.endsWith(it, ignoreCase = true) }) {
            val path = resolveBackgroundImageFile(
                DataManager.themesDir,
                themeId,
                backgroundFolder,
                value,
            ).absolutePath
            if (value.endsWith(".svg", ignoreCase = true)) {
                val bitmap =
                    bitmapCache?.get(path)
                        ?: loadSvgBitmap(path)?.also {
                            bitmapCache?.put(path, it)
                        } ?: return null
                return bitmap.toDrawable(Resources.getSystem())
            }
            val bitmap =
                bitmapCache?.get(path)
                    ?: BitmapFactory.decodeFile(path)?.also {
                        bitmapCache?.put(path, it)
                    } ?: return null
            if (path.endsWith(".9.png")) {
                val chunk = bitmap.ninePatchChunk
                return if (NinePatch.isNinePatchChunk(chunk)) {
                    // for compiled nine patch image
                    NinePatchDrawable(Resources.getSystem(), bitmap, chunk, null, null)
                } else {
                    // for source nine patch image
                    NinePatchBitmapFactory.createNinePatchDrawable(Resources.getSystem(), bitmap)
                }
            }
            return bitmap.toDrawable(Resources.getSystem())
        }
        val color =
            try {
                ColorUtils.parseColor(value)
            } catch (_: Exception) {
                Color.TRANSPARENT
            }
        val cached = gradientDrawableCache?.get(color)
        return cached?.constantState?.newDrawable()
            ?: GradientDrawable().apply {
                setColor(color)
                gradientDrawableCache?.put(color, this)
            }
    }

    private fun loadSvgBitmap(path: String): Bitmap? = try {
        val svg = SVG.getFromInputStream(FileInputStream(path))
        val docWidth = svg.documentWidth
        val docHeight = svg.documentHeight
        val width = if (docWidth > 0f) docWidth.toInt() else 256
        val height = if (docHeight > 0f) docHeight.toInt() else 256
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        svg.renderToCanvas(canvas)
        bitmap
    } catch (e: Exception) {
        Timber.w(e, "Failed to load SVG: $path")
        null
    }
}

internal fun resolveBackgroundImageFile(
    themesDir: File,
    themeId: String,
    backgroundFolder: String,
    value: String,
): File {
    val themeBackgrounds = themesDir.resolve(themeId).resolve("backgrounds")
    val globalBackgrounds = themesDir.resolve("backgrounds")
    val candidates = listOf(
        themeBackgrounds.resolve(backgroundFolder).resolve(value),
        themeBackgrounds.resolve(value),
        globalBackgrounds.resolve(backgroundFolder).resolve(value),
        globalBackgrounds.resolve(value),
    )
    return candidates.firstOrNull { it.exists() } ?: candidates.last()
}
