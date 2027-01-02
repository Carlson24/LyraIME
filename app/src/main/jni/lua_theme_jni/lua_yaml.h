/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

#pragma once

#include <yaml-cpp/yaml.h>

#include <string>

#include "lua_json.h"

namespace lua_theme {

bool yaml_to_json(const YAML::Node& node, std::string* out,
                  LuaJsonError* error = nullptr);

std::string yaml_to_json(const YAML::Node& node);

}  // namespace lua_theme
