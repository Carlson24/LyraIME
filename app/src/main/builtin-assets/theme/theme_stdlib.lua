-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
-- SPDX-FileCopyrightText: 2026 LyraIME Contributors
--
-- SPDX-License-Identifier: GPL-3.0-or-later
--
-- LyraIME theme normalization and validation helpers.
-- Loaded by the Lua sandbox after theme_schema.lua.

local schema = __lyra_schema
if type(schema) ~= "table" or type(schema.shapes) ~= "table" then
  error("theme schema is not loaded", 0)
end
local shapes = schema.shapes

local builtin_key_style_parents = {}
if type(schema.key_color_styles) == "table" then
  for id, parent in pairs(schema.key_color_styles) do
    builtin_key_style_parents[id] = parent
  end
end

local function fail(path, message, hint)
  local detail = message
  if hint and hint ~= "" then
    detail = detail .. "; " .. hint
  end
  __lyra_last_error = {
    stage = "validate",
    message = detail,
    path = path or "",
  }
  local text = path ~= "" and (path .. ": " .. detail) or detail
  error(text, 0)
end

local function type_name(value)
  local t = type(value)
  if t == "number" then
    if value ~= value then return "NaN" end
    if value == math.huge or value == -math.huge then return "infinity" end
    return "number"
  end
  return t
end

local function is_array(value)
  if type(value) ~= "table" then return false end
  local n = 0
  local count = 0
  for k in pairs(value) do
    if type(k) ~= "number" or k < 1 or k % 1 ~= 0 then
      return false
    end
    if k > n then n = k end
    count = count + 1
  end
  return count == n
end

local function join_key(path, key)
  if path == "" then return tostring(key) end
  return path .. "." .. tostring(key)
end

local function join_index(path, index)
  return path .. "[" .. tostring(index - 1) .. "]"
end

local validate_value, validate_shape, validate_object
local normalize_label_value, normalize_action_value

local function check_enum(value, enum, path, expected)
  for _, allowed in ipairs(enum) do
    if value == allowed then return end
  end
  local list = {}
  for i, allowed in ipairs(enum) do
    list[i] = "'" .. tostring(allowed) .. "'"
  end
  fail(path, "invalid value '" .. tostring(value) .. "'; expected one of " .. table.concat(list, ", "))
  return false
end

local function validate_number(value, path)
  if type(value) ~= "number" or value ~= value or value == math.huge or value == -math.huge then
    fail(path, "expected number, got " .. type_name(value))
  end
end

local function validate_integer(value, path)
  if type(value) ~= "number" or value ~= value or value == math.huge or value == -math.huge or value % 1 ~= 0 then
    fail(path, "expected integer, got " .. type_name(value))
  end
end

local function validate_label_scalar_or_array(value, path, kind)
  local function check_one(v, p)
    if kind == "string" then
      if type(v) ~= "string" then fail(p, "expected string, got " .. type_name(v)) end
    elseif kind == "boolean" then
      if type(v) ~= "boolean" then fail(p, "expected boolean, got " .. type_name(v)) end
    elseif kind == "number" then
      validate_number(v, p)
    end
  end
  if type(value) == "table" then
    if not is_array(value) then
      fail(path, "expected array, got " .. type_name(value))
    end
    for i = 1, #value do
      check_one(value[i], join_index(path, i))
    end
  else
    check_one(value, path)
  end
end

