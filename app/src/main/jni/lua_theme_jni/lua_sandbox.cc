// SPDX-FileCopyrightText: 2015 - 2024 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

#include "lua_sandbox.h"

#include <dirent.h>
#include <sys/stat.h>

#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "lua_actions.h"
#include "lua_json.h"
#include "lua_yaml.h"

extern "C" {
#include <lauxlib.h>
#include <lualib.h>
}

namespace lua_theme {

namespace {

int l_fallback_identity(lua_State* L) {
  luaL_checktype(L, 1, LUA_TTABLE);
  return 1;
}

}  // namespace

// ---------------------------------------------------------------------------
// Singleton
// ---------------------------------------------------------------------------

LuaThemeEngine& LuaThemeEngine::instance() {
  static LuaThemeEngine engine;
  return engine;
}

LuaThemeEngine::~LuaThemeEngine() { destroy(); }

// ---------------------------------------------------------------------------
// Lifecycle
// ---------------------------------------------------------------------------

bool LuaThemeEngine::init(const std::string& themes_dir,
                          const std::string& user_themes_dir,
                          const std::string& stdlib_source,
                          const std::string& schema_source) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L != nullptr) return true;

  L = luaL_newstate();
  if (L == nullptr) return false;

  themes_dir_ = themes_dir;
  user_themes_dir_ = user_themes_dir;

  setupSandbox();
  injectApi();

  std::string user_path = buildSearchPath(user_themes_dir);
  std::string bundled_path = buildSearchPath(themes_dir);
  shared_search_path_.clear();
  if (!user_path.empty()) shared_search_path_ += user_path;
  if (!bundled_path.empty()) {
    if (!shared_search_path_.empty()) shared_search_path_ += ';';
    shared_search_path_ += bundled_path;
  }

  if (!schema_source.empty() && !loadSchema(schema_source)) {
    lua_close(L);
    L = nullptr;
    return false;
  }
  if (!stdlib_source.empty() && !loadStdlib(stdlib_source)) {
    lua_close(L);
    L = nullptr;
    return false;
  }
  if (stdlib_source.empty()) {
    // Minimal fallback API (no normalization); kept for tools that only parse
    // sound effects or YAML without loading full themes.
    lua_pushcfunction(L, l_fallback_identity);
    lua_setglobal(L, "style");
    lua_pushcfunction(L, l_fallback_identity);
    lua_setglobal(L, "theme");
  }

  applySearchPath(shared_search_path_);
  return true;
}

void LuaThemeEngine::destroy() {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L != nullptr) {
    lua_close(L);
    L = nullptr;
  }
}

// ---------------------------------------------------------------------------
// Sandbox setup
// ---------------------------------------------------------------------------

void LuaThemeEngine::setupSandbox() {
  luaL_openlibs(L);

  // --- Remove entire unsafe libraries ---
  lua_pushnil(L);
  lua_setglobal(L, "io");
  lua_pushnil(L);
  lua_setglobal(L, "debug");

  // --- Remove unsafe global functions ---
  lua_pushnil(L);
  lua_setglobal(L, "dofile");
  lua_pushnil(L);
  lua_setglobal(L, "loadfile");

  // --- Sanitize os library ---
  lua_getglobal(L, "os");
  if (lua_istable(L, -1)) {
    const char* unsafe[] = {"execute", "exit",    "remove",
                            "rename",  "tmpname", nullptr};
    for (int i = 0; unsafe[i] != nullptr; i++) {
      lua_pushnil(L);
      lua_setfield(L, -2, unsafe[i]);
    }
  }
  lua_pop(L, 1);

  // --- Sanitize package library ---
  lua_getglobal(L, "package");
  if (lua_istable(L, -1)) {
    lua_pushnil(L);
    lua_setfield(L, -2, "loadlib");
    // Keep package.preload and package.searchers for module loading
  }
  lua_pop(L, 1);

  // keep require and expose safe_require as a compatibility alias
  lua_getglobal(L, "require");
  lua_setglobal(L, "safe_require");
}

bool LuaThemeEngine::loadSchema(const std::string& source) {
  if (luaL_loadbuffer(L, source.data(), source.size(), "@theme_schema.lua") !=
      LUA_OK) {
    lua_pop(L, 1);
    return false;
  }
  if (lua_pcall(L, 0, 1, 0) != LUA_OK) {
    lua_pop(L, 1);
    return false;
  }
  if (!lua_istable(L, -1)) {
    lua_pop(L, 1);
    return false;
  }
  lua_setglobal(L, "__lyra_schema");
  return true;
}

