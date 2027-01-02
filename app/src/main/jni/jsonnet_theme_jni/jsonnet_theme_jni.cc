/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include <jni.h>
#include <limits.h>
#include <sys/stat.h>
#include <unistd.h>

#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iterator>
#include <mutex>
#include <string>
#include <vector>

extern "C" {
#include <libjsonnet.h>
}

namespace {

constexpr const char* kStdlibImport = "lyra.libsonnet";
constexpr size_t kMaxImportBytes = 4 * 1024 * 1024;
constexpr size_t kMaxSourceBytes = 4 * 1024 * 1024;

class JsonnetThemeEngine {
 public:
  static JsonnetThemeEngine& instance() {
    static JsonnetThemeEngine engine;
    return engine;
  }

  JsonnetThemeEngine(const JsonnetThemeEngine&) = delete;
  JsonnetThemeEngine& operator=(const JsonnetThemeEngine&) = delete;

  void init(const std::string& themes_dir, const std::string& layouts_dir,
            const std::string& stdlib_source) {
    std::lock_guard<std::mutex> lock(mutex_);
    themes_dir_ = canonicalDir(themes_dir);
    layouts_dir_ = canonicalDir(layouts_dir);
    stdlib_source_ = stdlib_source;
    initialized_ = true;
  }

  void destroy() {
    std::lock_guard<std::mutex> lock(mutex_);
    themes_dir_.clear();
    layouts_dir_.clear();
    stdlib_source_.clear();
    initialized_ = false;
  }

  std::string evaluateFile(const std::string& path) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (!initialized_)
      return errorJson("load", "Jsonnet engine is not initialized");
    return evaluate([&](JsonnetVm* vm) {
      int error = 0;
      char* output = jsonnet_evaluate_file(vm, path.c_str(), &error);
      std::string result = takeOutput(vm, output, error);
      return result;
    });
  }

