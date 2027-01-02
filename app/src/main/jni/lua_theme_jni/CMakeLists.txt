# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

file(
  GLOB LUA_THEME_JNI_SOURCES CONFIGURE_DEPENDS
  "${CMAKE_CURRENT_SOURCE_DIR}/*.cc")
add_library(lua_theme_jni SHARED ${LUA_THEME_JNI_SOURCES})
target_link_libraries(lua_theme_jni PRIVATE lua55 yaml-cpp
                                         lyraime-reproducible-build)
target_include_directories(lua_theme_jni PRIVATE
  "${LUA55_DIR}"
  "${RAPIDJSON_INCLUDE_DIR}"
  "${CMAKE_SOURCE_DIR}/yaml-cpp/include"
)
