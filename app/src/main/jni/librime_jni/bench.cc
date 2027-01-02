/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

// JNI wrapper around the rime_bench workload. The benchmark runs inside a
// dedicated ":bench" app process, so it can call setup/initialize/finalize
// without interfering with the IME's Rime instance.

#include <jni.h>
#include <rime_api.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <iomanip>
#include <iterator>
#include <mutex>
#include <sstream>
#include <string>
#include <string_view>
#include <vector>

#include "jni-utils.h"

namespace {

using Clock = std::chrono::steady_clock;

constexpr int kNumBuckets = 5;
const char* const kBucketNames[kNumBuckets] = {
    "1-2 keys", "3-4 keys", "5-7 keys", "8-11 keys", "12+ keys"};

const char* const kDefaultCorpus[] = {
    "a",
    "e",
    "ni",
    "wo",
    "de",
    "shi",
    "xiang",
    "huijia",
    "nihao",
    "zhongguo",
    "weishenme",
    "jintian",
    "mingtian",
    "pengyou",
    "shijian",
    "diannao",
    "yinhang",
    "nh",
    "wm",
    "jttq",
    "bjdx",
    "zy",
    "qsj",
    "lengjingxialai",
    "jintiantianqizhenbucuo",
    "womenyiqiquchifanba",
    "zhonghuarenmingongheguo",
    "wangluoanquanjishu",
    "daxianshentong",
};

std::atomic<bool> g_cancel{false};
std::mutex g_rime_mutex;

// Progress stages, mirrored by BenchViewModel:
// 0 idle, 1 maintenance, 2 select schema, 3 warmup, 4 measuring, 5 done.
void NotifyProgress(JNIEnv* env, int stage, int current, int total) {
  if (!env) return;
  jclass cls = env->FindClass("com/carlson/lyraime/core/RimeBench");
  if (!cls) {
    env->ExceptionClear();
    return;
  }
  jmethodID method = env->GetStaticMethodID(cls, "onNativeProgress", "(III)V");
  if (!method) {
    env->ExceptionClear();
    env->DeleteLocalRef(cls);
    return;
  }
  env->CallStaticVoidMethod(cls, method, stage, current, total);
  if (env->ExceptionCheck()) env->ExceptionClear();
  env->DeleteLocalRef(cls);
}

std::string EscapeJson(std::string_view input) {
  std::string out;
  out.reserve(input.size() + 8);
  for (const char ch : input) {
    switch (ch) {
      case '"':
        out += "\\\"";
        break;
      case '\\':
        out += "\\\\";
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
        if (static_cast<unsigned char>(ch) < 0x20) {
          out += '?';
        } else {
          out += ch;
        }
        break;
    }
  }
  return out;
}

#if defined(__linux__)
size_t ReadProcStatus(const char* field) {
  std::ifstream in("/proc/self/status");
  std::string line;
  const size_t field_size = std::strlen(field);
  while (std::getline(in, line)) {
    if (line.compare(0, field_size, field) == 0)
      return static_cast<size_t>(
          std::strtoul(line.c_str() + field_size, nullptr, 10));
  }
  return 0;
}
#endif

size_t CurrentRssKb() {
#if defined(__linux__)
  return ReadProcStatus("VmRSS:");
#else
  return 0;
#endif
}

size_t PeakRssKb() {
#if defined(__linux__)
  return ReadProcStatus("VmHWM:");
#else
  return 0;
#endif
}

void ResetPeakRss() {
#if defined(__linux__)
  std::ofstream clear_refs("/proc/self/clear_refs");
  if (clear_refs) clear_refs << "5";
#endif
}

int BucketFor(size_t length) {
  if (length <= 2) return 0;
  if (length <= 4) return 1;
  if (length <= 7) return 2;
  if (length <= 11) return 3;
  return 4;
}

double Micros(Clock::time_point start, Clock::time_point end) {
  return std::chrono::duration<double, std::micro>(end - start).count();
}

double Percentile(const std::vector<double>& sorted, double p) {
  if (sorted.empty()) return 0.0;
  const double rank = p / 100.0 * (static_cast<double>(sorted.size()) - 1);
  const size_t lo = static_cast<size_t>(rank);
  const size_t hi = std::min(lo + 1, sorted.size() - 1);
  const double frac = rank - static_cast<double>(lo);
  return sorted[lo] * (1.0 - frac) + sorted[hi] * frac;
}

double Mean(const std::vector<double>& values) {
  double sum = 0.0;
  for (double value : values) sum += value;
  return values.empty() ? 0.0 : sum / static_cast<double>(values.size());
}

struct LatencyStats {
  std::vector<double> all;
  std::vector<double> by_length[kNumBuckets];
  size_t unhandled_keys = 0;
  size_t total_candidates = 0;
  size_t max_candidates = 0;

