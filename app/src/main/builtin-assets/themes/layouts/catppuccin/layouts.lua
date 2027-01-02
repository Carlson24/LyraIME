-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
-- SPDX-FileCopyrightText: 2026 LyraIME Contributors
--
-- SPDX-License-Identifier: GPL-3.0-or-later

-- Catppuccin 内置键盘布局包
-- 与视觉主题 catppuccin 独立加载；可在 App 设置中选择其他布局包覆盖。

local A = {}

A.BackSpace = action {
  label = { { text = "⌫", color = "key_symbol_color" } },
  send = "BackSpace",
  repeatable = true
}

A.Shift = action {
  label = { { text = "⇧", scale = 0.9 } },
  send = "Shift_L",
  shift_lock = "ascii_long"
}

A.Return = action {
  label = "↩",
  send = "Return"
}

A.Space = action {
  label = " ",
  send = "space",
  repeatable = false,
  functional = false
}

A.Menu = action {
  label = "☰",
  send = "MENU"
}

A.KeyboardSymbols = action {
  label = "符",
  send = "Eisu_toggle",
  select = "symbols"
}

A.KeyboardNumber = action {
  label = "数",
  send = "Eisu_toggle",
  select = "number"
}

A.KeyboardDefault = action {
  label = "返",
  send = "Eisu_toggle",
  select = ".default"
}

A.ModeSwitch = action {
  label = "中/En",
  toggle = "ascii_mode",
  send = "SWITCH_CHARSET",
  states = { "中文", "西文" }
}

A.Cut = action {
  label = "ic@content_copy",
  send = "Control+x"
}

A.Copy = action {
  label = "ic@content_copy",
  send = "Control+c"
}

A.Paste = action {
  label = "ic@content_paste",
  send = "Control+v"
}

A.LiquidKeyboardSwitch = action {
  label = "…",
  send = "FUNCTION",
  command = "liquid_keyboard",
  option = "更多"
}

-- 26 键 QWERTY 布局（共享，中文/英文模式复用）
local qwerty_rows = {
  -- 第 1 行：q w e r t  y u i o p
  row {
    keys = {
      key { actions = { click = "q", long_click = "1" } },
      key { actions = { click = "w", long_click = "2" } },
      key { actions = { click = "e", long_click = "3" } },
      key { actions = { click = "r", long_click = "4" } },
      key { actions = { click = "t", long_click = "5" } },
      key { actions = { click = "y", long_click = "6" } },
      key { actions = { click = "u", long_click = "7" } },
      key { actions = { click = "i", long_click = "8" } },
      key { actions = { click = "o", long_click = "9" } },
      key { actions = { click = "p", long_click = "0" } }
    }
  },
  -- 第 2 行：a s d f g  h j k l
  row {
    keys = {
      key { width = 0.05, spacer = true },
      key { actions = { click = "a", long_click = "@" } },
      key { actions = { click = "s", long_click = "#" } },
      key { actions = { click = "d", long_click = "$" } },
      key { actions = { click = "f", long_click = "%" } },
      key { actions = { click = "g", long_click = "!" } },
      key { actions = { click = "h", long_click = "&" } },
      key { actions = { click = "j", long_click = "*" } },
      key { actions = { click = "k", long_click = "_" } },
      key { actions = { click = "l", long_click = "=" } },
      key { width = 0.05, spacer = true }
    }
  },
  -- 第 3 行：⇧ z x c v b  n m ⌫
  row {
    keys = {
      key { actions = { click = A.Shift }, width = 0.15 },
      key { actions = { click = "z", long_click = "`" } },
      key { actions = { click = "x", long_click = A.Cut } },
      key { actions = { click = "c", long_click = A.Copy } },
      key { actions = { click = "v", long_click = A.Paste } },
      key { actions = { click = "b", long_click = ";" } },
      key { actions = { click = "n", long_click = ":" } },
      key { actions = { click = "m", long_click = "?" } },
      key { actions = { click = A.BackSpace }, width = 0.15 }
    }
  },
  -- 第 4 行：符 中/En ␣ ␣ ␣  ↩
  row {
    keys = {
      key { actions = { click = A.KeyboardSymbols, long_click = A.KeyboardNumber }, width = 0.12 },
      key { actions = { click = A.ModeSwitch, long_click = A.Menu }, width = 0.12 },
      key { actions = { click = ",", long_click = "<" } },
      key {
        actions = {
          click = A.Space,
          long_click = A.LiquidKeyboardSwitch,
          swipe = {
            left = "Left",
            right = "Right",
            up = "Up",
            down = "Down"
          }
        },
        label = { { text = "schema_name" } },
        width = 0.32
      },
      key { actions = { click = ".", long_click = ">" } },
      key { actions = { click = "/", long_click = "?" } },
      key { actions = { click = A.Return, long_click = A.Return }, width = 0.15 }
    }
  }
}

-- 基础键盘定义（中文模式）
local base_keyboard = {
  name = "26键 · Catppuccin",
  author = "LyraIME",
  ascii_mode = false,
  rows = qwerty_rows
}


return layout_package {
  name = "Catppuccin",
  version = "1.0",
  author = "LyraIME",
  keyboards = {
    default = keyboard(base_keyboard),
    letter = keyboard(merge(base_keyboard, {
      name = "26键 (英文) · Catppuccin",
      ascii_mode = true
    }))
  }
}
