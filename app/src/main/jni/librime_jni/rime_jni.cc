/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include <rime_api.h>
#include <rime_disambiguation_api.h>

#include <cstdint>
#include <memory>
#include <string>
#include <vector>

#include "frontend.h"
#include "ids_reverse_variant_ui.h"
#include "jni-utils.h"
#include "objconv.h"
#include "session.h"

#define MAX_BUFFER_LENGTH 2048

extern void rime_require_module_lua();
extern void rime_require_module_octagram();
extern void rime_require_module_user_predict();
extern void rime_require_module_calculator();
extern void rime_require_module_ids_reverse();
extern void rime_require_module_rewrite();
extern void rime_require_module_disambiguation();
extern void rime_require_module_js();
// librime is compiled as a static library, we have to link modules explicitly
static void declare_librime_module_dependencies() {
  rime_require_module_lua();
  rime_require_module_octagram();
  rime_require_module_user_predict();
  rime_require_module_calculator();
  rime_require_module_ids_reverse();
  rime_require_module_rewrite();
  rime_require_module_disambiguation();
  rime_require_module_js();
}

class Rime {
 public:
  Rime() : rime(rime_get_api()) {}
  Rime(Rime const&) = delete;
  void operator=(Rime const&) = delete;

  static Rime& Instance() {
    static Rime instance;
    return instance;
  }

  void startup(bool fullCheck,
               const RimeNotificationHandler& notificationHandler) {
    if (!rime) return;
    const char* userDir = getenv("RIME_USER_DATA_DIR");
    const char* sharedDir = getenv("RIME_SHARED_DATA_DIR");
    const char* versionName = getenv("RIME_DISTRIBUTION_VERSION");

    RIME_STRUCT(RimeTraits, trime_traits)
    trime_traits.shared_data_dir = sharedDir;
    trime_traits.user_data_dir = userDir;
    trime_traits.log_dir = "";  // set empty log_dir to log to logcat only
    trime_traits.app_name = "rime.lyraime";
    trime_traits.distribution_name = "LyraIme";
    trime_traits.distribution_code_name = "lyraime";
    trime_traits.distribution_version = versionName;

    rime->setup(&trime_traits);
    rime->initialize(&trime_traits);
    rime->set_notification_handler(notificationHandler, GlobalRef->jvm);
    rime->start_maintenance(fullCheck);
  }

  bool deploySchema(std::string_view schemaFile) {
    return rime->deploy_schema(schemaFile.data());
  }

  bool deployConfigFile(std::string_view configFile,
                        std::string_view versionKey) {
    return rime->deploy_config_file(configFile.data(), versionKey.data());
  }

  bool processKey(int keycode, int mask) {
    return rime->process_key(session(), keycode, mask);
  }

  bool simulateKeySequence(const std::string& sequence) {
    return rime->simulate_key_sequence(session(), sequence.data());
  }

  bool commitComposition() { return rime->commit_composition(session()); }

  void clearComposition() { rime->clear_composition(session()); }

  std::unique_ptr<CommitProto> commit() {
    RIME_STRUCT(RimeCommit, data)
    if (rime->get_commit(session(), &data)) {
      auto p = std::make_unique<CommitProto>(&data);
      rime->free_commit(&data);
      return p;
    }
    return std::make_unique<CommitProto>();
  }

  std::unique_ptr<ContextProto> context() {
    RIME_STRUCT(RimeContext, data)
    auto s = session();
    if (rime->get_context(s, &data)) {
      auto input = rime->get_input(s);
      auto caretPos = rime->get_caret_pos(s);
      auto p = std::make_unique<ContextProto>(&data, input, caretPos);
      rime->free_context(&data);
      return p;
    }
    return std::make_unique<ContextProto>();
  }

  std::unique_ptr<StatusProto> status() {
    RIME_STRUCT(RimeStatus, data)
    if (rime->get_status(session(), &data)) {
      auto p = std::make_unique<StatusProto>(&data);
      rime->free_status(&data);
      return p;
    }
    return std::make_unique<StatusProto>();
  }

  void setOption(std::string_view key, bool value) {
    rime->set_option(session(), key.data(), value);
  }

  bool getOption(std::string_view key) {
    return rime->get_option(session(), key.data());
  }

  void setProperty(const std::string& key, const std::string& value) {
    rime->set_property(session(), key.c_str(), value.c_str());
  }

