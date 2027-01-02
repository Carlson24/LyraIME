/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.plum

/**
 * Recipes hidden from the recipe browser.
 *
 * The hidden sources are either already shipped with the app (prelude and
 * pinyin-simp live in the shared data directory) or cannot be installed on
 * Android (the octagram language model data needs `steps` patches).
 *
 * This only affects presentation: [PlumResolver] still expands these recipes as
 * dependencies, so collections such as `preset` keep installing them normally.
 */
object PlumCatalogVisibility {
    val hiddenSources = setOf(
        "rime/rime-prelude",
        "rime/rime-pinyin-simp",
        "lotem/rime-octagram-data",
    )

    /** Meta recipes that only aggregate hidden sources or need unsupported steps. */
    val hiddenRecipeIds = setOf("octagram")

    fun isBrowsable(recipe: PlumRecipe): Boolean {
        if (recipe.id in hiddenRecipeIds) return false
        val repository = recipe.source?.substringBefore('@')?.trim()
        return repository !in hiddenSources
    }
}
