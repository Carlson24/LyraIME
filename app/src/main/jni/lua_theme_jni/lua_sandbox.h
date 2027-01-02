/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#pragma once

#include <mutex>
#include <string>

extern "C" {
#include <lua.h>
}

namespace lua_theme {

class LuaThemeEngine {
 public:
  static LuaThemeEngine& instance();

  LuaThemeEngine(LuaThemeEngine const&) = delete;
  void operator=(LuaThemeEngine const&) = delete;

  bool init(const std::string& themes_dir, const std::string& user_themes_dir,
            const std::string& stdlib_source = std::string(),
            const std::string& schema_source = std::string());
  void destroy();

  std::string loadTheme(const std::string& path);
  std::string loadThemeFromBytes(const std::string& source,
                                 const std::string& chunk_name);
  std::string loadLayoutPackage(const std::string& path);
  std::string loadLayoutPackageFromBytes(const std::string& source,
                                         const std::string& chunk_name);
  std::string loadKeyList(const std::string& path);
  std::string loadKeyListFromBytes(const std::string& source,
                                   const std::string& chunk_name);
  std::string loadLiquidKeyboards(const std::string& path);
  std::string loadLiquidKeyboardsFromBytes(const std::string& source,
                                           const std::string& chunk_name);
  std::string loadSoundEffect(const std::string& path);
  std::string parseYaml(const std::string& path, const std::string& key_path);

  bool isInitialized() const { return L != nullptr; }

 private:
  LuaThemeEngine() = default;
  ~LuaThemeEngine();

  void setupSandbox();
  bool loadSchema(const std::string& source);
  bool loadStdlib(const std::string& source);
  void injectApi();
  std::string buildSearchPath(const std::string& themes_dir);
  std::string buildThemeSearchPath(const std::string& theme_path);
  void applySearchPath(const std::string& prefix);

  lua_State* L = nullptr;
  std::string themes_dir_;
  std::string user_themes_dir_;
  std::string shared_search_path_;
  mutable std::mutex mutex_;
};

}  // namespace lua_theme