  void Record(int bucket, double micros, size_t candidates) {
    all.push_back(micros);
    by_length[bucket].push_back(micros);
    total_candidates += candidates;
    max_candidates = std::max(max_candidates, candidates);
  }

  void Sort() {
    std::sort(all.begin(), all.end());
    for (auto& bucket : by_length) std::sort(bucket.begin(), bucket.end());
  }
};

struct BenchOptions {
  std::string shared_dir;
  std::string user_dir;
  std::string version_name;
  std::string schema;
  std::vector<std::string> corpus;
  int warmup = 1;
  int repeat = 5;
  bool with_context = true;
  bool maintenance = true;
};

struct Timings {
  double maintenance_ms = 0.0;
  double select_schema_ms = 0.0;
  double cold_first_key_us = 0.0;
  double measured_s = 0.0;
};

struct ComponentTimingEntry {
  std::string type;
  std::string prescription;
  std::string component_class;
  std::string name_space;
  long long cost_us = 0;
  double cost_ms = 0.0;
  bool success = false;
};

struct TimingCollector {
  std::mutex mutex;
  std::vector<ComponentTimingEntry> entries;
};

std::string ExtractLogField(const std::string& message, std::string_view key) {
  const std::string marker = std::string(key) + "=";
  size_t pos = message.find(marker);
  if (pos == std::string::npos) return {};
  pos += marker.size();
  if (pos >= message.size()) return {};
  if (message[pos] == '\'') {
    ++pos;
    const size_t end = message.find('\'', pos);
    if (end == std::string::npos) return message.substr(pos);
    return message.substr(pos, end - pos);
  }
  const size_t end = message.find(' ', pos);
  return message.substr(pos, end == std::string::npos ? end : end - pos);
}

bool ParseComponentTiming(const std::string& message,
                          ComponentTimingEntry* entry) {
  static constexpr char kPrefix[] = "[ComponentTiming]";
  if (message.compare(0, sizeof(kPrefix) - 1, kPrefix) != 0) return false;
  entry->type = ExtractLogField(message, "type");
  entry->prescription = ExtractLogField(message, "prescription");
  entry->component_class = ExtractLogField(message, "class");
  entry->name_space = ExtractLogField(message, "namespace");
  const std::string cost_us = ExtractLogField(message, "cost_us");
  entry->cost_us =
      cost_us.empty() ? 0 : std::strtoll(cost_us.c_str(), nullptr, 10);
  const std::string cost_ms = ExtractLogField(message, "cost_ms");
  entry->cost_ms =
      cost_ms.empty() ? 0.0 : std::strtod(cost_ms.c_str(), nullptr);
  const std::string success = ExtractLogField(message, "success");
  entry->success = success == "1" || success == "true";
  return true;
}

void ComponentTimingLogHandler(void* user_data, RimeLogLevel /* level */,
                               const char* /* file */, int /* line */,
                               const char* message) {
  if (!user_data || !message) return;
  ComponentTimingEntry entry;
  if (!ParseComponentTiming(message, &entry)) return;
  auto* collector = static_cast<TimingCollector*>(user_data);
  std::lock_guard<std::mutex> lock(collector->mutex);
  collector->entries.push_back(std::move(entry));
}

std::vector<ComponentTimingEntry> SnapshotTimings(TimingCollector* collector) {
  std::lock_guard<std::mutex> lock(collector->mutex);
  return collector->entries;
}

class LogHandlerGuard {
 public:
  LogHandlerGuard(RimeApi* rime, RimeLogHandler handler, void* user_data)
      : rime_(rime) {
    if (rime_ && rime_->set_log_handler) {
      rime_->set_log_handler(handler, user_data);
    }
  }