bool LuaThemeEngine::loadStdlib(const std::string& source) {
  if (luaL_loadbuffer(L, source.data(), source.size(), "@theme_stdlib.lua") !=
      LUA_OK) {
    lua_pop(L, 1);
    return false;
  }
  if (lua_pcall(L, 0, 0, 0) != LUA_OK) {
    lua_pop(L, 1);
    return false;
  }
  lua_getglobal(L, "__lyra_normalize_theme");
  bool has_normalize = lua_isfunction(L, -1);
  lua_pop(L, 1);
  return has_normalize;
}

// ---------------------------------------------------------------------------
// Functional API injection
// ---------------------------------------------------------------------------

namespace {

int l_merge(lua_State* L) {
  luaL_checktype(L, 1, LUA_TTABLE);
  luaL_checktype(L, 2, LUA_TTABLE);
  lua_newtable(L);

  lua_pushnil(L);
  while (lua_next(L, 1)) {
    lua_pushvalue(L, -2);
    lua_pushvalue(L, -2);
    lua_settable(L, -5);
    lua_pop(L, 1);
  }

  lua_pushnil(L);
  while (lua_next(L, 2)) {
    lua_pushvalue(L, -2);
    lua_gettable(L, 3);
    int both_tables = lua_istable(L, -1) && lua_istable(L, -2);
    lua_pop(L, 1);

    lua_pushvalue(L, -2);
    if (both_tables) {
      lua_getglobal(L, "merge");
      lua_pushvalue(L, -2);
      lua_gettable(L, 3);
      lua_pushvalue(L, -4);
      lua_call(L, 2, 1);
    } else {
      lua_pushvalue(L, -2);
    }
    lua_settable(L, 3);
    lua_pop(L, 1);
  }

  return 1;
}

int l_insert(lua_State* L) {
  luaL_checktype(L, 1, LUA_TTABLE);
  int pos = static_cast<int>(luaL_checkinteger(L, 2));
  luaL_checkany(L, 3);

  int n = static_cast<int>(lua_rawlen(L, 1));
  if (n == 0) {
    lua_pushnil(L);
    while (lua_next(L, 1)) {
      n++;
      lua_pop(L, 1);
    }
  }

  lua_newtable(L);
  for (int i = 1; i < pos && i <= n; i++) {
    lua_rawgeti(L, 1, i);
    lua_rawseti(L, -2, i);
  }
  lua_pushvalue(L, 3);
  lua_rawseti(L, -2, pos);
  for (int i = pos; i <= n; i++) {
    lua_rawgeti(L, 1, i);
    lua_rawseti(L, -2, i + 1);
  }
  return 1;
}

}  // namespace

void LuaThemeEngine::injectApi() {
  lua_pushcfunction(L, l_merge);
  lua_setglobal(L, "merge");
  lua_pushcfunction(L, l_insert);
  lua_setglobal(L, "insert");
}

// ---------------------------------------------------------------------------
// Search path builder
// ---------------------------------------------------------------------------

namespace {

void collect_search_paths(const std::string& abs_dir,
                          std::vector<std::string>& paths) {
  struct stat st;
  if (stat(abs_dir.c_str(), &st) != 0 || !S_ISDIR(st.st_mode)) return;

  paths.push_back(abs_dir);

  DIR* d = opendir(abs_dir.c_str());
  if (!d) return;

  struct dirent* entry;
  while ((entry = readdir(d)) != nullptr) {
    if (strcmp(entry->d_name, ".") == 0 || strcmp(entry->d_name, "..") == 0)
      continue;
    std::string full = abs_dir + "/" + entry->d_name;
    struct stat child_st;
    if (stat(full.c_str(), &child_st) != 0) continue;
    if (S_ISDIR(child_st.st_mode)) {
      collect_search_paths(full, paths);
    }
  }
  closedir(d);
}

std::string make_lua_path(const std::vector<std::string>& dirs) {
  std::string path;
  for (const auto& d : dirs) {
    if (!path.empty()) path += ';';
    path += d + "/?.lua";
    path += ';';
    path += d + "/?/init.lua";
  }
  return path;
}

}  // namespace

std::string LuaThemeEngine::buildSearchPath(const std::string& themes_dir) {
  if (themes_dir.empty()) return std::string();
  std::vector<std::string> dirs;
  collect_search_paths(themes_dir + "/lib", dirs);
  return make_lua_path(dirs);
}

