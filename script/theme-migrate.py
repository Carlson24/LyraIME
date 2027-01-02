#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later
"""Migrate LyraIME legacy Lua themes to the structured theme DSL.

The migration is intentionally best-effort: it rewrites the well-known
flat behavior/geometry fields, `preset_keys` modules, relative `safe_require`
paths and legacy merge-style color scheme tables.  Files that still contain
constructs requiring manual attention are reported.
"""

from __future__ import annotations

import argparse
import difflib
import re
import sys
from pathlib import Path
from typing import Iterable

BEHAVIOR_DIRECT = {
    "click": "click",
    "long_click": "long_click",
    "double_click": "double_click",
    "combo": "combo",
    "extra": "extra",
}
BEHAVIOR_SWIPE = {
    "swipe_up": "up",
    "swipe_down": "down",
    "swipe_left": "left",
    "swipe_right": "right",
}
BEHAVIOR_STATE = {
    "composing": "composing",
    "has_menu": "has_menu",
    "paging": "paging",
    "ascii": "ascii",
}
OFFSET_FIELDS = {
    "key_text_offset_x": ("text", "x"),
    "key_text_offset_y": ("text", "y"),
    "key_symbol_offset_x": ("symbol", "x"),
    "key_symbol_offset_y": ("symbol", "y"),
    "key_hint_offset_x": ("hint", "x"),
    "key_hint_offset_y": ("hint", "y"),
    "key_press_offset_x": ("press", "x"),
    "key_press_offset_y": ("press", "y"),
}
FONT_FIELDS = {
    "key_text_size": "key",
    "symbol_text_size": "symbol",
    "hint_text_size": "hint",
}
BORDER_FIELDS = {
    "key_border": "width",
    "key_border_color": "color",
}
SHADOW_FIELDS = {
    "key_shadow_radius": "radius",
    "key_shadow_direction": "direction",
}
CORNER_FIELDS = {
    "round_corner_top_left": "top_left",
    "round_corner_top_right": "top_right",
    "round_corner_bottom_left": "bottom_left",
    "round_corner_bottom_right": "bottom_right",
}
LEGACY_KEYS = (
    set(BEHAVIOR_DIRECT)
    | set(BEHAVIOR_SWIPE)
    | set(BEHAVIOR_STATE)
    | set(OFFSET_FIELDS)
    | set(FONT_FIELDS)
    | set(BORDER_FIELDS)
    | set(SHADOW_FIELDS)
    | set(CORNER_FIELDS)
    | {"lazy_double_click"}
)
MOVED_TO_APP_FIELDS = (
    "keyboard_order",
    "auto_caps",
    "reset_ascii_mode_on_focus_change",
    "enter_label_mode",
    "lock",
    "reset_ascii_mode",
    "navbar",
    "landscape_split_percent",
)


def remove_moved_app_fields(src: str) -> str:
    """Remove fields that have been migrated to app preferences."""
    fields = "|".join(re.escape(name) for name in MOVED_TO_APP_FIELDS)
    pattern = re.compile(rf"^[ \t]*(?:{fields})[ \t]*=[ \t]*[^\n]*\n", re.MULTILINE)
    return pattern.sub("", src)


STYLE_FONT_RENAMES = {
    "candidate_size": "candidate",
    "candidate_label_size": "candidate_label",
    "comment_size": "comment",
    "key_size": "key",
    "key_long_size": "key_long",
    "label_size": "label",
    "symbol_size": "symbol",
    "hint_size": "hint",
    "popup_size": "popup",
    "clipboard_category_size": "clipboard_category",
    "clipboard_size": "clipboard",
    "sidebar_size": "sidebar",
    "liquid_tabs_size": "liquid_tabs",
}