  std::string currentSchemaId() {
    char result[MAX_BUFFER_LENGTH];
    return rime->get_current_schema(session(), result, MAX_BUFFER_LENGTH)
               ? result
               : "";
  }

  std::vector<SchemaItem> schemaList() {
    std::vector<SchemaItem> result;
    RimeSchemaList list{};
    if (rime->get_schema_list(&list)) {
      result = SchemaItem::fromCList(list);
      rime->free_schema_list(&list);
    }
    return std::move(result);
  }

  bool selectSchema(std::string_view schemaId) {
    return rime->select_schema(session(), schemaId.data());
  }

  std::string rawInput() {
    auto cStr = rime->get_input(session());
    return cStr ? cStr : "";
  }

  bool setRawInput(const std::string& input) {
    return rime->set_input(session(), input.c_str());
  }

  size_t caretPosition() { return rime->get_caret_pos(session()); }

  void setCaretPosition(size_t caretPos) {
    rime->set_caret_pos(session(), caretPos);
  }

  bool selectCandidate(size_t index, bool global) {
    if (global) {
      return rime->select_candidate(session(), index);
    } else {
      return rime->select_candidate_on_current_page(session(), index);
    }
  }

  bool highlightCandidate(size_t index, bool global) {
    if (global) {
      return rime->highlight_candidate(session(), index);
    } else {
      return rime->highlight_candidate_on_current_page(session(), index);
    }
  }

  bool deleteCandidate(size_t index, bool global) {
    if (global) {
      return rime->delete_candidate(session(), index);
    } else {
      return rime->delete_candidate_on_current_page(session(), index);
    }
  }

  bool changePage(bool backward) {
    return rime->change_page(session(), backward);
  }

  std::vector<CandidateProto> getCandidates(int startIndex, int limit) {
    std::vector<CandidateProto> result;
    result.reserve(limit);
    RimeCandidateListIterator iter{};
    if (rime->candidate_list_from_index(session(), &iter, startIndex)) {
      int count = 0;
      while (rime->candidate_list_next(&iter)) {
        if (count >= limit) break;
        result.emplace_back(iter.candidate);
        ++count;
      }
      rime->candidate_list_end(&iter);
    }
    return std::move(result);
  }

  std::tuple<int, int, std::vector<CandidateProto>> getBulkCandidates() {
    constexpr int limit = 16;
    auto list = getCandidates(0, limit);
    // use -1 to indicate it's not sure how many candidates now
    auto size = list.size() < limit ? list.size() : -1;
    auto highlighted = rime_get_highlighted_candidate_index(session());
    return std::make_tuple(size, highlighted, std::move(list));
  }

  RimeDisambiguationApi* disambiguationApi() const {
    if (!rime) return nullptr;
    RimeModule* module = rime->find_module("disambiguation");
    if (!module || !module->get_api) return nullptr;
    auto* api = reinterpret_cast<RimeDisambiguationApi*>(module->get_api());
    if (!api->get_syllable_graph_choices) return nullptr;
    return api;
  }

  std::unique_ptr<SyllableGraphChoicesProto> getDisambiguationChoices() {
    auto* api = disambiguationApi();
    if (!api) return nullptr;
    auto s = session();
    RIME_STRUCT(RimeSyllableGraphChoiceList, data)
    if (!api->get_syllable_graph_choices(s, &data)) {
      if (api->free_syllable_graph_choices) {
        api->free_syllable_graph_choices(&data);
      }
      return nullptr;
    }
    auto result = std::make_unique<SyllableGraphChoicesProto>();
    result->revision = data.revision;
    const char* raw = rime->get_input(s);
    result->input = raw ? raw : "";
    result->choices.reserve(data.count);
    for (size_t i = 0; i < data.count; ++i) {
      const auto& choice = data.choices[i];
      SyllableGraphChoiceProto proto;
      proto.label = choice.label ? choice.label : "";
      proto.position = choice.position;
      proto.span = choice.span;
      proto.kind = choice.kind;
      result->choices.push_back(std::move(proto));
    }
    if (api->free_syllable_graph_choices) {
      api->free_syllable_graph_choices(&data);
    }
    return result;
  }

  bool variantUiAvailable() {
    auto s = session();
    return s && ids_reverse::IsVariantUiAvailable(s);
  }

