#!/usr/bin/env python3
# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later
# REUSE-IgnoreStart
"""Convert the structured LyraIME Lua theme DSL to Jsonnet.

This is an offline, best-effort migration helper. It understands the documented
structured DSL subset: local variables, table constructors, string/number/
boolean literals, simple expressions, and the theme constructor functions
(`theme`, `style`, `keyboard`, `row`, `key`, `action`, `scheme`, `palette`,
`key_styles`, `toolbar`, `btn`, `bg`, `fg`, `layout_package`, `key_list`,
`liquid_keyboards`, `liquid`, `merge`, `insert`).

Constructs outside this subset are reported with TODOs. Existing `.lua` files
are not modified; converted files are written as `.jsonnet` next to them.
"""

from __future__ import annotations

import argparse
import difflib
import json
import re
import sys
from dataclasses import dataclass
from pathlib import Path

IDENTITY_CONSTRUCTORS = {
    "theme", "style", "keyboard", "row", "key", "action", "palette",
    "key_styles", "toolbar", "btn", "bg", "fg", "layout_package",
    "key_list", "liquid_keyboards", "liquid",
}

KEYWORDS = {
    "and", "break", "do", "else", "elseif", "end", "false", "for",
    "function", "if", "in", "local", "nil", "not", "or", "repeat",
    "return", "then", "true", "until", "while",
}


@dataclass
class Token:
    kind: str
    value: str
    line: int
    col: int


class Unsupported(Exception):
    pass


def long_bracket_level(src: str, pos: int) -> int | None:
    if pos >= len(src) or src[pos] != "[":
        return None
    i = pos + 1
    while i < len(src) and src[i] == "=":
        i += 1
    if i < len(src) and src[i] == "[":
        return i - pos - 1
    return None


def read_long_bracket(src: str, pos: int, level: int) -> tuple[str, int]:
    close = "]" + "=" * level + "]"
    start = pos + level + 2
    end = src.find(close, start)
    if end < 0:
        raise Unsupported("unterminated long bracket string")
    content = src[start:end]
    if content.startswith("\n"):
        content = content[1:]
    return content, end + len(close)


def decode_lua_string(raw: str) -> str:
    body = raw[1:-1]
    out: list[str] = []
    i = 0
    while i < len(body):
        c = body[i]
        if c != "\\":
            out.append(c)
            i += 1
            continue
        i += 1
        if i >= len(body):
            break
        esc = body[i]
        i += 1
        mapping = {
            "a": "\a", "b": "\b", "f": "\f", "n": "\n", "r": "\r",
            "t": "\t", "v": "\v", "\\": "\\", '"': '"', "'": "'",
            "\n": "\n",
        }
        if esc in mapping:
            out.append(mapping[esc])
        elif esc == "u":
            if i < len(body) and body[i] == "{":
                end = body.find("}", i + 1)
                if end > i + 1:
                    digits = body[i + 1 : end]
                    try:
                        out.append(chr(int(digits, 16)))
                        i = end + 1
                    except ValueError:
                        out.append("u")
                else:
                    out.append("u")
            else:
                digits = body[i : i + 4]
                if len(digits) == 4 and all(ch in "0123456789abcdefABCDEF" for ch in digits):
                    out.append(chr(int(digits, 16)))
                    i += 4
                else:
                    out.append("u")
        elif esc == "x":
            digits = body[i : i + 2]
            if len(digits) == 2 and all(ch in "0123456789abcdefABCDEF" for ch in digits):
                out.append(chr(int(digits, 16)))
                i += 2
            else:
                out.append("x")
        elif esc == "z":
            while i < len(body) and body[i].isspace():
                i += 1
        elif esc.isdigit():
            digits = esc
            while len(digits) < 3 and i < len(body) and body[i].isdigit():
                digits += body[i]
                i += 1
            out.append(chr(int(digits)))
        else:
            out.append(esc)
    return "".join(out)


