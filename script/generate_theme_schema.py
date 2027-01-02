#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later
# REUSE-IgnoreStart
"""Generate theme schema JSON, defaults docs and Kotlin schema constants from theme-schema.json."""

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
    "schema_json": ROOT / "app/src/main/builtin-assets/theme/theme_schema.json",
    "defaults": ROOT / "doc/theme-defaults.md",
    "kotlin_fallbacks": ROOT / "app/src/main/java/com/carlson/lyraime/data/theme/ThemeBuiltinFallbacks.kt",
    "kotlin_key_styles": ROOT / "app/src/main/java/com/carlson/lyraime/data/theme/ThemeBuiltinKeyStyles.kt",
}

def expand_color_fallbacks(schema: dict[str, Any]) -> dict[str, str]:
    """Return the semantic fallback table.

    Per-key fallbacks are derived at runtime from `key_color_styles` and
    `key_color_suffixes`, so they no longer need to be expanded into Kotlin.
    """
    return dict(schema.get("fallback_colors", {}))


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


def _array_type(item: dict[str, Any], render) -> str:
    rendered = render(item)
    if "|" in rendered:
        rendered = f"({rendered})"
    return rendered + "[]"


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
    lines.append("SPDX-FileCopyrightText: 2026 LyraIME Contributors")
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
        " * SPDX-FileCopyrightText: 2026 LyraIME Contributors",
        " *",
        " * SPDX-License-Identifier: GPL-3.0-or-later",
        " *",
        " * 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。",
        " * 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。",
        " */",
        "",
        "package com.carlson.lyraime.data.theme",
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
        " * SPDX-FileCopyrightText: 2026 LyraIME Contributors",
        " *",
        " * SPDX-License-Identifier: GPL-3.0-or-later",
        " *",
        " * 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。",
        " * 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。",
        " */",
        "",
        "package com.carlson.lyraime.data.theme",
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
        "schema_json": json.dumps(schema, ensure_ascii=False, indent=2) + "\n",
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
# REUSE-IgnoreEnd
