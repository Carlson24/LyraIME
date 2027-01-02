// SPDX-FileCopyrightText: 2015 - 2026 Rime community
// SPDX-FileCopyrightText: 2026 LyraIME Contributors
//
// SPDX-License-Identifier: GPL-3.0-or-later

// Catppuccin 内置键盘布局包
// 与视觉主题 catppuccin 独立加载；可在 App 设置中选择其他布局包覆盖。

local A = {
  BackSpace: {
    label: [{ text: '⌫', color: 'key_symbol_color' }],
    send: 'BackSpace',
    repeatable: true,
  },

  Shift: {
    label: [{ text: '⇧', scale: 0.9 }],
    send: 'Shift_L',
    shift_lock: 'ascii_long',
  },

  Return: {
    label: '↩',
    send: 'Return',
  },

  Space: {
    label: ' ',
    send: 'space',
    repeatable: false,
    functional: false,
  },

  Menu: {
    label: '☰',
    send: 'MENU',
  },

  KeyboardSymbols: {
    label: '符',
    send: 'Eisu_toggle',
    select: 'symbols',
  },

  KeyboardNumber: {
    label: '数',
    send: 'Eisu_toggle',
    select: 'number',
  },

  KeyboardDefault: {
    label: '返',
    send: 'Eisu_toggle',
    select: '.default',
  },

  ModeSwitch: {
    label: '中/En',
    toggle: 'ascii_mode',
    send: 'SWITCH_CHARSET',
    states: ['中文', '西文'],
  },

  Cut: {
    label: 'ic@content_copy',
    send: 'Control+x',
  },

  Copy: {
    label: 'ic@content_copy',
    send: 'Control+c',
  },

  Paste: {
    label: 'ic@content_paste',
    send: 'Control+v',
  },

  LiquidKeyboardSwitch: {
    label: '…',
    send: 'FUNCTION',
    command: 'liquid_keyboard',
    option: '更多',
  },
};

// 26 键 QWERTY 布局（共享，中文/英文模式复用）
local qwertyRows = [
  // 第 1 行：q w e r t  y u i o p
  {
    keys: [
      { actions: { click: 'q', long_click: '1' } },
      { actions: { click: 'w', long_click: '2' } },
      { actions: { click: 'e', long_click: '3' } },
      { actions: { click: 'r', long_click: '4' } },
      { actions: { click: 't', long_click: '5' } },
      { actions: { click: 'y', long_click: '6' } },
      { actions: { click: 'u', long_click: '7' } },
      { actions: { click: 'i', long_click: '8' } },
      { actions: { click: 'o', long_click: '9' } },
      { actions: { click: 'p', long_click: '0' } },
    ],
  },
  // 第 2 行：a s d f g  h j k l
  {
    keys: [
      { width: 0.05, spacer: true },
      { actions: { click: 'a', long_click: '@' } },
      { actions: { click: 's', long_click: '#' } },
      { actions: { click: 'd', long_click: '$' } },
      { actions: { click: 'f', long_click: '%' } },
      { actions: { click: 'g', long_click: '!' } },
      { actions: { click: 'h', long_click: '&' } },
      { actions: { click: 'j', long_click: '*' } },
      { actions: { click: 'k', long_click: '_' } },
      { actions: { click: 'l', long_click: '=' } },
      { width: 0.05, spacer: true },
    ],
  },
  // 第 3 行：⇧ z x c v b  n m ⌫
  {
    keys: [
      { actions: { click: A.Shift }, width: 0.15 },
      { actions: { click: 'z', long_click: '`' } },
      { actions: { click: 'x', long_click: A.Cut } },
      { actions: { click: 'c', long_click: A.Copy } },
      { actions: { click: 'v', long_click: A.Paste } },
      { actions: { click: 'b', long_click: ';' } },
      { actions: { click: 'n', long_click: ':' } },
      { actions: { click: 'm', long_click: '?' } },
      { actions: { click: A.BackSpace }, width: 0.15 },
    ],
  },
  // 第 4 行：符 中/En ␣ ␣ ␣  ↩
  {
    keys: [
      { actions: { click: A.KeyboardSymbols, long_click: A.KeyboardNumber }, width: 0.12 },
      { actions: { click: A.ModeSwitch, long_click: A.Menu }, width: 0.12 },
      { actions: { click: ',', long_click: '<' } },
      {
        actions: {
          click: A.Space,
          long_click: A.LiquidKeyboardSwitch,
          swipe: {
            left: 'Left',
            right: 'Right',
            up: 'Up',
            down: 'Down',
          },
        },
        label: [{ text: 'schema_name' }],
        width: 0.32,
      },
      { actions: { click: '.', long_click: '>' } },
      { actions: { click: '/', long_click: '?' } },
      { actions: { click: A.Return, long_click: A.Return }, width: 0.15 },
    ],
  },
];

// 基础键盘定义（中文模式）
local baseKeyboard = {
  name: '26键 · Catppuccin',
  author: 'LyraIME',
  ascii_mode: false,
  rows: qwertyRows,
};

{
  name: 'Catppuccin',
  version: '1.0',
  author: 'LyraIME',
  keyboards: {
    default: baseKeyboard,
    letter: baseKeyboard + {
      name: '26键 (英文) · Catppuccin',
      ascii_mode: true,
    },
  },
}
