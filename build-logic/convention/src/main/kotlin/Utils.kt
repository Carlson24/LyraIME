/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import kotlinx.serialization.json.Json
import org.gradle.api.Project

val json = Json { prettyPrint = true }

inline fun envOrDefault(
    env: String,
    default: () -> String,
) = System.getenv(env)?.takeIf { it.isNotBlank() } ?: default()

inline fun Project.propertyOrDefault(
    prop: String,
    default: () -> String,
) = runCatching { property(prop)!!.toString() }.getOrElse {
    default()
}

internal inline fun Project.envOrProp(
    env: String,
    prop: String,
    block: () -> String,
) = envOrDefault(env) {
    propertyOrDefault(prop) {
        block()
    }
}

fun Project.envOrPropOrNull(
    env: String,
    prop: String,
) = System.getenv(env)?.takeIf { it.isNotBlank() }
    ?: runCatching { property(prop)!!.toString() }.getOrNull()