local function validate_label_segment(seg, path)
  if type(seg) ~= "table" or is_array(seg) then
    fail(path, "expected LabelSegment object, got " .. type_name(seg))
  end
  local allowed = {
    text = true, bold = true, color = true, scale = true, align = true, valign = true,
  }
  for k in pairs(seg) do
    if type(k) ~= "string" or not allowed[k] then
      fail(join_key(path, k), "unknown field '" .. tostring(k) .. "' in LabelSegment")
    end
  end
  if seg.text ~= nil then
    validate_label_scalar_or_array(seg.text, join_key(path, "text"), "string")
  end
  if seg.bold ~= nil then
    validate_label_scalar_or_array(seg.bold, join_key(path, "bold"), "boolean")
  end
  if seg.color ~= nil then
    validate_label_scalar_or_array(seg.color, join_key(path, "color"), "string")
  end
  if seg.scale ~= nil then
    validate_label_scalar_or_array(seg.scale, join_key(path, "scale"), "number")
  end
  if seg.align ~= nil then
    validate_label_scalar_or_array(seg.align, join_key(path, "align"), "string")
    local function check(v, p)
      if type(v) == "string" then
        local lower = v:lower()
        if lower ~= "left" and lower ~= "center" and lower ~= "right" and lower ~= "justify" then
          fail(p, "invalid align '" .. v .. "'; expected left, center, right or justify")
        end
      end
    end
    if type(seg.align) == "table" then
      for i = 1, #seg.align do check(seg.align[i], join_index(join_key(path, "align"), i)) end
    else
      check(seg.align, join_key(path, "align"))
    end
  end
  if seg.valign ~= nil then
    validate_label_scalar_or_array(seg.valign, join_key(path, "valign"), "string")
    local function check(v, p)
      if type(v) == "string" then
        local lower = v:lower()
        if lower ~= "top" and lower ~= "center" and lower ~= "bottom" and lower ~= "justify" then
          fail(p, "invalid valign '" .. v .. "'; expected top, center, bottom or justify")
        end
      end
    end
    if type(seg.valign) == "table" then
      for i = 1, #seg.valign do check(seg.valign[i], join_index(join_key(path, "valign"), i)) end
    else
      check(seg.valign, join_key(path, "valign"))
    end
  end
end

local function validate_label(value, path)
  if type(value) == "string" then return end
  if type(value) ~= "table" then
    fail(path, "expected string or LabelSpec table, got " .. type_name(value))
  end
  if is_array(value) then
    for i = 1, #value do
      validate_label_segment(value[i], join_index(path, i))
    end
  else
    validate_label_segment(value, path)
  end
end

validate_object = function(value, shape, path)
  if type(value) ~= "table" then
    fail(path, "expected object, got " .. type_name(value))
  end
  local fields = shape.fields or {}
  for k, v in pairs(value) do
    if type(k) ~= "string" then
      fail(path, "object keys must be strings, got " .. type_name(k))
    end
    local child_path = join_key(path, k)
    local desc = fields[k]
    if desc == nil then
      local hint = nil
      if shape.migrations and shape.migrations[k] then
        hint = shape.migrations[k]
      elseif schema.migrations and schema.migrations[k] then
        hint = schema.migrations[k]
      end
      fail(child_path, "unknown field '" .. k .. "'", hint)
    end
    validate_value(v, desc, child_path)
  end
  if shape.required then
    for _, req in ipairs(shape.required) do
      if value[req] == nil then
        fail(join_key(path, req), "missing required field '" .. req .. "'")
      end
    end
  end
end

validate_shape = function(value, shape_name, path)
  local shape = shapes[shape_name]
  if shape == nil then
    fail(path, "unknown schema shape '" .. tostring(shape_name) .. "'")
  end
  if shape.type == "object" then
    validate_object(value, shape, path)
  else
    validate_value(value, shape, path)
  end
end

validate_value = function(value, desc, path)
  local shape_ref = desc["$shape"]
  if shape_ref ~= nil then
    validate_shape(value, shape_ref, path)
    return
  end
  local kind = desc.type or "any"
  if kind == "string" then
    if type(value) ~= "string" then
      fail(path, "expected string, got " .. type_name(value))
    end
    if desc.enum then check_enum(value, desc.enum, path) end
  elseif kind == "number" then
    validate_number(value, path)
  elseif kind == "integer" then
    validate_integer(value, path)
  elseif kind == "boolean" then
    if type(value) ~= "boolean" then
      fail(path, "expected boolean, got " .. type_name(value))
    end
  elseif kind == "any" then
    local t = type(value)
    if t == "function" or t == "userdata" or t == "thread" then
      fail(path, "unsupported value type " .. t)
    end
  elseif kind == "array" then
    if type(value) ~= "table" or not is_array(value) then
      fail(path, "expected array, got " .. type_name(value))
    end
    local item = desc.item or { type = "any" }
    for i = 1, #value do
      validate_value(value[i], item, join_index(path, i))
    end
  elseif kind == "map" then
    if type(value) ~= "table" or (next(value) ~= nil and is_array(value) and value[1] ~= nil) then
      fail(path, "expected object map, got " .. type_name(value))
    end
    local values = desc.values or { type = "any" }
    for k, v in pairs(value) do
      if type(k) ~= "string" then
        fail(path, "map key must be string, got " .. type_name(k))
      end
      validate_value(v, values, join_key(path, k))
    end
  elseif kind == "ActionValue" then
    if type(value) == "string" then return end
    if type(value) ~= "table" then
      fail(path, "expected string or ActionSpec, got " .. type_name(value))
    end
    validate_shape(value, "ActionSpec", path)
  elseif kind == "LabelSpec" then
    validate_label(value, path)
  elseif kind == "stringOrList" then
    if type(value) == "string" then return end
    if type(value) ~= "table" or not is_array(value) then
      fail(path, "expected string or array of strings, got " .. type_name(value))
    end
    for i = 1, #value do
      if type(value[i]) ~= "string" then
        fail(join_index(path, i), "expected string, got " .. type_name(value[i]))
      end
    end
  elseif kind == "LiquidKeyItem" then
    if type(value) == "string" then return end
    if type(value) ~= "table" then
      fail(path, "expected string or LiquidKeyboardItem object, got " .. type_name(value))
    end
    validate_shape(value, "LiquidKeyItem", path)
  else
    fail(path, "unknown schema type '" .. tostring(kind) .. "'")
  end
