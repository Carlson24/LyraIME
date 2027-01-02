/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import java.io.File

/** A GitHub repository holding the data files of one recipe. */
data class PlumSource(
    val repository: String,
    val branch: String,
) {
    val url: String get() = "https://github.com/$repository.git"

    /** Stable, filesystem friendly key for the shared repository cache. */
    val cacheKey: String
        get() = repository.replace('/', '_') + "@" + branch.ifBlank { "default" }
}

data class ResolvedRecipe(
    val recipe: PlumRecipe,
    val source: PlumSource?,
    val params: Map<String, String>,
)

class PlumResolveException(message: String) : Exception(message)

/**
 * Expands a recipe and its dependency tree into the ordered list of data packages
 * that have to be fetched. Dependencies are resolved before their dependents.
 */
object PlumResolver {
    fun resolve(
        catalog: PlumCatalogRepository.Catalog,
        rootRecipeId: String,
        values: Map<String, String> = emptyMap(),
    ): List<ResolvedRecipe> {
        val root = catalog.recipe(rootRecipeId)
            ?: throw PlumResolveException("Unknown recipe: $rootRecipeId")
        val ordered = mutableListOf<ResolvedRecipe>()
        val visiting = LinkedHashSet<String>()
        val visited = mutableSetOf<String>()

        fun visit(
            recipe: PlumRecipe,
            overrides: Map<String, String>,
        ) {
            if (recipe.id in visited) return
            if (!visiting.add(recipe.id)) {
                throw PlumResolveException("Circular dependency: ${recipe.id}")
            }
            val params = resolveParams(recipe, overrides)
            recipe.dependencies.forEach { dependency ->
                val name = substitute(dependency, params)
                val child = catalog.recipe(name.removePrefix(":"), recipe.catalog)
                    ?: catalog.recipe(name.removePrefix(":"))
                    ?: throw PlumResolveException("Unknown dependency: $name (required by ${recipe.id})")
                visit(child, emptyMap())
            }
            visiting.remove(recipe.id)
            visited += recipe.id
            ordered += ResolvedRecipe(
                recipe = recipe,
                source = recipe.source?.let { parseSource(substitute(it, params)) },
                params = params,
            )
        }

        visit(root, values)
        return ordered
    }

    fun parseSource(source: String): PlumSource {
        val trimmed = source.trim()
        if (trimmed.isBlank()) throw PlumResolveException("Empty recipe source")
        val at = trimmed.indexOf('@')
        val repository = if (at >= 0) trimmed.substring(0, at) else trimmed
        val branch = if (at >= 0) trimmed.substring(at + 1) else ""
        if (repository.count { it == '/' } != 1 || repository.startsWith("/") || repository.endsWith("/")) {
            throw PlumResolveException("Unsupported recipe source: $source")
        }
        return PlumSource(repository = repository, branch = branch)
    }

    private fun resolveParams(
        recipe: PlumRecipe,
        overrides: Map<String, String>,
    ): Map<String, String> {
        if (recipe.params.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, String>()
        recipe.params.forEach { param ->
            val value = overrides[param.name]?.takeIf { it.isNotBlank() } ?: param.defaultValue
            if (value == null) {
                if (param.required) {
                    throw PlumResolveException("Recipe ${recipe.id} requires option: ${param.name}")
                }
                return@forEach
            }
            if (param.values.isNotEmpty() && value !in param.values) {
                throw PlumResolveException("Unsupported value for ${param.name}: $value")
            }
            result[param.name] = value
        }
        return result
    }

    /**
     * Replaces `{name}` placeholders with the values of [params].
     *
     * Implemented by hand instead of a [Regex]: Android's ICU regex engine rejects
     * patterns that the JVM accepts (e.g. an unescaped `}`), and this form keeps the
     * behaviour identical on both platforms. Unknown or malformed placeholders are
     * kept verbatim so that upstream catalog mistakes surface as a readable
     * "unknown dependency" error.
     */
    private fun substitute(
        raw: String,
        params: Map<String, String>,
    ): String {
        if (params.isEmpty() || !raw.contains('{')) return raw
        val builder = StringBuilder(raw.length)
        var index = 0
        while (index < raw.length) {
            val char = raw[index]
            if (char == '{') {
                val end = raw.indexOf('}', index + 1)
                if (end > index + 1) {
                    val name = raw.substring(index + 1, end)
                    val value = params[name]
                    if (value != null && name.all { it.isLetterOrDigit() || it == '_' }) {
                        builder.append(value)
                        index = end + 1
                        continue
                    }
                }
            }
            builder.append(char)
            index++
        }
        return builder.toString()
    }
}

/** plum's data file selection rules. */
object PlumFileRules {
    private val ignoredTopLevel = setOf("recipe.yaml")

    fun isDataFile(relativePath: String): Boolean {
        val normalized = relativePath.replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) return false
        val parts = normalized.split('/')
        if (parts.any { it.isEmpty() || it.startsWith(".") }) return false
        val name = parts.last()
        if (parts.size == 1) {
            if (name == "rime.js") return true
            if (name in ignoredTopLevel) return false
            if (name.endsWith(".custom.yaml") || name.endsWith(".recipe.yaml")) return false
            return name.endsWith(".yaml") || name.endsWith(".txt") || name.endsWith(".gram")
        }
        return when (parts.first()) {
            "js" -> parts.size >= 2 && name.endsWith(".js")

            "opencc" ->
                parts.size == 2 &&
                    (name.endsWith(".json") || name.endsWith(".ocd") || name.endsWith(".txt"))

            else -> false
        }
    }

    fun listDataFiles(dir: File): List<String> {
        if (!dir.isDirectory) return emptyList()
        val result = sortedSetOf<String>()
        dir.listFiles()?.forEach { file ->
            if (file.isFile && isDataFile(file.name)) result += file.name
        }
        val opencc = File(dir, "opencc")
        if (opencc.isDirectory) {
            opencc.listFiles()?.forEach { file ->
                val relative = "opencc/${file.name}"
                if (file.isFile && isDataFile(relative)) result += relative
            }
        }
        val js = File(dir, "js")
        if (js.isDirectory) {
            js.walkTopDown().forEach { file ->
                if (file.isFile) {
                    val relative = file.relativeTo(dir).invariantSeparatorsPath
                    if (isDataFile(relative)) result += relative
                }
            }
        }
        return result.toList()
    }
}
