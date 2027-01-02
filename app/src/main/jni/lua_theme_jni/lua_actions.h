/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#pragma once

extern "C" {
#include <lua.h>
}

#include "lua_json.h"

namespace lua_theme {

// Collects every ActionSpec table reachable from the theme's action slots,
// replaces them with { "$ref": "<id>" } tables and stores the unique
// definitions in root.action_defs.
bool dedup_theme_actions(lua_State* L, int root_index,
                         LuaJsonError* error = nullptr);

}  // namespace lua_theme