def tokenize(src: str) -> list[tuple[str, str, int, int]]:
    tokens: list[tuple[str, str, int, int]] = []
    i = 0
    n = len(src)
    while i < n:
        c = src[i]
        if c.isspace():
            i += 1
            continue
        if src.startswith("--", i):
            if src.startswith("--[[", i):
                end = src.find("]]", i + 4)
                i = n if end < 0 else end + 2
            else:
                nl = src.find("\n", i)
                i = n if nl < 0 else nl + 1
            continue
        if src.startswith("[[", i):
            end = src.find("]]", i + 2)
            text = src[i : (n if end < 0 else end + 2)]
            tokens.append(("string", text, i, i + len(text)))
            i += len(text)
            continue
        if c in "'\"":
            quote = c
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == quote:
                    j += 1
                    break
                j += 1
            tokens.append(("string", src[i:j], i, j))
            i = j
            continue
        if c.isalpha() or c == "_":
            j = i + 1
            while j < n and (src[j].isalnum() or src[j] == "_"):
                j += 1
            tokens.append(("ident", src[i:j], i, j))
            i = j
            continue
        if c.isdigit():
            j = i + 1
            while j < n and (src[j].isalnum() or src[j] in "._"):
                j += 1
            tokens.append(("number", src[i:j], i, j))
            i = j
            continue
        # operators / punctuation (multi-char for common Lua operators)
        two = src[i : i + 2]
        if two in ("==", "~=", "<=", ">=", "..", "::", "//", "<<", ">>"):
            tokens.append(("symbol", two, i, i + 2))
            i += 2
            continue
        tokens.append(("symbol", c, i, i + 1))
        i += 1
    return tokens


def find_table_fields(src: str, open_idx: int) -> tuple[int, list[tuple[str | None, str]]]:
    """Given index of '{', returns (close_idx, fields) where fields are (key, raw_value)."""
    tokens = tokenize(src)
    start_tok = None
    for idx, tok in enumerate(tokens):
        if tok[2] == open_idx:
            start_tok = idx
            break
    if start_tok is None:
        raise ValueError("open brace not found")
    depth_brace = 1
    depth_paren = 0
    depth_bracket = 0
    segments: list[list[tuple[str, str, int, int]]] = []
    current: list[tuple[str, str, int, int]] = []
    close_idx = None
    i = start_tok + 1
    while i < len(tokens):
        tok = tokens[i]
        typ, text, start, end = tok
        if typ == "symbol":
            if text == "{":
                depth_brace += 1
                current.append(tok)
            elif text == "}":
                depth_brace -= 1
                if depth_brace == 0:
                    close_idx = start
                    if current:
                        segments.append(current)
                    break
                current.append(tok)
            elif text == "(":
                depth_paren += 1
                current.append(tok)
            elif text == ")":
                depth_paren -= 1
                current.append(tok)
            elif text == "[":
                depth_bracket += 1
                current.append(tok)
            elif text == "]":
                depth_bracket -= 1
                current.append(tok)
            elif text in (",", ";") and depth_brace == 1 and depth_paren == 0 and depth_bracket == 0:
                if current:
                    segments.append(current)
                    current = []
            else:
                current.append(tok)
        else:
            current.append(tok)
        i += 1
    if close_idx is None:
        raise ValueError("unmatched table")
    fields: list[tuple[str | None, str]] = []
    for seg in segments:
        if not seg:
            continue
        first = seg[0]
        if len(seg) >= 2 and first[0] == "ident" and seg[1][0] == "symbol" and seg[1][1] == "=":
            key = first[1]
            value_start = seg[1][3]
            value_end = seg[-1][3]
            fields.append((key, src[value_start:value_end].strip()))
        else:
            fields.append((None, src[seg[0][2] : seg[-1][3]].strip()))
    return close_idx, fields

def lua_quote(value: str) -> str:
    return '"' + value.replace("\\", "\\\\").replace('"', '\\"') + '"'