def tokenize(src: str) -> tuple[list[Token], str]:
    tokens: list[Token] = []
    i = 0
    line = 1
    col = 1
    n = len(src)
    header_lines: list[str] = []
    leading = True
    while i < n:
        c = src[i]
        if c in " \t\r":
            i += 1
            col += 1
            continue
        if c == "\n":
            i += 1
            line += 1
            col = 1
            continue
        if src.startswith("--", i):
            level = long_bracket_level(src, i + 2)
            if level is not None:
                _, end = read_long_bracket(src, i + 2, level)
                i = end
                leading = False
                continue
            end = src.find("\n", i)
            end = n if end < 0 else end
            comment = src[i:end]
            if leading and "SPDX-" in comment:
                header_lines.append(comment)
            elif leading and comment.startswith("--") and not comment.startswith("---"):
                # Preserve short header comments (excluding copyright noise later).
                if header_lines:
                    header_lines.append(comment)
            i = end
            continue
        level = long_bracket_level(src, i)
        if level is not None:
            content, end = read_long_bracket(src, i, level)
            tokens.append(Token("string", json.dumps(content, ensure_ascii=False), line, col))
            i = end
            leading = False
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
            raw = src[i:j]
            tokens.append(Token("string", json.dumps(decode_lua_string(raw), ensure_ascii=False), line, col))
            col += j - i
            i = j
            leading = False
            continue
        if c.isalpha() or c == "_":
            j = i + 1
            while j < n and (src[j].isalnum() or src[j] == "_"):
                j += 1
            word = src[i:j]
            tokens.append(Token("keyword" if word in KEYWORDS else "ident", word, line, col))
            col += j - i
            i = j
            leading = False
            continue
        if c.isdigit() or (c == "." and i + 1 < n and src[i + 1].isdigit()):
            m = re.match(r"(?:0[xX][0-9a-fA-F]+)|(?:\d+(?:\.\d*)?(?:[eE][+-]?\d+)?)|(?:\.\d+(?:[eE][+-]?\d+)?)", src[i:])
            if not m:
                raise Unsupported(f"invalid number at line {line}")
            num = m.group(0)
            tokens.append(Token("number", num, line, col))
            i += len(num)
            col += len(num)
            leading = False
            continue
        two = src[i : i + 2]
        if two in ("==", "~=", "<=", ">=", "..", "//", "::"):
            tokens.append(Token("symbol", two, line, col))
            i += 2
            col += 2
            leading = False
            continue
        tokens.append(Token("symbol", c, line, col))
        i += 1
        col += 1
        leading = False
    header = "\n".join(h.replace("--", "//", 1) for h in header_lines)
    return tokens, header


@dataclass
class Node:
    kind: str
    value: object = None


