// SPDX-FileCopyrightText: 2015 - 2026 Rime community
// SPDX-FileCopyrightText: 2026 LyraIME Contributors
//
// SPDX-License-Identifier: GPL-3.0-or-later

// 内置主题辅助函数。可通过 `import 'lyra.libsonnet'` 引入。
local _merge(a, b) =
  if std.isObject(a) && std.isObject(b) then
    local aFields = std.objectFields(a);
    local bFields = std.objectFields(b);
    { [k]: _merge(a[k], b[k]) for k in aFields if std.objectHas(b, k) } +
    { [k]: a[k] for k in aFields if !std.objectHas(b, k) } +
    { [k]: b[k] for k in bFields if !std.objectHas(a, k) }
  else if std.isArray(a) && std.isArray(b) then
    local la = std.length(a);
    local lb = std.length(b);
    local n = if la > lb then la else lb;
    local mergeAt(i) =
      if i < lb && b[i] != null then
        if i < la && a[i] != null then _merge(a[i], b[i]) else b[i]
      else if i < la then a[i] else null;
    [mergeAt(i) for i in std.range(0, n - 1)]
  else b;

local _insert(arr, pos, val) =
  arr[0:pos - 1] + [val] + arr[pos - 1:];

{
  // 为配色方案补充 id 字段：lyra.scheme('latte', { ... })
  scheme(id, spec):: spec + { id: id },

  // 与旧 Lua DSL 一致的深度合并（数组按下标合并，缺省位置视为不存在）
  merge(a, b):: _merge(a, b),

  // 在数组指定位置插入（pos 从 1 开始）
  insert(arr, pos, val):: _insert(arr, pos, val),
}