def replace_preset_refs(value: str, preset_names: set[str]) -> str:
    # dynamic concatenation patterns such as `"SelectCand" .. name`
    def dynamic(match: re.Match[str]) -> str:
        prefix, expr = match.group(1), match.group(2)
        return f'A[{lua_quote(prefix)} .. {expr.strip()}]'

    value = re.sub(r'"(SelectCand|SelectTone)"\s*\.\.\s*([A-Za-z_][A-Za-z0-9_]*)', dynamic, value)

    def repl(match: re.Match[str]) -> str:
        name = match.group(1)
        if name in preset_names:
            return f"A.{name}"
        return match.group(0)

    return re.sub(r'"([A-Za-z_][A-Za-z0-9_]*)"', repl, value)


def collect_preset_names_from_keys(src: str) -> set[str]:
    names: set[str] = set()
    for m in re.finditer(r'^\s{2}([A-Za-z_][A-Za-z0-9_]*)\s*=\s*', src, re.M):
        names.add(m.group(1))
    # dynamic loops: pk["SelectCand" .. name]
    arrays: dict[str, list[str]] = {}
    for m in re.finditer(r"local\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*\{(.*?)\}", src, re.S):
        arr_name, body = m.group(1), m.group(2)
        items = []
        if "{" in body:
            # array of small tables; first string in each row
            for row in re.finditer(r"\{([^{}]*)\}", body):
                sm = re.search(r'"([^"]+)"', row.group(1))
                if sm:
                    items.append(sm.group(1))
        else:
            items = re.findall(r'"([^"]+)"', body)
        if items:
            arrays[arr_name] = items
    for m in re.finditer(r'pk\["([^"]+)"\s*\.\.\s*([A-Za-z_][A-Za-z0-9_]*)\]', src):
        prefix, var = m.group(1), m.group(2)
        for item in arrays.get(var, []):
            names.add(prefix + item)
    return names


def build_nested_table(path: list[str], value: str) -> str:
    if not path:
        return value
    key = path[0]
    return f"{{ {key} = {build_nested_table(path[1:], value)} }}"


def collect_tables(src: str) -> list[tuple[int, int, str | None]]:
    """Collect table spans with the field name that owns them (if any)."""
    tokens = tokenize(src)
    stack: list[tuple[int, str | None]] = []
    tables: list[tuple[int, int, str | None]] = []
    last_ident: str | None = None
    pending_field: str | None = None
    for typ, text, start, end in tokens:
        if typ == "ident":
            pending_field = None
            last_ident = text
            continue
        if typ == "symbol" and text == "=":
            pending_field = last_ident
            last_ident = None
            continue
        if typ == "symbol" and text == "{":
            context = pending_field if pending_field is not None else None
            stack.append((start, context))
            pending_field = None
            last_ident = None
            continue
        if typ == "symbol" and text == "}":
            if stack:
                open_idx, context = stack.pop()
                tables.append((open_idx, start, context))
            pending_field = None
            last_ident = None
            continue
        if typ == "symbol" and text in (",", ";", "(", ")", "[", "]"):
            pending_field = None
            last_ident = None
            continue
        if typ == "symbol" and text == ".":
            # keep last_ident for member access? field key is only direct ident =
            last_ident = None
            continue
        last_ident = None
    return tables


SKIP_TABLE_CONTEXTS = {
    "actions", "swipe", "state", "offset", "round_corner", "shadow",
    "fonts", "border", "colors", "popup", "label", "ascii_label",
    "label_symbol", "hint", "enter_labels", "palettes", "appearance",
    "key_styles", "sidebar_layout", "background", "foreground",
}


