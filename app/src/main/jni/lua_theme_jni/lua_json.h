/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#pragma once

#include <cstddef>
#include <string>

extern "C" {
#include <lua.h>
}

namespace lua_theme {

struct LuaJsonOptions {
  bool sort_object_keys = true;
  bool validate_utf8 = true;
  bool allow_sparse_array = false;
  size_t max_depth = 128;

  enum class EmptyTableMode {
    Object,
    Array,
  };
  EmptyTableMode empty_table = EmptyTableMode::Object;
};

struct LuaJsonError {
  std::string message;
  std::string path;
};

bool lua_to_json(lua_State* L, int index, const LuaJsonOptions& options,
                 std::string* out, LuaJsonError* error = nullptr);

std::string lua_to_json(lua_State* L, int index,
                        const LuaJsonOptions& options = {});

std::string make_error_json(const std::string& stage,
                            const std::string& message,
                            const std::string& path = std::string(),
                            const std::string& source = std::string(),
                            int line = 0);

}  // namespace lua_theme