std::string LuaThemeEngine::buildThemeSearchPath(
    const std::string& theme_path) {
  std::vector<std::string> dirs;

  auto slash = theme_path.find_last_of('/');
  std::string dir;
  std::string filename;
  if (slash == std::string::npos) {
    dir = ".";
    filename = theme_path;
  } else {
    dir = theme_path.substr(0, slash);
    filename = theme_path.substr(slash + 1);
  }

  std::string candidate;
  if (filename == "theme.lua" || filename == "layouts.lua" ||
      filename == "key_list.lua" || filename == "liquid_keyboards.lua") {
    candidate = dir;
  } else {
    auto dot = filename.find_last_of('.');
    std::string stem =
        dot == std::string::npos ? filename : filename.substr(0, dot);
    candidate = dir + "/" + stem;
  }
  collect_search_paths(candidate, dirs);
  return make_lua_path(dirs);
}

void LuaThemeEngine::applySearchPath(const std::string& prefix) {
  std::string full = prefix;
  if (!shared_search_path_.empty()) {
    if (!full.empty()) full += ';';
    full += shared_search_path_;
  }
  lua_getglobal(L, "package");
  if (lua_istable(L, -1)) {
    lua_pushlstring(L, full.data(), full.size());
    lua_setfield(L, -2, "path");
  }
  lua_pop(L, 1);
}

// ---------------------------------------------------------------------------
// Load & execute Lua file → JSON
// ---------------------------------------------------------------------------