def rewrite_table_fields(
    src: str,
    preset_names: set[str],
) -> str:
    """Rewrite legacy fields in table constructors that contain them."""
    while True:
        tables = collect_tables(src)
        target = None
        target_fields = None
        for open_idx, close_idx, context in sorted(tables, key=lambda x: x[0], reverse=True):
            if context in SKIP_TABLE_CONTEXTS:
                continue
            _, fields = find_table_fields(src, open_idx)
            if any(key in LEGACY_KEYS for key, _ in fields):
                target = (open_idx, close_idx, context)
                target_fields = fields
                break
        if target is None:
            break
        open_idx, close_idx, _ = target
        fields = target_fields or []
        content = src[open_idx + 1 : close_idx]
        multiline = "\n" in content
        indent = "  "
        first_line = content.lstrip("\n")
        m = re.match(r"[ \t]*", first_line)
        if m and multiline:
            indent = m.group(0) or "  "

        behavior: dict[str, dict[str, object]] = {"direct": {}, "swipe": {}, "state": {}}
        offsets: dict[str, dict[str, str]] = {}
        fonts: dict[str, str] = {}
        border: dict[str, str] = {}
        shadow: dict[str, str] = {}
        corners: dict[str, str] = {}
        existing_round_corner: str | None = None

        entries: list[str] = []

        def make_generated() -> list[str]:
            out: list[str] = []
            direct = behavior["direct"]
            swipe = behavior["swipe"]
            state = behavior["state"]
            if direct or swipe or state:
                parts: list[str] = []
                for key in ("click", "long_click", "double_click", "combo", "extra"):
                    if key in direct:
                        parts.append(f"{key} = {direct[key]}")
                if swipe:
                    inner = ", ".join(f"{k} = {swipe[k]}" for k in ("up", "down", "left", "right") if k in swipe)
                    parts.append(f"swipe = {{ {inner} }}")
                if state:
                    inner = ", ".join(f"{k} = {state[k]}" for k in ("composing", "has_menu", "paging", "ascii") if k in state)
                    parts.append(f"state = {{ {inner} }}")
                out.append(f"actions = {{ {', '.join(parts)} }}")
            if offsets:
                groups = []
                for group in ("text", "symbol", "hint", "press"):
                    if group in offsets:
                        axes = offsets[group]
                        inner = ", ".join(f"{axis} = {axes[axis]}" for axis in ("x", "y") if axis in axes)
                        groups.append(f"{group} = {{ {inner} }}")
                out.append(f"offset = {{ {', '.join(groups)} }}")
            if corners or (existing_round_corner is not None and existing_round_corner.lstrip().startswith("{")):
                parts = []
                if existing_round_corner is not None:
                    rc = existing_round_corner.strip()
                    if rc.startswith("{") and rc.endswith("}"):
                        parts.append(rc[1:-1].strip())
                    else:
                        parts.append(f"all = {rc}")
                for key in ("top_left", "top_right", "bottom_left", "bottom_right"):
                    if key in corners:
                        parts.append(f"{key} = {corners[key]}")
                out.append(f"round_corner = {{ {', '.join(p for p in parts if p)} }}")
            if shadow:
                inner = ", ".join(f"{key} = {shadow[key]}" for key in ("radius", "direction") if key in shadow)
                out.append(f"shadow = {{ {inner} }}")
            if fonts:
                inner = ", ".join(f"{key} = {fonts[key]}" for key in ("key", "symbol", "hint") if key in fonts)
                out.append(f"fonts = {{ {inner} }}")
            if border:
                inner = ", ".join(f"{key} = {border[key]}" for key in ("width", "color") if key in border)
                out.append(f"border = {{ {inner} }}")
            return out

        for key, value in fields:
            if key in BEHAVIOR_DIRECT:
                behavior["direct"][BEHAVIOR_DIRECT[key]] = replace_preset_refs(value, preset_names)
                continue
            if key in BEHAVIOR_SWIPE:
                behavior["swipe"][BEHAVIOR_SWIPE[key]] = replace_preset_refs(value, preset_names)
                continue
            if key in BEHAVIOR_STATE:
                behavior["state"][BEHAVIOR_STATE[key]] = replace_preset_refs(value, preset_names)
                continue
            if key == "lazy_double_click":
                continue
            if key in OFFSET_FIELDS:
                group, axis = OFFSET_FIELDS[key]
                offsets.setdefault(group, {})[axis] = value
                continue
            if key in FONT_FIELDS:
                fonts[FONT_FIELDS[key]] = value
                continue
            if key in BORDER_FIELDS:
                border[BORDER_FIELDS[key]] = value
                continue
            if key in SHADOW_FIELDS:
                shadow[SHADOW_FIELDS[key]] = value
                continue
            if key in CORNER_FIELDS:
                corners[CORNER_FIELDS[key]] = value
                continue
            if key == "round_corner":
                existing_round_corner = value
                continue
            if key == "popup":
                entries.append(f"{key} = {replace_preset_refs(value, preset_names)}")
            else:
                entries.append(f"{key} = {value}" if key else value)

        if existing_round_corner is not None and not corners and not existing_round_corner.lstrip().startswith("{"):
            entries.insert(0, f"round_corner = {existing_round_corner}")

        generated = make_generated()
        if generated:
            entries = generated + entries
        if multiline:
            body = ",\n".join(f"{indent}{entry}" for entry in entries)
            new_content = f"\n{body}\n"
        else:
            new_content = " " + ", ".join(entries) + " "
        src = src[: open_idx + 1] + new_content + src[close_idx:]
    return src