  std::string evaluateSource(const std::string& source,
                             const std::string& filename) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (!initialized_)
      return errorJson("load", "Jsonnet engine is not initialized");
    if (source.size() > kMaxSourceBytes) {
      return errorJson("load", "theme source is too large");
    }
    return evaluate([&](JsonnetVm* vm) {
      int error = 0;
      char* output = jsonnet_evaluate_snippet(vm, filename.c_str(),
                                              source.c_str(), &error);
      std::string result = takeOutput(vm, output, error);
      return result;
    });
  }

 private:
  struct ImportContext {
    JsonnetVm* vm = nullptr;
    const JsonnetThemeEngine* engine = nullptr;
  };

  JsonnetThemeEngine() = default;

  static std::string canonicalDir(const std::string& path) {
    if (path.empty()) return {};
    char resolved[PATH_MAX];
    if (realpath(path.c_str(), resolved) != nullptr) return resolved;
    return path;
  }

  static bool isWithinRoot(const std::string& path, const std::string& root) {
    if (root.empty() || path.empty()) return false;
    if (path == root) return true;
    if (path.size() <= root.size()) return false;
    return path.compare(0, root.size(), root) == 0 && path[root.size()] == '/';
  }

  static char* allocate(JsonnetVm* vm, const char* data, size_t size,
                        bool null_terminate = false) {
    size_t total = size + (null_terminate ? 1 : 0);
    if (total == 0) return nullptr;
    char* buffer = jsonnet_realloc(vm, nullptr, total);
    if (size > 0) memcpy(buffer, data, size);
    if (null_terminate) buffer[size] = '\0';
    return buffer;
  }

  static char* allocateString(JsonnetVm* vm, const std::string& value) {
    return allocate(vm, value.data(), value.size(), true);
  }

  static bool readFile(const std::string& path, std::string* out) {
    struct stat st;
    if (stat(path.c_str(), &st) != 0 || !S_ISREG(st.st_mode)) return false;
    if (st.st_size < 0 || static_cast<size_t>(st.st_size) > kMaxImportBytes) {
      return false;
    }
    std::ifstream input(path, std::ios::binary);
    if (!input) return false;
    out->assign(std::istreambuf_iterator<char>(input),
                std::istreambuf_iterator<char>());
    return !input.bad();
  }

  bool resolveImport(const std::string& base, const std::string& rel,
                     std::string* resolved_path) const {
    if (rel.empty() || rel[0] == '/') return false;
    std::vector<std::string> candidates;
    if (!base.empty() && base[0] != '@') {
      candidates.push_back(base + "/" + rel);
    }
    if (!themes_dir_.empty()) {
      candidates.push_back(themes_dir_ + "/lib/" + rel);
      candidates.push_back(themes_dir_ + "/" + rel);
    }
    if (!layouts_dir_.empty()) {
      candidates.push_back(layouts_dir_ + "/lib/" + rel);
    }
    for (const auto& candidate : candidates) {
      char resolved[PATH_MAX];
      if (realpath(candidate.c_str(), resolved) == nullptr) continue;
      std::string path(resolved);
      struct stat st;
      if (stat(path.c_str(), &st) != 0 || !S_ISREG(st.st_mode)) continue;
      if (!isWithinRoot(path, themes_dir_) &&
          !isWithinRoot(path, layouts_dir_)) {
        continue;
      }
      *resolved_path = path;
      return true;
    }
    return false;
  }

  static int importCallback(void* raw_ctx, const char* base, const char* rel,
                            char** found_here, char** buf, size_t* buflen) {
    auto* ctx = static_cast<ImportContext*>(raw_ctx);
    JsonnetVm* vm = ctx->vm;
    const JsonnetThemeEngine& engine = *ctx->engine;
    *found_here = nullptr;
    *buf = nullptr;
    *buflen = 0;

    std::string relative = rel != nullptr ? rel : "";
    if (relative == kStdlibImport) {
      if (engine.stdlib_source_.empty()) {
        const char* message = "bundled theme stdlib is not available";
        *buf = allocateString(vm, message);
        *buflen = strlen(message);
        return 1;
      }
      *found_here = allocateString(vm, kStdlibImport);
      *buf = allocate(vm, engine.stdlib_source_.data(),
                      engine.stdlib_source_.size());
      *buflen = engine.stdlib_source_.size();
      return 0;
    }

    std::string base_dir = base != nullptr ? base : "";
    while (!base_dir.empty() && base_dir.back() == '/') base_dir.pop_back();
    std::string resolved;
    if (!engine.resolveImport(base_dir, relative, &resolved)) {
      std::string message =
          "import is outside the allowed theme directories: " + relative;
      *buf = allocateString(vm, message);
      *buflen = message.size();
      return 1;
    }
    std::string content;
    if (!readFile(resolved, &content)) {
      std::string message = "unable to read import: " + relative;
      *buf = allocateString(vm, message);
      *buflen = message.size();
      return 1;
    }
    *found_here = allocateString(vm, resolved);
    *buf = allocate(vm, content.data(), content.size());
    *buflen = content.size();
    return 0;
  }

  static std::string takeOutput(JsonnetVm* vm, char* output, int error) {
    std::string result = output != nullptr ? output : "";
    if (output != nullptr) jsonnet_realloc(vm, output, 0);
    if (error) return normalizeError(result);
    return result;
  }

  template <typename Eval>
  std::string evaluate(Eval&& eval) const {
    JsonnetVm* vm = jsonnet_make();
    if (vm == nullptr) return errorJson("load", "Failed to create Jsonnet VM");
    jsonnet_max_stack(vm, 256);
    jsonnet_max_trace(vm, 20);
    jsonnet_set_trailing_newline(vm, 0);
    ImportContext context{vm, this};
    jsonnet_import_callback(vm, importCallback, &context);
    std::string result = eval(vm);
    jsonnet_destroy(vm);
    return result;
  }

  struct Location {
    std::string source;
    int line = 0;
  };

  static bool isDigits(char c) { return c >= '0' && c <= '9'; }

  static Location parseLocation(const std::string& raw) {
    size_t pos = 0;
    while (pos < raw.size()) {
      size_t i = pos;
      while (i < raw.size()) {
        if (raw[i] != ':') {
          ++i;
          continue;
        }
        size_t line_start = i + 1;
        size_t line_end = line_start;
        while (line_end < raw.size() && isDigits(raw[line_end])) ++line_end;
        if (line_end == line_start) {
          ++i;
          continue;
        }
        if (line_end >= raw.size() || raw[line_end] != ':') {
          ++i;
          continue;
        }
        size_t source_start = i;
        while (source_start > pos && raw[source_start - 1] != ' ' &&
               raw[source_start - 1] != '\t' && raw[source_start - 1] != '\n' &&
               raw[source_start - 1] != '(' && raw[source_start - 1] != '"') {
          --source_start;
        }
        std::string source = raw.substr(source_start, i - source_start);
        if (!source.empty() && source[0] != '/') {
          // Accept relative paths and virtual names as well; reject prose.
          bool plausible = source.find('.') != std::string::npos ||
                           source.find('/') != std::string::npos;
          if (!plausible) {
            ++i;
            continue;
          }
        }
        Location location;
        location.source = source;
        location.line =
            std::atoi(raw.substr(line_start, line_end - line_start).c_str());
        if (!location.source.empty() && location.line > 0) return location;
        ++i;
      }
      ++pos;
    }
    return {};
  }

  static std::string escapeJson(const std::string& value) {
    std::string out;
    out.reserve(value.size() + 16);
    for (unsigned char c : value) {
      switch (c) {
        case '"':
          out += "\\\"";
          break;
        case '\\':
          out += "\\\\";
          break;
        case '\b':
          out += "\\b";
          break;
        case '\f':
          out += "\\f";
          break;
        case '\n':
          out += "\\n";
          break;
        case '\r':
          out += "\\r";
          break;
        case '\t':
          out += "\\t";
          break;
        default:
          if (c < 0x20) {
            char buffer[8];
            snprintf(buffer, sizeof(buffer), "\\u%04x", c);
            out += buffer;
          } else {
            out += static_cast<char>(c);
          }
      }
    }
    return out;
  }

  static std::string normalizeError(const std::string& raw) {
    std::string stage =
        raw.find("STATIC ERROR:") != std::string::npos ? "load" : "exec";
    Location location = parseLocation(raw);
    std::string json = "{\"error\":{\"stage\":\"" + stage +
                       "\",\"message\":\"" + escapeJson(raw) + "\"";
    if (!location.source.empty()) {
      json += ",\"source\":\"" + escapeJson(location.source) + "\"";
    }
    if (location.line > 0) {
      json += ",\"line\":" + std::to_string(location.line);
    }
    json += "}}";
    return json;
  }

  static std::string errorJson(const std::string& stage,
                               const std::string& message) {
    return "{\"error\":{\"stage\":\"" + stage + "\",\"message\":\"" +
           escapeJson(message) + "\"}}";
  }

  mutable std::mutex mutex_;
  std::string themes_dir_;
  std::string layouts_dir_;
  std::string stdlib_source_;
  bool initialized_ = false;
};