class Parser:
    def __init__(self, tokens: list[Token], script: "JsonnetTranslator"):
        self.tokens = tokens
        self.pos = 0
        self.script = script

    def peek(self, offset: int = 0) -> Token | None:
        idx = self.pos + offset
        return self.tokens[idx] if idx < len(self.tokens) else None

    def at(self, value: str, kind: str | None = None) -> bool:
        tok = self.peek()
        return tok is not None and tok.value == value and (kind is None or tok.kind == kind)

    def consume(self, value: str | None = None) -> Token:
        tok = self.peek()
        if tok is None:
            raise Unsupported("unexpected end of file")
        if value is not None and tok.value != value:
            raise Unsupported(f"expected '{value}' at line {tok.line}, got '{tok.value}'")
        self.pos += 1
        return tok

    def accept(self, value: str) -> bool:
        if self.at(value):
            self.pos += 1
            return True
        return False

    def parse_program(self) -> tuple[list[tuple[str, Node]], Node | None]:
        local_order: list[str] = []
        local_exprs: dict[str, Node] = {}
        pending_assignments: list[tuple[str, Node, Node, int]] = []
        result: Node | None = None
        while self.peek() is not None:
            tok = self.peek()
            assert tok is not None
            if tok.kind == "keyword" and tok.value == "local":
                self.consume()
                name_tok = self.peek()
                if name_tok is None or name_tok.kind != "ident":
                    raise Unsupported(f"unsupported local declaration at line {tok.line}")
                name = self.consume().value
                if self.accept("="):
                    expr = self.parse_expr()
                    if name not in local_exprs:
                        local_order.append(name)
                    local_exprs[name] = expr
                elif self.accept(","):
                    raise Unsupported(f"multiple local declarations at line {tok.line}")
                else:
                    raise Unsupported(f"local without initializer at line {tok.line}")
                self.accept(";")
                continue
            if tok.kind == "keyword" and tok.value == "return":
                self.consume()
                if self.peek() is not None and not self.at(";"):
                    result = self.parse_expr()
                else:
                    result = Node("lit", "null")
                self.accept(";")
                continue
            if tok.kind == "keyword" and tok.value in {
                "for", "if", "while", "repeat", "function", "do", "break",
            }:
                raise Unsupported(f"unsupported Lua statement '{tok.value}' at line {tok.line}")
            if tok.value == ";":
                self.consume()
                continue
            if tok.kind == "ident":
                nxt = self.peek(1)
                if nxt is not None and nxt.value in (".", "[", "="):
                    base = self.consume().value
                    key: Node | None = None
                    if self.accept("."):
                        member = self.consume()
                        if member.kind not in ("ident", "keyword"):
                            raise Unsupported(f"invalid assignment target at line {tok.line}")
                        key = Node("literal", json.dumps(member.value, ensure_ascii=False))
                    elif self.accept("["):
                        key = self.parse_expr()
                        self.consume("]")
                    self.consume("=")
                    value = self.parse_expr()
                    self.accept(";")
                    if key is None:
                        if base not in local_exprs:
                            local_order.append(base)
                        local_exprs[base] = value
                    else:
                        pending_assignments.append((base, key, value, tok.line))
                    continue
            raise Unsupported(f"unsupported statement starting with '{tok.value}' at line {tok.line}")
        for base, key, value, line in pending_assignments:
            decl = local_exprs.get(base)
            if decl is None:
                self.script.todos.append(
                    f"line {line}: assignment to undeclared '{base}' converted to a local object; verify manually",
                )
                decl = Node("table", (True, []))
                local_order.append(base)
            if decl.kind != "table":
                raise Unsupported(f"line {line}: cannot assign field on non-table local '{base}'")
            is_object, fields = decl.value
            if fields and not is_object:
                raise Unsupported(f"line {line}: cannot merge object field into array local '{base}'")
            local_exprs[base] = Node("table", (True, list(fields) + [Node("field", (key, value))]))
        return [(name, local_exprs[name]) for name in local_order], result

    def parse_expr(self, min_prec: int = 0) -> Node:
        node = self.parse_unary()
        while True:
            tok = self.peek()
            if tok is None:
                break
            op = self.script.binary_op(tok)
            if op is None:
                break
            prec, right_assoc, js_op = op
            if prec < min_prec:
                break
            self.consume()
            next_min = prec if right_assoc else prec + 1
            rhs = self.parse_expr(next_min)
            node = Node("bin", (js_op, node, rhs))
        return node

    def parse_unary(self) -> Node:
        tok = self.peek()
        if tok is None:
            raise Unsupported("unexpected end of expression")
        if tok.value == "-":
            self.consume()
            return Node("un", ("-", self.parse_unary()))
        if tok.value == "not":
            self.consume()
            return Node("un", ("!", self.parse_unary()))
        if tok.value == "#":
            self.consume()
            return Node("un", ("std.length", self.parse_unary()))
        return self.parse_postfix()

    def parse_postfix(self) -> Node:
        node = self.parse_primary()
        while True:
            tok = self.peek()
            if tok is None:
                break
            if tok.value == ".":
                self.consume()
                key = self.consume()
                if key.kind not in ("ident", "keyword"):
                    raise Unsupported(f"invalid member access at line {tok.line}")
                node = Node("member", (node, key.value))
            elif tok.value == "[":
                self.consume()
                key = self.parse_expr()
                self.consume("]")
                node = Node("index", (node, key))
            elif tok.value == "(":
                self.consume()
                args = self.parse_args(")")
                node = self.script.make_call(node, args, tok.line)
            elif tok.value == "{":
                table = self.parse_table()
                node = self.script.make_call(node, [table], tok.line)
            else:
                break
        return node

    def parse_args(self, closing: str) -> list[Node]:
        args: list[Node] = []
        if self.accept(closing):
            return args
        while True:
            args.append(self.parse_expr())
            if self.accept(closing):
                break
            self.consume(",")
        return args

    def parse_primary(self) -> Node:
        tok = self.peek()
        if tok is None:
            raise Unsupported("unexpected end of expression")
        if tok.kind == "string":
            self.consume()
            return Node("literal", tok.value)
        if tok.kind == "number":
            self.consume()
            value = tok.value
            if value.lower().startswith("0x"):
                value = str(int(value, 16))
            return Node("literal", value)
        if tok.kind == "keyword":
            if tok.value == "true" or tok.value == "false":
                self.consume()
                return Node("literal", tok.value)
            if tok.value == "nil":
                self.consume()
                return Node("literal", "null")
        if tok.kind == "ident":
            self.consume()
            return Node("ident", tok.value)
        if tok.value == "(":
            self.consume()
            expr = self.parse_expr()
            self.consume(")")
            return expr
        if tok.value == "{":
            return self.parse_table()
        raise Unsupported(f"unsupported expression '{tok.value}' at line {tok.line}")

    def parse_table(self) -> Node:
        start = self.consume("{")
        fields: list[Node] = []
        while not self.at("}"):
            if self.peek() is None:
                raise Unsupported(f"unmatched table at line {start.line}")
            key: Node | None = None
            if self.at("["):
                self.consume()
                key_expr = self.parse_expr()
                self.consume("]")
                self.consume("=")
                key = key_expr
            else:
                first = self.peek()
                second = self.peek(1)
                if (
                    first is not None
                    and first.kind in ("ident", "keyword")
                    and second is not None
                    and second.value == "="
                ):
                    self.consume()
                    self.consume("=")
                    key = Node("literal", json.dumps(first.value, ensure_ascii=False))
                elif first is not None and first.kind == "keyword" and second is not None and second.value == "=":
                    self.consume()
                    self.consume("=")
                    key = Node("literal", json.dumps(first.value, ensure_ascii=False))
            value = self.parse_expr()
            fields.append(Node("field", (key, value)))
            if self.accept(",") or self.accept(";"):
                continue
            if not self.at("}"):
                raise Unsupported(f"expected ',' or '}}' at line {start.line}")
        self.consume("}")
        keyed = [f for f in fields if f.value[0] is not None]
        positional = [f for f in fields if f.value[0] is None]
        if keyed and positional:
            raise Unsupported(f"mixed array/object table at line {start.line}")
        if keyed:
            numeric: list[tuple[int, Node]] = []
            all_numeric = True
            for field in keyed:
                key_node, value_node = field.value
                if (
                    key_node.kind == "literal"
                    and isinstance(key_node.value, str)
                    and re.fullmatch(r"\d+", key_node.value)
                ):
                    idx = int(key_node.value)
                    if idx < 1:
                        all_numeric = False
                        break
                    numeric.append((idx, value_node))
                else:
                    all_numeric = False
                    break
            if all_numeric:
                numeric.sort(key=lambda item: item[0])
                max_idx = numeric[-1][0]
                by_idx = {idx: value for idx, value in numeric}
                values = [by_idx.get(i, Node("literal", "null")) for i in range(1, max_idx + 1)]
                return Node("array_table", values)
            # string keys expected for objects
        return Node("table", (bool(keyed), fields))


