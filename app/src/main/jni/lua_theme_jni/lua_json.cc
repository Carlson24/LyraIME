/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include "lua_json.h"

#include <rapidjson/stringbuffer.h>
#include <rapidjson/writer.h>

#include <algorithm>
#include <cmath>
#include <cstdint>
#include <limits>
#include <set>
#include <string>
#include <unordered_set>
#include <utility>
#include <vector>

extern "C" {
#include <lauxlib.h>
#include <lualib.h>
}

namespace lua_theme {

namespace {

using JsonWriter = rapidjson::Writer<rapidjson::StringBuffer, rapidjson::UTF8<>,
                                     rapidjson::UTF8<>, rapidjson::CrtAllocator,
                                     rapidjson::kWriteValidateEncodingFlag>;

using ErrorJsonWriter = rapidjson::Writer<rapidjson::StringBuffer>;

struct KeyEntry {
  bool is_integer = false;
  lua_Integer ival = 0;
  std::string str;
};

std::string join_key(const std::string& path, const std::string& key) {
  if (path.empty()) return key;
  return path + "." + key;
}

std::string join_index(const std::string& path, size_t index) {
  return path + "[" + std::to_string(index) + "]";
}

bool fail(LuaJsonError* error, const std::string& path,
          const std::string& message) {
  if (error != nullptr) {
    error->path = path;
    error->message = message;
  }
  return false;
}

std::string read_table_marker(lua_State* L, int index) {
  if (!lua_getmetatable(L, index)) return {};
  lua_pushliteral(L, "__lyra_json");
  lua_rawget(L, -2);
  std::string marker;
  if (lua_type(L, -1) == LUA_TSTRING) {
    size_t len = 0;
    const char* s = lua_tolstring(L, -1, &len);
    marker.assign(s, len);
  }
  lua_pop(L, 2);
  return marker;
}

bool write_lua_value(lua_State* L, int index, JsonWriter& writer,
                     const LuaJsonOptions& options, int depth,
                     const std::string& path,
                     std::unordered_set<const void*>& visited,
                     LuaJsonError* error);

bool write_table(lua_State* L, int index, JsonWriter& writer,
                 const LuaJsonOptions& options, int depth,
                 const std::string& path,
                 std::unordered_set<const void*>& visited,
                 LuaJsonError* error) {
  if (depth > static_cast<int>(options.max_depth)) {
    return fail(error, path, "maximum nesting depth exceeded");
  }

  const void* ptr = lua_topointer(L, index);
  if (!visited.insert(ptr).second) {
    return fail(error, path, "cyclic table reference");
  }

  struct Guard {
    std::unordered_set<const void*>& visited;
    const void* ptr;
    ~Guard() { visited.erase(ptr); }
  } guard{visited, ptr};

  std::string marker = read_table_marker(L, index);
  if (!marker.empty() && marker != "object" && marker != "array") {
    return fail(error, path, "invalid __lyra_json marker '" + marker + "'");
  }

  std::vector<KeyEntry> keys;
  bool has_string_key = false;
  bool has_integer_key = false;
  bool has_invalid_key = false;
  lua_Integer max_key = 0;

  lua_pushnil(L);
  while (lua_next(L, index) != 0) {
    int key_type = lua_type(L, -2);
    KeyEntry entry;
    if (key_type == LUA_TSTRING) {
      size_t len = 0;
      const char* s = lua_tolstring(L, -2, &len);
      entry.is_integer = false;
      entry.str.assign(s, len);
      has_string_key = true;
    } else if (key_type == LUA_TNUMBER && lua_isinteger(L, -2)) {
      entry.is_integer = true;
      entry.ival = lua_tointeger(L, -2);
      if (entry.ival > max_key) max_key = entry.ival;
      has_integer_key = true;
    } else {
      has_invalid_key = true;
    }
    keys.push_back(std::move(entry));
    lua_pop(L, 1);
  }

  if (has_invalid_key) {
    return fail(error, path, "table key must be a string or integer");
  }

  if (keys.empty()) {
    bool as_array = marker == "array";
    if (marker.empty()) {
      as_array = options.empty_table == LuaJsonOptions::EmptyTableMode::Array;
    }
    if (as_array) {
      if (!writer.StartArray() || !writer.EndArray()) {
        return fail(error, path, "failed to encode empty array");
      }
    } else {
      if (!writer.StartObject() || !writer.EndObject()) {
        return fail(error, path, "failed to encode empty object");
      }
    }
    return true;
  }

  if (has_string_key && has_integer_key) {
    return fail(error, path, "table mixes array and object keys");
  }

  bool as_array = false;
  if (has_integer_key && marker != "object") {
    bool dense = true;
    if (max_key < 0 || static_cast<size_t>(max_key) != keys.size())
      dense = false;
    if (dense) {
      std::vector<bool> seen(static_cast<size_t>(max_key) + 1, false);
      for (const auto& entry : keys) {
        if (entry.ival < 1 || entry.ival > max_key) {
          dense = false;
          break;
        }
        if (seen[static_cast<size_t>(entry.ival)]) {
          dense = false;
          break;
        }
        seen[static_cast<size_t>(entry.ival)] = true;
      }
    }
    if (!dense) {
      if (!options.allow_sparse_array || marker == "array") {
        return fail(error, path, "sparse array is not allowed");
      }
    } else {
      as_array = true;
    }
  }

  if (marker == "array" && !as_array) {
    return fail(error, path, "table marked as array is not a dense array");
  }

  if (as_array) {
    if (!writer.StartArray())
      return fail(error, path, "failed to encode array");
    for (lua_Integer i = 1; i <= max_key; ++i) {
      lua_rawgeti(L, index, i);
      if (lua_isnil(L, -1)) {
        lua_pop(L, 1);
        if (!writer.Null())
          return fail(error, path, "failed to encode array item");
        continue;
      }
      bool ok = write_lua_value(L, -1, writer, options, depth + 1,
                                join_index(path, static_cast<size_t>(i)),
                                visited, error);
      lua_pop(L, 1);
      if (!ok) return false;
    }
    if (!writer.EndArray()) return fail(error, path, "failed to encode array");
    return true;
  }

  // Object output. Integer keys are converted to strings.
  if (options.sort_object_keys) {
    std::sort(keys.begin(), keys.end(),
              [](const KeyEntry& a, const KeyEntry& b) {
                if (a.is_integer != b.is_integer) return !a.is_integer;
                if (a.is_integer) return a.ival < b.ival;
                return a.str < b.str;
              });
  }

  if (!writer.StartObject())
    return fail(error, path, "failed to encode object");
  std::set<std::string> emitted_names;
  for (const auto& entry : keys) {
    std::string name =
        entry.is_integer ? std::to_string(entry.ival) : entry.str;
    if (!emitted_names.insert(name).second) {
      return fail(error, join_key(path, name), "duplicate object key");
    }
    if (!writer.Key(name.data(),
                    static_cast<rapidjson::SizeType>(name.size()))) {
      return fail(error, join_key(path, name), "invalid UTF-8 in object key");
    }
    if (entry.is_integer) {
      lua_rawgeti(L, index, entry.ival);
    } else {
      lua_pushlstring(L, entry.str.data(), entry.str.size());
      lua_rawget(L, index);
    }
    bool ok = write_lua_value(L, -1, writer, options, depth + 1,
                              join_key(path, name), visited, error);
    lua_pop(L, 1);
    if (!ok) return false;
  }
  if (!writer.EndObject()) return fail(error, path, "failed to encode object");
  return true;
}

bool write_lua_value(lua_State* L, int index, JsonWriter& writer,
                     const LuaJsonOptions& options, int depth,
                     const std::string& path,
                     std::unordered_set<const void*>& visited,
                     LuaJsonError* error) {
  if (depth > static_cast<int>(options.max_depth)) {
    return fail(error, path, "maximum nesting depth exceeded");
  }

  index = lua_absindex(L, index);
  switch (lua_type(L, index)) {
    case LUA_TNIL:
      if (!writer.Null()) return fail(error, path, "failed to encode null");
      return true;

    case LUA_TBOOLEAN:
      if (!writer.Bool(lua_toboolean(L, index) != 0)) {
        return fail(error, path, "failed to encode boolean");
      }
      return true;

    case LUA_TNUMBER:
      if (lua_isinteger(L, index)) {
        lua_Integer value = lua_tointeger(L, index);
        if (value >= 0) {
          if (!writer.Uint64(static_cast<uint64_t>(value))) {
            return fail(error, path, "failed to encode unsigned integer");
          }
        } else {
          if (!writer.Int64(static_cast<int64_t>(value))) {
            return fail(error, path, "failed to encode integer");
          }
        }
        return true;
      } else {
        double value = static_cast<double>(lua_tonumber(L, index));
        if (!std::isfinite(value)) {
          return fail(error, path, "NaN or Infinity is not valid JSON");
        }
        if (!writer.Double(value)) {
          return fail(error, path, "failed to encode number");
        }
        return true;
      }

    case LUA_TSTRING: {
      size_t len = 0;
      const char* s = lua_tolstring(L, index, &len);
      if (len > std::numeric_limits<rapidjson::SizeType>::max()) {
        return fail(error, path, "string too long");
      }
      if (!writer.String(s, static_cast<rapidjson::SizeType>(len))) {
        return fail(error, path, "invalid UTF-8 in string");
      }
      return true;
    }

    case LUA_TTABLE:
      return write_table(L, index, writer, options, depth, path, visited,
                         error);

    default:
      return fail(error, path,
                  std::string("unsupported Lua type '") +
                      lua_typename(L, lua_type(L, index)) + "'");
  }
}

}  // namespace

bool lua_to_json(lua_State* L, int index, const LuaJsonOptions& options,
                 std::string* out, LuaJsonError* error) {
  rapidjson::StringBuffer buffer;
  JsonWriter writer(buffer);
  std::unordered_set<const void*> visited;
  if (!write_lua_value(L, index, writer, options, 0, std::string(), visited,
                       error)) {
    return false;
  }
  if (out != nullptr) out->assign(buffer.GetString(), buffer.GetSize());
  return true;
}

std::string lua_to_json(lua_State* L, int index,
                        const LuaJsonOptions& options) {
  std::string out;
  LuaJsonError error;
  if (!lua_to_json(L, index, options, &out, &error)) {
    return make_error_json("encode", error.message, error.path);
  }
  return out;
}

std::string make_error_json(const std::string& stage,
                            const std::string& message, const std::string& path,
                            const std::string& source, int line) {
  rapidjson::StringBuffer buffer;
  ErrorJsonWriter writer(buffer);
  writer.StartObject();
  writer.Key("error");
  writer.StartObject();
  writer.Key("stage");
  writer.String(stage.data(), static_cast<rapidjson::SizeType>(stage.size()));
  if (line > 0) {
    writer.Key("line");
    writer.Int(line);
  }
  writer.Key("message");
  writer.String(message.data(),
                static_cast<rapidjson::SizeType>(message.size()));
  if (!path.empty()) {
    writer.Key("path");
    writer.String(path.data(), static_cast<rapidjson::SizeType>(path.size()));
  }
  if (!source.empty()) {
    writer.Key("source");
    writer.String(source.data(),
                  static_cast<rapidjson::SizeType>(source.size()));
  }
  writer.EndObject();
  writer.EndObject();
  return std::string(buffer.GetString(), buffer.GetSize());
}

}  // namespace lua_theme