def rewrite_safe_require(src: str, prefix: str) -> str:
    if prefix:
        src = re.sub(
            r'"' + re.escape(prefix) + r'([^"]+)"',
            lambda m: f'"{m.group(1)}"',
            src,
        )
    return re.sub(r"\bsafe_require\s*\(", "require(", src)


def replace_all_preset_refs(src: str, preset_names: set[str]) -> str:
    if not preset_names:
        return src
    pattern = re.compile(r'"([A-Za-z_][A-Za-z0-9_]*)"')
    return pattern.sub(
        lambda m: f"A.{m.group(1)}" if m.group(1) in preset_names else m.group(0),
        src,
    )


def ensure_actions_require(src: str) -> str:
    if not re.search(r"\bA\s*[.\[]", src):
        return src
    if re.search(r'local\s+A\s*=\s*require\(\s*"actions"\s*\)', src):
        return src
    if re.search(r"local\s+A\s*=\s*\{\s*\}", src):
        return src
    lines = src.splitlines(keepends=True)
    insert_at = 0
    for i, line in enumerate(lines):
        if line.strip() == "" or line.lstrip().startswith("--"):
            insert_at = i + 1
        else:
            break
    lines.insert(insert_at, 'local A = require("actions")\n')
    return "".join(lines)


def rewrite_text_calls(src: str, preset_names: set[str]) -> str:
    def repl(match: re.Match[str]) -> str:
        name = match.group(2)
        if name in preset_names:
            return f'{match.group(1)}A.{name}'
        return match.group(0)

    src = re.sub(r'(K\.text\(\s*[^,]+,\s*)"([A-Za-z_][A-Za-z0-9_]*)"', repl, src)
    # toolbar / candidate action fields outside key tables (and any remaining simple action fields)
    def action_repl(match: re.Match[str]) -> str:
        name = match.group(2)
        if name in preset_names:
            return f'{match.group(1)}A.{name}'
        return match.group(0)

    src = re.sub(r'(\b(?:action|long_press_action)\s*=\s*)"([A-Za-z_][A-Za-z0-9_]*)"', action_repl, src)
    return src


def migrate_presets_file(src: str, preset_names: set[str]) -> str:
    """Convert an old presets/keys.lua module into an actions module."""
    if "local pk = {" not in src and "local pk=" not in src:
        return src
    # Replace helper return tables
    src = re.sub(r"return\s*\{\s*label\s*=\s*name\s*,\s*popup_label", "return action { label = name, popup_label", src)
    # find top-level `local pk = { ... }` table
    m = re.search(r"local\s+pk\s*=\s*\{", src)
    if not m:
        return src
    open_idx = src.index("{", m.start())
    close_idx, fields = find_table_fields(src, open_idx)
    lines: list[str] = []
    for key, value in fields:
        if key is None:
            continue
        if value.startswith("{") and value.endswith("}"):
            value = value[1:-1].strip()
            if key == "Calculator" or "actions =" in value:
                pass
            value = value.replace("actions =", "sequence =")

            def seq_repl(match: re.Match[str]) -> str:
                body = match.group(1)

                def item_repl(item: re.Match[str]) -> str:
                    name = item.group(1)
                    return f"A.{name}" if name in preset_names else item.group(0)

                body = re.sub(r'"([A-Za-z_][A-Za-z0-9_]*)"', item_repl, body)
                return f"sequence = {{{body}}}"

            value = re.sub(r"sequence\s*=\s*\{([^{}]*)\}", seq_repl, value)
            lines.append(f"A.{key} = action {{ {value} }}")
        else:
            # calc_func(...) already returns action
            lines.append(f"A.{key} = {value}")
    header = "local A = {}\n\n" + "\n".join(lines) + "\n"
    tail = src[close_idx + 1 :]
    tail = tail.replace('pk["SelectCand" .. name] = {', 'A["SelectCand" .. name] = action {')
    tail = tail.replace('pk["SelectTone" .. name] = {', 'A["SelectTone" .. name] = action {')
    tail = tail.replace("return pk", "return A")
    # if table literal replacement didn't wrap top-level because single-line? handled above
    return src[: m.start()] + header + tail