  std::string beginVariantUi(int component_index) {
    auto s = session();
    if (!s) return {};
    auto snapshot = ids_reverse::BeginVariantUi(s, component_index);
    if (!snapshot.request_id) return {};
    std::string out = std::to_string(snapshot.request_id);
    out += "|" + std::to_string(static_cast<int>(snapshot.kind));
    out += "|" + std::to_string(snapshot.base_cp) + "|" +
           std::to_string(snapshot.target_index) + "|";
    for (size_t i = 0; i < snapshot.components.size(); ++i) {
      if (i) out += ",";
      out += std::to_string(snapshot.components[i].index) + ":" +
             std::to_string(snapshot.components[i].cp);
    }
    out += "|";
    for (size_t i = 0; i < snapshot.variants.size(); ++i) {
      if (i) out += ",";
      out += std::to_string(snapshot.variants[i]);
    }
    return out;
  }

  bool applyVariantUi(uint64_t request_id, uint32_t cp) {
    auto s = session();
    return s && ids_reverse::ApplyVariantUi(s, request_id, cp);
  }

  void cancelVariantUi(uint64_t request_id) {
    auto s = session();
    if (s) ids_reverse::CancelVariantUi(s, request_id);
  }

  bool selectDisambiguationChoice(uint64_t revision, size_t index) {
    auto* api = disambiguationApi();
    return api && api->select_syllable_graph_choice &&
           api->select_syllable_graph_choice(session(), revision, index);
  }

  bool undoDisambiguationChoice() {
    auto* api = disambiguationApi();
    return api && api->undo_syllable_graph_choice &&
           api->undo_syllable_graph_choice(session());
  }

  bool clearDisambiguationChoices() {
    auto* api = disambiguationApi();
    return api && api->clear_syllable_graph_choices &&
           api->clear_syllable_graph_choices(session());
  }

  void exit() {
    session_.reset();
    rime->finalize();
  }

  bool sync() {
    session_.reset();
    return rime->sync_user_data();
  }

 private:
  RimeApi* rime;
  std::shared_ptr<SessionHolder> session_;

  RimeSessionId session(bool requestNewSession = true) {
    if (!session_ && requestNewSession) {
      try {
        auto newSession = std::make_shared<SessionHolder>();
        session_ = newSession;
      } catch (...) {
        session_ = nullptr;
      }
    }
    if (!session_) {
      return 0;
    }
    return session_->id();
  }
};

