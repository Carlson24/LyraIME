# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

# if you want to add some new plugins, add them to librime_jni/rime_jni.cc too
set(RIME_PLUGINS librime-lua librime-octagram librime-user-predict librime-calculator librime-ids-reverse librime-rewrite librime-disambiguation librime-js)

# symlink plugins
foreach(plugin ${RIME_PLUGINS})
  if(NOT EXISTS "${CMAKE_SOURCE_DIR}/librime/plugins/${plugin}")
    file(CREATE_LINK "${CMAKE_SOURCE_DIR}/librime-plugins/${plugin}"
         "${CMAKE_SOURCE_DIR}/librime/plugins/${plugin}" COPY_ON_ERROR SYMBOLIC)
  endif()
endforeach()

# librime-lua
if(NOT EXISTS "${CMAKE_SOURCE_DIR}/librime/plugins/librime-lua/thirdparty")
  file(CREATE_LINK "${CMAKE_SOURCE_DIR}/librime-plugins/librime-lua-deps"
       "${CMAKE_SOURCE_DIR}/librime/plugins/librime-lua/thirdparty"
       COPY_ON_ERROR SYMBOLIC)
endif()

option(BUILD_TEST "Build librime tests" OFF)
option(BUILD_STATIC "Build librime statically" ON)
set(BUILD_TOOLS OFF CACHE BOOL "" FORCE)
add_compile_definitions(KENLM_MAX_ORDER=16)
add_subdirectory(librime)

# librime
target_compile_options(rime-static PRIVATE "-Wno-deprecated-declarations")
target_link_libraries(rime-static PRIVATE lyraime-reproducible-build)

# plugins
foreach(
  __objs
  rime-lua-objs
  rime-octagram-objs
  rime-user-predict-objs
  rime-calculator-objs
  rime-ids-reverse-objs
  rime-rewrite-objs
  rime-disambiguation-objs
  rime-js-objs)
  target_link_libraries(${__objs} PRIVATE lyraime-reproducible-build)
endforeach()

target_link_libraries(qjs PRIVATE lyraime-reproducible-build)