class JsonnetTranslator:
    def __init__(self):
        self.todos: list[str] = []
        self.uses_lyra = False

    @staticmethod
    def binary_op(tok: Token) -> tuple[int, bool, str] | None:
        table = {
            "//": (6, False, "//"),
            "or": (1, False, "||"),
            "and": (2, False, "&&"),
            "==": (3, False, "=="),
            "~=": (3, False, "!="),
            "<": (3, False, "<"),
            ">": (3, False, ">"),
            "<=": (3, False, "<="),
            ">=": (3, False, ">="),
            "..": (4, True, "+"),
            "+": (5, False, "+"),
            "-": (5, False, "-"),
            "*": (6, False, "*"),
            "/": (6, False, "/"),
            "%": (6, False, "%"),
        }
        return table.get(tok.value)

    @staticmethod
    def _field_key_name(field: Node) -> str | None:
        key, _ = field.value
        if key.kind == "literal" and isinstance(key.value, str) and key.value.startswith('"'):
            return json.loads(key.value)
        return None

    @staticmethod
    def _literal_group(value: Node) -> str | None:
        if value.kind == "literal" and isinstance(value.value, str) and value.value.startswith('"'):
            raw = json.loads(value.value).strip()
            if raw == "" or raw == "default":
                return "默认"
            return raw
        return None

    def _with_group(self, item: Node, group: str, line: int) -> Node:
        if item.kind != "table" or not item.value[0]:
            self.todos.append(f"line {line}: key list preset is not an object; add group '{group}' manually")
            return item
        fields = [
            f for f in item.value[1]
            if self._field_key_name(f) != "group"
        ]
        fields.append(Node("field", (
            Node("literal", json.dumps("group", ensure_ascii=False)),
            Node("literal", json.dumps(group, ensure_ascii=False)),
        )))
        return Node("table", (True, fields))

    def _convert_key_list_section(self, section: Node, line: int) -> Node:
        if section.kind != "table":
            self.todos.append(f"line {line}: key list section is not a table; verify manually")
            return section
        is_object, fields = section.value
        if not is_object:
            items: list[Node] = []
            for field in fields:
                item = field.value[1]
                group = "默认"
                if item.kind == "table" and item.value[0]:
                    for f in item.value[1]:
                        if self._field_key_name(f) == "group":
                            literal = self._literal_group(f.value[1])
                            if literal is not None:
                                group = literal
                            else:
                                self.todos.append(f"line {line}: dynamic group name kept as-is; verify manually")
                                group = None
                            break
                if group is not None and item.kind == "table" and item.value[0]:
                    has_group = any(self._field_key_name(f) == "group" for f in item.value[1])
                    if not has_group:
                        item = self._with_group(item, group, line)
                    else:
                        item = Node("table", (True, [
                            f if self._field_key_name(f) != "group" else Node("field", (
                                f.value[0],
                                Node("literal", json.dumps(group, ensure_ascii=False)),
                            ))
                            for f in item.value[1]
                        ]))
                items.append(Node("field", (None, item)))
            return Node("table", (False, items))
        groups: list[tuple[str, Node]] = []
        for field in fields:
            raw_name = self._field_key_name(field)
            group = self._literal_group(field.value[0])
            if raw_name is None or group is None:
                self.todos.append(f"line {line}: dynamic key list group key cannot be converted automatically")
                continue
            groups.append((group, field.value[1]))
        groups.sort(key=lambda entry: (0 if entry[0] == "默认" else 1, entry[0].encode("utf-8")))
        items = []
        for group, presets in groups:
            if presets.kind != "table" or presets.value[0]:
                self.todos.append(f"line {line}: key list group '{group}' is not an array; verify manually")
                continue
            for field in presets.value[1]:
                item = self._with_group(field.value[1], group, line)
                items.append(Node("field", (None, item)))
        return Node("table", (False, items))

    def _convert_key_list(self, spec: Node, line: int) -> Node:
        if spec.kind != "table" or not spec.value[0]:
            self.todos.append(f"line {line}: key_list() argument is not an object; verify manually")
            return spec
        sections = {"toolbar", "candidate_bar", "candidate_popup"}
        new_fields: list[Node] = []
        for field in spec.value[1]:
            name = self._field_key_name(field)
            key, value = field.value
            if name in sections:
                value = self._convert_key_list_section(value, line)
            new_fields.append(Node("field", (key, value)))
        return Node("table", (True, new_fields))

    def make_call(self, callee: Node, args: list[Node], line: int) -> Node:
        if callee.kind != "ident":
            return Node("call", (callee, args))
        name = callee.value
        if name == "key_list":
            if len(args) != 1:
                self.todos.append(f"line {line}: key_list() expected 1 argument, kept as call")
                return Node("call", (callee, args))
            return self._convert_key_list(args[0], line)
        if name in IDENTITY_CONSTRUCTORS:
            if len(args) != 1:
                self.todos.append(f"line {line}: {name}() expected 1 argument, kept as call")
                return Node("call", (callee, args))
            return args[0]
        if name == "scheme":
            if len(args) != 2:
                self.todos.append(f"line {line}: scheme() expected 2 arguments, kept as call")
                return Node("call", (callee, args))
            return Node("scheme", (args[0], args[1]))
        if name == "merge":
            if len(args) != 2:
                self.todos.append(f"line {line}: merge() expected 2 arguments, kept as call")
                return Node("call", (callee, args))
            self.uses_lyra = True
            return Node("merge", (args[0], args[1]))
        if name == "insert":
            if len(args) != 3:
                self.todos.append(f"line {line}: insert() expected 3 arguments, kept as call")
                return Node("call", (callee, args))
            return Node("insert", (args[0], args[1], args[2]))
        if name == "require":
            if len(args) == 1 and args[0].kind == "literal":
                module = json.loads(args[0].value) if isinstance(args[0].value, str) else ""
                self.todos.append(f"line {line}: require({module}) converted to import; verify module path")
                return Node("literal", f"import {json.dumps(module + '.libsonnet', ensure_ascii=False)}")
        self.todos.append(f"line {line}: unknown function '{name}' kept as call; verify manually")
        return Node("call", (callee, args))

    def render(self, node: Node, indent: int = 0) -> str:
        pad = "  " * indent
        kind = node.kind
        if kind == "literal":
            return str(node.value)
        if kind == "ident":
            return str(node.value)
        if kind == "member":
            obj, key = node.value
            base = self.render(obj, indent)
            if re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", key) and key not in KEYWORDS:
                return f"{base}.{key}"
            return f'{base}[{json.dumps(key, ensure_ascii=False)}]'
        if kind == "index":
            obj, key = node.value
            return f"{self.render(obj, indent)}[{self.render(key, indent)}]"
        if kind == "un":
            op, expr = node.value
            if op == "std.length":
                return f"std.length({self.render(expr, indent)})"
            return f"{op}({self.render(expr, indent)})" if op == "!" else f"{op}{self.render(expr, indent)}"
        if kind == "bin":
            op, left, right = node.value
            l = self.render(left, indent)
            r = self.render(right, indent)
            if op == "%":
                return f"std.mod({l}, {r})"
            if op == "//":
                return f"std.floor({l} / {r})"
            return f"({l} {op} {r})"
        if kind == "call":
            callee, args = node.value
            rendered = ", ".join(self.render(a, indent) for a in args)
            return f"{self.render(callee, indent)}({rendered})"
        if kind == "scheme":
            scheme_id, spec = node.value
            if spec.kind == "table" and spec.value[0]:
                fields = list(spec.value[1])
                fields.append(Node("field", (
                    Node("literal", json.dumps("id", ensure_ascii=False)),
                    scheme_id,
                )))
                return self.render(Node("table", (True, fields)), indent)
            return f"({self.render(spec, indent)} + {{ id: {self.render(scheme_id, indent)} }})"
        if kind == "merge":
            left, right = node.value
            return f"lyra.merge({self.render(left, indent)}, {self.render(right, indent)})"
        if kind == "insert":
            arr, pos, value = node.value
            a = self.render(arr, indent)
            p = self.render(pos, indent)
            v = self.render(value, indent)
            return f"({a}[0:({p}) - 1] + [{v}] + {a}[({p}) - 1:])"
        if kind == "array_table":
            values = node.value
            items = [self.render(v, indent + 1) for v in values]
            if all("\n" not in item for item in items) and len(", ".join(items)) < 80:
                return "[" + ", ".join(items) + "]"
            inner = ",\n".join(f"{pad}  {item}" for item in items)
            return "[\n" + inner + f"\n{pad}]"
        if kind == "table":
            is_object, fields = node.value
            if not fields:
                return "{}" if not is_object else "{}"
            if not is_object:
                items = [self.render(f.value[1], indent + 1) for f in fields]
                if all("\n" not in item for item in items) and len(", ".join(items)) < 80:
                    return "[" + ", ".join(items) + "]"
                inner = ",\n".join(f"{pad}  {item}" for item in items)
                return "[\n" + inner + f"\n{pad}]"
            lines: list[str] = []
            for field in fields:
                key, value = field.value
                rendered_value = self.render(value, indent + 1)
                if key.kind == "literal":
                    key_text = key.value
                    if isinstance(key_text, str) and key_text.startswith('"'):
                        decoded = json.loads(key_text)
                        if re.fullmatch(r"[A-Za-z_][A-Za-z0-9_]*", decoded) and decoded not in KEYWORDS:
                            key_render = decoded
                        else:
                            key_render = json.dumps(decoded, ensure_ascii=False)
                    else:
                        key_render = str(key_text)
                else:
                    key_render = f"[{self.render(key, indent)}]"
                lines.append(f"{pad}  {key_render}: {rendered_value}")
            return "{\n" + ",\n".join(lines) + f"\n{pad}}}"
        if kind == "field":
            raise Unsupported("internal field render")
        raise Unsupported(f"cannot render node {kind}")


