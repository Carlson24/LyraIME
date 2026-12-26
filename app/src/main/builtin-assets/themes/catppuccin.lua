-- SPDX-FileCopyrightText: 2015 - 2024 Rime community
--
-- SPDX-License-Identifier: GPL-3.0-or-later

-- Catppuccin 示例主题
-- 亮色模式：Catppuccin Latte  暗色模式：Catppuccin Mocha
-- 26 键 QWERTY 布局，覆盖 Lua 主题系统全部可配置项

local latte = palette {
  rosewater = "0xdc8a78",
  flamingo = "0xdd7878",
  pink = "0xea76cb",
  mauve = "0x8839ef",
  red = "0xd20f39",
  maroon = "0xe64553",
  peach = "0xfe640b",
  yellow = "0xdf8e1d",
  green = "0x40a02b",
  teal = "0x179299",
  sky = "0x04a5e5",
  sapphire = "0x209fb5",
  blue = "0x1e66f5",
  lavender = "0x7287fd",
  text = "0x4c4f69",
  subtext1 = "0x5c5f77",
  subtext0 = "0x6c6f85",
  overlay2 = "0x7c7f93",
  overlay1 = "0x8c8fa1",
  overlay0 = "0x9ca0b0",
  surface2 = "0xacb0be",
  surface1 = "0xbcc0cc",
  surface0 = "0xccd0da",
  base = "0xeff1f5",
  mantle = "0xe6e9ef",
  crust = "0xdce0e8"
}

local mocha = palette {
  rosewater = "0xf5e0dc",
  flamingo = "0xf2cdcd",
  pink = "0xf5c2e7",
  mauve = "0xcba6f7",
  red = "0xf38ba8",
  maroon = "0xeba0ac",
  peach = "0xfab387",
  yellow = "0xf9e2af",
  green = "0xa6e3a1",
  teal = "0x94e2d5",
  sky = "0x89dceb",
  sapphire = "0x74c7ec",
  blue = "0x89b4fa",
  lavender = "0xb4befe",
  text = "0xcdd6f4",
  subtext1 = "0xbac2de",
  subtext0 = "0xa6adc8",
  overlay2 = "0x9399b2",
  overlay1 = "0x7f849c",
  overlay0 = "0x6c7086",
  surface2 = "0x585b70",
  surface1 = "0x45475a",
  surface0 = "0x313244",
  base = "0x1e1e2e",
  mantle = "0x181825",
  crust = "0x11111b"
}

