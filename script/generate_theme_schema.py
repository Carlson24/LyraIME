#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2015 - 2026 Rime community
#
# SPDX-License-Identifier: GPL-3.0-or-later
"""Generate Lua validator data, LuaLS stubs and defaults docs from theme-schema.json."""

from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parent.parent
SCHEMA_PATH = ROOT / "schema" / "theme-schema.json"
OUTPUTS = {
    "schema_lua": ROOT / "app/src/main/builtin-assets/theme/theme_schema.lua",
    "schema_json": ROOT / "app/src/main/builtin-assets/theme/theme_schema.json",
    "dsl": ROOT / "doc/theme-dsl.lua",
    "defaults": ROOT / "doc/theme-defaults.md",
    "kotlin_fallbacks": ROOT / "app/src/main/java/com/osfans/trime/data/theme/ThemeBuiltinFallbacks.kt",
    "kotlin_key_styles": ROOT / "app/src/main/java/com/osfans/trime/data/theme/ThemeBuiltinKeyStyles.kt",
}

HEADER = """-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
--
-- SPDX-License-Identifier: GPL-3.0-or-later
--
-- 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。
-- 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。
"""


def lua_string(value: str) -> str:
    out = ['"']
    for ch in value:
        code = ord(ch)
        if ch == "\\":
            out.append("\\\\")
        elif ch == '"':
            out.append('\\"')
        elif ch == "\n":
            out.append("\\n")
        elif ch == "\r":
            out.append("\\r")
        elif ch == "\t":
            out.append("\\t")
        elif code < 0x20:
            out.append(f"\\{code:03d}")
        else:
            out.append(ch)
    out.append('"')
    return "".join(out)


def lua_value(value: Any, indent: int = 0) -> str:
    pad = "  " * indent
    if value is None:
        return "nil"
    if value is True:
        return "true"
    if value is False:
        return "false"
    if isinstance(value, str):
        return lua_string(value)
    if isinstance(value, (int, float)):
        if isinstance(value, float) and value.is_integer():
            return str(int(value))
        return repr(value)
    if isinstance(value, list):
        if not value:
            return "{}"
        parts = [lua_value(item, indent + 1) for item in value]
        if all(isinstance(item, (str, int, float, bool)) for item in value) and len(" , ".join(parts)) < 60:
            return "{ " + ", ".join(parts) + " }"
        inner = ",\n".join(f"{pad}  {part}" for part in parts)
        return "{\n" + inner + f"\n{pad}}}"
    if isinstance(value, dict):
        if not value:
            return "{}"
        items = []
        for key in sorted(value.keys()):
            items.append(f"{pad}  [{lua_string(str(key))}] = {lua_value(value[key], indent + 1)}")
        inner = ",\n".join(items)
        return "{\n" + inner + f"\n{pad}}}"
    raise TypeError(f"unsupported schema value: {type(value)!r}")


def expand_color_fallbacks(schema: dict[str, Any]) -> dict[str, str]:
    fallbacks = dict(schema.get("fallback_colors", {}))
    suffixes = schema.get("key_color_suffixes", [])
    for key_id, parent in schema.get("key_color_styles", {}).items():
        for suffix in suffixes:
            target = suffix if parent == "default" else f"{parent}_{suffix}"
            fallbacks[f"{key_id}_{suffix}"] = target
    return fallbacks


def key_color_role_lines(schema: dict[str, Any]) -> list[str]:
    suffixes = schema.get("key_color_suffixes", [])
    suffix_descriptions = schema.get("key_color_suffix_descriptions", {})
    lines: list[str] = []
    for key_id, parent in schema.get("key_color_styles", {}).items():
        for suffix in suffixes:
            target = suffix if parent == "default" else f"{parent}_{suffix}"
            base_desc = suffix_descriptions.get(suffix, suffix)
            lines.append(f"---@field {key_id}_{suffix}? Color # {key_id} 键{base_desc}（回退至 {target}）")
    return lines


def build_schema_lua(schema: dict[str, Any]) -> str:
    body = lua_value(schema)
    return HEADER + "\nreturn " + body + "\n"


def _array_type(item: dict[str, Any], render) -> str:
    rendered = render(item)
    if "|" in rendered:
        rendered = f"({rendered})"
    return rendered + "[]"


