# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

find_package(Opencc REQUIRED)

file(
  GLOB RIME_JNI_SOURCES CONFIGURE_DEPENDS
  "${CMAKE_CURRENT_SOURCE_DIR}/*.cc")
add_library(rime_jni SHARED ${RIME_JNI_SOURCES})
target_link_libraries(rime_jni PRIVATE rime-static ${Opencc_LIBRARY}
                                   lyraime-reproducible-build)
target_include_directories(
  rime_jni PRIVATE
  "${CMAKE_BINARY_DIR}/librime/src"
  "${CMAKE_SOURCE_DIR}/librime/src"
  "${CMAKE_SOURCE_DIR}/librime-plugins/librime-disambiguation"
  "${CMAKE_SOURCE_DIR}/librime-plugins/librime-ids-reverse/src"
  "${X11Keysym}"
  "${Opencc_INCLUDE_PATH}")