void throwRuntime(JNIEnv* env, const std::string& message) {
  jclass ex_class = env->FindClass("java/lang/RuntimeException");
  if (ex_class != nullptr) env->ThrowNew(ex_class, message.c_str());
}

std::string readJString(JNIEnv* env, jstring value) {
  if (value == nullptr) return {};
  const char* chars = env->GetStringUTFChars(value, nullptr);
  if (chars == nullptr) return {};
  std::string result(chars);
  env->ReleaseStringUTFChars(value, chars);
  return result;
}

std::string readByteArray(JNIEnv* env, jbyteArray source) {
  if (source == nullptr) return {};
  jsize length = env->GetArrayLength(source);
  if (length <= 0) return {};
  std::string buffer(static_cast<size_t>(length), '\0');
  env->GetByteArrayRegion(source, 0, length,
                          reinterpret_cast<jbyte*>(buffer.data()));
  return buffer;
}

bool isErrorResult(const std::string& result) {
  return result.rfind("{\"error\":", 0) == 0;
}

jstring returnResult(JNIEnv* env, const std::string& result) {
  if (isErrorResult(result)) {
    throwRuntime(env, result);
    return nullptr;
  }
  return env->NewStringUTF(result.c_str());
}

}  // namespace

#define PACKAGE "com/carlson/lyraime/data/theme/JsonnetThemeBridge"

extern "C" {

JNIEXPORT void JNICALL
Java_com_carlson_lyraime_data_theme_JsonnetThemeBridge_nativeInit(
    JNIEnv* env, jclass, jstring themes_dir, jstring layouts_dir,
    jstring stdlib_source) {
  JsonnetThemeEngine::instance().init(readJString(env, themes_dir),
                                      readJString(env, layouts_dir),
                                      readJString(env, stdlib_source));
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_JsonnetThemeBridge_nativeEvalFile(
    JNIEnv* env, jclass, jstring path) {
  std::string result =
      JsonnetThemeEngine::instance().evaluateFile(readJString(env, path));
  return returnResult(env, result);
}

JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_data_theme_JsonnetThemeBridge_nativeEvalSource(
    JNIEnv* env, jclass, jbyteArray source, jstring filename) {
  std::string result = JsonnetThemeEngine::instance().evaluateSource(
      readByteArray(env, source), readJString(env, filename));
  return returnResult(env, result);
}

JNIEXPORT void JNICALL
Java_com_carlson_lyraime_data_theme_JsonnetThemeBridge_nativeDestroy(JNIEnv*,
                                                                     jclass) {
  JsonnetThemeEngine::instance().destroy();
}

}  // extern "C"