GlobalRefSingleton* GlobalRef;

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* jvm, void* reserved) {
  GlobalRef = new GlobalRefSingleton(jvm);
  declare_librime_module_dependencies();
  return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_startupRime(JNIEnv* env, jclass clazz,
                                               jstring shared_dir,
                                               jstring user_dir,
                                               jstring version_name,
                                               jboolean full_check) {
  // for rime shared data dir
  setenv("RIME_SHARED_DATA_DIR", CString(env, shared_dir), 1);
  // for rime user data dir
  setenv("RIME_USER_DATA_DIR", CString(env, user_dir), 1);
  setenv("RIME_DISTRIBUTION_VERSION", CString(env, version_name), 1);

  auto notificationHandler = [](void* context_object, RimeSessionId session_id,
                                const char* message_type,
                                const char* message_value) {
    auto env = GlobalRef->AttachEnv();
    int type = 0;  // unknown
    if (strcmp(message_type, "schema") == 0) {
      type = 1;
    } else if (strcmp(message_type, "option") == 0) {
      type = 2;
    } else if (strcmp(message_type, "deploy") == 0) {
      type = 3;
    }
    auto vararg = JRef<jobjectArray>(
        env, env->NewObjectArray(1, GlobalRef->Object, nullptr));
    env->SetObjectArrayElement(vararg, 0, JString(env, message_value));
    env->CallStaticVoidMethod(GlobalRef->Rime, GlobalRef->HandleRimeMessage,
                              type, *vararg);
  };

  Rime::Instance().startup(full_check, notificationHandler);
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_exitRime(JNIEnv* env, jclass /* thiz */) {
  Rime::Instance().exit();
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_nativeVariantAvailable(JNIEnv* env, jclass) {
  return Rime::Instance().variantUiAvailable() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_core_Rime_nativeVariantBegin(JNIEnv* env, jclass,
                                                      jint component_index) {
  return env->NewStringUTF(
      Rime::Instance().beginVariantUi(component_index).c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_nativeVariantApply(JNIEnv* env, jclass,
                                                      jlong request_id,
                                                      jint code_point) {
  return Rime::Instance().applyVariantUi(static_cast<uint64_t>(request_id),
                                         static_cast<uint32_t>(code_point))
             ? JNI_TRUE
             : JNI_FALSE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_nativeVariantCancel(JNIEnv* env, jclass,
                                                       jlong request_id) {
  Rime::Instance().cancelVariantUi(static_cast<uint64_t>(request_id));
}

// deployment
extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_deployRimeSchemaFile(JNIEnv* env,
                                                        jclass /* thiz */,
                                                        jstring schema_file) {
  return Rime::Instance().deploySchema(*CString(env, schema_file));
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_deployRimeConfigFile(JNIEnv* env,
                                                        jclass /* thiz */,
                                                        jstring file_name,
                                                        jstring version_key) {
  return Rime::Instance().deployConfigFile(*CString(env, file_name),
                                           *CString(env, version_key));
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_syncRimeUserData(JNIEnv* env,
                                                    jclass /* thiz */) {
  return Rime::Instance().sync();
}

// input
extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_processRimeKey(JNIEnv* env,
                                                  jclass /* thiz */,
                                                  jint keycode, jint mask) {
  return Rime::Instance().processKey(keycode, mask);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_commitRimeComposition(JNIEnv* env,
                                                         jclass /* thiz */) {
  return Rime::Instance().commitComposition();
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_clearRimeComposition(JNIEnv* env,
                                                        jclass /* thiz */) {
  Rime::Instance().clearComposition();
}

// output
extern "C" JNIEXPORT jobject JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeCommit(JNIEnv* env,
                                                 jclass /* thiz */) {
  auto commit = Rime::Instance().commit();
  return rimeCommitToJObject(env, *commit);
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeContext(JNIEnv* env,
                                                  jclass /* thiz */) {
  auto context = Rime::Instance().context();
  return rimeContextToJObject(env, *context);
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeStatus(JNIEnv* env,
                                                 jclass /* thiz */) {
  auto status = Rime::Instance().status();
  return rimeStatusToJObject(env, *status);
}

// runtime options
extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_setRimeOption(JNIEnv* env, jclass /* thiz */,
                                                 jstring option,
                                                 jboolean value) {
  Rime::Instance().setOption(*CString(env, option), value);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeOption(JNIEnv* env, jclass /* thiz */,
                                                 jstring option) {
  return Rime::Instance().getOption(*CString(env, option));
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_setRimeProperty(JNIEnv* env,
                                                   jclass /* thiz */,
                                                   jstring key, jstring value) {
  std::string k = CString(env, key);
  std::string v = CString(env, value);
  Rime::Instance().setProperty(k, v);
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeSchemaList(JNIEnv* env,
                                                     jclass /* thiz */) {
  return rimeSchemaListToJObjectArray(env, Rime::Instance().schemaList());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_core_Rime_getCurrentRimeSchema(JNIEnv* env,
                                                        jclass /* thiz */) {
  return env->NewStringUTF(Rime::Instance().currentSchemaId().c_str());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_selectRimeSchema(JNIEnv* env,
                                                    jclass /* thiz */,
                                                    jstring schema_id) {
  return Rime::Instance().selectSchema(*CString(env, schema_id));
}

// testing
extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_simulateRimeKeySequence(
    JNIEnv* env, jclass /* thiz */, jstring key_sequence) {
  return Rime::Instance().simulateKeySequence(CString(env, key_sequence));
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeRawInput(JNIEnv* env,
                                                   jclass /* thiz */) {
  return env->NewStringUTF(Rime::Instance().rawInput().data());
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_setRimeRawInput(JNIEnv* env,
                                                   jclass /* thiz */,
                                                   jstring input) {
  return Rime::Instance().setRawInput(CString(env, input));
}

extern "C" JNIEXPORT jint JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeCaretPos(JNIEnv* env,
                                                   jclass /* thiz */) {
  return static_cast<jint>(Rime::Instance().caretPosition());
}

extern "C" JNIEXPORT void JNICALL
Java_com_carlson_lyraime_core_Rime_setRimeCaretPos(JNIEnv* env,
                                                   jclass /* thiz */,
                                                   jint caret_pos) {
  Rime::Instance().setCaretPosition(caret_pos);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_selectRimeCandidate(JNIEnv* env,
                                                       jclass /* thiz */,
                                                       jint index,
                                                       jboolean global) {
  return Rime::Instance().selectCandidate(index, global);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_highlightRimeCandidate(JNIEnv* env,
                                                          jclass /* thiz */,
                                                          jint index,
                                                          jboolean global) {
  return Rime::Instance().highlightCandidate(index, global);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_deleteRimeCandidate(JNIEnv* env,
                                                       jclass /* thiz */,
                                                       jint index,
                                                       jboolean global) {
  return Rime::Instance().deleteCandidate(index, global);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_changeRimeCandidatePage(JNIEnv* env,
                                                           jclass clazz,
                                                           jboolean backward) {
  return Rime::Instance().changePage(backward);
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeCandidates(JNIEnv* env, jclass clazz,
                                                     jint start_index,
                                                     jint limit) {
  return rimeCandidateListToJObjectArray(
      env, Rime::Instance().getCandidates(start_index, limit));
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeBulkCandidates(JNIEnv* env,
                                                         jclass clazz) {
  auto [size, highlighted, list] = Rime::Instance().getBulkCandidates();
  auto jSize = JRef(
      env, env->NewObject(GlobalRef->Integer, GlobalRef->IntegerInit, size));
  auto jHighlighted = JRef(
      env,
      env->NewObject(GlobalRef->Integer, GlobalRef->IntegerInit, highlighted));
  auto jList =
      JRef<jobjectArray>(env, rimeCandidateListToJObjectArray(env, list));
  auto params = env->NewObjectArray(3, GlobalRef->Object, nullptr);
  env->SetObjectArrayElement(params, 0, jSize);
  env->SetObjectArrayElement(params, 1, jHighlighted);
  env->SetObjectArrayElement(params, 2, jList);
  return params;
}

extern "C" JNIEXPORT jobjectArray JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeResponse(JNIEnv* env, jclass clazz) {
  auto& rime = Rime::Instance();

  auto commit = rime.commit();
  auto context = rime.context();
  auto [size, highlighted, bulkList] = rime.getBulkCandidates();
  auto status = rime.status();

  auto jCommit = JRef(env, rimeCommitToJObject(env, *commit));
  auto jContext = JRef(env, rimeContextToJObject(env, *context));

  auto jSize = JRef(
      env, env->NewObject(GlobalRef->Integer, GlobalRef->IntegerInit, size));
  auto jHighlighted = JRef(
      env,
      env->NewObject(GlobalRef->Integer, GlobalRef->IntegerInit, highlighted));
  auto jList =
      JRef<jobjectArray>(env, rimeCandidateListToJObjectArray(env, bulkList));
  auto jStatus = JRef(env, rimeStatusToJObject(env, *status));

  auto result = env->NewObjectArray(6, GlobalRef->Object, nullptr);
  env->SetObjectArrayElement(result, 0, jCommit);
  env->SetObjectArrayElement(result, 1, jContext);
  env->SetObjectArrayElement(result, 2, jSize);
  env->SetObjectArrayElement(result, 3, jHighlighted);
  env->SetObjectArrayElement(result, 4, jList);
  env->SetObjectArrayElement(result, 5, jStatus);
  return result;
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_carlson_lyraime_core_Rime_getRimeSyllableGraphChoices(JNIEnv* env,
                                                               jclass clazz) {
  auto choices = Rime::Instance().getDisambiguationChoices();
  if (!choices) return nullptr;
  return rimeSyllableGraphChoicesToJObject(env, *choices);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_selectRimeSyllableGraphChoice(JNIEnv* env,
                                                                 jclass clazz,
                                                                 jlong revision,
                                                                 jint index) {
  if (index < 0) return JNI_FALSE;
  return Rime::Instance().selectDisambiguationChoice(
             static_cast<uint64_t>(revision), static_cast<size_t>(index))
             ? JNI_TRUE
             : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_undoRimeSyllableGraphChoice(JNIEnv* env,
                                                               jclass clazz) {
  return Rime::Instance().undoDisambiguationChoice() ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_carlson_lyraime_core_Rime_clearRimeSyllableGraphChoices(JNIEnv* env,
                                                                 jclass clazz) {
  return Rime::Instance().clearDisambiguationChoices() ? JNI_TRUE : JNI_FALSE;
}