def lua_type(desc: dict[str, Any], level_lang: bool = True) -> str:
    if "doc_type" in desc:
        return desc["doc_type"]
    if "$shape" in desc:
        return desc["$shape"]
    t = desc.get("type", "any")
    if "enum" in desc:
        return "|".join(lua_string(v) if v != "" else '""' for v in desc["enum"])
    if t in ("string", "number", "integer", "boolean", "any"):
        return t
    if t == "array":
        return _array_type(desc.get("item", {"type": "any"}), lua_type)
    if t == "map":
        return "table<string, " + lua_type(desc.get("values", {"type": "any"})) + ">"
    if t == "ActionValue":
        return "string|ActionSpec"
    if t == "LabelSpec":
        return "string|LabelSegment|LabelSegment[]"
    if t == "stringOrList":
        return "string|string[]"
    if t == "LiquidKeyItem":
        return "string|LiquidKeyItem"
    return "any"


def doc_type(desc: dict[str, Any]) -> str:
    if "doc_type" in desc:
        return desc["doc_type"]
    if "$shape" in desc:
        return desc["$shape"]
    t = desc.get("type", "any")
    if "enum" in desc:
        return " | ".join(("`" + v + "`") if v else "`\"\"`" for v in desc["enum"])
    if t == "array":
        return _array_type(desc.get("item", {"type": "any"}), doc_type)
    if t == "map":
        return "map<string, " + doc_type(desc.get("values", {"type": "any"})) + ">"
    if t == "ActionValue":
        return "string | ActionSpec"
    if t == "LabelSpec":
        return "string | LabelSegment | LabelSegment[]"
    if t == "stringOrList":
        return "string | string[]"
    if t == "LiquidKeyItem":
        return "string | LiquidKeyItem"
    return {
        "string": "string",
        "number": "number",
        "integer": "int",
        "boolean": "bool",
        "any": "any",
    }.get(t, "any")


