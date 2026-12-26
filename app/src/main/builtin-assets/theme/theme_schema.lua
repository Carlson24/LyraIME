-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
--
-- SPDX-License-Identifier: GPL-3.0-or-later
--
-- 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。
-- 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。

return {
  ["color_roles"] = {
    ["back_color"] = "候选区背景（必须定义）",
    ["border_color"] = "边框颜色（回退至 back_color）",
    ["candidate_background"] = "候选区背景（回退至 back_color）",
    ["candidate_border_color"] = "候选边框（回退至 border_color）",
    ["candidate_separator_color"] = "候选分割线（回退至 border_color）",
    ["candidate_separator_color_unrolled"] = "展开候选分割线（回退至 candidate_separator_color）",
    ["candidate_text_color"] = "候选文字（回退至 text_color）",
    ["clipboard_category_back_color"] = "剪贴板分类标签背景（回退至 key_back_color）",
    ["clipboard_category_selected_back_color"] = "剪贴板选中标签背景（回退至 hilited_candidate_back_color）",
    ["clipboard_category_selected_text_color"] = "剪贴板选中标签文字（回退至 hilited_candidate_text_color）",
    ["clipboard_checkbox_color"] = "剪贴板复选框颜色（回退至 key_text_color）",
    ["clipboard_entry_back_color"] = "剪贴板条目背景（回退至 key_back_color）",
    ["comment_text_color"] = "编码注释（回退至 candidate_text_color）",
    ["hilited_back_color"] = "标明的编码背景（回退至 back_color）",
    ["hilited_candidate_back_color"] = "标明的候选背景（回退至 hilited_back_color）",
    ["hilited_candidate_button_color"] = "标明的候选按钮（回退至 hilited_candidate_back_color）",
    ["hilited_candidate_text_color"] = "标明的候选文字（回退至 hilited_text_color）",
    ["hilited_clipboard_entry_back_color"] = "剪贴板选中条目背景（回退至 hilited_candidate_back_color）",
    ["hilited_comment_text_color"] = "标明的注释（回退至 comment_text_color）",
    ["hilited_key_back_color"] = "标明的按键背景（回退至 hilited_candidate_back_color）",
    ["hilited_key_symbol_color"] = "标明的按键符号（回退至 hilited_comment_text_color）",
    ["hilited_key_text_color"] = "标明的按键文字（回退至 hilited_candidate_text_color）",
    ["hilited_label_color"] = "标明的标签（回退至 hilited_candidate_text_color）",
    ["hilited_off_key_back_color"] = "标明-关闭按键背景（回退至 hilited_key_back_color）",
    ["hilited_off_key_symbol_color"] = "标明-关闭按键符号（回退至 hilited_key_symbol_color）",
    ["hilited_off_key_text_color"] = "标明-关闭按键文字（回退至 hilited_key_text_color）",
    ["hilited_on_key_back_color"] = "标明-打开按键背景（回退至 hilited_key_back_color）",
    ["hilited_on_key_symbol_color"] = "标明-打开按键符号（回退至 hilited_key_symbol_color）",
    ["hilited_on_key_text_color"] = "标明-打开按键文字（回退至 hilited_key_text_color）",
    ["hilited_popup_back_color"] = "标明弹窗背景（回退至 hilited_key_back_color）",
    ["hilited_popup_text_color"] = "标明弹窗文字（回退至 hilited_key_text_color）",
    ["hilited_preview_back_color"] = "标明预览背景（回退至 hilited_key_back_color）",
    ["hilited_preview_text_color"] = "标明预览文字（回退至 hilited_key_text_color）",
    ["hilited_text_color"] = "标明的编码文字（回退至 text_color）",
    ["key_back_color"] = "按键背景（回退至 back_color）",
    ["key_border_color"] = "按键边框（回退至 border_color）",
    ["key_shadow_color"] = "按键阴影颜色（回退至 shadow_color）",
    ["key_symbol_color"] = "按键符号（回退至 comment_text_color）",
    ["key_text_color"] = "按键文字（回退至 candidate_text_color）",
    ["keyboard_back_color"] = "键盘背景色（回退至 border_color）",
    ["keyboard_background"] = "键盘背景（回退至 keyboard_back_color）",
    ["label_color"] = "候选序号/标签（回退至 candidate_text_color）",
    ["liquid_keyboard_background"] = "液态键盘背景（回退至 keyboard_back_color）",
    ["liquid_keyboard_board"] = "液态键盘边框（回退至 key_border_color）",
    ["liquid_keyboard_divider_color"] = "液态键盘分割线颜色（回退至 candidate_separator_color）",
    ["long_text_back_color"] = "长文本/剪贴板背景（回退至 key_back_color）",
    ["long_text_color"] = "长文本/剪贴板文字（回退至 key_text_color）",
    ["off_key_back_color"] = "关闭状态按键背景（回退至 key_back_color）",
    ["off_key_symbol_color"] = "关闭状态按键符号（回退至 key_symbol_color）",
    ["off_key_text_color"] = "关闭状态按键文字（回退至 key_text_color）",
    ["on_key_back_color"] = "打开状态按键背景（回退至 hilited_key_back_color）",
    ["on_key_symbol_color"] = "打开状态按键符号（回退至 hilited_key_symbol_color）",
    ["on_key_text_color"] = "打开状态按键文字（回退至 hilited_key_text_color）",
    ["popup_back_color"] = "弹窗背景（回退至 key_back_color）",
    ["popup_text_color"] = "弹窗文字（回退至 key_text_color）",
    ["preview_back_color"] = "按键预览/弹出背景（回退至 key_back_color）",
    ["preview_text_color"] = "按键预览/弹出文字（回退至 key_text_color）",
    ["root_background"] = "全局/根背景（回退至 back_color）",
    ["shadow_color"] = "阴影颜色（回退至 border_color）",
    ["sidebar_back_color"] = "侧栏背景（回退至 key_back_color）",
    ["sidebar_border_color"] = "侧栏边框（回退至 key_border_color）",
    ["sidebar_hilited_back_color"] = "侧栏高亮背景（回退至 hilited_key_back_color）",
    ["sidebar_spacing_color"] = "侧栏间距颜色（回退至 key_border_color）",
    ["sidebar_text_color"] = "侧栏文字（回退至 key_text_color）",
    ["text_back_color"] = "编码区背景（回退至 back_color）",
    ["text_color"] = "编码文字颜色（必须定义）"
  },
  ["exports"] = {
    ["theme_globals"] = {
      "theme",
      "style",
      "keyboard",
      "row",
      "key",
      "action",
      "scheme",
      "palette",
      "key_styles",
      "toolbar",
      "btn",
      "bg",
      "fg",
      "liquid",
      "merge",
      "insert",
      "layout_package",
      "key_list",
      "liquid_keyboards"
    }
  },
  ["fallback_colors"] = {
    ["border_color"] = "back_color",
    ["candidate_background"] = "back_color",
    ["candidate_border_color"] = "border_color",
    ["candidate_separator_color"] = "border_color",
    ["candidate_separator_color_unrolled"] = "candidate_separator_color",
    ["candidate_text_color"] = "text_color",
    ["clipboard_category_back_color"] = "key_back_color",
    ["clipboard_category_selected_back_color"] = "hilited_candidate_back_color",
    ["clipboard_category_selected_text_color"] = "hilited_candidate_text_color",
    ["clipboard_checkbox_color"] = "key_text_color",
    ["clipboard_entry_back_color"] = "key_back_color",
    ["comment_text_color"] = "candidate_text_color",
    ["hilited_back_color"] = "back_color",
    ["hilited_candidate_back_color"] = "hilited_back_color",
    ["hilited_candidate_button_color"] = "hilited_candidate_back_color",
    ["hilited_candidate_text_color"] = "hilited_text_color",
    ["hilited_clipboard_entry_back_color"] = "hilited_candidate_back_color",
    ["hilited_comment_text_color"] = "comment_text_color",
    ["hilited_key_back_color"] = "hilited_candidate_back_color",
    ["hilited_key_symbol_color"] = "hilited_comment_text_color",
    ["hilited_key_text_color"] = "hilited_candidate_text_color",
    ["hilited_label_color"] = "hilited_candidate_text_color",
    ["hilited_off_key_back_color"] = "hilited_key_back_color",
    ["hilited_off_key_symbol_color"] = "hilited_key_symbol_color",
    ["hilited_off_key_text_color"] = "hilited_key_text_color",
    ["hilited_on_key_back_color"] = "hilited_key_back_color",
    ["hilited_on_key_symbol_color"] = "hilited_key_symbol_color",
    ["hilited_on_key_text_color"] = "hilited_key_text_color",
    ["hilited_popup_back_color"] = "hilited_key_back_color",
    ["hilited_popup_text_color"] = "hilited_key_text_color",
    ["hilited_text_color"] = "text_color",
    ["key_back_color"] = "back_color",
    ["key_border_color"] = "border_color",
    ["key_shadow_color"] = "shadow_color",
    ["key_symbol_color"] = "comment_text_color",
    ["key_text_color"] = "candidate_text_color",
    ["keyboard_back_color"] = "border_color",
    ["keyboard_background"] = "keyboard_back_color",
    ["label_color"] = "candidate_text_color",
    ["liquid_keyboard_background"] = "keyboard_back_color",
    ["liquid_keyboard_board"] = "key_border_color",
    ["liquid_keyboard_divider_color"] = "candidate_separator_color",
    ["long_text_back_color"] = "key_back_color",
    ["long_text_color"] = "key_text_color",
    ["off_key_back_color"] = "key_back_color",
    ["off_key_symbol_color"] = "key_symbol_color",
    ["off_key_text_color"] = "key_text_color",
    ["on_key_back_color"] = "hilited_key_back_color",
    ["on_key_symbol_color"] = "hilited_key_symbol_color",
    ["on_key_text_color"] = "hilited_key_text_color",
    ["popup_back_color"] = "key_back_color",
    ["popup_text_color"] = "key_text_color",
    ["root_background"] = "back_color",
    ["shadow_color"] = "border_color",
    ["sidebar_back_color"] = "key_back_color",
    ["sidebar_border_color"] = "key_border_color",
    ["sidebar_hilited_back_color"] = "hilited_key_back_color",
    ["sidebar_spacing_color"] = "key_border_color",
    ["sidebar_text_color"] = "key_text_color",
    ["text_back_color"] = "back_color"
  },
  ["key_color_styles"] = {
    ["a"] = "home_row",
    ["alt"] = "func",
    ["b"] = "bottom_row",
    ["backspace"] = "func",
    ["bottom_row"] = "mainkey",
    ["c"] = "bottom_row",
    ["capslock"] = "func",
    ["clear"] = "func",
    ["comma"] = "func",
    ["ctrl"] = "func",
    ["d"] = "home_row",
    ["delete"] = "func",
    ["down"] = "func",
    ["e"] = "top_row",
    ["enter"] = "func",
    ["escape"] = "func",
    ["f"] = "home_row",
    ["func"] = "default",
    ["g"] = "home_row",
    ["h"] = "home_row",
    ["home_row"] = "mainkey",
    ["i"] = "top_row",
    ["j"] = "home_row",
    ["k"] = "home_row",
    ["kp0"] = "mainkey",
    ["kp1"] = "mainkey",
    ["kp2"] = "mainkey",
    ["kp3"] = "mainkey",
    ["kp4"] = "mainkey",
    ["kp5"] = "mainkey",
    ["kp6"] = "mainkey",
    ["kp7"] = "mainkey",
    ["kp8"] = "mainkey",
    ["kp9"] = "mainkey",
    ["l"] = "home_row",
    ["left"] = "func",
    ["lookup"] = "func",
    ["m"] = "bottom_row",
    ["mainkey"] = "default",
    ["n"] = "bottom_row",
    ["num"] = "func",
    ["num0"] = "num_row",
    ["num1"] = "num_row",
    ["num2"] = "num_row",
    ["num3"] = "num_row",
    ["num4"] = "num_row",
    ["num5"] = "num_row",
    ["num6"] = "num_row",
    ["num7"] = "num_row",
    ["num8"] = "num_row",
    ["num9"] = "num_row",
    ["num_row"] = "func",
    ["o"] = "top_row",
    ["p"] = "top_row",
    ["period"] = "func",
    ["q"] = "top_row",
    ["r"] = "top_row",
    ["right"] = "func",
    ["s"] = "home_row",
    ["semicolon"] = "func",
    ["shift"] = "func",
    ["slash"] = "func",
    ["space"] = "default",
    ["switch"] = "func",
    ["t"] = "top_row",
    ["tab"] = "func",
    ["top_row"] = "mainkey",
    ["u"] = "top_row",
    ["up"] = "func",
    ["v"] = "bottom_row",
    ["w"] = "top_row",
    ["x"] = "bottom_row",
    ["y"] = "top_row",
    ["z"] = "bottom_row"
  },
  ["key_color_suffix_descriptions"] = {
    ["hilited_key_back_color"] = "高亮背景独立色",
    ["hilited_key_symbol_color"] = "高亮符号独立色",
    ["hilited_key_text_color"] = "高亮文字独立色",
    ["key_back_color"] = "背景独立色",
    ["key_border_color"] = "边框独立色",
    ["key_symbol_color"] = "符号独立色",
    ["key_text_color"] = "文字独立色"
  },
  ["key_color_suffixes"] = {
    "key_back_color",
    "key_text_color",
    "key_symbol_color",
    "key_border_color",
    "hilited_key_back_color",
    "hilited_key_text_color",
    "hilited_key_symbol_color"
  },
  ["migrations"] = {
    ["action_defs"] = "action_defs is generated internally and cannot be authored",
    ["fallback_colors"] = "fallback_colors has been removed; use palettes, scheme colors and key_styles instead",
    ["lazy_double_click"] = "lazy_double_click has been removed; use double_click",
    ["preset_keyboards"] = "preset_keyboards has been moved to layout packages; migrate it to themes/layouts/<id>/layouts.lua and remove it from the theme",
    ["preset_keys"] = "preset_keys has been removed; define actions with action { ... } and Lua variables"
  },
  ["root"] = "Theme",
  ["shapes"] = {
    ["ActionSpec"] = {
      ["description"] = "动作定义",
      ["fields"] = {
        ["ascii_label"] = {
          ["description"] = "ASCII 模式标签",
          ["type"] = "LabelSpec"
        },
        ["command"] = {
          ["default"] = "",
          ["description"] = "功能命令",
          ["type"] = "string"
        },
        ["commit"] = {
          ["default"] = "",
          ["description"] = "直接上屏文本",
          ["type"] = "string"
        },
        ["functional"] = {
          ["default"] = false,
          ["description"] = "是否为功能键",
          ["type"] = "boolean"
        },
        ["label"] = {
          ["description"] = "动作标签",
          ["type"] = "LabelSpec"
        },
        ["option"] = {
          ["default"] = "",
          ["description"] = "命令参数",
          ["type"] = "string"
        },
        ["popup_label"] = {
          ["default"] = "",
          ["description"] = "弹出标签",
          ["type"] = "string"
        },
        ["preview"] = {
          ["description"] = "预览文本",
          ["type"] = "string"
        },
        ["repeatable"] = {
          ["default"] = false,
          ["description"] = "是否可长按重复",
          ["type"] = "boolean"
        },
        ["select"] = {
          ["default"] = "",
          ["description"] = "键盘切换目标",
          ["type"] = "string"
        },
        ["send"] = {
          ["default"] = "",
          ["description"] = "发送键码（支持 Control+a 形式）",
          ["type"] = "string"
        },
        ["sequence"] = {
          ["default"] = {},
          ["description"] = "多步动作序列",
          ["item"] = {
            ["type"] = "ActionValue"
          },
          ["type"] = "array"
        },
        ["shift_lock"] = {
          ["default"] = "",
          ["description"] = "Shift 锁定模式",
          ["type"] = "string"
        },
        ["slide_cursor"] = {
          ["default"] = false,
          ["description"] = "是否启用滑动光标",
          ["type"] = "boolean"
        },
        ["slide_delete"] = {
          ["default"] = false,
          ["description"] = "是否启用滑动删除",
          ["type"] = "boolean"
        },
        ["states"] = {
          ["default"] = {},
          ["description"] = "开关状态文本",
          ["item"] = {
            ["type"] = "string"
          },
          ["type"] = "array"
        },
        ["sticky"] = {
          ["default"] = false,
          ["description"] = "是否为粘滞键",
          ["type"] = "boolean"
        },
        ["text"] = {
          ["default"] = "",
          ["description"] = "模拟输入文本",
          ["type"] = "string"
        },
        ["toggle"] = {
          ["default"] = "",
          ["description"] = "切换的 Rime 开关",
          ["type"] = "string"
        }
      },
      ["migrations"] = {
        ["$ref"] = "$ref is internal and cannot be authored",
        ["actions"] = "use sequence"
      },
      ["type"] = "object"
    },
    ["Appearance"] = {
      ["description"] = "主题默认亮/暗配色方案 id",
      ["fields"] = {
        ["dark"] = {
          ["default"] = "",
          ["description"] = "暗色模式配色方案 id",
          ["type"] = "string"
        },
        ["light"] = {
          ["default"] = "",
          ["description"] = "亮色模式配色方案 id",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["ButtonBackground"] = {
      ["description"] = "工具栏按钮背景",
      ["fields"] = {
        ["corner_radius"] = {
          ["default"] = 10,
          ["description"] = "圆角半径",
          ["type"] = "number"
        },
        ["highlight"] = {
          ["default"] = "",
          ["description"] = "高亮状态颜色",
          ["type"] = "string"
        },
        ["horizontal_inset"] = {
          ["default"] = 4,
          ["description"] = "水平内缩",
          ["type"] = "integer"
        },
        ["normal"] = {
          ["default"] = "",
          ["description"] = "普通状态颜色",
          ["type"] = "string"
        },
        ["type"] = {
          ["default"] = "rectangle",
          ["description"] = "背景类型：rectangle/circle",
          ["type"] = "string"
        },
        ["vertical_inset"] = {
          ["default"] = 4,
          ["description"] = "垂直内缩",
          ["type"] = "integer"
        }
      },
      ["type"] = "object"
    },
    ["ButtonForeground"] = {
      ["description"] = "工具栏按钮前景",
      ["fields"] = {
        ["font_size"] = {
          ["default"] = 18,
          ["description"] = "字号",
          ["type"] = "number"
        },
        ["highlight"] = {
          ["default"] = "",
          ["description"] = "高亮状态颜色",
          ["type"] = "string"
        },
        ["normal"] = {
          ["default"] = "",
          ["description"] = "普通状态颜色",
          ["type"] = "string"
        },
        ["option_styles"] = {
          ["default"] = {},
          ["description"] = "开关状态样式",
          ["item"] = {
            ["type"] = "string"
          },
          ["type"] = "array"
        },
        ["padding"] = {
          ["default"] = 4,
          ["description"] = "内边距",
          ["type"] = "integer"
        },
        ["style"] = {
          ["default"] = "",
          ["description"] = "样式或图标文本",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["CandidatesTool"] = {
      ["description"] = "候选工具栏",
      ["fields"] = {
        ["background"] = {
          ["default"] = "",
          ["description"] = "背景颜色",
          ["type"] = "string"
        },
        ["buttons"] = {
          ["default"] = {},
          ["description"] = "按钮列表",
          ["item"] = {
            ["$shape"] = "ToolBarButton"
          },
          ["type"] = "array"
        },
        ["nav_width"] = {
          ["default"] = 44,
          ["description"] = "侧边栏宽度",
          ["type"] = "integer"
        },
        ["popup"] = {
          ["default"] = {},
          ["description"] = "菜单项列表",
          ["item"] = {
            ["$shape"] = "PopupAction"
          },
          ["type"] = "array"
        },
        ["popup_background_color"] = {
          ["default"] = "",
          ["description"] = "菜单背景颜色",
          ["type"] = "string"
        },
        ["popup_by_type"] = {
          ["default"] = {},
          ["description"] = "按类型区分的菜单",
          ["type"] = "map",
          ["values"] = {
            ["$shape"] = "TypePopupConfig"
          }
        },
        ["popup_text_color"] = {
          ["default"] = "",
          ["description"] = "菜单文字颜色",
          ["type"] = "string"
        },
        ["popup_text_size"] = {
          ["default"] = 0,
          ["description"] = "菜单字号",
          ["type"] = "number"
        },
        ["popup_width"] = {
          ["default"] = 0,
          ["description"] = "菜单宽度",
          ["type"] = "integer"
        },
        ["separator_color"] = {
          ["default"] = "",
          ["description"] = "分割线颜色",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["ColorScheme"] = {
      ["description"] = "配色方案",
      ["fields"] = {
        ["appearance"] = {
          ["default"] = "",
          ["description"] = "外观类型：light 或 dark",
          ["enum"] = { "", "light", "dark" },
          ["type"] = "string"
        },
        ["colors"] = {
          ["default"] = {},
          ["description"] = "语义颜色角色映射",
          ["doc_type"] = "SchemeColors",
          ["type"] = "map",
          ["values"] = {
            ["type"] = "string"
          }
        },
        ["id"] = {
          ["description"] = "配色方案唯一 id",
          ["type"] = "string"
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "显示名称",
          ["type"] = "string"
        },
        ["pair"] = {
          ["default"] = "",
          ["description"] = "配对的亮/暗配色方案 id",
          ["type"] = "string"
        },
        ["palette"] = {
          ["default"] = "",
          ["description"] = "引用的调色板名",
          ["type"] = "string"
        }
      },
      ["required"] = { "id" },
      ["type"] = "object"
    },
    ["EnterLabel"] = {
      ["description"] = "回车键文本映射",
      ["fields"] = {
        ["default"] = {
          ["default"] = "default",
          ["description"] = "默认",
          ["type"] = "string"
        },
        ["done"] = {
          ["default"] = "done",
          ["description"] = "完成",
          ["type"] = "string"
        },
        ["go"] = {
          ["default"] = "go",
          ["description"] = "前往",
          ["type"] = "string"
        },
        ["next"] = {
          ["default"] = "next",
          ["description"] = "下一个",
          ["type"] = "string"
        },
        ["pre"] = {
          ["default"] = "pre",
          ["description"] = "上一个",
          ["type"] = "string"
        },
        ["search"] = {
          ["default"] = "search",
          ["description"] = "搜索",
          ["type"] = "string"
        },
        ["send"] = {
          ["default"] = "send",
          ["description"] = "发送",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["GeneralStyle"] = {
      ["description"] = "全局样式",
      ["fields"] = {
        ["background_folder"] = {
          ["default"] = "backgrounds",
          ["description"] = "背景图子目录",
          ["type"] = "string"
        },
        ["border"] = {
          ["$shape"] = "StyleBorder",
          ["description"] = "按键边框"
        },
        ["candidate_border"] = {
          ["default"] = 0,
          ["description"] = "候选边框宽度",
          ["type"] = "integer"
        },
        ["candidate_border_round"] = {
          ["default"] = 0,
          ["description"] = "候选边框圆角",
          ["type"] = "number"
        },
        ["candidate_corner_radius"] = {
          ["default"] = 5,
          ["description"] = "候选项圆角半径",
          ["type"] = "number"
        },
        ["candidate_label"] = {
          ["default"] = false,
          ["description"] = "显示候选序号",
          ["type"] = "boolean"
        },
        ["candidate_padding"] = {
          ["default"] = 0,
          ["description"] = "候选项内边距",
          ["type"] = "integer"
        },
        ["candidate_spacing"] = {
          ["default"] = 0,
          ["description"] = "候选间距",
          ["type"] = "number"
        },
        ["candidate_text_vertical_bias"] = {
          ["default"] = 1,
          ["description"] = "候选文字垂直偏移",
          ["type"] = "number"
        },
        ["candidate_view_height"] = {
          ["default"] = 28,
          ["description"] = "候选区高度",
          ["type"] = "integer"
        },
        ["comment_height"] = {
          ["default"] = 12,
          ["description"] = "编码注释区高度",
          ["type"] = "integer"
        },
        ["comment_position"] = {
          ["default"] = "RIGHT",
          ["description"] = "编码注释位置",
          ["enum"] = { "RIGHT", "TOP", "OVERLAY" },
          ["type"] = "string"
        },
        ["comment_vertical_bias"] = {
          ["default"] = 0,
          ["description"] = "注释垂直偏移",
          ["type"] = "number"
        },
        ["content_padding"] = {
          ["default"] = 0,
          ["description"] = "裁切边距",
          ["type"] = "integer"
        },
        ["enter_labels"] = {
          ["$shape"] = "EnterLabel",
          ["description"] = "回车键文本映射"
        },
        ["fonts"] = {
          ["$shape"] = "StyleFonts",
          ["description"] = "全局字号"
        },
        ["horizontal_gap"] = {
          ["default"] = 0,
          ["description"] = "键水平间距",
          ["type"] = "integer"
        },
        ["keyboard_height"] = {
          ["default"] = 0,
          ["description"] = "竖屏键盘高度",
          ["type"] = "integer"
        },
        ["keyboard_height_land"] = {
          ["default"] = 0,
          ["description"] = "横屏键盘高度",
          ["type"] = "integer"
        },
        ["offset"] = {
          ["$shape"] = "KeyOffsets",
          ["description"] = "按键偏移"
        },
        ["popup_bottom_margin"] = {
          ["default"] = 0,
          ["description"] = "弹出气泡底部边距",
          ["type"] = "integer"
        },
        ["popup_height"] = {
          ["default"] = 0,
          ["description"] = "弹出气泡高度",
          ["type"] = "integer"
        },
        ["popup_key_height"] = {
          ["default"] = 0,
          ["description"] = "弹出按键高度",
          ["type"] = "integer"
        },
        ["popup_width"] = {
          ["default"] = 0,
          ["description"] = "弹出气泡宽度",
          ["type"] = "integer"
        },
        ["round_corner"] = {
          ["$shape"] = "StyleRoundCorner",
          ["description"] = "按键圆角"
        },
        ["shadow"] = {
          ["$shape"] = "StyleShadow",
          ["description"] = "按键阴影"
        },
        ["sidebar_round_corner"] = {
          ["default"] = -1,
          ["description"] = "侧栏圆角（-1 跟随 round_corner）",
          ["type"] = "number"
        },
        ["vertical_gap"] = {
          ["default"] = 0,
          ["description"] = "键盘行距",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["auto_caps"] = "auto_caps has been moved to app settings; remove it from the theme",
        ["enter_label_mode"] = "enter_label_mode has been moved to app settings; remove it from the theme",
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color",
        ["key_hint_offset_x"] = "use offset.hint.x",
        ["key_hint_offset_y"] = "use offset.hint.y",
        ["key_press_offset_x"] = "use offset.press.x",
        ["key_press_offset_y"] = "use offset.press.y",
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius",
        ["key_symbol_offset_x"] = "use offset.symbol.x",
        ["key_symbol_offset_y"] = "use offset.symbol.y",
        ["key_text_offset_x"] = "use offset.text.x",
        ["key_text_offset_y"] = "use offset.text.y",
        ["reset_ascii_mode_on_focus_change"] = "reset_ascii_mode_on_focus_change has been moved to app settings; remove it from the theme",
        ["round_corner_bottom_left"] = "cannot be set in style",
        ["round_corner_bottom_right"] = "cannot be set in style",
        ["round_corner_top_left"] = "cannot be set in style",
        ["round_corner_top_right"] = "cannot be set in style",
        ["shadow_radius"] = "use shadow.radius"
      },
      ["type"] = "object"
    },
    ["KeyActions"] = {
      ["description"] = "按键行为动作分组",
      ["fields"] = {
        ["click"] = {
          ["description"] = "普通点击",
          ["type"] = "ActionValue"
        },
        ["combo"] = {
          ["description"] = "多键组合",
          ["type"] = "ActionValue"
        },
        ["double_click"] = {
          ["description"] = "双击",
          ["type"] = "ActionValue"
        },
        ["extra"] = {
          ["description"] = "扩展弹窗按键",
          ["type"] = "ActionValue"
        },
        ["long_click"] = {
          ["description"] = "长按",
          ["type"] = "ActionValue"
        },
        ["state"] = {
          ["$shape"] = "StateActions",
          ["description"] = "状态相关动作"
        },
        ["swipe"] = {
          ["$shape"] = "SwipeActions",
          ["description"] = "滑动动作"
        }
      },
      ["type"] = "object"
    },
    ["KeyBorder"] = {
      ["description"] = "按键边框",
      ["fields"] = {
        ["color"] = {
          ["default"] = "",
          ["description"] = "边框颜色角色",
          ["type"] = "string"
        },
        ["width"] = {
          ["default"] = -1,
          ["description"] = "边框宽度（-1 继承）",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color"
      },
      ["type"] = "object"
    },
    ["KeyFonts"] = {
      ["description"] = "按键字号覆盖",
      ["fields"] = {
        ["hint"] = {
          ["default"] = 0,
          ["description"] = "按键助记字号（0 继承）",
          ["type"] = "number"
        },
        ["key"] = {
          ["default"] = 0,
          ["description"] = "按键文字字号（0 继承）",
          ["type"] = "number"
        },
        ["symbol"] = {
          ["default"] = 0,
          ["description"] = "按键符号字号（0 继承）",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["hint_text_size"] = "use fonts.hint",
        ["key_text_size"] = "use fonts.key",
        ["symbol_text_size"] = "use fonts.symbol"
      },
      ["type"] = "object"
    },
    ["KeyList"] = {
      ["description"] = "布局按键列表（独立于键盘布局）",
      ["fields"] = {
        ["candidate_bar"] = {
          ["default"] = {},
          ["description"] = "候选工具栏预设按键",
          ["item"] = {
            ["$shape"] = "KeyPreset"
          },
          ["type"] = "array"
        },
        ["candidate_popup"] = {
          ["default"] = {},
          ["description"] = "候选长按菜单预设",
          ["item"] = {
            ["$shape"] = "KeyPreset"
          },
          ["type"] = "array"
        },
        ["toolbar"] = {
          ["default"] = {},
          ["description"] = "顶部工具栏预设按键",
          ["item"] = {
            ["$shape"] = "KeyPreset"
          },
          ["type"] = "array"
        }
      },
      ["type"] = "object"
    },
    ["KeyOffsets"] = {
      ["description"] = "按键各元素偏移",
      ["fields"] = {
        ["hint"] = {
          ["$shape"] = "OffsetPoint",
          ["description"] = "按键助记偏移"
        },
        ["press"] = {
          ["$shape"] = "OffsetPoint",
          ["description"] = "按下状态偏移"
        },
        ["symbol"] = {
          ["$shape"] = "OffsetPoint",
          ["description"] = "按键符号偏移"
        },
        ["text"] = {
          ["$shape"] = "OffsetPoint",
          ["description"] = "按键文字偏移"
        }
      },
      ["type"] = "object"
    },
    ["KeyPreset"] = {
      ["description"] = "工具栏或候选菜单预设按键",
      ["fields"] = {
        ["action"] = {
          ["description"] = "按键动作",
          ["type"] = "ActionValue"
        },
        ["group"] = {
          ["default"] = "",
          ["description"] = "预设分组",
          ["type"] = "string"
        },
        ["icon"] = {
          ["default"] = "",
          ["description"] = "前景图标或文本样式",
          ["type"] = "string"
        },
        ["id"] = {
          ["description"] = "预设按键唯一 id",
          ["type"] = "string"
        },
        ["label"] = {
          ["default"] = "",
          ["description"] = "候选菜单显示文本",
          ["type"] = "string"
        },
        ["long_press_action"] = {
          ["description"] = "长按动作",
          ["type"] = "ActionValue"
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "界面显示名称",
          ["type"] = "string"
        },
        ["option_icons"] = {
          ["default"] = {},
          ["description"] = "双态按钮图标",
          ["item"] = {
            ["type"] = "string"
          },
          ["type"] = "array"
        }
      },
      ["required"] = { "id", "action" },
      ["type"] = "object"
    },
    ["KeyRoundCorner"] = {
      ["description"] = "按键圆角",
      ["fields"] = {
        ["all"] = {
          ["default"] = -1,
          ["description"] = "四角统一圆角半径（-1 继承）",
          ["type"] = "number"
        },
        ["bottom_left"] = {
          ["description"] = "左下角圆角",
          ["type"] = "number"
        },
        ["bottom_right"] = {
          ["description"] = "右下角圆角",
          ["type"] = "number"
        },
        ["top_left"] = {
          ["description"] = "左上角圆角",
          ["type"] = "number"
        },
        ["top_right"] = {
          ["description"] = "右上角圆角",
          ["type"] = "number"
        }
      },
      ["type"] = "object"
    },
    ["KeyShadow"] = {
      ["description"] = "按键阴影",
      ["fields"] = {
        ["direction"] = {
          ["description"] = "阴影方向列表（缺省继承）",
          ["type"] = "stringOrList"
        },
        ["radius"] = {
          ["default"] = -1,
          ["description"] = "阴影模糊半径（-1 继承）",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius"
      },
      ["type"] = "object"
    },
    ["KeyStyle"] = {
      ["description"] = "按键颜色样式角色",
      ["fields"] = {
        ["back"] = {
          ["description"] = "普通背景色角色",
          ["type"] = "string"
        },
        ["border"] = {
          ["description"] = "边框颜色角色",
          ["type"] = "string"
        },
        ["extends"] = {
          ["default"] = "",
          ["description"] = "继承的按键样式名",
          ["type"] = "string"
        },
        ["off_back"] = {
          ["description"] = "关闭状态背景色角色",
          ["type"] = "string"
        },
        ["off_symbol"] = {
          ["description"] = "关闭状态符号颜色角色",
          ["type"] = "string"
        },
        ["off_text"] = {
          ["description"] = "关闭状态文字颜色角色",
          ["type"] = "string"
        },
        ["on_back"] = {
          ["description"] = "开启状态背景色角色",
          ["type"] = "string"
        },
        ["on_symbol"] = {
          ["description"] = "开启状态符号颜色角色",
          ["type"] = "string"
        },
        ["on_text"] = {
          ["description"] = "开启状态文字颜色角色",
          ["type"] = "string"
        },
        ["pressed_back"] = {
          ["description"] = "按下背景色角色",
          ["type"] = "string"
        },
        ["pressed_symbol"] = {
          ["description"] = "按下符号颜色角色",
          ["type"] = "string"
        },
        ["pressed_text"] = {
          ["description"] = "按下文字颜色角色",
          ["type"] = "string"
        },
        ["symbol"] = {
          ["description"] = "普通符号颜色角色",
          ["type"] = "string"
        },
        ["text"] = {
          ["description"] = "普通文字颜色角色",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["KeyboardBorder"] = {
      ["description"] = "键盘级按键边框",
      ["fields"] = {
        ["color"] = {
          ["default"] = "",
          ["description"] = "边框颜色角色",
          ["type"] = "string"
        },
        ["width"] = {
          ["default"] = -1,
          ["description"] = "边框宽度（-1 继承）",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color"
      },
      ["type"] = "object"
    },
    ["KeyboardRoundCorner"] = {
      ["description"] = "键盘级圆角（只允许 all）",
      ["fields"] = {
        ["all"] = {
          ["default"] = -1,
          ["description"] = "四角统一圆角半径（-1 继承全局）",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["round_corner_bottom_left"] = "round_corner corners are only allowed on keys",
        ["round_corner_bottom_right"] = "round_corner corners are only allowed on keys",
        ["round_corner_top_left"] = "round_corner corners are only allowed on keys",
        ["round_corner_top_right"] = "round_corner corners are only allowed on keys"
      },
      ["type"] = "object"
    },
    ["KeyboardRow"] = {
      ["description"] = "键盘行",
      ["fields"] = {
        ["height"] = {
          ["default"] = 0,
          ["description"] = "行高度权重",
          ["type"] = "number"
        },
        ["keys"] = {
          ["default"] = {},
          ["description"] = "按键列表",
          ["item"] = {
            ["$shape"] = "TextKey"
          },
          ["type"] = "array"
        },
        ["split"] = {
          ["default"] = false,
          ["description"] = "是否参与分体键盘拆分",
          ["type"] = "boolean"
        }
      },
      ["type"] = "object"
    },
    ["KeyboardShadow"] = {
      ["description"] = "键盘级阴影",
      ["fields"] = {
        ["direction"] = {
          ["description"] = "阴影方向列表（缺省继承）",
          ["type"] = "stringOrList"
        },
        ["radius"] = {
          ["default"] = -1,
          ["description"] = "阴影模糊半径（-1 继承）",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius"
      },
      ["type"] = "object"
    },
    ["LayoutPackage"] = {
      ["description"] = "键盘布局包根表",
      ["fields"] = {
        ["author"] = {
          ["default"] = "",
          ["description"] = "布局包作者",
          ["type"] = "string"
        },
        ["keyboards"] = {
          ["description"] = "键盘布局映射表",
          ["type"] = "map",
          ["values"] = {
            ["$shape"] = "TextKeyboard"
          }
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "布局包名称",
          ["type"] = "string"
        },
        ["version"] = {
          ["default"] = "",
          ["description"] = "布局包版本",
          ["type"] = "string"
        }
      },
      ["migrations"] = {
        ["preset_keyboards"] = "preset_keyboards has been removed from layout packages; use 'keyboards'",
        ["theme"] = "theme fields are not allowed in a layout package; use layout_package { keyboards = ... }"
      },
      ["required"] = { "keyboards" },
      ["type"] = "object"
    },
    ["LiquidKeyItem"] = {
      ["description"] = "液态键盘条目",
      ["fields"] = {
        ["alt_text"] = {
          ["default"] = "",
          ["description"] = "替代文本",
          ["type"] = "string"
        },
        ["text"] = {
          ["default"] = "",
          ["description"] = "文本",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["LiquidKeyboard"] = {
      ["description"] = "液态键盘",
      ["fields"] = {
        ["bottom_padding"] = {
          ["description"] = "底部内边距",
          ["type"] = "integer"
        },
        ["columns"] = {
          ["default"] = 6,
          ["description"] = "列数",
          ["type"] = "integer"
        },
        ["rows"] = {
          ["default"] = 5,
          ["description"] = "行数",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["keyboards"] = "liquid keyboard categories have been moved to layouts/<id>/liquid_keyboards.lua; remove keyboards from the theme"
      },
      ["type"] = "object"
    },
    ["LiquidKeyboardEntry"] = {
      ["description"] = "液态键盘分类",
      ["fields"] = {
        ["id"] = {
          ["default"] = "",
          ["description"] = "分类 id",
          ["type"] = "string"
        },
        ["keys"] = {
          ["default"] = {},
          ["description"] = "按键列表（字符串或对象）",
          ["item"] = {
            ["type"] = "LiquidKeyItem"
          },
          ["type"] = "array"
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "分类名称",
          ["type"] = "string"
        },
        ["type"] = {
          ["description"] = "分类类型",
          ["enum"] = { "SINGLE", "SYMBOL", "TABS", "HISTORY", "VAR_LENGTH" },
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["OffsetPoint"] = {
      ["description"] = "二维偏移",
      ["fields"] = {
        ["x"] = {
          ["default"] = 0,
          ["description"] = "水平偏移",
          ["type"] = "number"
        },
        ["y"] = {
          ["default"] = 0,
          ["description"] = "垂直偏移",
          ["type"] = "number"
        }
      },
      ["type"] = "object"
    },
    ["PopupAction"] = {
      ["description"] = "候选长按菜单项",
      ["fields"] = {
        ["action"] = {
          ["description"] = "菜单动作",
          ["type"] = "ActionValue"
        },
        ["label"] = {
          ["default"] = "",
          ["description"] = "菜单文本",
          ["type"] = "string"
        }
      },
      ["type"] = "object"
    },
    ["StateActions"] = {
      ["description"] = "状态相关动作",
      ["fields"] = {
        ["ascii"] = {
          ["description"] = "ASCII 模式动作",
          ["type"] = "ActionValue"
        },
        ["composing"] = {
          ["description"] = "输入中动作",
          ["type"] = "ActionValue"
        },
        ["has_menu"] = {
          ["description"] = "有候选时动作",
          ["type"] = "ActionValue"
        },
        ["paging"] = {
          ["description"] = "翻页时动作",
          ["type"] = "ActionValue"
        }
      },
      ["type"] = "object"
    },
    ["StyleBorder"] = {
      ["description"] = "全局按键边框",
      ["fields"] = {
        ["color"] = {
          ["default"] = "",
          ["description"] = "边框颜色角色",
          ["type"] = "string"
        },
        ["width"] = {
          ["default"] = 0,
          ["description"] = "边框宽度",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color"
      },
      ["type"] = "object"
    },
    ["StyleFonts"] = {
      ["description"] = "全局字号",
      ["fields"] = {
        ["candidate"] = {
          ["default"] = 15,
          ["description"] = "候选词字号",
          ["type"] = "number"
        },
        ["candidate_label"] = {
          ["default"] = 14,
          ["description"] = "候选序号字号",
          ["type"] = "number"
        },
        ["clipboard"] = {
          ["default"] = 14,
          ["description"] = "剪贴板条目字号",
          ["type"] = "number"
        },
        ["clipboard_category"] = {
          ["default"] = 13,
          ["description"] = "剪贴板分类字号",
          ["type"] = "number"
        },
        ["comment"] = {
          ["default"] = 10,
          ["description"] = "编码注释字号",
          ["type"] = "number"
        },
        ["hint"] = {
          ["default"] = 0,
          ["description"] = "助记字号",
          ["type"] = "number"
        },
        ["key"] = {
          ["default"] = 15,
          ["description"] = "按键文字字号",
          ["type"] = "number"
        },
        ["key_long"] = {
          ["default"] = 15,
          ["description"] = "长文字按键字号",
          ["type"] = "number"
        },
        ["label"] = {
          ["default"] = 0,
          ["description"] = "标签字号",
          ["type"] = "number"
        },
        ["liquid_tabs"] = {
          ["default"] = -1,
          ["description"] = "液态键盘标签字号",
          ["type"] = "number"
        },
        ["popup"] = {
          ["default"] = 0,
          ["description"] = "弹出气泡字号",
          ["type"] = "number"
        },
        ["sidebar"] = {
          ["default"] = -1,
          ["description"] = "侧栏字号",
          ["type"] = "number"
        },
        ["symbol"] = {
          ["default"] = 0,
          ["description"] = "符号字号",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["candidate_label_size"] = "renamed to candidate_label",
        ["candidate_size"] = "renamed to candidate",
        ["clipboard_category_size"] = "renamed to clipboard_category",
        ["clipboard_size"] = "renamed to clipboard",
        ["comment_size"] = "renamed to comment",
        ["hint_size"] = "renamed to hint",
        ["key_long_size"] = "renamed to key_long",
        ["key_size"] = "renamed to key",
        ["label_size"] = "renamed to label",
        ["liquid_tabs_size"] = "renamed to liquid_tabs",
        ["popup_size"] = "renamed to popup",
        ["sidebar_size"] = "renamed to sidebar",
        ["symbol_size"] = "renamed to symbol"
      },
      ["type"] = "object"
    },
    ["StyleRoundCorner"] = {
      ["description"] = "全局圆角（只允许 all）",
      ["fields"] = {
        ["all"] = {
          ["default"] = 0,
          ["description"] = "四角统一圆角半径",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["round_corner_bottom_left"] = "round_corner corners are only allowed on keys",
        ["round_corner_bottom_right"] = "round_corner corners are only allowed on keys",
        ["round_corner_top_left"] = "round_corner corners are only allowed on keys",
        ["round_corner_top_right"] = "round_corner corners are only allowed on keys"
      },
      ["type"] = "object"
    },
    ["StyleShadow"] = {
      ["description"] = "全局阴影",
      ["fields"] = {
        ["direction"] = {
          ["default"] = {},
          ["description"] = "阴影方向列表：left/right/up/down",
          ["type"] = "stringOrList"
        },
        ["radius"] = {
          ["default"] = 0,
          ["description"] = "阴影模糊半径",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius",
        ["shadow_radius"] = "use shadow.radius"
      },
      ["type"] = "object"
    },
    ["SwipeActions"] = {
      ["description"] = "滑动手势动作",
      ["fields"] = {
        ["down"] = {
          ["description"] = "下滑动作",
          ["type"] = "ActionValue"
        },
        ["left"] = {
          ["description"] = "左滑动作",
          ["type"] = "ActionValue"
        },
        ["right"] = {
          ["description"] = "右滑动作",
          ["type"] = "ActionValue"
        },
        ["up"] = {
          ["description"] = "上滑动作",
          ["type"] = "ActionValue"
        }
      },
      ["type"] = "object"
    },
    ["TextKey"] = {
      ["description"] = "按键定义",
      ["fields"] = {
        ["actions"] = {
          ["$shape"] = "KeyActions",
          ["description"] = "按键动作分组"
        },
        ["ascii_label"] = {
          ["description"] = "ASCII 模式标签",
          ["type"] = "LabelSpec"
        },
        ["border"] = {
          ["$shape"] = "KeyBorder",
          ["description"] = "按键边框覆盖"
        },
        ["dynamic"] = {
          ["default"] = "",
          ["description"] = "动态键盘输入目标",
          ["type"] = "string"
        },
        ["fonts"] = {
          ["$shape"] = "KeyFonts",
          ["description"] = "按键字号覆盖"
        },
        ["hilited_key_back_color"] = {
          ["default"] = "",
          ["description"] = "按下背景颜色覆盖",
          ["type"] = "string"
        },
        ["hilited_key_symbol_color"] = {
          ["default"] = "",
          ["description"] = "按下符号颜色覆盖",
          ["type"] = "string"
        },
        ["hilited_key_text_color"] = {
          ["default"] = "",
          ["description"] = "按下文字颜色覆盖",
          ["type"] = "string"
        },
        ["hint"] = {
          ["description"] = "按键助记标签",
          ["type"] = "LabelSpec"
        },
        ["key_back_color"] = {
          ["default"] = "",
          ["description"] = "按键背景颜色覆盖",
          ["type"] = "string"
        },
        ["key_symbol_color"] = {
          ["default"] = "",
          ["description"] = "按键符号颜色覆盖",
          ["type"] = "string"
        },
        ["key_text_color"] = {
          ["default"] = "",
          ["description"] = "按键文字颜色覆盖",
          ["type"] = "string"
        },
        ["label"] = {
          ["description"] = "按键主标签",
          ["type"] = "LabelSpec"
        },
        ["label_symbol"] = {
          ["description"] = "按键符号标签",
          ["type"] = "LabelSpec"
        },
        ["offset"] = {
          ["$shape"] = "KeyOffsets",
          ["description"] = "按键偏移覆盖"
        },
        ["popup"] = {
          ["default"] = {},
          ["description"] = "长按弹出按键列表",
          ["item"] = {
            ["type"] = "ActionValue"
          },
          ["type"] = "array"
        },
        ["round_corner"] = {
          ["$shape"] = "KeyRoundCorner",
          ["description"] = "按键圆角覆盖"
        },
        ["send_bindings"] = {
          ["default"] = true,
          ["description"] = "是否发送组合键绑定",
          ["type"] = "boolean"
        },
        ["shadow"] = {
          ["$shape"] = "KeyShadow",
          ["description"] = "按键阴影覆盖"
        },
        ["spacer"] = {
          ["default"] = false,
          ["description"] = "是否为空占位键",
          ["type"] = "boolean"
        },
        ["style"] = {
          ["default"] = "default",
          ["description"] = "引用的 key_styles 名称；可使用内置常见按键 id（如 q、func、enter 等）或主题自定义样式",
          ["type"] = "string"
        },
        ["width"] = {
          ["default"] = 0,
          ["description"] = "按键宽度权重",
          ["type"] = "number"
        }
      },
      ["migrations"] = {
        ["ascii"] = "use actions.state.ascii",
        ["click"] = "use actions.click",
        ["combo"] = "use actions.combo",
        ["composing"] = "use actions.state.composing",
        ["double_click"] = "use actions.double_click",
        ["extra"] = "use actions.extra",
        ["has_menu"] = "use actions.state.has_menu",
        ["hint_text_size"] = "use fonts.hint",
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color",
        ["key_hint_offset_x"] = "use offset.hint.x",
        ["key_hint_offset_y"] = "use offset.hint.y",
        ["key_press_offset_x"] = "use offset.press.x",
        ["key_press_offset_y"] = "use offset.press.y",
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius",
        ["key_symbol_offset_x"] = "use offset.symbol.x",
        ["key_symbol_offset_y"] = "use offset.symbol.y",
        ["key_text_offset_x"] = "use offset.text.x",
        ["key_text_offset_y"] = "use offset.text.y",
        ["key_text_size"] = "use fonts.key",
        ["lazy_double_click"] = "lazy_double_click has been removed; use double_click",
        ["long_click"] = "use actions.long_click",
        ["paging"] = "use actions.state.paging",
        ["round_corner_bottom_left"] = "use round_corner.bottom_left",
        ["round_corner_bottom_right"] = "use round_corner.bottom_right",
        ["round_corner_top_left"] = "use round_corner.top_left",
        ["round_corner_top_right"] = "use round_corner.top_right",
        ["swipe_down"] = "use actions.swipe.down",
        ["swipe_left"] = "use actions.swipe.left",
        ["swipe_right"] = "use actions.swipe.right",
        ["swipe_up"] = "use actions.swipe.up",
        ["symbol_text_size"] = "use fonts.symbol"
      },
      ["type"] = "object"
    },
    ["TextKeyboard"] = {
      ["description"] = "键盘布局",
      ["fields"] = {
        ["ascii_keyboard"] = {
          ["default"] = "",
          ["description"] = "ASCII 模式切换的键盘 id",
          ["type"] = "string"
        },
        ["ascii_mode"] = {
          ["default"] = true,
          ["description"] = "默认 ASCII 模式",
          ["type"] = "boolean"
        },
        ["author"] = {
          ["default"] = "",
          ["description"] = "键盘作者",
          ["type"] = "string"
        },
        ["auto_height_index"] = {
          ["default"] = -1,
          ["description"] = "自动高度索引",
          ["type"] = "integer"
        },
        ["border"] = {
          ["$shape"] = "KeyboardBorder",
          ["description"] = "键盘级边框"
        },
        ["horizontal_gap"] = {
          ["default"] = 0,
          ["description"] = "键水平间距",
          ["type"] = "integer"
        },
        ["key_xlit"] = {
          ["default"] = "",
          ["description"] = "按键映射表",
          ["type"] = "string"
        },
        ["keyboard_height"] = {
          ["default"] = 0,
          ["description"] = "键盘高度",
          ["type"] = "integer"
        },
        ["keyboard_height_land"] = {
          ["default"] = 0,
          ["description"] = "横屏键盘高度",
          ["type"] = "integer"
        },
        ["keyboard_padding_top"] = {
          ["default"] = 0,
          ["description"] = "键盘顶部留白",
          ["type"] = "integer"
        },
        ["label_transform"] = {
          ["description"] = "标签大小写转换：none/uppercase",
          ["type"] = "string"
        },
        ["landscape_keyboard"] = {
          ["default"] = "",
          ["description"] = "横屏键盘 id",
          ["type"] = "string"
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "键盘名称",
          ["type"] = "string"
        },
        ["offset"] = {
          ["$shape"] = "KeyOffsets",
          ["description"] = "键盘级偏移"
        },
        ["round_corner"] = {
          ["$shape"] = "KeyboardRoundCorner",
          ["description"] = "键盘级圆角"
        },
        ["rows"] = {
          ["default"] = {},
          ["description"] = "键盘行列表",
          ["item"] = {
            ["$shape"] = "KeyboardRow"
          },
          ["type"] = "array"
        },
        ["shadow"] = {
          ["$shape"] = "KeyboardShadow",
          ["description"] = "键盘级阴影"
        },
        ["sidebar_layout"] = {
          ["description"] = "侧栏布局配置",
          ["type"] = "any"
        },
        ["sidebar_mode"] = {
          ["default"] = false,
          ["description"] = "侧栏模式",
          ["type"] = "boolean"
        },
        ["sidebar_position"] = {
          ["default"] = "left",
          ["description"] = "侧栏位置：left/right",
          ["type"] = "string"
        },
        ["sidebar_show_items"] = {
          ["default"] = 4,
          ["description"] = "侧栏显示项数",
          ["type"] = "integer"
        },
        ["sidebar_span_rows"] = {
          ["default"] = 3,
          ["description"] = "侧栏跨行数",
          ["type"] = "integer"
        },
        ["sidebar_symbols"] = {
          ["default"] = {},
          ["description"] = "侧栏符号表",
          ["item"] = {
            ["type"] = "string"
          },
          ["type"] = "array"
        },
        ["sidebar_text_size"] = {
          ["default"] = 0,
          ["description"] = "侧栏字号",
          ["type"] = "number"
        },
        ["sidebar_width"] = {
          ["default"] = 0.15,
          ["description"] = "侧栏宽度比例",
          ["type"] = "number"
        },
        ["sound_theme"] = {
          ["default"] = "",
          ["description"] = "音效主题",
          ["type"] = "string"
        },
        ["vertical_gap"] = {
          ["default"] = 0,
          ["description"] = "键盘行距",
          ["type"] = "integer"
        }
      },
      ["migrations"] = {
        ["dynamic_mode"] = "dynamic_mode has been removed; dynamic layouts are detected from keys with dynamic bindings",
        ["dynamic_original"] = "dynamic_original has been removed; the active layout is used as the dynamic original",
        ["import_preset"] = "import_preset has been removed and is no longer supported",
        ["key_border"] = "use border.width",
        ["key_border_color"] = "use border.color",
        ["key_hint_offset_x"] = "use offset.hint.x",
        ["key_hint_offset_y"] = "use offset.hint.y",
        ["key_press_offset_x"] = "use offset.press.x",
        ["key_press_offset_y"] = "use offset.press.y",
        ["key_shadow_direction"] = "use shadow.direction",
        ["key_shadow_radius"] = "use shadow.radius",
        ["key_symbol_offset_x"] = "use offset.symbol.x",
        ["key_symbol_offset_y"] = "use offset.symbol.y",
        ["key_text_offset_x"] = "use offset.text.x",
        ["key_text_offset_y"] = "use offset.text.y",
        ["landscape_split_percent"] = "landscape_split_percent has been moved to app settings; remove it from the theme",
        ["lock"] = "lock has been moved to app settings; remove it from the theme",
        ["navbar"] = "navbar has been moved to app settings; remove it from the theme",
        ["reset_ascii_mode"] = "reset_ascii_mode has been moved to app settings; remove it from the theme",
        ["round_corner_bottom_left"] = "cannot be set in keyboard",
        ["round_corner_bottom_right"] = "cannot be set in keyboard",
        ["round_corner_top_left"] = "cannot be set in keyboard",
        ["round_corner_top_right"] = "cannot be set in keyboard"
      },
      ["type"] = "object"
    },
    ["Theme"] = {
      ["description"] = "主题根表",
      ["fields"] = {
        ["appearance"] = {
          ["$shape"] = "Appearance",
          ["description"] = "默认亮/暗配色方案"
        },
        ["author"] = {
          ["default"] = "",
          ["description"] = "主题作者",
          ["type"] = "string"
        },
        ["candidates_tool"] = {
          ["$shape"] = "CandidatesTool",
          ["description"] = "候选工具栏"
        },
        ["extends"] = {
          ["description"] = "继承的父主题 id，可为字符串或字符串列表",
          ["type"] = "stringOrList"
        },
        ["key_styles"] = {
          ["description"] = "按键颜色样式角色",
          ["type"] = "map",
          ["values"] = {
            ["$shape"] = "KeyStyle"
          }
        },
        ["layout_package"] = {
          ["default"] = "",
          ["description"] = "默认布局包 id；为空时使用主题 id",
          ["type"] = "string"
        },
        ["liquid_keyboard"] = {
          ["$shape"] = "LiquidKeyboard",
          ["description"] = "液态键盘配置"
        },
        ["name"] = {
          ["default"] = "",
          ["description"] = "主题名称",
          ["type"] = "string"
        },
        ["palettes"] = {
          ["description"] = "调色板表：palette 名 → 颜色 token → 颜色值",
          ["doc_type"] = "Palettes",
          ["type"] = "map",
          ["values"] = {
            ["type"] = "map",
            ["values"] = {
              ["type"] = "string"
            }
          }
        },
        ["preset_color_schemes"] = {
          ["description"] = "配色方案列表",
          ["item"] = {
            ["$shape"] = "ColorScheme"
          },
          ["type"] = "array"
        },
        ["style"] = {
          ["$shape"] = "GeneralStyle",
          ["description"] = "全局样式"
        },
        ["tool_bar"] = {
          ["$shape"] = "ToolBar",
          ["description"] = "工具栏"
        },
        ["version"] = {
          ["default"] = "",
          ["description"] = "主题版本",
          ["type"] = "string"
        }
      },
      ["migrations"] = {
        ["action_defs"] = "action_defs is generated internally and cannot be authored",
        ["fallback_colors"] = "fallback_colors has been removed; use palettes, scheme colors and key_styles instead",
        ["keyboard_order"] = "keyboard_order has been moved to app settings; remove it from the theme",
        ["preset_keyboards"] = "preset_keyboards has been moved to layout packages; migrate it to themes/layouts/<id>/layouts.lua and remove it from the theme",
        ["preset_keys"] = "preset_keys has been removed; define actions with action { ... } and Lua variables"
      },
      ["type"] = "object"
    },
    ["ToolBar"] = {
      ["description"] = "工具栏",
      ["fields"] = {
        ["back_style"] = {
          ["default"] = "ic@arrow-left",
          ["description"] = "返回按钮样式",
          ["type"] = "string"
        },
        ["buttons"] = {
          ["default"] = {},
          ["description"] = "按钮列表",
          ["item"] = {
            ["$shape"] = "ToolBarButton"
          },
          ["type"] = "array"
        },
        ["primary_button"] = {
          ["$shape"] = "ToolBarButton",
          ["description"] = "主按钮"
        }
      },
      ["type"] = "object"
    },
    ["ToolBarButton"] = {
      ["description"] = "工具栏按钮",
      ["fields"] = {
        ["action"] = {
          ["description"] = "按钮动作",
          ["type"] = "ActionValue"
        },
        ["background"] = {
          ["$shape"] = "ButtonBackground",
          ["description"] = "按钮背景"
        },
        ["foreground"] = {
          ["$shape"] = "ButtonForeground",
          ["description"] = "按钮前景"
        },
        ["long_press_action"] = {
          ["description"] = "长按动作",
          ["type"] = "ActionValue"
        },
        ["size"] = {
          ["default"] = {},
          ["description"] = "按钮尺寸",
          ["item"] = {
            ["type"] = "integer"
          },
          ["type"] = "array"
        }
      },
      ["type"] = "object"
    },
    ["TypePopupConfig"] = {
      ["description"] = "按候选类型区分的弹出菜单",
      ["fields"] = {
        ["popup"] = {
          ["default"] = {},
          ["description"] = "菜单项列表",
          ["item"] = {
            ["$shape"] = "PopupAction"
          },
          ["type"] = "array"
        },
        ["popup_width"] = {
          ["default"] = 0,
          ["description"] = "菜单宽度",
          ["type"] = "integer"
        }
      },
      ["type"] = "object"
    }
  },
  ["title"] = "LyraIME Theme Schema",
  ["version"] = 1
}