namespace {

int traceback_handler(lua_State* L) {
  const char* msg = lua_tostring(L, 1);
  if (msg == nullptr) msg = "(error object is not a string)";
  luaL_traceback(L, L, msg, 2);
  return 1;
}

void reset_loaded_modules(lua_State* L) {
  lua_getfield(L, LUA_REGISTRYINDEX, LUA_LOADED_TABLE);
  if (lua_istable(L, -1)) {
    lua_pushnil(L);
    while (lua_next(L, -2)) {
      lua_pop(L, 1);
      lua_pushvalue(L, -1);
      lua_pushnil(L);
      lua_settable(L, -4);
    }
  }
  lua_getglobal(L, "package");
  lua_pushvalue(L, -2);
  lua_setfield(L, -2, "loaded");
  lua_pop(L, 2);
}

std::string collect_loaded_modules(lua_State* L) {
  std::string modules;
  lua_getglobal(L, "package");
  if (lua_istable(L, -1)) {
    lua_getfield(L, -1, "loaded");
    if (lua_istable(L, -1)) {
      modules = "\nloaded modules:";
      lua_pushnil(L);
      while (lua_next(L, -2)) {
        modules += "\n  '";
        if (lua_type(L, -2) == LUA_TSTRING) {
          modules += lua_tostring(L, -2);
        }
        modules += "' -> ";
        modules += lua_typename(L, lua_type(L, -1));
        lua_pop(L, 1);
      }
    }
    lua_pop(L, 1);
  }
  lua_pop(L, 1);
  return modules;
}

struct LuaLocation {
  std::string source;
  int line = 0;
};

LuaLocation extract_lua_location(const std::string& trace) {
  LuaLocation result;
  auto parse_frame = [](const std::string& text) -> LuaLocation {
    LuaLocation loc;
    size_t pos = 0;
    while (pos < text.size()) {
      size_t end = text.find('\n', pos);
      std::string line = text.substr(
          pos, end == std::string::npos ? std::string::npos : end - pos);
      size_t start = line.find_first_not_of(" \t");
      if (start != std::string::npos) line.erase(0, start);
      size_t in_pos = line.find(": in ");
      if (in_pos != std::string::npos) {
        size_t colon = line.rfind(':', in_pos - 1);
        if (colon != std::string::npos) {
          std::string number = line.substr(colon + 1, in_pos - colon - 1);
          bool digits = !number.empty();
          for (char c : number) {
            if (c < '0' || c > '9') {
              digits = false;
              break;
            }
          }
          std::string source = line.substr(0, colon);
          bool internal =
              source.find("theme_stdlib.lua") != std::string::npos ||
              source.find("theme_schema.lua") != std::string::npos;
          if (digits && !source.empty() && source != "[C]" && !internal &&
              source.find('?') == std::string::npos) {
            loc.source = source;
            loc.line = std::stoi(number);
            return loc;
          }
        }
      }
      if (end == std::string::npos) break;
      pos = end + 1;
    }
    return loc;
  };

  LuaLocation frame = parse_frame(trace);
  if (!frame.source.empty() && frame.line > 0) return frame;

  // Fallback for load errors: "path/file.lua:12: message"
  size_t pos = 0;
  while (pos < trace.size()) {
    size_t end = trace.find('\n', pos);
    std::string line = trace.substr(
        pos, end == std::string::npos ? std::string::npos : end - pos);
    size_t start = line.find_first_not_of(" \t");
    if (start != std::string::npos) line.erase(0, start);
    size_t search = 0;
    while (true) {
      size_t colon = line.find(':', search);
      if (colon == std::string::npos) break;
      size_t digits_end = colon + 1;
      while (digits_end < line.size() && line[digits_end] >= '0' &&
             line[digits_end] <= '9') {
        digits_end++;
      }
      if (digits_end > colon + 1 && digits_end < line.size() &&
          line[digits_end] == ':') {
        std::string source = line.substr(0, colon);
        bool internal = source.find("theme_stdlib.lua") != std::string::npos ||
                        source.find("theme_schema.lua") != std::string::npos;
        if (source != "[C]" && !source.empty() && !internal &&
            source.find('?') == std::string::npos) {
          result.source = source;
          result.line =
              std::stoi(line.substr(colon + 1, digits_end - colon - 1));
          return result;
        }
      }
      search = colon + 1;
    }
    if (end == std::string::npos) break;
    pos = end + 1;
  }
  return result;
}

bool read_structured_error(lua_State* L, std::string& stage,
                           std::string& message, std::string& path) {
  lua_getglobal(L, "__lyra_last_error");
  if (!lua_istable(L, -1)) {
    lua_pop(L, 1);
    return false;
  }
  auto read_field = [&](const char* name, std::string& out) {
    lua_getfield(L, -1, name);
    if (lua_type(L, -1) == LUA_TSTRING) {
      size_t len = 0;
      const char* s = lua_tolstring(L, -1, &len);
      out.assign(s, len);
    }
    lua_pop(L, 1);
  };
  read_field("stage", stage);
  read_field("message", message);
  read_field("path", path);
  lua_pop(L, 1);
  lua_pushnil(L);
  lua_setglobal(L, "__lyra_last_error");
  return true;
}

std::string execute_loaded_chunk(
    lua_State* L, int status, bool normalize,
    const char* normalize_fn = "__lyra_normalize_theme") {
  if (status != LUA_OK) {
    std::string err = lua_tostring(L, -1);
    lua_pop(L, 1);
    LuaLocation loc = extract_lua_location(err);
    return make_error_json("load", err, std::string(), loc.source, loc.line);
  }

  int func = lua_gettop(L);
  lua_pushcfunction(L, traceback_handler);
  lua_insert(L, func);
  status = lua_pcall(L, 0, 1, func);
  if (status != LUA_OK) {
    std::string trace = lua_tostring(L, -1);
    lua_pop(L, 1);
    lua_remove(L, func);
    LuaLocation loc = extract_lua_location(trace);
    std::string stage;
    std::string message;
    std::string path;
    if (read_structured_error(L, stage, message, path)) {
      return make_error_json(stage.empty() ? "exec" : stage, message, path,
                             loc.source, loc.line);
    }
    return make_error_json("exec", trace + collect_loaded_modules(L),
                           std::string(), loc.source, loc.line);
  }
  lua_remove(L, func);

  if (lua_isnil(L, -1)) {
    lua_pop(L, 1);
    return "{}";
  }

  int root_index = lua_gettop(L);
  if (normalize) {
    lua_pushcfunction(L, traceback_handler);
    int handler_index = lua_gettop(L);
    lua_getglobal(L, normalize_fn);
    if (lua_isfunction(L, -1)) {
      lua_pushvalue(L, root_index);
      if (lua_pcall(L, 1, 1, handler_index) != LUA_OK) {
        std::string err = lua_tostring(L, -1);
        lua_pop(L, 1);
        lua_remove(L, handler_index);
        LuaLocation loc = extract_lua_location(err);
        std::string stage;
        std::string message;
        std::string path;
        if (read_structured_error(L, stage, message, path)) {
          lua_pop(L, 1);  // root
          return make_error_json(stage.empty() ? "validate" : stage, message,
                                 path, loc.source, loc.line);
        }
        lua_pop(L, 1);  // root
        return make_error_json("validate", err, std::string(), loc.source,
                               loc.line);
      }
      lua_remove(L, handler_index);
      lua_replace(L, root_index);
      root_index = lua_gettop(L);
    } else {
      lua_pop(L, 1);
      lua_pop(L, 1);  // handler
    }

    LuaJsonError action_error;
    if (!dedup_theme_actions(L, root_index, &action_error)) {
      lua_pop(L, 1);
      return make_error_json("validate", action_error.message,
                             action_error.path);
    }
  }

  LuaJsonOptions options;
  std::string json;
  LuaJsonError encode_error;
  if (!lua_to_json(L, root_index, options, &json, &encode_error)) {
    lua_pop(L, 1);
    return make_error_json("encode", encode_error.message, encode_error.path);
  }
  lua_pop(L, 1);
  return json;
}

std::string load_and_serialize(
    lua_State* L, const std::string& path, bool normalize,
    const char* normalize_fn = "__lyra_normalize_theme") {
  reset_loaded_modules(L);
  return execute_loaded_chunk(L, luaL_loadfile(L, path.c_str()), normalize,
                              normalize_fn);
}

std::string load_bytes_and_serialize(
    lua_State* L, const std::string& source, const std::string& chunk_name,
    bool normalize, const char* normalize_fn = "__lyra_normalize_theme") {
  reset_loaded_modules(L);
  return execute_loaded_chunk(
      L, luaL_loadbuffer(L, source.data(), source.size(), chunk_name.c_str()),
      normalize, normalize_fn);
}

}  // namespace

