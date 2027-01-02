/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include <jni.h>

#include <string>

#include "lua_sandbox.h"

#define PACKAGE "com/carlson/lyraime/data/theme/LuaThemeBridge"

static void throwRuntime(JNIEnv* env, const std::string& msg) {
  jclass exClass = env->FindClass("java/lang/RuntimeException");
  if (exClass != nullptr) {
    env->ThrowNew(exClass, msg.c_str());
  }
}

extern "C" {

JNIEXPORT void JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeInit(
    JNIEnv* env, jclass, jstring themesDir, jstring userThemesDir,
    jstring stdlibSource, jstring schemaSource) {
  const char* dir = env->GetStringUTFChars(themesDir, nullptr);
  const char* userDir = env->GetStringUTFChars(userThemesDir, nullptr);
  const char* stdlib = env->GetStringUTFChars(stdlibSource, nullptr);
  const char* schema = env->GetStringUTFChars(schemaSource, nullptr);
  bool ok =
      lua_theme::LuaThemeEngine::instance().init(dir, userDir, stdlib, schema);
  env->ReleaseStringUTFChars(schemaSource, schema);
  env->ReleaseStringUTFChars(stdlibSource, stdlib);
  env->ReleaseStringUTFChars(userThemesDir, userDir);
  env->ReleaseStringUTFChars(themesDir, dir);
  if (!ok) {
    throwRuntime(env, "Failed to initialize Lua sandbox");
  }
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadTheme(
    JNIEnv* env, jclass, jstring path) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  std::string json = lua_theme::LuaThemeEngine::instance().loadTheme(p);
  env->ReleaseStringUTFChars(path, p);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadThemeFromBytes(
    JNIEnv* env, jclass, jbyteArray source, jstring chunk_name) {
  jsize length = env->GetArrayLength(source);
  std::string buffer;
  if (length > 0) {
    buffer.resize(static_cast<size_t>(length));
    env->GetByteArrayRegion(source, 0, length,
                            reinterpret_cast<jbyte*>(buffer.data()));
  }
  const char* name = env->GetStringUTFChars(chunk_name, nullptr);
  std::string json =
      lua_theme::LuaThemeEngine::instance().loadThemeFromBytes(buffer, name);
  env->ReleaseStringUTFChars(chunk_name, name);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadLayoutPackage(
    JNIEnv* env, jclass, jstring path) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  std::string json = lua_theme::LuaThemeEngine::instance().loadLayoutPackage(p);
  env->ReleaseStringUTFChars(path, p);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadLayoutPackageFromBytes(
    JNIEnv* env, jclass, jbyteArray source, jstring chunk_name) {
  jsize length = env->GetArrayLength(source);
  std::string buffer;
  if (length > 0) {
    buffer.resize(static_cast<size_t>(length));
    env->GetByteArrayRegion(source, 0, length,
                            reinterpret_cast<jbyte*>(buffer.data()));
  }
  const char* name = env->GetStringUTFChars(chunk_name, nullptr);
  std::string json =
      lua_theme::LuaThemeEngine::instance().loadLayoutPackageFromBytes(buffer,
                                                                       name);
  env->ReleaseStringUTFChars(chunk_name, name);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadKeyList(
    JNIEnv* env, jclass, jstring path) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  std::string json = lua_theme::LuaThemeEngine::instance().loadKeyList(p);
  env->ReleaseStringUTFChars(path, p);
  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadKeyListFromBytes(
    JNIEnv* env, jclass, jbyteArray source, jstring chunk_name) {
  jsize length = env->GetArrayLength(source);
  std::string buffer;
  if (length > 0) {
    buffer.resize(static_cast<size_t>(length));
    env->GetByteArrayRegion(source, 0, length,
                            reinterpret_cast<jbyte*>(buffer.data()));
  }
  const char* name = env->GetStringUTFChars(chunk_name, nullptr);
  std::string json =
      lua_theme::LuaThemeEngine::instance().loadKeyListFromBytes(buffer, name);
  env->ReleaseStringUTFChars(chunk_name, name);
  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadLiquidKeyboards(
    JNIEnv* env, jclass, jstring path) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  std::string json =
      lua_theme::LuaThemeEngine::instance().loadLiquidKeyboards(p);
  env->ReleaseStringUTFChars(path, p);
  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadLiquidKeyboardsFromBytes(
    JNIEnv* env, jclass, jbyteArray source, jstring chunk_name) {
  jsize length = env->GetArrayLength(source);
  std::string buffer;
  if (length > 0) {
    buffer.resize(static_cast<size_t>(length));
    env->GetByteArrayRegion(source, 0, length,
                            reinterpret_cast<jbyte*>(buffer.data()));
  }
  const char* name = env->GetStringUTFChars(chunk_name, nullptr);
  std::string json =
      lua_theme::LuaThemeEngine::instance().loadLiquidKeyboardsFromBytes(buffer,
                                                                         name);
  env->ReleaseStringUTFChars(chunk_name, name);
  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeLoadSoundEffect(
    JNIEnv* env, jclass, jstring path) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  std::string json = lua_theme::LuaThemeEngine::instance().loadSoundEffect(p);
  env->ReleaseStringUTFChars(path, p);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeParseYaml(
    JNIEnv* env, jclass, jstring path, jstring keyPath) {
  const char* p = env->GetStringUTFChars(path, nullptr);
  const char* kp = env->GetStringUTFChars(keyPath, nullptr);
  std::string json = lua_theme::LuaThemeEngine::instance().parseYaml(p, kp);
  env->ReleaseStringUTFChars(keyPath, kp);
  env->ReleaseStringUTFChars(path, p);

  if (json.find("{\"error\":") == 0) {
    throwRuntime(env, json);
    return nullptr;
  }
  return env->NewStringUTF(json.c_str());
}

JNIEXPORT void JNICALL
Java_com_carlson_lyraime_data_theme_LuaThemeBridge_nativeDestroy(JNIEnv*,
                                                                 jclass) {
  lua_theme::LuaThemeEngine::instance().destroy();
}

}  // extern "C"