def translate(src: str, source_name: str) -> tuple[str, list[str]]:
    tokens, header = tokenize(src)
    translator = JsonnetTranslator()
    parser = Parser(tokens, translator)
    locals_, root = parser.parse_program()
    if root is None:
        raise Unsupported("no return expression found")
    output_lines: list[str] = []
    if header.strip():
        output_lines.append(header.strip())
        output_lines.append("")
    if translator.uses_lyra:
        output_lines.append("local lyra = import 'lyra.libsonnet';")
        output_lines.append("")
    if locals_:
        for name, expr in locals_:
            output_lines.append(f"local {name} = {translator.render(expr)};")
        output_lines.append("")
    output_lines.append(translator.render(root))
    result = "\n".join(output_lines).rstrip() + "\n"
    todos = [f"{source_name}: {todo}" for todo in translator.todos]
    return result, todos


def output_path(path: Path) -> Path:
    if path.name.endswith(".lua"):
        return path.with_name(path.name[:-4] + ".jsonnet")
    return path.with_suffix(path.suffix + ".jsonnet")


def collect_files(target: Path) -> list[Path]:
    if target.is_file():
        return [target]
    return sorted(p for p in target.rglob("*.lua") if "build" not in p.parts)


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("path", help="theme .lua file or directory")
    parser.add_argument("--dry-run", action="store_true", help="print diffs without writing")
    parser.add_argument("--write", action="store_true", help="write converted .jsonnet files")
    parser.add_argument("--force", action="store_true", help="overwrite existing .jsonnet files")
    args = parser.parse_args()

    target = Path(args.path)
    failed = 0
    for path in collect_files(target):
        source = path.read_text(encoding="utf-8")
        try:
            converted, todos = translate(source, str(path))
        except Unsupported as exc:
            print(f"unsupported: {path}: {exc}", file=sys.stderr)
            failed += 1
            continue
        for todo in todos:
            print(f"TODO: {todo}", file=sys.stderr)
        dest = output_path(path)
        if args.dry_run or not args.write:
            if dest.exists() and not args.force:
                print(f"exists (use --force): {dest}", file=sys.stderr)
                continue
            diff = difflib.unified_diff(
                source.splitlines(keepends=True),
                converted.splitlines(keepends=True),
                fromfile=str(path),
                tofile=str(dest),
            )
            sys.stdout.writelines(diff)
        else:
            if dest.exists() and not args.force:
                print(f"exists (use --force): {dest}", file=sys.stderr)
                continue
            dest.write_text(converted, encoding="utf-8")
            print(f"converted: {path} -> {dest}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
# REUSE-IgnoreEnd
