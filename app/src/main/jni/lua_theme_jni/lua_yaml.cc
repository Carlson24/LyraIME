/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#include "lua_yaml.h"

#include <rapidjson/stringbuffer.h>
#include <rapidjson/writer.h>

#include <algorithm>
#include <cmath>
#include <limits>
#include <string>
#include <utility>
#include <vector>

namespace lua_theme {

namespace {

using JsonWriter = rapidjson::Writer<rapidjson::StringBuffer, rapidjson::UTF8<>,
                                     rapidjson::UTF8<>, rapidjson::CrtAllocator,
                                     rapidjson::kWriteValidateEncodingFlag>;

std::string join_key(const std::string& path, const std::string& key) {
  return path.empty() ? key : path + "." + key;
}

std::string join_index(const std::string& path, size_t index) {
  return path + "[" + std::to_string(index) + "]";
}

bool fail(LuaJsonError* error, const std::string& path,
          const std::string& message) {
  if (error != nullptr) {
    error->path = path;
    error->message = message;
  }
  return false;
}

bool write_yaml_node(const YAML::Node& node, JsonWriter& writer, int depth,
                     const std::string& path, const LuaJsonOptions& options,
                     LuaJsonError* error) {
  if (depth > static_cast<int>(options.max_depth)) {
    return fail(error, path, "maximum nesting depth exceeded");
  }
  switch (node.Type()) {
    case YAML::NodeType::Null:
      if (!writer.Null()) return fail(error, path, "failed to encode null");
      return true;
    case YAML::NodeType::Scalar: {
      try {
        if (node.Tag() != "?") {
          bool b;
          int i;
          long long ll;
          double d;
          if (YAML::convert<bool>::decode(node, b)) {
            if (!writer.Bool(b)) {
              return fail(error, path, "failed to encode boolean");
            }
            return true;
          }
          if (YAML::convert<int>::decode(node, i)) {
            if (!writer.Int(i)) {
              return fail(error, path, "failed to encode integer");
            }
            return true;
          }
          if (YAML::convert<long long>::decode(node, ll)) {
            if (!writer.Int64(ll)) {
              return fail(error, path, "failed to encode integer");
            }
            return true;
          }
          if (YAML::convert<double>::decode(node, d)) {
            if (!std::isfinite(d)) {
              return fail(error, path, "NaN or Infinity is not valid JSON");
            }
            if (!writer.Double(d)) {
              return fail(error, path, "failed to encode number");
            }
            return true;
          }
        }
        std::string val = node.as<std::string>();
        if (val.size() > std::numeric_limits<rapidjson::SizeType>::max()) {
          return fail(error, path, "string too long");
        }
        if (!writer.String(val.data(),
                           static_cast<rapidjson::SizeType>(val.size()))) {
          return fail(error, path, "invalid UTF-8 in string");
        }
        return true;
      } catch (...) {
        std::string val = node.as<std::string>();
        if (!writer.String(val.data(),
                           static_cast<rapidjson::SizeType>(val.size()))) {
          return fail(error, path, "invalid UTF-8 in string");
        }
        return true;
      }
    }
    case YAML::NodeType::Sequence: {
      if (!writer.StartArray())
        return fail(error, path, "failed to encode array");
      size_t index = 0;
      for (const auto& item : node) {
        if (!write_yaml_node(item, writer, depth + 1, join_index(path, index++),
                             options, error)) {
          return false;
        }
      }
      if (!writer.EndArray())
        return fail(error, path, "failed to encode array");
      return true;
    }
    case YAML::NodeType::Map: {
      std::vector<std::pair<std::string, YAML::Node>> entries;
      for (const auto& kv : node) {
        entries.emplace_back(kv.first.as<std::string>(), kv.second);
      }
      if (options.sort_object_keys) {
        std::sort(
            entries.begin(), entries.end(),
            [](const auto& a, const auto& b) { return a.first < b.first; });
      }
      if (!writer.StartObject()) {
        return fail(error, path, "failed to encode object");
      }
      for (const auto& entry : entries) {
        if (!writer.Key(entry.first.data(),
                        static_cast<rapidjson::SizeType>(entry.first.size()))) {
          return fail(error, join_key(path, entry.first),
                      "invalid UTF-8 in object key");
        }
        if (!write_yaml_node(entry.second, writer, depth + 1,
                             join_key(path, entry.first), options, error)) {
          return false;
        }
      }
      if (!writer.EndObject()) {
        return fail(error, path, "failed to encode object");
      }
      return true;
    }
    case YAML::NodeType::Undefined:
      if (!writer.Null()) return fail(error, path, "failed to encode null");
      return true;
  }
  return fail(error, path, "unsupported YAML node type");
}

}  // namespace

bool yaml_to_json(const YAML::Node& node, std::string* out,
                  LuaJsonError* error) {
  rapidjson::StringBuffer buffer;
  JsonWriter writer(buffer);
  LuaJsonOptions options;
  if (!write_yaml_node(node, writer, 0, std::string(), options, error)) {
    return false;
  }
  if (out != nullptr) out->assign(buffer.GetString(), buffer.GetSize());
  return true;
}

std::string yaml_to_json(const YAML::Node& node) {
  std::string out;
  LuaJsonError error;
  if (!yaml_to_json(node, &out, &error)) {
    return make_error_json("encode", error.message, error.path);
  }
  return out;
}

}  // namespace lua_theme
