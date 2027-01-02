/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.theme

import android.content.res.AssetManager
import timber.log.Timber
import java.io.File

object ThemeFilesManager {
    private val namePattern = Regex("""(?m)^\s*name\s*:\s*(?:"([^"]*)"|'([^']*)')""")

    private fun themeItem(configId: String, file: File): ThemeItem {
        val name = runCatching {
            val text = file.readText()
            namePattern.find(text)?.let { it.groupValues[1].ifEmpty { it.groupValues[2] } } ?: configId
        }.getOrElse { e ->
            Timber.w("Failed to read theme name from ${file.absolutePath}: ${e.message}")
            configId
        }
        return ThemeItem(configId, name)
    }

    fun listThemes(dir: File): MutableList<ThemeItem> {
        val fileThemes = dir.listFiles { file -> file.isFile && file.name.endsWith(".jsonnet") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file -> themeItem(file.nameWithoutExtension, file) }
            .orEmpty()

        val directoryThemes = dir.listFiles { file -> file.isDirectory && file.name != "layouts" }
            ?.mapNotNull { subdir ->
                val themeFile = subdir.resolve("theme.jsonnet")
                if (themeFile.isFile) themeItem(subdir.name, themeFile) else null
            }
            .orEmpty()

        return (fileThemes + directoryThemes).toMutableList()
    }

    fun listThemes(assets: AssetManager, dir: String): MutableList<ThemeItem> {
        val fileNames = assets.list(dir)?.filter { it.endsWith(".jsonnet") } ?: return mutableListOf()

        return fileNames
            .sorted()
            .mapNotNull { fileName ->
                val configId = fileName.removeSuffix(".jsonnet")
                val name = runCatching {
                    assets.open("$dir/$fileName").bufferedReader().use { it.readText() }
                        .let { text ->
                            namePattern.find(text)?.let { it.groupValues[1].ifEmpty { it.groupValues[2] } } ?: configId
                        }
                }.getOrElse { e ->
                    Timber.w("Failed to read theme name from asset $dir/$fileName: ${e.message}")
                    configId
                }
                ThemeItem(configId, name)
            }
            .toMutableList()
    }
}