def migrate_color_file(src: str, require_prefix: str) -> tuple[str, list[str]]:
    """Convert `id = merge(safe_require("...colors.latte"), { ... })` entries."""
    todos: list[str] = []
    pattern = re.compile(
        r'([A-Za-z_][A-Za-z0-9_]*)\s*=\s*merge\(\s*safe_require\(\s*"([^"]*colors\.(?:latte|mocha))"\s*\)\s*,\s*\{',
    )
    out = src
    search_pos = 0
    while True:
        m = pattern.search(out, search_pos)
        if not m:
            break
        palette = m.group(2).rsplit(".", 1)[-1]
        brace_idx = out.index("{", m.end() - 1)
        close_idx, fields = find_table_fields(out, brace_idx)
        special: dict[str, str] = {}
        colors: list[tuple[str | None, str]] = []
        for key, value in fields:
            if key in ("name", "dark_scheme", "light_scheme"):
                special[key] = value
            else:
                colors.append((key, value))
        appearance = "dark" if "light_scheme" in special else "light"
        pair = special.get("dark_scheme") or special.get("light_scheme") or ""
        parts = []
        if "name" in special:
            parts.append(f"name = {special['name']}")
        parts.append(f'appearance = "{appearance}"')
        if pair:
            parts.append(f"pair = {pair}")
        parts.append(f'palette = "{palette}"')
        color_lines = []
        for key, value in colors:
            if key is None:
                continue
            color_lines.append(f"    {key} = {value}")
        if color_lines:
            color_lines = [line + "," for line in color_lines[:-1]] + [color_lines[-1]]
        colors_block = "colors = {\n" + "\n".join(color_lines) + "\n  }"
        parts.append(colors_block)
        replacement = f"{m.group(1)} = {{\n  " + ",\n  ".join(parts) + "\n}"
        tail = out[close_idx + 1 :]
        if tail.lstrip().startswith(")"):
            # remove the closing parenthesis of the old merge(...) call
            stripped = tail.lstrip()
            offset = len(tail) - len(stripped)
            tail = tail[:offset] + stripped[1:]
        out = out[: m.start()] + replacement + tail
        search_pos = m.start() + len(replacement)
    if "fallback_colors" in out or "_key_colors" in out:
        todos.append("fallback_colors / _key_colors usage requires manual migration")
    return out, todos


def rewrite_fonts_table(src: str) -> str:
    """Rename legacy keys inside `fonts = { ... }` tables."""
    out = src
    pattern = re.compile(r"(\bfonts\s*=\s*)\{")
    search = 0
    while True:
        m = pattern.search(out, search)
        if not m:
            break
        brace = out.index("{", m.end() - 1)
        close_idx, fields = find_table_fields(out, brace)
        changed = False
        new_fields = []
        for key, value in fields:
            if key in STYLE_FONT_RENAMES:
                key = STYLE_FONT_RENAMES[key]
                changed = True
            new_fields.append((key, value))
        if changed:
            entries = [f"{k} = {v}" if k else v for k, v in new_fields]
            replacement = f"{m.group(1)}{{ {', '.join(entries)} }}"
            out = out[: m.start()] + replacement + out[close_idx + 1 :]
            search = m.start() + len(replacement)
        else:
            search = m.start() + len(m.group(0))
    return out

