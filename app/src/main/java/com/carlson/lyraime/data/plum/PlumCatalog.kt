/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

import org.tomlj.Toml
import org.tomlj.TomlTable

/** The two catalogs published by [plum](https://github.com/rime/plum). */
enum class PlumCatalogKind(
    val key: String,
    val fileName: String,
    val url: String,
) {
    OFFICIAL(
        key = "official",
        fileName = "catalog.toml",
        url = "https://raw.githubusercontent.com/rime/plum/master/catalog.toml",
    ),
    COMMUNITY(
        key = "community",
        fileName = "community.toml",
        url = "https://raw.githubusercontent.com/rime/plum/master/community.toml",
    ),
}

/** A user selectable option declared by `[recipes.<id>.params]`. */
data class PlumParam(
    val name: String,
    val required: Boolean = false,
    val defaultValue: String? = null,
    val values: List<String> = emptyList(),
    val description: String = "",
)

/**
 * A single plum recipe.
 *
 * Recipes without a [source] are meta recipes that only aggregate other recipes
 * through [dependencies].
 */
data class PlumRecipe(
    val id: String,
    val name: String,
    val description: String = "",
    val source: String? = null,
    val dependencies: List<String> = emptyList(),
    val provides: List<String> = emptyList(),
    val category: String = "",
    val tags: List<String> = emptyList(),
    val license: String = "",
    val params: List<PlumParam> = emptyList(),
    val hasSteps: Boolean = false,
    val catalog: PlumCatalogKind = PlumCatalogKind.OFFICIAL,
) {
    val isMeta: Boolean get() = source.isNullOrBlank()

    /** Number of input schemata the recipe declares, used as a compact summary. */
    val schemaCount: Int get() = provides.count { it.startsWith("schema:") }
}

class PlumCatalogException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

object PlumCatalogParser {
    fun parse(
        text: String,
        kind: PlumCatalogKind,
    ): List<PlumRecipe> {
        val parsed = Toml.parse(text)
        if (parsed.hasErrors()) {
            val detail = parsed.errors().joinToString("; ") { it.toString() }
            throw PlumCatalogException("${kind.fileName}: $detail")
        }
        val recipes = parsed.getTable("recipes") ?: return emptyList()
        return recipes.keySet()
            .mapNotNull { id ->
                recipes.getTable(id)?.let { parseRecipe(id, it, kind) }
            }.sortedBy { it.id }
    }

    private fun parseRecipe(
        id: String,
        table: TomlTable,
        kind: PlumCatalogKind,
    ): PlumRecipe = PlumRecipe(
        id = id,
        name = table.getString("name") ?: id,
        description = table.getString("description").orEmpty(),
        source = table.getString("source")?.takeIf { it.isNotBlank() },
        dependencies = table.stringList("dependencies"),
        provides = table.stringList("provides"),
        category = table.getString("category").orEmpty(),
        tags = table.stringList("tags"),
        license = table.getString("license").orEmpty(),
        params = parseParams(table),
        hasSteps = table.get("steps") != null,
        catalog = kind,
    )

    private fun parseParams(table: TomlTable): List<PlumParam> {
        val params = table.getTable("params") ?: return emptyList()
        return params.keySet().sorted().mapNotNull { name ->
            val value = params.get(name) ?: return@mapNotNull null
            if (value is TomlTable) {
                PlumParam(
                    name = name,
                    required = value.getBoolean("required") ?: false,
                    defaultValue = value.getString("default"),
                    values = value.stringList("values"),
                    description = value.getString("description").orEmpty(),
                )
            } else {
                PlumParam(name = name, defaultValue = value.toString())
            }
        }
    }

    private fun TomlTable.stringList(key: String): List<String> {
        val array = getArray(key) ?: return emptyList()
        return (0 until array.size()).mapNotNull { array.getString(it) }
    }
}