std::string LuaThemeEngine::loadTheme(const std::string& path) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(buildThemeSearchPath(path));
  return load_and_serialize(L, path, true);
}

std::string LuaThemeEngine::loadThemeFromBytes(const std::string& source,
                                               const std::string& chunk_name) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(std::string());
  return load_bytes_and_serialize(L, source, chunk_name, true);
}

std::string LuaThemeEngine::loadLayoutPackage(const std::string& path) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(buildThemeSearchPath(path));
  return load_and_serialize(L, path, true, "__lyra_normalize_layout_package");
}

std::string LuaThemeEngine::loadLayoutPackageFromBytes(
    const std::string& source, const std::string& chunk_name) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(std::string());
  return load_bytes_and_serialize(L, source, chunk_name, true,
                                  "__lyra_normalize_layout_package");
}

std::string LuaThemeEngine::loadKeyList(const std::string& path) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(buildThemeSearchPath(path));
  return load_and_serialize(L, path, true, "__lyra_normalize_key_list");
}

std::string LuaThemeEngine::loadKeyListFromBytes(
    const std::string& source, const std::string& chunk_name) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(std::string());
  return load_bytes_and_serialize(L, source, chunk_name, true,
                                  "__lyra_normalize_key_list");
}

std::string LuaThemeEngine::loadLiquidKeyboards(const std::string& path) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(buildThemeSearchPath(path));
  return load_and_serialize(L, path, true, "__lyra_normalize_liquid_keyboards");
}

std::string LuaThemeEngine::loadLiquidKeyboardsFromBytes(
    const std::string& source, const std::string& chunk_name) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(std::string());
  return load_bytes_and_serialize(L, source, chunk_name, true,
                                  "__lyra_normalize_liquid_keyboards");
}

std::string LuaThemeEngine::loadSoundEffect(const std::string& path) {
  std::lock_guard<std::mutex> lock(mutex_);
  if (L == nullptr) return make_error_json("load", "not initialized");
  applySearchPath(std::string());
  return load_and_serialize(L, path, false);
}

// ---------------------------------------------------------------------------
// YAML parsing via yaml-cpp
// ---------------------------------------------------------------------------

std::string LuaThemeEngine::parseYaml(const std::string& path,
                                      const std::string& key_path) {
  std::lock_guard<std::mutex> lock(mutex_);
  try {
    YAML::Node root = YAML::LoadFile(path);
    if (!root) return "null";

    YAML::Node current = root;
    if (!key_path.empty()) {
      std::string remaining = key_path;
      size_t pos;
      while ((pos = remaining.find('.')) != std::string::npos) {
        std::string key = remaining.substr(0, pos);
        remaining = remaining.substr(pos + 1);
        if (!current[key]) return "null";
        current = current[key];
      }
      if (!current[remaining]) return "null";
      current = current[remaining];
    }

    std::string out;
    LuaJsonError error;
    if (!yaml_to_json(current, &out, &error)) {
      return make_error_json("load", error.message, error.path);
    }
    return out;
  } catch (const YAML::Exception& e) {
    return make_error_json("load", std::string(e.what()));
  }
}

}  // namespace lua_theme