def migrate_file(src: str, preset_names: set[str], require_prefix: str, path: Path) -> tuple[str, list[str]]:
    todos: list[str] = []
    if path.name == "keys.lua" and ("local pk =" in src or "local pk=" in src):
        src = migrate_presets_file(src, preset_names)
    if "merge(safe_require" in src and "colors." in src:
        src, color_todos = migrate_color_file(src, require_prefix)
        todos.extend(color_todos)
    if "safe_require" in src:
        src = rewrite_safe_require(src, require_prefix)
    is_color_file = "colors" in path.parts
    is_preset_file = path.name == "keys.lua" and "A." in src and "local A = {}" in src
    if not is_color_file:
        src = remove_moved_app_fields(src)
        src = rewrite_fonts_table(src)
        src = rewrite_table_fields(src, preset_names)
        src = rewrite_text_calls(src, preset_names)
        if not is_preset_file and ("layouts" in path.parts or "ui" in path.parts or path.name == "keyboards.lua"):
            src = replace_all_preset_refs(src, preset_names)
        src = ensure_actions_require(src)
    return src, todos


def find_preset_file(root: Path) -> Path | None:
    candidates = list(root.rglob("presets/keys.lua")) + list(root.rglob("keys.lua"))
    return candidates[0] if candidates else None


def collect_files(target: Path) -> list[Path]:
    if target.is_file():
        return [target]
    return sorted(p for p in target.rglob("*.lua") if "build" not in p.parts)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("path", help="theme .lua file or directory")
    parser.add_argument("--check", action="store_true", help="report files that still need migration")
    parser.add_argument("--dry-run", action="store_true", help="print diffs without writing")
    parser.add_argument("--write", action="store_true", help="write migrated files in place")
    parser.add_argument("--require-prefix", default="nekocat.", help="legacy safe_require prefix")
    parser.add_argument("--preset-file", help="legacy presets/keys.lua used to resolve preset names")
    args = parser.parse_args()

    target = Path(args.path)
    preset_file = Path(args.preset_file) if args.preset_file else find_preset_file(target if target.is_dir() else target.parent)
    preset_names: set[str] = set()
    if preset_file and preset_file.exists():
        preset_names = collect_preset_names_from_keys(preset_file.read_text(encoding="utf-8"))

    changed_any = False
    todo_lines: list[str] = []
    for path in collect_files(target):
        original = path.read_text(encoding="utf-8")
        migrated, todos = migrate_file(original, preset_names, args.require_prefix, path)
        for todo in todos:
            todo_lines.append(f"{path}: {todo}")
        if migrated != original:
            changed_any = True
            if args.check:
                print(f"needs migration: {path}")
            elif args.dry_run:
                diff = difflib.unified_diff(
                    original.splitlines(keepends=True),
                    migrated.splitlines(keepends=True),
                    fromfile=str(path),
                    tofile=str(path),
                )
                sys.stdout.writelines(diff)
            elif args.write:
                path.write_text(migrated, encoding="utf-8")
                print(f"migrated: {path}")
    for line in sorted(set(todo_lines)):
        print(f"TODO: {line}", file=sys.stderr if args.write or args.dry_run or args.check else sys.stdout)
    if args.check:
        legacy_markers = []
        for path in collect_files(target):
            text = path.read_text(encoding="utf-8")
            if re.search(r"\bfallback_colors\b|\bpreset_keys\b|\bpreset_keyboards\b|\blazy_double_click\b|\bsafe_require\(\s*\"nekocat\.", text):
                legacy_markers.append(str(path))
        for path in legacy_markers:
            print(f"legacy marker: {path}", file=sys.stderr)
        return 1 if changed_any or legacy_markers else 0
    return 0


if __name__ == "__main__":
    sys.exit(main())