end

-- ---------------------------------------------------------------------------
-- Container markers (__lyra_json metatable)
-- ---------------------------------------------------------------------------

local MARKS = {
  object = { __lyra_json = "object" },
  array = { __lyra_json = "array" },
}

local function mark_table(t, kind)
  if type(t) == "table" then
    setmetatable(t, MARKS[kind])
  end
end

-- ---------------------------------------------------------------------------
-- Normalization
-- ---------------------------------------------------------------------------

local function normalize_round_corner(value)
  if type(value) == "number" then
    return { all = value }
  end
  if type(value) == "table" then
    mark_table(value, "object")
  end
  return value
end

local function normalize_offsets(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  for _, name in ipairs({ "text", "symbol", "hint", "press" }) do
    if type(value[name]) == "table" then
      mark_table(value[name], "object")
    end
  end
  return value
end

local function normalize_shadow(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.direction) == "string" then
    value.direction = { value.direction }
  end
  if type(value.direction) == "table" then
    mark_table(value.direction, "array")
  end
  return value
end

local function normalize_border(value)
  if type(value) == "table" then mark_table(value, "object") end
  return value
end

local function normalize_fonts(value)
  if type(value) == "table" then mark_table(value, "object") end
  return value
end

normalize_label_value = function(value)
  if type(value) ~= "table" then return value end
  if is_array(value) then
    mark_table(value, "array")
    for _, seg in ipairs(value) do
      if type(seg) == "table" then
        mark_table(seg, "object")
        for _, key in ipairs({ "text", "bold", "color", "scale", "align", "valign" }) do
          if type(seg[key]) == "table" then
            mark_table(seg[key], "array")
          end
        end
      end
    end
  else
    mark_table(value, "object")
    for _, key in ipairs({ "text", "bold", "color", "scale", "align", "valign" }) do
      if type(value[key]) == "table" then
        mark_table(value[key], "array")
      end
    end
  end
  return value
end

normalize_action_value = function(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if value.sequence ~= nil then
    if type(value.sequence) == "table" then
      mark_table(value.sequence, "array")
      for i = 1, #value.sequence do
        value.sequence[i] = normalize_action_value(value.sequence[i])
      end
    end
  end
  for _, key in ipairs({ "label", "ascii_label" }) do
    if value[key] ~= nil then
      value[key] = normalize_label_value(value[key])
    end
  end
  return value
end

local function normalize_actions(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  for _, key in ipairs({ "click", "long_click", "double_click", "combo", "extra" }) do
    if value[key] ~= nil then
      value[key] = normalize_action_value(value[key])
    end
  end
  for _, group in ipairs({ "swipe", "state" }) do
    if type(value[group]) == "table" then
      mark_table(value[group], "object")
      for k, v in pairs(value[group]) do
        if type(k) == "string" and type(v) == "table" then
          value[group][k] = normalize_action_value(v)
        end
      end
    end
  end
  return value
end

local function normalize_key(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if value.round_corner ~= nil then
    value.round_corner = normalize_round_corner(value.round_corner)
  end
  if value.offset ~= nil then
    value.offset = normalize_offsets(value.offset)
  end
  if value.shadow ~= nil then
    value.shadow = normalize_shadow(value.shadow)
  end
  if value.fonts ~= nil then
    value.fonts = normalize_fonts(value.fonts)
  end
  if value.border ~= nil then
    value.border = normalize_border(value.border)
  end
  if value.actions ~= nil then
    value.actions = normalize_actions(value.actions)
  end
  for _, key in ipairs({ "label", "ascii_label", "label_symbol", "hint" }) do
    if value[key] ~= nil then
      value[key] = normalize_label_value(value[key])
    end
  end
  if type(value.popup) == "table" then
    mark_table(value.popup, "array")
    for i = 1, #value.popup do
      value.popup[i] = normalize_action_value(value.popup[i])
    end
  end
  return value
end

local function normalize_row(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.keys) == "table" then
    mark_table(value.keys, "array")
    for i = 1, #value.keys do
      value.keys[i] = normalize_key(value.keys[i])
    end
  end
  return value
end

local function normalize_style(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if value.round_corner ~= nil then
    value.round_corner = normalize_round_corner(value.round_corner)
  end
  if value.offset ~= nil then
    value.offset = normalize_offsets(value.offset)
  end
  if value.shadow ~= nil then
    value.shadow = normalize_shadow(value.shadow)
  end
  if value.border ~= nil then
    value.border = normalize_border(value.border)
  end
  if value.fonts ~= nil then
    value.fonts = normalize_fonts(value.fonts)
  end
  if type(value.enter_labels) == "table" then
    mark_table(value.enter_labels, "object")
  end
  return value
end

local function normalize_keyboard(value, path)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if value.round_corner ~= nil then
    value.round_corner = normalize_round_corner(value.round_corner)
  end
  if value.offset ~= nil then
    value.offset = normalize_offsets(value.offset)
  end
  if value.shadow ~= nil then
    value.shadow = normalize_shadow(value.shadow)
  end
  if value.border ~= nil then
    value.border = normalize_border(value.border)
  end
  if type(value.rows) == "table" then
    mark_table(value.rows, "array")
    for i = 1, #value.rows do
      value.rows[i] = normalize_row(value.rows[i])
    end
  end
  if type(value.sidebar_layout) == "table" then
    mark_table(value.sidebar_layout, "object")
    for _, key in ipairs({ "initials", "finals", "zero_initials", "zero_init_alt", "zero_initial_alts" }) do
      if type(value.sidebar_layout[key]) == "table" then
        mark_table(value.sidebar_layout[key], "object")
      end
    end
  end
  return value
end

local function normalize_scheme(value, path)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.colors) == "table" then mark_table(value.colors, "object") end
  return value
end

local function normalize_button(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.background) == "table" then mark_table(value.background, "object") end
  if type(value.foreground) == "table" then mark_table(value.foreground, "object") end
  if value.action ~= nil then value.action = normalize_action_value(value.action) end
  if value.long_press_action ~= nil then value.long_press_action = normalize_action_value(value.long_press_action) end
  return value
end

local function normalize_toolbar(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if value.primary_button ~= nil then
    value.primary_button = normalize_button(value.primary_button)
  end
  if type(value.buttons) == "table" then
    mark_table(value.buttons, "array")
    for i = 1, #value.buttons do
      value.buttons[i] = normalize_button(value.buttons[i])
    end
  end
  return value
end

local function normalize_candidates_tool(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.buttons) == "table" then
    mark_table(value.buttons, "array")
    for i = 1, #value.buttons do
      value.buttons[i] = normalize_button(value.buttons[i])
    end
  end
  return value
end

local function normalize_liquid(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  if type(value.keyboards) == "table" then
    mark_table(value.keyboards, "array")
    for i = 1, #value.keyboards do
      local kb = value.keyboards[i]
      if type(kb) == "table" then
        mark_table(kb, "object")
        if type(kb.keys) == "table" then
          mark_table(kb.keys, "array")
          for j = 1, #kb.keys do
            if type(kb.keys[j]) == "table" then
              mark_table(kb.keys[j], "object")
            end
          end
        end
      end
    end
  end
  return value
end

local function normalize_palettes(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  for _, palette in pairs(value) do
    if type(palette) == "table" then
      mark_table(palette, "object")
    end
  end
  return value
end

local function normalize_key_styles(value)
  if type(value) ~= "table" then return value end
  mark_table(value, "object")
  for _, style in pairs(value) do
    if type(style) == "table" then
      mark_table(style, "object")
    end
  end
  return value
end

local function style_exists(key_styles, name)
  if name == "default" then return true end
  if type(key_styles) == "table" and key_styles[name] ~= nil then return true end
  return builtin_key_style_parents[name] ~= nil
end

local function style_parent(key_styles, name)
  if type(key_styles) == "table" and key_styles[name] ~= nil then
    local style = key_styles[name]
    if type(style) == "table" and type(style.extends) == "string" and style.extends ~= "" then
      return style.extends
    end
    return nil
  end
  if name == "default" then return nil end
  return builtin_key_style_parents[name]
end

local function check_key_style_refs(root)
  local key_styles = root.key_styles
  local explicit_names = {}
  if type(key_styles) == "table" then
    for name, style in pairs(key_styles) do
      explicit_names[#explicit_names + 1] = name
      if type(style) == "table" and type(style.extends) == "string" and style.extends ~= "" then
        if not style_exists(key_styles, style.extends) then
          fail("key_styles." .. tostring(name) .. ".extends",
            "unknown key style '" .. style.extends .. "'")
        end
      end
    end
    for _, name in ipairs(explicit_names) do
      local seen = {}
      local current = name
      while type(current) == "string" and current ~= "" do
        if seen[current] then
          fail("key_styles." .. tostring(name),
            "key style inheritance cycle detected at '" .. current .. "'")
        end
        seen[current] = true
        local next_name = style_parent(key_styles, current)
        if next_name == nil or next_name == "" then break end
        current = next_name
      end
    end
  end

  local function check_key(key, path)
    if type(key) ~= "table" then return end
    if type(key.style) == "string" and key.style ~= "" and not style_exists(key_styles, key.style) then
      fail(path .. ".style", "unknown key style '" .. key.style .. "'")
    end
  end
  if type(root.preset_keyboards) == "table" then
    for kb_name, kb in pairs(root.preset_keyboards) do
      if type(kb) == "table" and type(kb.rows) == "table" then
        for r = 1, #kb.rows do
          local row = kb.rows[r]
          if type(row) == "table" and type(row.keys) == "table" then
            for k = 1, #row.keys do
              check_key(row.keys[k],
                "preset_keyboards." .. tostring(kb_name) .. ".rows[" .. (r - 1) .. "].keys[" .. (k - 1) .. "]")
            end
          end
        end
      end
    end
  end
end

local function check_scheme_refs(root)
  local palettes = root.palettes
  local schemes = root.preset_color_schemes
  local ids = {}
  if type(schemes) == "table" then
    for i, scheme in ipairs(schemes) do
      if type(scheme) == "table" then
        local id = scheme.id
        if type(id) == "string" then
          if ids[id] then
            fail("preset_color_schemes[" .. (i - 1) .. "].id",
              "duplicate color scheme id '" .. id .. "'")
          end
          ids[id] = true
        end
        if type(scheme.palette) == "string" and scheme.palette ~= "" then
          if type(palettes) ~= "table" or palettes[scheme.palette] == nil then
            fail("preset_color_schemes[" .. (i - 1) .. "].palette",
              "unknown palette '" .. scheme.palette .. "'")
          end
        end
      end
    end
  end
  local appearance = root.appearance
  if type(appearance) == "table" then
    for _, mode in ipairs({ "light", "dark" }) do
      local scheme_id = appearance[mode]
      if type(scheme_id) == "string" and scheme_id ~= "" and type(schemes) == "table" and #schemes > 0 then
        if not ids[scheme_id] then
          fail("appearance." .. mode, "unknown color scheme id '" .. scheme_id .. "'")
        end
      end
    end
  end
end

local function normalize_root(root)
  if type(root) ~= "table" then
    fail("", "theme must return a table, got " .. type_name(root))
  end
  mark_table(root, "object")

  if root.preset_keys ~= nil then
    fail("preset_keys", "preset_keys has been removed; define actions with action { ... } and Lua variables")
  end
  if root.fallback_colors ~= nil then
    fail("fallback_colors", "fallback_colors has been removed; use palettes, scheme colors and key_styles instead")
  end
  if root.action_defs ~= nil then
    fail("action_defs", "action_defs is generated internally and cannot be authored")
  end

  if root.style ~= nil then root.style = normalize_style(root.style) end
  if root.tool_bar ~= nil then root.tool_bar = normalize_toolbar(root.tool_bar) end
  if root.candidates_tool ~= nil then root.candidates_tool = normalize_candidates_tool(root.candidates_tool) end
  if root.palettes ~= nil then root.palettes = normalize_palettes(root.palettes) end
  if root.key_styles ~= nil then root.key_styles = normalize_key_styles(root.key_styles) end
  if type(root.appearance) == "table" then mark_table(root.appearance, "object") end

  if type(root.preset_color_schemes) == "table" then
    mark_table(root.preset_color_schemes, "array")
    for i = 1, #root.preset_color_schemes do
      root.preset_color_schemes[i] = normalize_scheme(root.preset_color_schemes[i], "preset_color_schemes[" .. (i - 1) .. "]")
    end
  end

  if root.extends ~= nil then
    if type(root.extends) == "table" and is_array(root.extends) then
      mark_table(root.extends, "array")
    end
  end

  validate_shape(root, "Theme", "")
  check_key_style_refs(root)
  check_scheme_refs(root)
  return root
end

-- ---------------------------------------------------------------------------
-- DSL constructors
-- ---------------------------------------------------------------------------

local function expect_table(value, name)
  if type(value) ~= "table" then
    fail(name, "expected table, got " .. type_name(value))
  end
  return value
end

function theme(t)
  return normalize_root(expect_table(t, "theme"))
end

function style(t)
  return normalize_style(expect_table(t, "style"))
end

function keyboard(t)
  return normalize_keyboard(expect_table(t, "keyboard"), "keyboard")
end

function row(t)
  return normalize_row(expect_table(t, "row"))
end

function key(t)
  return normalize_key(expect_table(t, "key"))
end

function action(t)
  expect_table(t, "action")
  t = normalize_action_value(t)
  if t["$ref"] ~= nil then
    fail("action.$ref", "$ref is internal and cannot be authored")
  end
  validate_shape(t, "ActionSpec", "action")
  return t
end

function scheme(id, t)
  if type(id) ~= "string" or id == "" then
    fail("scheme", "scheme id must be a non-empty string")
  end
  expect_table(t, "scheme")
  local path = "scheme." .. id
  local allowed = { name = true, appearance = true, pair = true, palette = true, colors = true, id = false }
  for k in pairs(t) do
    if k == "id" then
      -- scheme id is provided as the first argument; ignore/reject duplicate id
      fail(path .. ".id", "scheme id is passed as the first argument and must not be repeated")
    elseif not allowed[k] then
      fail(path .. "." .. tostring(k), "unknown field '" .. tostring(k) .. "'",
        "scheme fields are name, appearance, pair, palette, colors; colors must be nested under colors = { ... }")
    end
  end
  if type(t.colors) ~= "table" then
    fail(path .. ".colors", "expected object, got " .. type_name(t.colors))
  end
  local special = {
    name = "moved to scheme.name",
    light_scheme = "use scheme.pair and scheme.appearance",
    dark_scheme = "use scheme.pair and scheme.appearance",
  }
  for k, hint in pairs(special) do
    if t.colors[k] ~= nil then
      fail(path .. ".colors." .. k, "color key '" .. k .. "' has been removed", hint)
    end
  end

  local result = {
    id = id,
    name = t.name,
    appearance = t.appearance,
    pair = t.pair,
    palette = t.palette,
    colors = t.colors,
  }
  mark_table(result, "object")
  mark_table(result.colors, "object")
  validate_shape(result, "ColorScheme", path)
  return result
end

function palette(t)
  expect_table(t, "palette")
  mark_table(t, "object")
  return t
end

function key_styles(t)
  expect_table(t, "key_styles")
  return normalize_key_styles(t)
end

function toolbar(t)
  return normalize_toolbar(expect_table(t, "toolbar"))
end

function btn(t)
  return normalize_button(expect_table(t, "btn"))
end

function bg(t)
  expect_table(t, "bg")
  mark_table(t, "object")
  return t
end

function fg(t)
  expect_table(t, "fg")
  mark_table(t, "object")
  return t
end

function liquid(t)
  return normalize_liquid(expect_table(t, "liquid"))
end

local function normalize_key_preset(item, path)
  if type(item) ~= "table" then
    fail(path, "expected KeyPreset object, got " .. type_name(item))
  end
  mark_table(item, "object")
  if item.action ~= nil then
    item.action = normalize_action_value(item.action)
  end
  if item.long_press_action ~= nil then
    item.long_press_action = normalize_action_value(item.long_press_action)
  end
  if type(item.option_icons) == "table" then
    mark_table(item.option_icons, "array")
  end
  return item
end

local DEFAULT_KEY_GROUP = "默认"

local function normalize_key_group_name(value)
  if type(value) ~= "string" then
    return value
  end
  local trimmed = value:match("^%s*(.-)%s*$")
  if trimmed == nil or trimmed == "" or trimmed == "default" then
    return DEFAULT_KEY_GROUP
  end
  return trimmed
end

local function normalize_key_list_section(list, section)
  local base_path = "key_list." .. section
  if is_array(list) then
    local result = {}
    for i = 1, #list do
      local item = normalize_key_preset(list[i], base_path .. "[" .. tostring(i - 1) .. "]")
      if item.group == nil then
        item.group = DEFAULT_KEY_GROUP
      else
        item.group = normalize_key_group_name(item.group)
      end
      result[i] = item
    end
    return result
  end

  local groups = {}
  for key in pairs(list) do
    if type(key) ~= "string" then
      fail(base_path, "group name must be a string, got " .. type_name(key))
    end
    groups[#groups + 1] = {
      key = key,
      name = normalize_key_group_name(key),
    }
  end
  table.sort(groups, function(a, b)
    if a.name ~= b.name then
      if a.name == DEFAULT_KEY_GROUP then return true end
      if b.name == DEFAULT_KEY_GROUP then return false end
      return a.name < b.name
    end
    return a.key < b.key
  end)

  local result = {}
  local seen = {}
  for _, entry in ipairs(groups) do
    if seen[entry.name] then
      fail(base_path, "duplicate group '" .. entry.name .. "'")
    end
    seen[entry.name] = true
    local presets = list[entry.key]
    local group_path = join_key(base_path, entry.key)
    if type(presets) ~= "table" or not is_array(presets) then
      fail(group_path, "expected array of KeyPreset, got " .. type_name(presets))
    end
    for i = 1, #presets do
      local item = normalize_key_preset(presets[i], group_path .. "[" .. tostring(i - 1) .. "]")
      item.group = entry.name
      result[#result + 1] = item
    end
  end
  return result
end

local function normalize_key_list(root)
  if type(root) ~= "table" then
    fail("", "key list must return a table, got " .. type_name(root))
  end
  mark_table(root, "object")
  for _, section in ipairs({ "toolbar", "candidate_bar", "candidate_popup" }) do
    local list = root[section]
    if type(list) == "table" then
      local result = normalize_key_list_section(list, section)
      mark_table(result, "array")
      root[section] = result
    end
  end
  validate_shape(root, "KeyList", "")
  return root
end

function key_list(t)
  return normalize_key_list(expect_table(t, "key_list"))
end

local function normalize_liquid_keyboards(root)
  if type(root) ~= "table" then
    fail("", "liquid keyboards must return an array, got " .. type_name(root))
  end
  mark_table(root, "array")
  for i = 1, #root do
    local entry = root[i]
    local path = "liquid_keyboards[" .. tostring(i - 1) .. "]"
    if type(entry) ~= "table" then
      fail(path, "expected LiquidKeyboardEntry object, got " .. type_name(entry))
    end
    mark_table(entry, "object")
    if type(entry.keys) == "table" then
      mark_table(entry.keys, "array")
      for j = 1, #entry.keys do
        if type(entry.keys[j]) == "table" then
          mark_table(entry.keys[j], "object")
        end
      end
    end
    validate_shape(entry, "LiquidKeyboardEntry", path)
  end
  return root
end

function liquid_keyboards(t)
  return normalize_liquid_keyboards(expect_table(t, "liquid_keyboards"))
end

local function normalize_layout_package(root)
  if type(root) ~= "table" then
    fail("", "layout package must return a table, got " .. type_name(root))
  end
  mark_table(root, "object")
  if type(root.keyboards) == "table" then
    mark_table(root.keyboards, "object")
    for kb_name, kb in pairs(root.keyboards) do
      root.keyboards[kb_name] = normalize_keyboard(kb, "keyboards." .. tostring(kb_name))
    end
  end
  validate_shape(root, "LayoutPackage", "")
  return root
end

function layout_package(t)
  return normalize_layout_package(expect_table(t, "layout_package"))
end

-- Global entry points invoked by the native sandbox after executing a source file.
__lyra_normalize_theme = normalize_root
__lyra_normalize_layout_package = normalize_layout_package
__lyra_normalize_key_list = normalize_key_list
__lyra_normalize_liquid_keyboards = normalize_liquid_keyboards