def build_dsl(schema: dict[str, Any]) -> str:
    lines: list[str] = []
    lines.append(HEADER)
    lines.append("--[[")
    lines.append("  LyraIME 键盘主题 Lua DSL · 类型补全与文档（自动生成）")
    lines.append("")
    lines.append(" 可用全局函数（沙箱注入）：")
    lines.append("   theme(t)            声明根主题表")
    lines.append("   style(t)            声明全局样式")
    lines.append("   keyboard(t)         声明键盘布局")
    lines.append("   row(t)              声明键盘行")
    lines.append("   key(t)              声明按键")
    lines.append("   action(t)           声明动作（ActionSpec）")
    lines.append("   scheme(id, t)       声明配色方案")
    lines.append("   palette(t)          声明调色板")
    lines.append("   key_styles(t)       声明按键颜色样式")
    lines.append("   toolbar(t)          声明工具栏")
    lines.append("   btn(t) / bg(t) / fg(t) 声明工具栏按钮及其背景/前景")
    lines.append("   key_list(t)         声明布局包按键列表预设")
    lines.append("   liquid_keyboards(t) 声明液态键盘分类列表")
    lines.append("   liquid(t)           声明液态键盘")
    lines.append("   merge(a, b)         深度合并两个表")
    lines.append("   insert(t, pos, val) 在数组指定位置插入值")
    lines.append("   require(name)       加载主题相对模块（safe_require 为兼容别名）")
    lines.append("]]")
    lines.append("")
    lines.append("---@alias Color string")
    lines.append("---@alias KeyName string")
    lines.append("---@alias Palette table<string, string>")
    lines.append("---@alias Palettes table<string, Palette>")
    lines.append("")
    lines.append("---@class LabelSegment")
    lines.append("---@field text? string|string[]")
    lines.append("---@field bold? boolean|boolean[]")
    lines.append("---@field color? string|string[]")
    lines.append("---@field scale? number|number[]")
    lines.append("---@field align? string|string[]")
    lines.append("---@field valign? string|string[]")
    lines.append("")
    lines.append("---@alias LabelSpec string | LabelSegment | LabelSegment[]")
    lines.append("")

    color_roles = schema.get("color_roles", {})
    if color_roles:
        lines.append("---@class SchemeColors")
        lines.append("--- 配色方案语义颜色角色表（允许主题自定义/逐键扩展角色）")
        for name, description in color_roles.items():
            opt = "" if name in ("text_color", "back_color") else "?"
            lines.append(f"---@field {name}{opt} Color # {description}")
        lines.extend(key_color_role_lines(schema))
        lines.append("")

    shapes = schema.get("shapes", {})
    for name, shape in shapes.items():
        lines.append(f"---@class {name}")
        if shape.get("description"):
            lines.append(f"--- {shape['description']}")
        required = set(shape.get("required", []))
        for field, desc in shape.get("fields", {}).items():
            opt = "" if field in required else "?"
            type_name = lua_type(desc).replace("|", "|")
            # LuaLS union types have no spaces around pipes
            comment = desc.get("description", "")
            line = f"---@field {field}{opt} {type_name}"
            if comment:
                line += f" # {comment}"
            lines.append(line)
        lines.append("")

    lines.append("---@param t Theme")
    lines.append("---@return Theme")
    lines.append("function theme(t) return t end")
    lines.append("")
    lines.append("---@param t LayoutPackage")
    lines.append("---@return LayoutPackage")
    lines.append("function layout_package(t) return t end")
    lines.append("")
    lines.append("---@param t GeneralStyle")
    lines.append("---@return GeneralStyle")
    lines.append("function style(t) return t end")
    lines.append("")
    lines.append("---@param t TextKeyboard")
    lines.append("---@return TextKeyboard")
    lines.append("function keyboard(t) return t end")
    lines.append("")
    lines.append("---@param t KeyboardRow")
    lines.append("---@return KeyboardRow")
    lines.append("function row(t) return t end")
    lines.append("")
    lines.append("---@param t TextKey")
    lines.append("---@return TextKey")
    lines.append("function key(t) return t end")
    lines.append("")
    lines.append("---@param t ActionSpec")
    lines.append("---@return ActionSpec")
    lines.append("function action(t) return t end")
    lines.append("")
    lines.append("---@param id string")
    lines.append("---@param t ColorScheme")
    lines.append("---@return ColorScheme")
    lines.append("function scheme(id, t)")
    lines.append("  if id == nil then return t end")
    lines.append("  return t")
    lines.append("end")
    lines.append("")
    lines.append("---@param t Palette")
    lines.append("---@return Palette")
    lines.append("function palette(t) return t end")
    lines.append("")
    lines.append("---@param t table<string, KeyStyle>")
    lines.append("---@return table<string, KeyStyle>")
    lines.append("function key_styles(t) return t end")
    lines.append("")
    lines.append("---@param t ToolBar")
    lines.append("---@return ToolBar")
    lines.append("function toolbar(t) return t end")
    lines.append("")
    lines.append("---@param t ToolBarButton")
    lines.append("---@return ToolBarButton")
    lines.append("function btn(t) return t end")
    lines.append("")
    lines.append("---@param t ButtonBackground")
    lines.append("---@return ButtonBackground")
    lines.append("function bg(t) return t end")
    lines.append("")
    lines.append("---@param t ButtonForeground")
    lines.append("---@return ButtonForeground")
    lines.append("function fg(t) return t end")
    lines.append("")
    lines.append("---@param t LiquidKeyboard")
    lines.append("---@return LiquidKeyboard")
    lines.append("function liquid(t) return t end")
    lines.append("")
    lines.append("---@param t KeyList")
    lines.append("---@return KeyList")
    lines.append("function key_list(t) return t end")
    lines.append("")
    lines.append("---@param t LiquidKeyboardEntry[]")
    lines.append("---@return LiquidKeyboardEntry[]")
    lines.append("function liquid_keyboards(t) return t end")
    lines.append("")
    lines.append("---@generic T")
    lines.append("---@param a T")
    lines.append("---@param b T")
    lines.append("---@return T")
    lines.append("function merge(a, b)")
    lines.append("  if b == nil then return a end")
    lines.append("  return a")
    lines.append("end")
    lines.append("")
    lines.append("---@generic T")
    lines.append("---@param t T[]")
    lines.append("---@param pos integer")
    lines.append("---@param val T")
    lines.append("---@return T[]")
    lines.append("function insert(t, pos, val)")
    lines.append("  if pos == nil or val == nil then return t end")
    lines.append("  return t")
    lines.append("end")
    lines.append("")
    lines.append("---@param name string")
    lines.append("---@return any")
    lines.append("function require(name) return name end")
    lines.append("")
    lines.append("---@param name string")
    lines.append("---@return any")
    lines.append("function safe_require(name) return name end")
    lines.append("")
    return "\n".join(lines)


def default_repr(desc: dict[str, Any]) -> str:
    if "default" in desc:
        value = desc["default"]
        if isinstance(value, bool):
            return "`true`" if value else "`false`"
        if isinstance(value, str):
            return "`" + (value if value else '""') + "`"
        if isinstance(value, list):
            return "`" + json.dumps(value, ensure_ascii=False) + "`"
        if isinstance(value, dict):
            return "`" + json.dumps(value, ensure_ascii=False) + "`"
        return f"`{value}`"
    if "$shape" in desc:
        return "—"
    if desc.get("type") == "array":
        return "`[]`"
    if desc.get("type") == "map":
        return "`{}`"
    if desc.get("type") == "ActionValue":
        return '`""`'
    return "—"


