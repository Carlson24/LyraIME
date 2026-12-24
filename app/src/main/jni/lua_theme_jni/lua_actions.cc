// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

#include "lua_actions.h"

#include <cstdint>
#include <iomanip>
#include <sstream>
#include <string>
#include <unordered_map>
#include <unordered_set>

extern "C" {
#include <lauxlib.h>
}

namespace lua_theme {

namespace {

std::string fnv1a_hex(const std::string& data) {
  uint64_t hash = 14695981039346656037ull;
  for (unsigned char c : data) {
    hash ^= static_cast<uint64_t>(c);
    hash *= 1099511628211ull;
  }
  std::ostringstream os;
  os << std::hex << std::setfill('0') << std::setw(16) << hash;
  return os.str();
}

struct DedupState {
  int defs_ref = LUA_NOREF;
  int def_count = 0;
  std::unordered_map<std::string, std::string> canonical_to_id;
  std::unordered_map<std::string, std::string> id_to_canonical;
  std::unordered_set<const void*> active_specs;
  LuaJsonError* error = nullptr;
};

bool fail(DedupState& state, const std::string& path,
          const std::string& message) {
  if (state.error != nullptr) {
    state.error->path = path;
    state.error->message = message;
  }
  return false;
}

void mark_object(lua_State* L, int index) {
  if (lua_getmetatable(L, index)) {
    lua_pop(L, 1);
    return;
  }
  lua_newtable(L);
  lua_pushliteral(L, "object");
  lua_setfield(L, -2, "__lyra_json");
  lua_setmetatable(L, index);
}

void mark_array(lua_State* L, int index) {
  if (lua_getmetatable(L, index)) {
    lua_pop(L, 1);
    return;
  }
  lua_newtable(L);
  lua_pushliteral(L, "array");
  lua_setfield(L, -2, "__lyra_json");
  lua_setmetatable(L, index);
}

void push_marked_table(lua_State* L, const char* marker) {
  lua_newtable(L);
  lua_newtable(L);
  lua_pushstring(L, marker);
  lua_setfield(L, -2, "__lyra_json");
  lua_setmetatable(L, -2);
}

std::string format_path(const std::string& base, const std::string& key) {
  return base.empty() ? key : base + "." + key;
}

std::string format_index(const std::string& base, size_t index) {
  return base + "[" + std::to_string(index) + "]";
}

bool is_action_value_string(lua_State* L, int index) {
  return lua_type(L, index) == LUA_TSTRING;
}

bool is_ref_table(lua_State* L, int index) {
  index = lua_absindex(L, index);
  if (lua_type(L, index) != LUA_TTABLE) return false;
  lua_pushliteral(L, "$ref");
  lua_rawget(L, index);
  bool result = lua_type(L, -1) == LUA_TSTRING;
  lua_pop(L, 1);
  return result;
}

bool process_action_spec(lua_State* L, int spec_index, int root_index,
                         DedupState& state, const std::string& path,
                         std::string* out_id);

// Reads field `key` of table at `table_index`; if it is an ActionSpec table,
// processes it and replaces the field with a $ref table. Returns false on
// error.
bool process_field(lua_State* L, int table_index, const char* key,
                   int root_index, DedupState& state, const std::string& path,
                   bool required_object = false) {
  table_index = lua_absindex(L, table_index);
  lua_pushstring(L, key);
  lua_rawget(L, table_index);
  int type = lua_type(L, -1);
  if (type == LUA_TNIL) {
    lua_pop(L, 1);
    return true;
  }
  if (type == LUA_TSTRING) {
    lua_pop(L, 1);
    return true;
  }
  if (type != LUA_TTABLE) {
    lua_pop(L, 1);
    return fail(state, format_path(path, key),
                "action value must be a string or ActionSpec table");
  }
  if (is_ref_table(L, -1)) {
    lua_pop(L, 1);
    return true;
  }

  std::string id;
  if (!process_action_spec(L, -1, root_index, state, format_path(path, key),
                           &id)) {
    lua_pop(L, 1);
    return false;
  }
  lua_pop(L, 1);

  push_marked_table(L, "object");
  lua_pushlstring(L, id.data(), id.size());
  lua_setfield(L, -2, "$ref");
  lua_pushstring(L, key);
  lua_pushvalue(L, -2);
  lua_rawset(L, table_index);
  lua_pop(L, 1);
  (void)required_object;
  return true;
}

bool process_array_slot(lua_State* L, int array_index, lua_Integer slot,
                        int root_index, DedupState& state,
                        const std::string& path) {
  array_index = lua_absindex(L, array_index);
  lua_rawgeti(L, array_index, slot);
  int type = lua_type(L, -1);
  if (type == LUA_TNIL) {
    lua_pop(L, 1);
    return true;
  }
  if (type == LUA_TSTRING) {
    lua_pop(L, 1);
    return true;
  }
  if (type != LUA_TTABLE) {
    lua_pop(L, 1);
    return fail(state, format_index(path, static_cast<size_t>(slot)),
                "action value must be a string or ActionSpec table");
  }
  if (is_ref_table(L, -1)) {
    lua_pop(L, 1);
    return true;
  }

  std::string id;
  if (!process_action_spec(L, -1, root_index, state,
                           format_index(path, static_cast<size_t>(slot)),
                           &id)) {
    lua_pop(L, 1);
    return false;
  }
  lua_pop(L, 1);

  push_marked_table(L, "object");
  lua_pushlstring(L, id.data(), id.size());
  lua_setfield(L, -2, "$ref");
  lua_rawseti(L, array_index, slot);
  return true;
}

bool process_array_values(lua_State* L, int array_index, int root_index,
                          DedupState& state, const std::string& path) {
  array_index = lua_absindex(L, array_index);
  if (!lua_istable(L, array_index)) return true;
  mark_array(L, array_index);
  lua_Integer len = static_cast<lua_Integer>(lua_rawlen(L, array_index));
  for (lua_Integer i = 1; i <= len; ++i) {
    if (!process_array_slot(L, array_index, i, root_index, state, path)) {
      return false;
    }
  }
  return true;
}

bool process_action_spec(lua_State* L, int spec_index, int root_index,
                         DedupState& state, const std::string& path,
                         std::string* out_id) {
  spec_index = lua_absindex(L, spec_index);
  const void* ptr = lua_topointer(L, spec_index);
  if (!state.active_specs.insert(ptr).second) {
    return fail(state, path, "cyclic ActionSpec reference");
  }
  struct Guard {
    std::unordered_set<const void*>& set;
    const void* ptr;
    ~Guard() { set.erase(ptr); }
  } guard{state.active_specs, ptr};

  // Normalize nested sequence entries first so their canonical JSON is stable.
  lua_pushliteral(L, "sequence");
  lua_rawget(L, spec_index);
  if (lua_istable(L, -1)) {
    int seq_index = lua_absindex(L, -1);
    mark_array(L, seq_index);
    lua_Integer len = static_cast<lua_Integer>(lua_rawlen(L, seq_index));
    for (lua_Integer i = 1; i <= len; ++i) {
      if (!process_array_slot(L, seq_index, i, root_index, state,
                              format_path(path, "sequence"))) {
        lua_pop(L, 1);
        return false;
      }
    }
  } else if (!lua_isnil(L, -1)) {
    lua_pop(L, 1);
    return fail(state, format_path(path, "sequence"),
                "sequence must be an array");
  }
  lua_pop(L, 1);

  LuaJsonOptions options;
  std::string canonical;
  LuaJsonError json_error;
  if (!lua_to_json(L, spec_index, options, &canonical, &json_error)) {
    return fail(
        state,
        path.empty()
            ? json_error.path
            : path + (json_error.path.empty() ? "" : "." + json_error.path),
        json_error.message);
  }

  auto it = state.canonical_to_id.find(canonical);
  if (it != state.canonical_to_id.end()) {
    if (out_id != nullptr) *out_id = it->second;
    return true;
  }

  std::string base_id = fnv1a_hex(canonical);
  std::string id = base_id;
  int suffix = 2;
  while (true) {
    auto existing = state.id_to_canonical.find(id);
    if (existing == state.id_to_canonical.end()) break;
    if (existing->second == canonical) {
      state.canonical_to_id.emplace(canonical, id);
      if (out_id != nullptr) *out_id = id;
      return true;
    }
    id = base_id + "_" + std::to_string(suffix++);
  }

  lua_rawgeti(L, LUA_REGISTRYINDEX, state.defs_ref);
  lua_pushlstring(L, id.data(), id.size());
  lua_pushvalue(L, spec_index);
  lua_rawset(L, -3);
  lua_pop(L, 1);

  state.canonical_to_id.emplace(canonical, id);
  state.id_to_canonical.emplace(id, canonical);
  state.def_count++;
  if (out_id != nullptr) *out_id = id;
  return true;
}

bool process_actions_table(lua_State* L, int actions_index, int root_index,
                           DedupState& state, const std::string& path) {
  actions_index = lua_absindex(L, actions_index);
  if (!lua_istable(L, actions_index)) return true;
  mark_object(L, actions_index);
  const char* direct[] = {"click", "long_click", "double_click", "combo",
                          "extra"};
  for (const char* key : direct) {
    if (!process_field(L, actions_index, key, root_index, state, path)) {
      return false;
    }
  }

  const struct {
    const char* group;
    const char* keys[4];
  } groups[] = {
      {"swipe", {"up", "down", "left", "right"}},
      {"state", {"composing", "has_menu", "paging", "ascii"}},
  };
  for (const auto& group : groups) {
    lua_pushstring(L, group.group);
    lua_rawget(L, actions_index);
    if (lua_istable(L, -1)) {
      int group_index = lua_absindex(L, -1);
      mark_object(L, group_index);
      std::string group_path = format_path(path, group.group);
      for (const char* key : group.keys) {
        if (!process_field(L, group_index, key, root_index, state,
                           group_path)) {
          lua_pop(L, 1);
          return false;
        }
      }
    } else if (!lua_isnil(L, -1)) {
      lua_pop(L, 1);
      return fail(state, format_path(path, group.group),
                  std::string("actions.") + group.group + " must be an object");
    }
    lua_pop(L, 1);
  }
  return true;
}

bool process_button(lua_State* L, int button_index, int root_index,
                    DedupState& state, const std::string& path) {
  button_index = lua_absindex(L, button_index);
  if (!lua_istable(L, button_index)) return true;
  if (!process_field(L, button_index, "action", root_index, state, path)) {
    return false;
  }
  if (!process_field(L, button_index, "long_press_action", root_index, state,
                     path)) {
    return false;
  }
  return true;
}

bool process_buttons_array(lua_State* L, int array_index, int root_index,
                           DedupState& state, const std::string& path) {
  array_index = lua_absindex(L, array_index);
  if (!lua_istable(L, array_index)) return true;
  mark_array(L, array_index);
  lua_Integer len = static_cast<lua_Integer>(lua_rawlen(L, array_index));
  for (lua_Integer i = 1; i <= len; ++i) {
    lua_rawgeti(L, array_index, i);
    if (!process_button(L, -1, root_index, state,
                        format_index(path, static_cast<size_t>(i)))) {
      lua_pop(L, 1);
      return false;
    }
    lua_pop(L, 1);
  }
  return true;
}

bool process_keyboards(lua_State* L, int root_index, DedupState& state) {
  lua_pushliteral(L, "preset_keyboards");
  lua_rawget(L, root_index);
  if (!lua_istable(L, -1)) {
    lua_pop(L, 1);
    return true;
  }
  int kbs_index = lua_absindex(L, -1);
  mark_object(L, kbs_index);

  lua_pushnil(L);
  while (lua_next(L, kbs_index) != 0) {
    if (lua_type(L, -2) != LUA_TSTRING || !lua_istable(L, -1)) {
      lua_pop(L, 2);
      return fail(state, "preset_keyboards",
                  "preset_keyboards must map names to keyboard tables");
    }
    size_t name_len = 0;
    const char* name_ptr = lua_tolstring(L, -2, &name_len);
    std::string kb_path =
        format_path("preset_keyboards", std::string(name_ptr, name_len));
    int kb_index = lua_absindex(L, -1);

    lua_pushliteral(L, "rows");
    lua_rawget(L, kb_index);
    if (lua_istable(L, -1)) {
      int rows_index = lua_absindex(L, -1);
      mark_array(L, rows_index);
      lua_Integer row_len = static_cast<lua_Integer>(lua_rawlen(L, rows_index));
      for (lua_Integer r = 1; r <= row_len; ++r) {
        lua_rawgeti(L, rows_index, r);
        if (!lua_istable(L, -1)) {
          lua_pop(L, 1);
          continue;
        }
        int row_index = lua_absindex(L, -1);
        std::string row_path =
            format_path(kb_path, "rows") + "[" + std::to_string(r - 1) + "]";
        lua_pushliteral(L, "keys");
        lua_rawget(L, row_index);
        if (lua_istable(L, -1)) {
          int keys_index = lua_absindex(L, -1);
          mark_array(L, keys_index);
          lua_Integer key_len =
              static_cast<lua_Integer>(lua_rawlen(L, keys_index));
          for (lua_Integer k = 1; k <= key_len; ++k) {
            lua_rawgeti(L, keys_index, k);
            if (!lua_istable(L, -1)) {
              lua_pop(L, 1);
              continue;
            }
            int key_index = lua_absindex(L, -1);
            std::string key_path =
                row_path + ".keys[" + std::to_string(k - 1) + "]";

            lua_pushliteral(L, "actions");
            lua_rawget(L, key_index);
            if (lua_istable(L, -1)) {
              if (!process_actions_table(L, -1, root_index, state,
                                         format_path(key_path, "actions"))) {
                lua_pop(L, 2);
                lua_pop(L, 2);
                lua_pop(L, 1);
                return false;
              }
            }
            lua_pop(L, 1);

            lua_pushliteral(L, "popup");
            lua_rawget(L, key_index);
            if (!process_array_values(L, -1, root_index, state,
                                      format_path(key_path, "popup"))) {
              lua_pop(L, 1);
              lua_pop(L, 1);
              lua_pop(L, 2);
              lua_pop(L, 1);
              return false;
            }
            lua_pop(L, 1);

            lua_pop(L, 1);
          }
        }
        lua_pop(L, 1);
        lua_pop(L, 1);
      }
    }
    lua_pop(L, 1);
    lua_pop(L, 1);
  }
  lua_pop(L, 1);
  return true;
}

bool process_tool_bars(lua_State* L, int root_index, DedupState& state) {
  lua_pushliteral(L, "tool_bar");
  lua_rawget(L, root_index);
  if (lua_istable(L, -1)) {
    int tb_index = lua_absindex(L, -1);
    lua_pushliteral(L, "primary_button");
    lua_rawget(L, tb_index);
    if (lua_istable(L, -1)) {
      if (!process_button(L, -1, root_index, state,
                          "tool_bar.primary_button")) {
        lua_pop(L, 1);
        lua_pop(L, 1);
        return false;
      }
    }
    lua_pop(L, 1);
    lua_pushliteral(L, "buttons");
    lua_rawget(L, tb_index);
    if (!process_buttons_array(L, -1, root_index, state, "tool_bar.buttons")) {
      lua_pop(L, 1);
      lua_pop(L, 1);
      return false;
    }
    lua_pop(L, 1);
  }
  lua_pop(L, 1);

  lua_pushliteral(L, "candidates_tool");
  lua_rawget(L, root_index);
  if (lua_istable(L, -1)) {
    int ct_index = lua_absindex(L, -1);
    lua_pushliteral(L, "buttons");
    lua_rawget(L, ct_index);
    if (!process_buttons_array(L, -1, root_index, state,
                               "candidates_tool.buttons")) {
      lua_pop(L, 1);
      lua_pop(L, 1);
      return false;
    }
    lua_pop(L, 1);

    lua_pushliteral(L, "popup");
    lua_rawget(L, ct_index);
    if (lua_istable(L, -1)) {
      int popup_index = lua_absindex(L, -1);
      mark_array(L, popup_index);
      lua_Integer len = static_cast<lua_Integer>(lua_rawlen(L, popup_index));
      for (lua_Integer i = 1; i <= len; ++i) {
        lua_rawgeti(L, popup_index, i);
        if (lua_istable(L, -1)) {
          if (!process_field(
                  L, -1, "action", root_index, state,
                  "candidates_tool.popup[" + std::to_string(i - 1) + "]")) {
            lua_pop(L, 1);
            lua_pop(L, 1);
            lua_pop(L, 1);
            return false;
          }
        }
        lua_pop(L, 1);
      }
    }
    lua_pop(L, 1);

    lua_pushliteral(L, "popup_by_type");
    lua_rawget(L, ct_index);
    if (lua_istable(L, -1)) {
      int by_type_index = lua_absindex(L, -1);
      mark_object(L, by_type_index);
      lua_pushnil(L);
      while (lua_next(L, by_type_index) != 0) {
        if (lua_type(L, -2) == LUA_TSTRING && lua_istable(L, -1)) {
          int cfg_index = lua_absindex(L, -1);
          size_t name_len = 0;
          const char* name_ptr = lua_tolstring(L, -2, &name_len);
          std::string base = "candidates_tool.popup_by_type." +
                             std::string(name_ptr, name_len) + ".popup";
          lua_pushliteral(L, "popup");
          lua_rawget(L, cfg_index);
          if (lua_istable(L, -1)) {
            int popup_index = lua_absindex(L, -1);
            mark_array(L, popup_index);
            lua_Integer len =
                static_cast<lua_Integer>(lua_rawlen(L, popup_index));
            for (lua_Integer i = 1; i <= len; ++i) {
              lua_rawgeti(L, popup_index, i);
              if (lua_istable(L, -1)) {
                if (!process_field(L, -1, "action", root_index, state,
                                   base + "[" + std::to_string(i - 1) + "]")) {
                  lua_pop(L, 1);
                  lua_pop(L, 1);
                  lua_pop(L, 1);
                  lua_pop(L, 1);
                  lua_pop(L, 1);
                  return false;
                }
              }
              lua_pop(L, 1);
            }
          }
          lua_pop(L, 1);
        }
        lua_pop(L, 1);
      }
    }
    lua_pop(L, 1);
  }
  lua_pop(L, 1);
  return true;
}

}  // namespace

bool dedup_theme_actions(lua_State* L, int root_index, LuaJsonError* error) {
  root_index = lua_absindex(L, root_index);
  if (!lua_istable(L, root_index)) return true;

  const int saved_top = lua_gettop(L);
  DedupState state;
  state.error = error;

  lua_newtable(L);
  mark_object(L, -1);
  state.defs_ref = luaL_ref(L, LUA_REGISTRYINDEX);

  bool ok = process_keyboards(L, root_index, state) &&
            process_tool_bars(L, root_index, state);

  if (ok && state.def_count > 0) {
    lua_rawgeti(L, LUA_REGISTRYINDEX, state.defs_ref);
    mark_object(L, -1);
    lua_pushliteral(L, "action_defs");
    lua_pushvalue(L, -2);
    lua_rawset(L, root_index);
    lua_pop(L, 1);
  }
  if (!ok) lua_settop(L, saved_top);

  luaL_unref(L, LUA_REGISTRYINDEX, state.defs_ref);
  return ok;
}

}  // namespace lua_theme
