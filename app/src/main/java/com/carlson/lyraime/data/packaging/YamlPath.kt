/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.packaging

import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor
import java.io.File

internal object YamlPath {
    private val loaderOptions = LoaderOptions().apply {
        maxAliasesForCollections = 32
        codePointLimit = 4 * 1024 * 1024
    }

    fun read(file: File, keyPath: String): Any? {
        val root = file.reader(Charsets.UTF_8).use { reader ->
            Yaml(SafeConstructor(loaderOptions)).load<Any?>(reader)
        }
        var current: Any? = root
        if (keyPath.isEmpty()) return current
        for (key in keyPath.split('.')) {
            current = (current as? Map<*, *>)?.get(key) ?: return null
        }
        return current
    }

    fun readString(file: File, keyPath: String): String? = read(file, keyPath) as? String
}