return theme {
  -- ========================================================================
  -- 元数据
  -- ========================================================================
  name = "Catppuccin",
  version = "1.0",
  author = "LyraIME",

  -- ========================================================================
  -- 全局样式 (GeneralStyle)
  -- ========================================================================
  style = style {
    fonts = {
      key = 22,
      key_long = 14,
      label = 22,
      symbol = 10,
      hint = 12,
      candidate = 22,
      candidate_label = 14,
      comment = 10,
      popup = 0,
      clipboard_category = 13,
      clipboard = 14,
      sidebar = -1
    },

    keyboard_height = 240,
    keyboard_height_land = 200,
    horizontal_gap = 1,
    vertical_gap = 1,
    round_corner = { all = 8 },
    shadow = { radius = 0 },
    border = { width = 0 },

    offset = {
      text = { x = 0, y = 0 },
      symbol = { x = 0, y = 0 },
      hint = { x = 0, y = 0 },
      press = { x = 0, y = 0 }
    },

    candidate_view_height = 28,
    candidate_padding = 5,
    candidate_spacing = 0.0,
    candidate_text_vertical_bias = 1.0,
    candidate_border = 0,
    candidate_border_round = 0,
    candidate_corner_radius = 5,

    comment_height = 12,
    comment_vertical_bias = 0.0,
    comment_position = "RIGHT",
    candidate_label = false,

    popup_bottom_margin = 0,
    popup_width = 0,
    popup_height = 0,
    popup_key_height = 0,

    enter_labels = {
      go = "前往",
      done = "完成",
      next = "下个",
      pre = "上个",
      search = "搜索",
      send = "发送",
      default = "Enter"
    },

    sidebar_round_corner = -1,
    background_folder = "backgrounds"
  },

  tool_bar = toolbar {
    back_style = "ic@arrow-left"
  },

  palettes = {
    latte = latte,
    mocha = mocha
  },

  appearance = {
    light = "latte",
    dark = "mocha"
  },

  key_styles = key_styles {
    default = {
      back = "key_back_color",
      text = "key_text_color",
      symbol = "key_symbol_color",
      border = "key_border_color",
      pressed_back = "hilited_key_back_color",
      pressed_text = "hilited_key_text_color",
      pressed_symbol = "hilited_key_symbol_color",
      off_back = "off_key_back_color",
      off_text = "off_key_text_color",
      off_symbol = "off_key_symbol_color",
      on_back = "on_key_back_color",
      on_text = "on_key_text_color",
      on_symbol = "on_key_symbol_color"
    }
  },

  preset_color_schemes = {
    scheme("latte", {
      name = "Latte",
      appearance = "light",
      pair = "mocha",
      palette = "latte",
      colors = {
        text_color = "text",
        back_color = "base",
        border_color = "crust",
        candidate_separator_color = "crust",
        candidate_text_color = "text",
        comment_text_color = "overlay0",
        label_color = "mauve",

        hilited_text_color = "blue",
        hilited_back_color = "surface0",
        hilited_candidate_text_color = "base",
        hilited_candidate_back_color = "blue",
        hilited_comment_text_color = "overlay0",

        key_back_color = "mantle",
        key_text_color = "text",
        key_symbol_color = "overlay0",
        key_border_color = "crust",
        hilited_key_back_color = "surface0",
        hilited_key_text_color = "blue",
        hilited_key_symbol_color = "overlay0",

        off_key_back_color = "surface0",
        off_key_text_color = "text",
        on_key_back_color = "blue",
        on_key_text_color = "base",
        hilited_off_key_back_color = "surface0",
        hilited_off_key_text_color = "blue",
        hilited_on_key_back_color = "blue",
        hilited_on_key_text_color = "base",

        preview_back_color = "surface0",
        preview_text_color = "blue",
        shadow_color = "crust",

        keyboard_back_color = "base",
        text_back_color = "mantle",
        root_background = "base",

        long_text_back_color = "mantle",
        clipboard_checkbox_color = "mauve",

        hilited_candidate_button_color = "overlay0",

        sidebar_back_color = "mantle",
        sidebar_hilited_back_color = "surface0",
        sidebar_text_color = "text",
        sidebar_border_color = "crust",
        sidebar_spacing_color = "crust"
      }
    }),

    scheme("mocha", {
      name = "Mocha",
      appearance = "dark",
      pair = "latte",
      palette = "mocha",
      colors = {
        text_color = "text",
        back_color = "base",
        border_color = "crust",
        candidate_separator_color = "crust",
        candidate_text_color = "text",
        comment_text_color = "overlay0",
        label_color = "mauve",

        hilited_text_color = "blue",
        hilited_back_color = "surface0",
        hilited_candidate_text_color = "base",
        hilited_candidate_back_color = "blue",
        hilited_comment_text_color = "overlay0",

        key_back_color = "mantle",
        key_text_color = "text",
        key_symbol_color = "overlay0",
        key_border_color = "crust",
        hilited_key_back_color = "surface0",
        hilited_key_text_color = "blue",
        hilited_key_symbol_color = "overlay0",

        off_key_back_color = "surface0",
        off_key_text_color = "text",
        on_key_back_color = "blue",
        on_key_text_color = "base",
        hilited_off_key_back_color = "surface0",
        hilited_off_key_text_color = "blue",
        hilited_on_key_back_color = "blue",
        hilited_on_key_text_color = "base",

        preview_back_color = "surface0",
        preview_text_color = "blue",
        shadow_color = "crust",

        keyboard_back_color = "base",
        text_back_color = "mantle",
        root_background = "base",

        long_text_back_color = "mantle",
        clipboard_checkbox_color = "mauve",

        hilited_candidate_button_color = "overlay0",

        sidebar_back_color = "mantle",
        sidebar_hilited_back_color = "surface0",
        sidebar_text_color = "text",
        sidebar_border_color = "crust",
        sidebar_spacing_color = "crust"
      }
    })
  }
}
