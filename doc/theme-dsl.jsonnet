// SPDX-FileCopyrightText: 2015 - 2026 Rime community
// SPDX-FileCopyrightText: 2026 LyraIME Contributors
//
// SPDX-License-Identifier: GPL-3.0-or-later
//
// LyraIME 主题 Jsonnet DSL 示例与说明。
// 主题求值后直接得到符合 schema/theme-schema.json 的 JSON 对象；
// 字段说明和默认值见 doc/theme-defaults.md。

local lyra = import 'lyra.libsonnet';

{
  // 元数据
  name: 'Example',
  version: '1.0',
  author: 'LyraIME',
  // 继承其他主题 id，可为字符串或字符串数组
  // extends: 'catppuccin',

  // 全局样式（完整字段见 doc/theme-defaults.md）
  style: {
    fonts: {
      key: 22,
      candidate: 22,
    },
    horizontal_gap: 1,
    vertical_gap: 1,
    round_corner: { all: 8 },
    shadow: { radius: 0, direction: [] },
    border: { width: 0 },
    offset: {
      text: { x: 0, y: 0 },
      symbol: { x: 0, y: 0 },
      hint: { x: 0, y: 0 },
      press: { x: 0, y: 0 },
    },
  },

  // 调色板：palette 名 -> 颜色 token -> 颜色值
  palettes: {
    paper: {
      text: '#1f2328',
      base: '#ffffff',
      accent: '#0969da',
    },
  },

  appearance: {
    light: 'light',
    dark: 'dark',
  },

  // 配色方案列表；可用 lyra.scheme(id, spec) 自动写入 id
  preset_color_schemes: [
    lyra.scheme('light', {
      name: 'Light',
      appearance: 'light',
      pair: 'dark',
      palette: 'paper',
      colors: {
        // text_color 与 back_color 必须定义
        text_color: 'text',
        back_color: 'base',
        label_color: 'accent',
        key_back_color: 'base',
        key_text_color: 'text',
      },
    }),
    lyra.scheme('dark', {
      name: 'Dark',
      appearance: 'dark',
      pair: 'light',
      palette: 'paper',
      colors: {
        text_color: 'base',
        back_color: 'text',
        key_back_color: 'text',
        key_text_color: 'base',
      },
    }),
  ],

  // 按键颜色样式；可 extends 内置样式或 default
  key_styles: {
    default: {
      back: 'key_back_color',
      text: 'key_text_color',
    },
  },

  tool_bar: {
    back_style: 'ic@arrow-left',
  },
}
// 布局包 <themes>/layouts/<id>/layouts.jsonnet 示例：
//
// local actions = {
//   BackSpace: { label: [{ text: '⌫' }], send: 'BackSpace', repeatable: true },
// };
//
// local base = {
//   name: '26键',
//   rows: [
//     { keys: [{ actions: { click: 'a', long_click: '1' } }] },
//   ],
// };
//
// { name: 'Example', keyboards: { default: base } }
//
// 按键列表 <themes>/layouts/<id>/key_list.jsonnet 直接返回：
//
// {
//   toolbar: [
//     { id: 'settings', name: '设置', group: '常用', action: { send: 'SETTINGS' } },
//   ],
//   candidate_bar: [],
//   candidate_popup: [],
// }
