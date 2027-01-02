# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

file(
  GLOB JSONNET_THEME_JNI_SOURCES CONFIGURE_DEPENDS
  "${CMAKE_CURRENT_SOURCE_DIR}/*.cc")
add_library(jsonnet_theme_jni SHARED ${JSONNET_THEME_JNI_SOURCES})
target_link_libraries(jsonnet_theme_jni PRIVATE jsonnet_static
                                                lyraime-reproducible-build)
target_include_directories(jsonnet_theme_jni PRIVATE
  "${CMAKE_SOURCE_DIR}/jsonnet/include"
)
