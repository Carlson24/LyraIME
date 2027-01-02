# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

cmake_minimum_required(VERSION 4.1)

project(lyraime VERSION 5.5.0)

list(PREPEND CMAKE_MODULE_PATH "${CMAKE_CURRENT_SOURCE_DIR}/cmake")

# For reproducible builds: strip absolute source paths from debug info, and omit
# the linker build-id (GNU hash is enough above API 22).
add_library(lyraime-reproducible-build INTERFACE)
target_compile_options(
  lyraime-reproducible-build INTERFACE
  "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=.")
target_link_options(lyraime-reproducible-build INTERFACE
                    "LINKER:--build-id=none")

# general options
# Must reset the cached value on every configure: sherpa-onnx below forces
# BUILD_SHARED_LIBS=ON in the same cache, and librime (configured earlier)
# expects a static rime-static target.
set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build shared libraries" FORCE)
option(BUILD_TESTING "Build tests" OFF)

# ---- shared: yaml-cpp (used by both rime and lua theme) ----
option(YAML_CPP_BUILD_TOOLS "Build yaml-cpp tools" OFF)
option(YAML_CPP_BUILD_TESTS "Build yaml-cpp tests" OFF)
option(YAML_CPP_INSTALL "Install yaml-cpp" OFF)
add_subdirectory(yaml-cpp)

# ---- jsonnet (theme engine) ----
find_package(Python3 REQUIRED COMPONENTS Interpreter)
set(PYTHON_EXECUTABLE "${Python3_EXECUTABLE}")
set(BUILD_JSONNET OFF CACHE BOOL "Build jsonnet CLI" FORCE)
set(BUILD_JSONNETFMT OFF CACHE BOOL "Build jsonnetfmt CLI" FORCE)
set(BUILD_TESTS OFF CACHE BOOL "Build jsonnet tests" FORCE)
set(BUILD_STATIC_LIBS ON CACHE BOOL "Build static libjsonnet" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "Build shared libjsonnet" FORCE)
set(BUILD_MAN_PAGES OFF CACHE BOOL "Build jsonnet man pages" FORCE)
add_subdirectory(jsonnet)
set_target_properties(jsonnet_obj_static PROPERTIES POSITION_INDEPENDENT_CODE ON)
# The Jsonnet interpreter is performance-sensitive even in debug packages.
target_compile_options(
  jsonnet_obj_static PRIVATE
  "$<$<CONFIG:Debug>:-O2>"
  "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=.")
target_compile_options(
  jsonnet_static PRIVATE
  "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=.")

# ---- rime (snappy, leveldb, marisa, opencc, boost, rime, librime_jni) ----
include(Boost)

# snappy: enable compression for leveldb
option(SNAPPY_BUILD_TESTS "Build snappy tests" OFF)
option(SNAPPY_BUILD_BENCHMARKS "Build snappy benchmarks" OFF)
option(SNAPPY_INSTALL "Install snappy" OFF)
add_subdirectory(librime-plugins/snappy)

# leveldb
set(HAVE_SNAPPY TRUE)
option(LEVELDB_BUILD_TESTS "Build leveldb tests" OFF)
option(LEVELDB_BUILD_BENCHMARKS "Build leveldb benchmarks" OFF)
option(LEVELDB_INSTALL "Install leveldb" OFF)
add_subdirectory(librime-plugins/leveldb)

# marisa
add_subdirectory(librime/deps/marisa-trie)
set(LIBMARISA marisa)
option(USE_SYSTEM_MARISA "Use the system marisa library" ON)
# marisa exports its build tree (export(EXPORT MarisaTargets)), so it cannot
# depend on a non-exported target here; set the option directly instead.
target_compile_options(
  marisa PRIVATE "-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=.")

# opencc
add_subdirectory(OpenCC)
# OpenCC uses the plain signature, so this one must be plain as well.
target_link_libraries(libopencc lyraime-reproducible-build)
include(OpenccWorkarounds)

# keysym.h is shipped in librime/include for cross-compilation; the include
# directory is added to the targets that actually need it (see librime_jni).
set(X11Keysym "${CMAKE_SOURCE_DIR}/librime/include")

include(Rime)

add_subdirectory(librime_jni)

# ---- jsonnet_theme_jni ----
add_subdirectory(jsonnet_theme_jni)

# ---- sherpa-onnx (voice ASR with optional QNN) ----
# Download the onnxruntime shared libs up front so that libonnxruntime.so is
# always available locally for pre-packaging into the APK.
include(OnnxRuntime)

# Point sherpa-onnx's cmake module to the downloaded onnxruntime shared libs
set(ENV{SHERPA_ONNXRUNTIME_LIB_DIR} "${SHERPA_ONNXRUNTIME_LIB_DIR}")
set(ENV{SHERPA_ONNXRUNTIME_INCLUDE_DIR} "${SHERPA_ONNXRUNTIME_INCLUDE_DIR}")

set(SHERPA_ONNX_ENABLE_PYTHON OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_TESTS OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_CHECK OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_PORTAUDIO OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_WEBSOCKET OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_GPU OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_BINARY OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_TTS OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_SPEAKER_DIARIZATION OFF CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_JNI ON CACHE BOOL "" FORCE)
set(SHERPA_ONNX_ENABLE_C_API ON CACHE BOOL "" FORCE)
set(SHERPA_ONNX_LINK_LIBSTDCPP_STATICALLY ON CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)

if(CMAKE_ANDROID_ARCH_ABI STREQUAL arm64-v8a AND (DEFINED ENV{QNN_SDK_ROOT} OR NOT QNN_SDK_ROOT STREQUAL ""))
  if(NOT DEFINED ENV{QNN_SDK_ROOT} AND NOT QNN_SDK_ROOT STREQUAL "")
    set(ENV{QNN_SDK_ROOT} "${QNN_SDK_ROOT}")
  endif()
  set(SHERPA_ONNX_ENABLE_QNN ON CACHE BOOL "" FORCE)
else()
  set(SHERPA_ONNX_ENABLE_QNN OFF CACHE BOOL "" FORCE)
endif()

add_subdirectory(sherpa-onnx)