  ~LogHandlerGuard() {
    if (rime_ && rime_->set_log_handler) {
      rime_->set_log_handler(nullptr, nullptr);
    }
  }

  LogHandlerGuard(const LogHandlerGuard&) = delete;
  LogHandlerGuard& operator=(const LogHandlerGuard&) = delete;

 private:
  RimeApi* rime_;
};

void RunCorpus(RimeApi* rime, RimeSessionId session,
               const std::vector<std::string>& corpus, bool with_context,
               LatencyStats* stats) {
  for (const auto& sequence : corpus) {
    if (g_cancel.load()) return;
    rime->clear_composition(session);
    for (size_t i = 0; i < sequence.size(); ++i) {
      if (g_cancel.load()) return;
      const int bucket = BucketFor(i + 1);
      const char key = sequence[i];
      const auto start = Clock::now();
      const Bool handled = rime->process_key(session, key, 0);
      size_t candidates = 0;
      if (with_context) {
        RIME_STRUCT(RimeContext, ctx);
        if (rime->get_context(session, &ctx))
          candidates = static_cast<size_t>(ctx.menu.num_candidates);
        rime->free_context(&ctx);
      }
      const auto end = Clock::now();
      if (!handled) ++stats->unhandled_keys;
      stats->Record(bucket, Micros(start, end), candidates);
    }
  }
}

double TimeColdKey(RimeApi* rime, RimeSessionId session, char key,
                   bool with_context) {
  rime->clear_composition(session);
  const auto start = Clock::now();
  rime->process_key(session, key, 0);
  if (with_context) {
    RIME_STRUCT(RimeContext, ctx);
    rime->get_context(session, &ctx);
    rime->free_context(&ctx);
  }
  const double micros = Micros(start, Clock::now());
  rime->clear_composition(session);
  return micros;
}

void SetupTraits(RimeTraits* traits, const BenchOptions& opts) {
  traits->shared_data_dir = opts.shared_dir.c_str();
  traits->user_data_dir = opts.user_dir.c_str();
  traits->log_dir = "";  // log to logcat only, matching the IME process
  traits->app_name = "rime.bench";
  traits->distribution_name = "LyraIme";
  traits->distribution_code_name = "lyraime";
  traits->distribution_version = opts.version_name.c_str();
}

void AppendLatencyFields(std::ostringstream& out,
                         const std::vector<double>& sorted) {
  out << "\"mean\":" << Mean(sorted) << ",\"p50\":" << Percentile(sorted, 50)
      << ",\"p90\":" << Percentile(sorted, 90)
      << ",\"p95\":" << Percentile(sorted, 95)
      << ",\"p99\":" << Percentile(sorted, 99)
      << ",\"max\":" << (sorted.empty() ? 0.0 : sorted.back());
}

std::string BuildReport(
    const BenchOptions& opts, const std::vector<std::string>& corpus,
    size_t baseline_rss_kb, const Timings& timings, const LatencyStats& stats,
    const std::vector<ComponentTimingEntry>& component_timings,
    bool cancelled) {
  std::ostringstream out;
  out << std::fixed << std::setprecision(3);
  out << "{\n";
  out << "  \"schema\": \"" << EscapeJson(opts.schema) << "\",\n";
  out << "  \"sequences\": " << corpus.size() << ",\n";
  out << "  \"keys_per_run\": "
      << (opts.repeat > 0 ? stats.all.size() / static_cast<size_t>(opts.repeat)
                          : 0)
      << ",\n";
  out << "  \"repeat\": " << opts.repeat << ",\n";
  out << "  \"warmup\": " << opts.warmup << ",\n";
  out << "  \"with_context\": " << (opts.with_context ? "true" : "false")
      << ",\n";
  out << "  \"maintenance\": " << (opts.maintenance ? "true" : "false")
      << ",\n";
  out << "  \"cancelled\": " << (cancelled ? "true" : "false") << ",\n";
  out << "  \"maintenance_ms\": " << timings.maintenance_ms << ",\n";
  out << "  \"select_schema_ms\": " << timings.select_schema_ms << ",\n";
  out << "  \"cold_first_key_us\": " << timings.cold_first_key_us << ",\n";
  out << "  \"measured_s\": " << timings.measured_s << ",\n";
  out << "  \"keys\": " << stats.all.size() << ",\n";
  out << "  \"unhandled_keys\": " << stats.unhandled_keys << ",\n";
  out << "  \"candidates_avg\": "
      << (stats.all.empty() ? 0.0
                            : static_cast<double>(stats.total_candidates) /
                                  static_cast<double>(stats.all.size()))
      << ",\n";
  out << "  \"candidates_max\": " << stats.max_candidates << ",\n";
  out << "  \"baseline_rss_mb\": "
      << static_cast<double>(baseline_rss_kb) / 1024.0 << ",\n";
  out << "  \"peak_rss_mb\": " << static_cast<double>(PeakRssKb()) / 1024.0
      << ",\n";
  out << "  \"latency_us\": {";
  AppendLatencyFields(out, stats.all);
  out << "},\n";
  out << "  \"latency_buckets\": [\n";
  for (int i = 0; i < kNumBuckets; ++i) {
    out << "    {\"label\": \"" << kBucketNames[i]
        << "\", \"count\": " << stats.by_length[i].size() << ", ";
    AppendLatencyFields(out, stats.by_length[i]);
    out << "}" << (i + 1 < kNumBuckets ? "," : "") << "\n";
  }
  out << "  ],\n";
  out << "  \"component_timing\": [\n";
  for (size_t i = 0; i < component_timings.size(); ++i) {
    const auto& entry = component_timings[i];
    out << "    {\"type\": \"" << EscapeJson(entry.type)
        << "\", \"prescription\": \"" << EscapeJson(entry.prescription)
        << "\", \"class\": \"" << EscapeJson(entry.component_class)
        << "\", \"namespace\": \"" << EscapeJson(entry.name_space)
        << "\", \"cost_us\": " << entry.cost_us
        << ", \"cost_ms\": " << entry.cost_ms
        << ", \"success\": " << (entry.success ? "true" : "false") << "}"
        << (i + 1 < component_timings.size() ? "," : "") << "\n";
  }
  out << "  ]\n";
  out << "}\n";
  return out.str();
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_core_RimeBench_runBench(
    JNIEnv* env, jclass /* clazz */, jstring shared_dir, jstring user_dir,
    jstring version_name, jstring schema, jobjectArray corpus_array,
    jint warmup, jint repeat, jboolean with_context, jboolean maintenance) {
  BenchOptions opts;
  opts.shared_dir = static_cast<std::string>(CString(env, shared_dir));
  opts.user_dir = static_cast<std::string>(CString(env, user_dir));
  opts.version_name = static_cast<std::string>(CString(env, version_name));
  opts.schema = static_cast<std::string>(CString(env, schema));
  opts.warmup = warmup;
  opts.repeat = repeat;
  opts.with_context = with_context;
  opts.maintenance = maintenance;

  if (opts.schema.empty()) {
    throwJavaException(env, "schema is required");
    return nullptr;
  }
  if (opts.warmup < 0 || opts.repeat < 0) {
    throwJavaException(env, "warmup and repeat must be non-negative");
    return nullptr;
  }

  if (corpus_array) {
    const jsize count = env->GetArrayLength(corpus_array);
    opts.corpus.reserve(static_cast<size_t>(count));
    for (jsize i = 0; i < count; ++i) {
      auto item = reinterpret_cast<jstring>(
          env->GetObjectArrayElement(corpus_array, i));
      if (!item) continue;
      opts.corpus.emplace_back(static_cast<std::string>(CString(env, item)));
      env->DeleteLocalRef(item);
    }
  }
  if (opts.corpus.empty()) {
    opts.corpus.assign(std::begin(kDefaultCorpus), std::end(kDefaultCorpus));
  }

  g_cancel.store(false);

  std::lock_guard<std::mutex> lock(g_rime_mutex);
  RimeApi* rime = rime_get_api();
  if (!rime) {
    throwJavaException(env, "librime API is unavailable");
    return nullptr;
  }

  setenv("RIME_SHARED_DATA_DIR", opts.shared_dir.c_str(), 1);
  setenv("RIME_USER_DATA_DIR", opts.user_dir.c_str(), 1);
  setenv("RIME_DISTRIBUTION_VERSION", opts.version_name.c_str(), 1);

  const size_t baseline_rss_kb = CurrentRssKb();

  TimingCollector timing_collector;
  LogHandlerGuard log_handler(rime, &ComponentTimingLogHandler,
                              &timing_collector);

  RIME_STRUCT(RimeTraits, traits);
  SetupTraits(&traits, opts);
  rime->setup(&traits);
  rime->initialize(&traits);

  Timings timings;
  if (opts.maintenance) {
    NotifyProgress(env, 1, 0, 1);
    const auto start = Clock::now();
    if (rime->start_maintenance(True)) rime->join_maintenance_thread();
    timings.maintenance_ms =
        std::chrono::duration<double, std::milli>(Clock::now() - start).count();
    ResetPeakRss();
  }

  if (g_cancel.load()) {
    rime->finalize();
    auto component_timings = SnapshotTimings(&timing_collector);
    const std::string report =
        BuildReport(opts, opts.corpus, baseline_rss_kb, timings, LatencyStats{},
                    component_timings, true);
    return env->NewStringUTF(report.c_str());
  }

  const RimeSessionId session = rime->create_session();
  if (!session) {
    rime->finalize();
    throwJavaException(env, "failed to create Rime session");
    return nullptr;
  }

  NotifyProgress(env, 2, 0, 1);
  const auto select_start = Clock::now();
  if (!rime->select_schema(session, opts.schema.c_str())) {
    rime->destroy_session(session);
    rime->finalize();
    const std::string message = "failed to select schema: " + opts.schema;
    throwJavaException(env, message.c_str());
    return nullptr;
  }
  timings.select_schema_ms =
      std::chrono::duration<double, std::milli>(Clock::now() - select_start)
          .count();

  if (!g_cancel.load()) {
    timings.cold_first_key_us =
        TimeColdKey(rime, session, opts.corpus.front()[0], opts.with_context);
  }

  LatencyStats warmup_stats;
  for (int i = 0; i < opts.warmup && !g_cancel.load(); ++i) {
    NotifyProgress(env, 3, i, opts.warmup);
    RunCorpus(rime, session, opts.corpus, opts.with_context, &warmup_stats);
  }

  LatencyStats stats;
  const auto measured_start = Clock::now();
  for (int i = 0; i < opts.repeat && !g_cancel.load(); ++i) {
    NotifyProgress(env, 4, i, opts.repeat);
    RunCorpus(rime, session, opts.corpus, opts.with_context, &stats);
  }
  timings.measured_s =
      std::chrono::duration<double>(Clock::now() - measured_start).count();

  const bool cancelled = g_cancel.load();
  rime->destroy_session(session);
  stats.Sort();
  rime->finalize();
  auto component_timings = SnapshotTimings(&timing_collector);
  const std::string report =
      BuildReport(opts, opts.corpus, baseline_rss_kb, timings, stats,
                  component_timings, cancelled);
  NotifyProgress(env, 5, 0, 0);
  return env->NewStringUTF(report.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_RimeBench_cancel(JNIEnv* /* env */,
                                               jclass /* clazz */) {
  g_cancel.store(true);
}