def build_defaults(schema: dict[str, Any]) -> str:
    lines: list[str] = []
    lines.append("<!--")
    lines.append("SPDX-FileCopyrightText: 2015 - 2026 Rime community")
    lines.append("")
    lines.append("SPDX-License-Identifier: GPL-3.0-or-later")
    lines.append("-->")
    lines.append("")
    lines.append("# 主题字段与默认值")
    lines.append("")
    lines.append("本文件由 `script/generate_theme_schema.py` 根据 `schema/theme-schema.json` 自动生成。")
    lines.append("")
    for name, shape in schema.get("shapes", {}).items():
        fields = shape.get("fields", {})
        if not fields:
            continue
        lines.append(f"## {name}")
        lines.append("")
        if shape.get("description"):
            lines.append(shape["description"])
            lines.append("")
        lines.append("| 字段 | 类型 | 默认值 | 说明 |")
        lines.append("|---|---|---|---|")
        for field, desc in fields.items():
            description = desc.get("description", "").replace("|", "\\|")
            lines.append(
                f"| `{field}` | {doc_type(desc)} | {default_repr(desc)} | {description} |"
            )
        lines.append("")
    color_roles = schema.get("color_roles", {})
    if color_roles:
        lines.append("## SchemeColors")
        lines.append("")
        lines.append("语义颜色角色表；`colors` 中允许额外自定义角色（例如逐键配色角色）。")
        lines.append("")
        lines.append("| 颜色键 | 说明 |")
        lines.append("|---|---|")
        for name, description in color_roles.items():
            lines.append(f"| `{name}` | {description} |")
        for line in key_color_role_lines(schema):
            rest = line[len("---@field "):]
            field, description = rest.split(" Color # ", 1)
            lines.append(f"| `{field}` | {description} |")
        lines.append("")
    return "\n".join(lines)


def build_kotlin_fallbacks(schema: dict[str, Any]) -> str:
    lines = [
        "/*",
        " * SPDX-FileCopyrightText: 2015 - 2026 Rime community",
        " * SPDX-License-Identifier: GPL-3.0-or-later",
        " *",
        " * 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。",
        " * 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。",
        " */",
        "",
        "package com.osfans.trime.data.theme",
        "",
        "internal object ThemeBuiltinFallbacks {",
        "    val colorFallbacks: Map<String, String> = mapOf(",
    ]
    fallbacks = expand_color_fallbacks(schema)
    for key in sorted(fallbacks.keys()):
        lines.append(f'        "{key}" to "{fallbacks[key]}",')
    lines += [
        "    )",
        "}",
        "",
    ]
    return "\n".join(lines)


def build_kotlin_key_styles(schema: dict[str, Any]) -> str:
    lines = [
        "/*",
        " * SPDX-FileCopyrightText: 2015 - 2026 Rime community",
        " * SPDX-License-Identifier: GPL-3.0-or-later",
        " *",
        " * 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。",
        " * 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。",
        " */",
        "",
        "package com.osfans.trime.data.theme",
        "",
        "internal object ThemeBuiltinKeyStyles {",
        "    val parents: Map<String, String> = mapOf(",
    ]
    for key_id, parent in schema.get("key_color_styles", {}).items():
        lines.append(f'        "{key_id}" to "{parent}",')
    lines += [
        "    )",
        "}",
        "",
    ]
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="verify generated outputs are up to date")
    args = parser.parse_args()

    schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    generated = {
        "schema_lua": build_schema_lua(schema),
        "schema_json": json.dumps(schema, ensure_ascii=False, indent=2) + "\n",
        "dsl": build_dsl(schema),
        "defaults": build_defaults(schema),
        "kotlin_fallbacks": build_kotlin_fallbacks(schema),
        "kotlin_key_styles": build_kotlin_key_styles(schema),
    }

    if args.check:
        stale = []
        for key, content in generated.items():
            path = OUTPUTS[key]
            if not path.exists() or path.read_text(encoding="utf-8") != content:
                stale.append(str(path.relative_to(ROOT)))
        if stale:
            print("Theme schema outputs are out of date:", file=sys.stderr)
            for item in stale:
                print(f"  - {item}", file=sys.stderr)
            print("Run `./gradlew :app:generateThemeSchema` to regenerate.", file=sys.stderr)
            return 1
        return 0

    for key, content in generated.items():
        path = OUTPUTS[key]
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
