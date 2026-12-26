-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
--
-- SPDX-License-Identifier: GPL-3.0-or-later
--
-- 本文件由 script/generate_theme_schema.py 根据 schema/theme-schema.json 自动生成。
-- 请勿手动编辑；修改 schema 后运行 `./gradlew :app:generateThemeSchema`。

--[[
  LyraIME 键盘主题 Lua DSL · 类型补全与文档（自动生成）

 可用全局函数（沙箱注入）：
   theme(t)            声明根主题表
   style(t)            声明全局样式
   keyboard(t)         声明键盘布局
   row(t)              声明键盘行
   key(t)              声明按键
   action(t)           声明动作（ActionSpec）
   scheme(id, t)       声明配色方案
   palette(t)          声明调色板
   key_styles(t)       声明按键颜色样式
   toolbar(t)          声明工具栏
   btn(t) / bg(t) / fg(t) 声明工具栏按钮及其背景/前景
   key_list(t)         声明布局包按键列表预设
   liquid_keyboards(t) 声明液态键盘分类列表
   liquid(t)           声明液态键盘
   merge(a, b)         深度合并两个表
   insert(t, pos, val) 在数组指定位置插入值
   require(name)       加载主题相对模块（safe_require 为兼容别名）
]]

---@alias Color string
---@alias KeyName string
---@alias Palette table<string, string>
---@alias Palettes table<string, Palette>

---@class LabelSegment
---@field text? string|string[]
---@field bold? boolean|boolean[]
---@field color? string|string[]
---@field scale? number|number[]
---@field align? string|string[]
---@field valign? string|string[]

---@alias LabelSpec string | LabelSegment | LabelSegment[]

---@class SchemeColors
--- 配色方案语义颜色角色表（允许主题自定义/逐键扩展角色）
---@field text_color Color # 编码文字颜色（必须定义）
---@field back_color Color # 候选区背景（必须定义）
---@field border_color? Color # 边框颜色（回退至 back_color）
---@field candidate_separator_color? Color # 候选分割线（回退至 border_color）
---@field candidate_separator_color_unrolled? Color # 展开候选分割线（回退至 candidate_separator_color）
---@field candidate_text_color? Color # 候选文字（回退至 text_color）
---@field comment_text_color? Color # 编码注释（回退至 candidate_text_color）
---@field label_color? Color # 候选序号/标签（回退至 candidate_text_color）
---@field hilited_text_color? Color # 标明的编码文字（回退至 text_color）
---@field hilited_back_color? Color # 标明的编码背景（回退至 back_color）
---@field hilited_candidate_text_color? Color # 标明的候选文字（回退至 hilited_text_color）
---@field hilited_candidate_back_color? Color # 标明的候选背景（回退至 hilited_back_color）
---@field hilited_candidate_button_color? Color # 标明的候选按钮（回退至 hilited_candidate_back_color）
---@field hilited_label_color? Color # 标明的标签（回退至 hilited_candidate_text_color）
---@field hilited_comment_text_color? Color # 标明的注释（回退至 comment_text_color）
---@field key_back_color? Color # 按键背景（回退至 back_color）
---@field key_text_color? Color # 按键文字（回退至 candidate_text_color）
---@field key_symbol_color? Color # 按键符号（回退至 comment_text_color）
---@field key_border_color? Color # 按键边框（回退至 border_color）
---@field hilited_key_back_color? Color # 标明的按键背景（回退至 hilited_candidate_back_color）
---@field hilited_key_text_color? Color # 标明的按键文字（回退至 hilited_candidate_text_color）
---@field hilited_key_symbol_color? Color # 标明的按键符号（回退至 hilited_comment_text_color）
---@field off_key_back_color? Color # 关闭状态按键背景（回退至 key_back_color）
---@field off_key_text_color? Color # 关闭状态按键文字（回退至 key_text_color）
---@field off_key_symbol_color? Color # 关闭状态按键符号（回退至 key_symbol_color）
---@field on_key_back_color? Color # 打开状态按键背景（回退至 hilited_key_back_color）
---@field on_key_text_color? Color # 打开状态按键文字（回退至 hilited_key_text_color）
---@field on_key_symbol_color? Color # 打开状态按键符号（回退至 hilited_key_symbol_color）
---@field hilited_off_key_back_color? Color # 标明-关闭按键背景（回退至 hilited_key_back_color）
---@field hilited_off_key_text_color? Color # 标明-关闭按键文字（回退至 hilited_key_text_color）
---@field hilited_off_key_symbol_color? Color # 标明-关闭按键符号（回退至 hilited_key_symbol_color）
---@field hilited_on_key_back_color? Color # 标明-打开按键背景（回退至 hilited_key_back_color）
---@field hilited_on_key_text_color? Color # 标明-打开按键文字（回退至 hilited_key_text_color）
---@field hilited_on_key_symbol_color? Color # 标明-打开按键符号（回退至 hilited_key_symbol_color）
---@field preview_back_color? Color # 按键预览/弹出背景（回退至 key_back_color）
---@field preview_text_color? Color # 按键预览/弹出文字（回退至 key_text_color）
---@field hilited_preview_back_color? Color # 标明预览背景（回退至 hilited_key_back_color）
---@field hilited_preview_text_color? Color # 标明预览文字（回退至 hilited_key_text_color）
---@field popup_back_color? Color # 弹窗背景（回退至 key_back_color）
---@field popup_text_color? Color # 弹窗文字（回退至 key_text_color）
---@field hilited_popup_back_color? Color # 标明弹窗背景（回退至 hilited_key_back_color）
---@field hilited_popup_text_color? Color # 标明弹窗文字（回退至 hilited_key_text_color）
---@field shadow_color? Color # 阴影颜色（回退至 border_color）
---@field key_shadow_color? Color # 按键阴影颜色（回退至 shadow_color）
---@field root_background? Color # 全局/根背景（回退至 back_color）
---@field candidate_background? Color # 候选区背景（回退至 back_color）
---@field candidate_border_color? Color # 候选边框（回退至 border_color）
---@field keyboard_back_color? Color # 键盘背景色（回退至 border_color）
---@field keyboard_background? Color # 键盘背景（回退至 keyboard_back_color）
---@field liquid_keyboard_background? Color # 液态键盘背景（回退至 keyboard_back_color）
---@field liquid_keyboard_board? Color # 液态键盘边框（回退至 key_border_color）
---@field liquid_keyboard_divider_color? Color # 液态键盘分割线颜色（回退至 candidate_separator_color）
---@field text_back_color? Color # 编码区背景（回退至 back_color）
---@field long_text_color? Color # 长文本/剪贴板文字（回退至 key_text_color）
---@field long_text_back_color? Color # 长文本/剪贴板背景（回退至 key_back_color）
---@field clipboard_category_back_color? Color # 剪贴板分类标签背景（回退至 key_back_color）
---@field clipboard_category_selected_back_color? Color # 剪贴板选中标签背景（回退至 hilited_candidate_back_color）
---@field clipboard_category_selected_text_color? Color # 剪贴板选中标签文字（回退至 hilited_candidate_text_color）
---@field clipboard_entry_back_color? Color # 剪贴板条目背景（回退至 key_back_color）
---@field hilited_clipboard_entry_back_color? Color # 剪贴板选中条目背景（回退至 hilited_candidate_back_color）
---@field clipboard_checkbox_color? Color # 剪贴板复选框颜色（回退至 key_text_color）
---@field sidebar_back_color? Color # 侧栏背景（回退至 key_back_color）
---@field sidebar_hilited_back_color? Color # 侧栏高亮背景（回退至 hilited_key_back_color）
---@field sidebar_text_color? Color # 侧栏文字（回退至 key_text_color）
---@field sidebar_border_color? Color # 侧栏边框（回退至 key_border_color）
---@field sidebar_spacing_color? Color # 侧栏间距颜色（回退至 key_border_color）
---@field a_key_back_color? Color # a 键背景独立色（回退至 home_row_key_back_color）
---@field a_key_text_color? Color # a 键文字独立色（回退至 home_row_key_text_color）
---@field a_key_symbol_color? Color # a 键符号独立色（回退至 home_row_key_symbol_color）
---@field a_key_border_color? Color # a 键边框独立色（回退至 home_row_key_border_color）
---@field a_hilited_key_back_color? Color # a 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field a_hilited_key_text_color? Color # a 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field a_hilited_key_symbol_color? Color # a 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field b_key_back_color? Color # b 键背景独立色（回退至 bottom_row_key_back_color）
---@field b_key_text_color? Color # b 键文字独立色（回退至 bottom_row_key_text_color）
---@field b_key_symbol_color? Color # b 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field b_key_border_color? Color # b 键边框独立色（回退至 bottom_row_key_border_color）
---@field b_hilited_key_back_color? Color # b 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field b_hilited_key_text_color? Color # b 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field b_hilited_key_symbol_color? Color # b 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field c_key_back_color? Color # c 键背景独立色（回退至 bottom_row_key_back_color）
---@field c_key_text_color? Color # c 键文字独立色（回退至 bottom_row_key_text_color）
---@field c_key_symbol_color? Color # c 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field c_key_border_color? Color # c 键边框独立色（回退至 bottom_row_key_border_color）
---@field c_hilited_key_back_color? Color # c 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field c_hilited_key_text_color? Color # c 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field c_hilited_key_symbol_color? Color # c 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field d_key_back_color? Color # d 键背景独立色（回退至 home_row_key_back_color）
---@field d_key_text_color? Color # d 键文字独立色（回退至 home_row_key_text_color）
---@field d_key_symbol_color? Color # d 键符号独立色（回退至 home_row_key_symbol_color）
---@field d_key_border_color? Color # d 键边框独立色（回退至 home_row_key_border_color）
---@field d_hilited_key_back_color? Color # d 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field d_hilited_key_text_color? Color # d 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field d_hilited_key_symbol_color? Color # d 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field e_key_back_color? Color # e 键背景独立色（回退至 top_row_key_back_color）
---@field e_key_text_color? Color # e 键文字独立色（回退至 top_row_key_text_color）
---@field e_key_symbol_color? Color # e 键符号独立色（回退至 top_row_key_symbol_color）
---@field e_key_border_color? Color # e 键边框独立色（回退至 top_row_key_border_color）
---@field e_hilited_key_back_color? Color # e 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field e_hilited_key_text_color? Color # e 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field e_hilited_key_symbol_color? Color # e 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field f_key_back_color? Color # f 键背景独立色（回退至 home_row_key_back_color）
---@field f_key_text_color? Color # f 键文字独立色（回退至 home_row_key_text_color）
---@field f_key_symbol_color? Color # f 键符号独立色（回退至 home_row_key_symbol_color）
---@field f_key_border_color? Color # f 键边框独立色（回退至 home_row_key_border_color）
---@field f_hilited_key_back_color? Color # f 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field f_hilited_key_text_color? Color # f 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field f_hilited_key_symbol_color? Color # f 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field g_key_back_color? Color # g 键背景独立色（回退至 home_row_key_back_color）
---@field g_key_text_color? Color # g 键文字独立色（回退至 home_row_key_text_color）
---@field g_key_symbol_color? Color # g 键符号独立色（回退至 home_row_key_symbol_color）
---@field g_key_border_color? Color # g 键边框独立色（回退至 home_row_key_border_color）
---@field g_hilited_key_back_color? Color # g 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field g_hilited_key_text_color? Color # g 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field g_hilited_key_symbol_color? Color # g 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field h_key_back_color? Color # h 键背景独立色（回退至 home_row_key_back_color）
---@field h_key_text_color? Color # h 键文字独立色（回退至 home_row_key_text_color）
---@field h_key_symbol_color? Color # h 键符号独立色（回退至 home_row_key_symbol_color）
---@field h_key_border_color? Color # h 键边框独立色（回退至 home_row_key_border_color）
---@field h_hilited_key_back_color? Color # h 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field h_hilited_key_text_color? Color # h 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field h_hilited_key_symbol_color? Color # h 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field i_key_back_color? Color # i 键背景独立色（回退至 top_row_key_back_color）
---@field i_key_text_color? Color # i 键文字独立色（回退至 top_row_key_text_color）
---@field i_key_symbol_color? Color # i 键符号独立色（回退至 top_row_key_symbol_color）
---@field i_key_border_color? Color # i 键边框独立色（回退至 top_row_key_border_color）
---@field i_hilited_key_back_color? Color # i 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field i_hilited_key_text_color? Color # i 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field i_hilited_key_symbol_color? Color # i 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field j_key_back_color? Color # j 键背景独立色（回退至 home_row_key_back_color）
---@field j_key_text_color? Color # j 键文字独立色（回退至 home_row_key_text_color）
---@field j_key_symbol_color? Color # j 键符号独立色（回退至 home_row_key_symbol_color）
---@field j_key_border_color? Color # j 键边框独立色（回退至 home_row_key_border_color）
---@field j_hilited_key_back_color? Color # j 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field j_hilited_key_text_color? Color # j 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field j_hilited_key_symbol_color? Color # j 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field k_key_back_color? Color # k 键背景独立色（回退至 home_row_key_back_color）
---@field k_key_text_color? Color # k 键文字独立色（回退至 home_row_key_text_color）
---@field k_key_symbol_color? Color # k 键符号独立色（回退至 home_row_key_symbol_color）
---@field k_key_border_color? Color # k 键边框独立色（回退至 home_row_key_border_color）
---@field k_hilited_key_back_color? Color # k 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field k_hilited_key_text_color? Color # k 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field k_hilited_key_symbol_color? Color # k 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field l_key_back_color? Color # l 键背景独立色（回退至 home_row_key_back_color）
---@field l_key_text_color? Color # l 键文字独立色（回退至 home_row_key_text_color）
---@field l_key_symbol_color? Color # l 键符号独立色（回退至 home_row_key_symbol_color）
---@field l_key_border_color? Color # l 键边框独立色（回退至 home_row_key_border_color）
---@field l_hilited_key_back_color? Color # l 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field l_hilited_key_text_color? Color # l 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field l_hilited_key_symbol_color? Color # l 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field m_key_back_color? Color # m 键背景独立色（回退至 bottom_row_key_back_color）
---@field m_key_text_color? Color # m 键文字独立色（回退至 bottom_row_key_text_color）
---@field m_key_symbol_color? Color # m 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field m_key_border_color? Color # m 键边框独立色（回退至 bottom_row_key_border_color）
---@field m_hilited_key_back_color? Color # m 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field m_hilited_key_text_color? Color # m 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field m_hilited_key_symbol_color? Color # m 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field n_key_back_color? Color # n 键背景独立色（回退至 bottom_row_key_back_color）
---@field n_key_text_color? Color # n 键文字独立色（回退至 bottom_row_key_text_color）
---@field n_key_symbol_color? Color # n 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field n_key_border_color? Color # n 键边框独立色（回退至 bottom_row_key_border_color）
---@field n_hilited_key_back_color? Color # n 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field n_hilited_key_text_color? Color # n 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field n_hilited_key_symbol_color? Color # n 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field o_key_back_color? Color # o 键背景独立色（回退至 top_row_key_back_color）
---@field o_key_text_color? Color # o 键文字独立色（回退至 top_row_key_text_color）
---@field o_key_symbol_color? Color # o 键符号独立色（回退至 top_row_key_symbol_color）
---@field o_key_border_color? Color # o 键边框独立色（回退至 top_row_key_border_color）
---@field o_hilited_key_back_color? Color # o 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field o_hilited_key_text_color? Color # o 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field o_hilited_key_symbol_color? Color # o 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field p_key_back_color? Color # p 键背景独立色（回退至 top_row_key_back_color）
---@field p_key_text_color? Color # p 键文字独立色（回退至 top_row_key_text_color）
---@field p_key_symbol_color? Color # p 键符号独立色（回退至 top_row_key_symbol_color）
---@field p_key_border_color? Color # p 键边框独立色（回退至 top_row_key_border_color）
---@field p_hilited_key_back_color? Color # p 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field p_hilited_key_text_color? Color # p 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field p_hilited_key_symbol_color? Color # p 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field q_key_back_color? Color # q 键背景独立色（回退至 top_row_key_back_color）
---@field q_key_text_color? Color # q 键文字独立色（回退至 top_row_key_text_color）
---@field q_key_symbol_color? Color # q 键符号独立色（回退至 top_row_key_symbol_color）
---@field q_key_border_color? Color # q 键边框独立色（回退至 top_row_key_border_color）
---@field q_hilited_key_back_color? Color # q 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field q_hilited_key_text_color? Color # q 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field q_hilited_key_symbol_color? Color # q 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field r_key_back_color? Color # r 键背景独立色（回退至 top_row_key_back_color）
---@field r_key_text_color? Color # r 键文字独立色（回退至 top_row_key_text_color）
---@field r_key_symbol_color? Color # r 键符号独立色（回退至 top_row_key_symbol_color）
---@field r_key_border_color? Color # r 键边框独立色（回退至 top_row_key_border_color）
---@field r_hilited_key_back_color? Color # r 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field r_hilited_key_text_color? Color # r 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field r_hilited_key_symbol_color? Color # r 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field s_key_back_color? Color # s 键背景独立色（回退至 home_row_key_back_color）
---@field s_key_text_color? Color # s 键文字独立色（回退至 home_row_key_text_color）
---@field s_key_symbol_color? Color # s 键符号独立色（回退至 home_row_key_symbol_color）
---@field s_key_border_color? Color # s 键边框独立色（回退至 home_row_key_border_color）
---@field s_hilited_key_back_color? Color # s 键高亮背景独立色（回退至 home_row_hilited_key_back_color）
---@field s_hilited_key_text_color? Color # s 键高亮文字独立色（回退至 home_row_hilited_key_text_color）
---@field s_hilited_key_symbol_color? Color # s 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color）
---@field t_key_back_color? Color # t 键背景独立色（回退至 top_row_key_back_color）
---@field t_key_text_color? Color # t 键文字独立色（回退至 top_row_key_text_color）
---@field t_key_symbol_color? Color # t 键符号独立色（回退至 top_row_key_symbol_color）
---@field t_key_border_color? Color # t 键边框独立色（回退至 top_row_key_border_color）
---@field t_hilited_key_back_color? Color # t 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field t_hilited_key_text_color? Color # t 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field t_hilited_key_symbol_color? Color # t 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field u_key_back_color? Color # u 键背景独立色（回退至 top_row_key_back_color）
---@field u_key_text_color? Color # u 键文字独立色（回退至 top_row_key_text_color）
---@field u_key_symbol_color? Color # u 键符号独立色（回退至 top_row_key_symbol_color）
---@field u_key_border_color? Color # u 键边框独立色（回退至 top_row_key_border_color）
---@field u_hilited_key_back_color? Color # u 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field u_hilited_key_text_color? Color # u 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field u_hilited_key_symbol_color? Color # u 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field v_key_back_color? Color # v 键背景独立色（回退至 bottom_row_key_back_color）
---@field v_key_text_color? Color # v 键文字独立色（回退至 bottom_row_key_text_color）
---@field v_key_symbol_color? Color # v 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field v_key_border_color? Color # v 键边框独立色（回退至 bottom_row_key_border_color）
---@field v_hilited_key_back_color? Color # v 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field v_hilited_key_text_color? Color # v 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field v_hilited_key_symbol_color? Color # v 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field w_key_back_color? Color # w 键背景独立色（回退至 top_row_key_back_color）
---@field w_key_text_color? Color # w 键文字独立色（回退至 top_row_key_text_color）
---@field w_key_symbol_color? Color # w 键符号独立色（回退至 top_row_key_symbol_color）
---@field w_key_border_color? Color # w 键边框独立色（回退至 top_row_key_border_color）
---@field w_hilited_key_back_color? Color # w 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field w_hilited_key_text_color? Color # w 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field w_hilited_key_symbol_color? Color # w 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field x_key_back_color? Color # x 键背景独立色（回退至 bottom_row_key_back_color）
---@field x_key_text_color? Color # x 键文字独立色（回退至 bottom_row_key_text_color）
---@field x_key_symbol_color? Color # x 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field x_key_border_color? Color # x 键边框独立色（回退至 bottom_row_key_border_color）
---@field x_hilited_key_back_color? Color # x 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field x_hilited_key_text_color? Color # x 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field x_hilited_key_symbol_color? Color # x 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field y_key_back_color? Color # y 键背景独立色（回退至 top_row_key_back_color）
---@field y_key_text_color? Color # y 键文字独立色（回退至 top_row_key_text_color）
---@field y_key_symbol_color? Color # y 键符号独立色（回退至 top_row_key_symbol_color）
---@field y_key_border_color? Color # y 键边框独立色（回退至 top_row_key_border_color）
---@field y_hilited_key_back_color? Color # y 键高亮背景独立色（回退至 top_row_hilited_key_back_color）
---@field y_hilited_key_text_color? Color # y 键高亮文字独立色（回退至 top_row_hilited_key_text_color）
---@field y_hilited_key_symbol_color? Color # y 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color）
---@field z_key_back_color? Color # z 键背景独立色（回退至 bottom_row_key_back_color）
---@field z_key_text_color? Color # z 键文字独立色（回退至 bottom_row_key_text_color）
---@field z_key_symbol_color? Color # z 键符号独立色（回退至 bottom_row_key_symbol_color）
---@field z_key_border_color? Color # z 键边框独立色（回退至 bottom_row_key_border_color）
---@field z_hilited_key_back_color? Color # z 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color）
---@field z_hilited_key_text_color? Color # z 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color）
---@field z_hilited_key_symbol_color? Color # z 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color）
---@field num0_key_back_color? Color # num0 键背景独立色（回退至 num_row_key_back_color）
---@field num0_key_text_color? Color # num0 键文字独立色（回退至 num_row_key_text_color）
---@field num0_key_symbol_color? Color # num0 键符号独立色（回退至 num_row_key_symbol_color）
---@field num0_key_border_color? Color # num0 键边框独立色（回退至 num_row_key_border_color）
---@field num0_hilited_key_back_color? Color # num0 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num0_hilited_key_text_color? Color # num0 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num0_hilited_key_symbol_color? Color # num0 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num1_key_back_color? Color # num1 键背景独立色（回退至 num_row_key_back_color）
---@field num1_key_text_color? Color # num1 键文字独立色（回退至 num_row_key_text_color）
---@field num1_key_symbol_color? Color # num1 键符号独立色（回退至 num_row_key_symbol_color）
---@field num1_key_border_color? Color # num1 键边框独立色（回退至 num_row_key_border_color）
---@field num1_hilited_key_back_color? Color # num1 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num1_hilited_key_text_color? Color # num1 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num1_hilited_key_symbol_color? Color # num1 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num2_key_back_color? Color # num2 键背景独立色（回退至 num_row_key_back_color）
---@field num2_key_text_color? Color # num2 键文字独立色（回退至 num_row_key_text_color）
---@field num2_key_symbol_color? Color # num2 键符号独立色（回退至 num_row_key_symbol_color）
---@field num2_key_border_color? Color # num2 键边框独立色（回退至 num_row_key_border_color）
---@field num2_hilited_key_back_color? Color # num2 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num2_hilited_key_text_color? Color # num2 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num2_hilited_key_symbol_color? Color # num2 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num3_key_back_color? Color # num3 键背景独立色（回退至 num_row_key_back_color）
---@field num3_key_text_color? Color # num3 键文字独立色（回退至 num_row_key_text_color）
---@field num3_key_symbol_color? Color # num3 键符号独立色（回退至 num_row_key_symbol_color）
---@field num3_key_border_color? Color # num3 键边框独立色（回退至 num_row_key_border_color）
---@field num3_hilited_key_back_color? Color # num3 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num3_hilited_key_text_color? Color # num3 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num3_hilited_key_symbol_color? Color # num3 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num4_key_back_color? Color # num4 键背景独立色（回退至 num_row_key_back_color）
---@field num4_key_text_color? Color # num4 键文字独立色（回退至 num_row_key_text_color）
---@field num4_key_symbol_color? Color # num4 键符号独立色（回退至 num_row_key_symbol_color）
---@field num4_key_border_color? Color # num4 键边框独立色（回退至 num_row_key_border_color）
---@field num4_hilited_key_back_color? Color # num4 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num4_hilited_key_text_color? Color # num4 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num4_hilited_key_symbol_color? Color # num4 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num5_key_back_color? Color # num5 键背景独立色（回退至 num_row_key_back_color）
---@field num5_key_text_color? Color # num5 键文字独立色（回退至 num_row_key_text_color）
---@field num5_key_symbol_color? Color # num5 键符号独立色（回退至 num_row_key_symbol_color）
---@field num5_key_border_color? Color # num5 键边框独立色（回退至 num_row_key_border_color）
---@field num5_hilited_key_back_color? Color # num5 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num5_hilited_key_text_color? Color # num5 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num5_hilited_key_symbol_color? Color # num5 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num6_key_back_color? Color # num6 键背景独立色（回退至 num_row_key_back_color）
---@field num6_key_text_color? Color # num6 键文字独立色（回退至 num_row_key_text_color）
---@field num6_key_symbol_color? Color # num6 键符号独立色（回退至 num_row_key_symbol_color）
---@field num6_key_border_color? Color # num6 键边框独立色（回退至 num_row_key_border_color）
---@field num6_hilited_key_back_color? Color # num6 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num6_hilited_key_text_color? Color # num6 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num6_hilited_key_symbol_color? Color # num6 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num7_key_back_color? Color # num7 键背景独立色（回退至 num_row_key_back_color）
---@field num7_key_text_color? Color # num7 键文字独立色（回退至 num_row_key_text_color）
---@field num7_key_symbol_color? Color # num7 键符号独立色（回退至 num_row_key_symbol_color）
---@field num7_key_border_color? Color # num7 键边框独立色（回退至 num_row_key_border_color）
---@field num7_hilited_key_back_color? Color # num7 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num7_hilited_key_text_color? Color # num7 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num7_hilited_key_symbol_color? Color # num7 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num8_key_back_color? Color # num8 键背景独立色（回退至 num_row_key_back_color）
---@field num8_key_text_color? Color # num8 键文字独立色（回退至 num_row_key_text_color）
---@field num8_key_symbol_color? Color # num8 键符号独立色（回退至 num_row_key_symbol_color）
---@field num8_key_border_color? Color # num8 键边框独立色（回退至 num_row_key_border_color）
---@field num8_hilited_key_back_color? Color # num8 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num8_hilited_key_text_color? Color # num8 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num8_hilited_key_symbol_color? Color # num8 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field num9_key_back_color? Color # num9 键背景独立色（回退至 num_row_key_back_color）
---@field num9_key_text_color? Color # num9 键文字独立色（回退至 num_row_key_text_color）
---@field num9_key_symbol_color? Color # num9 键符号独立色（回退至 num_row_key_symbol_color）
---@field num9_key_border_color? Color # num9 键边框独立色（回退至 num_row_key_border_color）
---@field num9_hilited_key_back_color? Color # num9 键高亮背景独立色（回退至 num_row_hilited_key_back_color）
---@field num9_hilited_key_text_color? Color # num9 键高亮文字独立色（回退至 num_row_hilited_key_text_color）
---@field num9_hilited_key_symbol_color? Color # num9 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color）
---@field kp0_key_back_color? Color # kp0 键背景独立色（回退至 mainkey_key_back_color）
---@field kp0_key_text_color? Color # kp0 键文字独立色（回退至 mainkey_key_text_color）
---@field kp0_key_symbol_color? Color # kp0 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp0_key_border_color? Color # kp0 键边框独立色（回退至 mainkey_key_border_color）
---@field kp0_hilited_key_back_color? Color # kp0 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp0_hilited_key_text_color? Color # kp0 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp0_hilited_key_symbol_color? Color # kp0 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp1_key_back_color? Color # kp1 键背景独立色（回退至 mainkey_key_back_color）
---@field kp1_key_text_color? Color # kp1 键文字独立色（回退至 mainkey_key_text_color）
---@field kp1_key_symbol_color? Color # kp1 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp1_key_border_color? Color # kp1 键边框独立色（回退至 mainkey_key_border_color）
---@field kp1_hilited_key_back_color? Color # kp1 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp1_hilited_key_text_color? Color # kp1 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp1_hilited_key_symbol_color? Color # kp1 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp2_key_back_color? Color # kp2 键背景独立色（回退至 mainkey_key_back_color）
---@field kp2_key_text_color? Color # kp2 键文字独立色（回退至 mainkey_key_text_color）
---@field kp2_key_symbol_color? Color # kp2 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp2_key_border_color? Color # kp2 键边框独立色（回退至 mainkey_key_border_color）
---@field kp2_hilited_key_back_color? Color # kp2 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp2_hilited_key_text_color? Color # kp2 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp2_hilited_key_symbol_color? Color # kp2 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp3_key_back_color? Color # kp3 键背景独立色（回退至 mainkey_key_back_color）
---@field kp3_key_text_color? Color # kp3 键文字独立色（回退至 mainkey_key_text_color）
---@field kp3_key_symbol_color? Color # kp3 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp3_key_border_color? Color # kp3 键边框独立色（回退至 mainkey_key_border_color）
---@field kp3_hilited_key_back_color? Color # kp3 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp3_hilited_key_text_color? Color # kp3 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp3_hilited_key_symbol_color? Color # kp3 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp4_key_back_color? Color # kp4 键背景独立色（回退至 mainkey_key_back_color）
---@field kp4_key_text_color? Color # kp4 键文字独立色（回退至 mainkey_key_text_color）
---@field kp4_key_symbol_color? Color # kp4 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp4_key_border_color? Color # kp4 键边框独立色（回退至 mainkey_key_border_color）
---@field kp4_hilited_key_back_color? Color # kp4 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp4_hilited_key_text_color? Color # kp4 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp4_hilited_key_symbol_color? Color # kp4 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp5_key_back_color? Color # kp5 键背景独立色（回退至 mainkey_key_back_color）
---@field kp5_key_text_color? Color # kp5 键文字独立色（回退至 mainkey_key_text_color）
---@field kp5_key_symbol_color? Color # kp5 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp5_key_border_color? Color # kp5 键边框独立色（回退至 mainkey_key_border_color）
---@field kp5_hilited_key_back_color? Color # kp5 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp5_hilited_key_text_color? Color # kp5 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp5_hilited_key_symbol_color? Color # kp5 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp6_key_back_color? Color # kp6 键背景独立色（回退至 mainkey_key_back_color）
---@field kp6_key_text_color? Color # kp6 键文字独立色（回退至 mainkey_key_text_color）
---@field kp6_key_symbol_color? Color # kp6 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp6_key_border_color? Color # kp6 键边框独立色（回退至 mainkey_key_border_color）
---@field kp6_hilited_key_back_color? Color # kp6 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp6_hilited_key_text_color? Color # kp6 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp6_hilited_key_symbol_color? Color # kp6 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp7_key_back_color? Color # kp7 键背景独立色（回退至 mainkey_key_back_color）
---@field kp7_key_text_color? Color # kp7 键文字独立色（回退至 mainkey_key_text_color）
---@field kp7_key_symbol_color? Color # kp7 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp7_key_border_color? Color # kp7 键边框独立色（回退至 mainkey_key_border_color）
---@field kp7_hilited_key_back_color? Color # kp7 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp7_hilited_key_text_color? Color # kp7 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp7_hilited_key_symbol_color? Color # kp7 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp8_key_back_color? Color # kp8 键背景独立色（回退至 mainkey_key_back_color）
---@field kp8_key_text_color? Color # kp8 键文字独立色（回退至 mainkey_key_text_color）
---@field kp8_key_symbol_color? Color # kp8 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp8_key_border_color? Color # kp8 键边框独立色（回退至 mainkey_key_border_color）
---@field kp8_hilited_key_back_color? Color # kp8 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp8_hilited_key_text_color? Color # kp8 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp8_hilited_key_symbol_color? Color # kp8 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field kp9_key_back_color? Color # kp9 键背景独立色（回退至 mainkey_key_back_color）
---@field kp9_key_text_color? Color # kp9 键文字独立色（回退至 mainkey_key_text_color）
---@field kp9_key_symbol_color? Color # kp9 键符号独立色（回退至 mainkey_key_symbol_color）
---@field kp9_key_border_color? Color # kp9 键边框独立色（回退至 mainkey_key_border_color）
---@field kp9_hilited_key_back_color? Color # kp9 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field kp9_hilited_key_text_color? Color # kp9 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field kp9_hilited_key_symbol_color? Color # kp9 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field func_key_back_color? Color # func 键背景独立色（回退至 key_back_color）
---@field func_key_text_color? Color # func 键文字独立色（回退至 key_text_color）
---@field func_key_symbol_color? Color # func 键符号独立色（回退至 key_symbol_color）
---@field func_key_border_color? Color # func 键边框独立色（回退至 key_border_color）
---@field func_hilited_key_back_color? Color # func 键高亮背景独立色（回退至 hilited_key_back_color）
---@field func_hilited_key_text_color? Color # func 键高亮文字独立色（回退至 hilited_key_text_color）
---@field func_hilited_key_symbol_color? Color # func 键高亮符号独立色（回退至 hilited_key_symbol_color）
---@field shift_key_back_color? Color # shift 键背景独立色（回退至 func_key_back_color）
---@field shift_key_text_color? Color # shift 键文字独立色（回退至 func_key_text_color）
---@field shift_key_symbol_color? Color # shift 键符号独立色（回退至 func_key_symbol_color）
---@field shift_key_border_color? Color # shift 键边框独立色（回退至 func_key_border_color）
---@field shift_hilited_key_back_color? Color # shift 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field shift_hilited_key_text_color? Color # shift 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field shift_hilited_key_symbol_color? Color # shift 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field backspace_key_back_color? Color # backspace 键背景独立色（回退至 func_key_back_color）
---@field backspace_key_text_color? Color # backspace 键文字独立色（回退至 func_key_text_color）
---@field backspace_key_symbol_color? Color # backspace 键符号独立色（回退至 func_key_symbol_color）
---@field backspace_key_border_color? Color # backspace 键边框独立色（回退至 func_key_border_color）
---@field backspace_hilited_key_back_color? Color # backspace 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field backspace_hilited_key_text_color? Color # backspace 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field backspace_hilited_key_symbol_color? Color # backspace 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field num_key_back_color? Color # num 键背景独立色（回退至 func_key_back_color）
---@field num_key_text_color? Color # num 键文字独立色（回退至 func_key_text_color）
---@field num_key_symbol_color? Color # num 键符号独立色（回退至 func_key_symbol_color）
---@field num_key_border_color? Color # num 键边框独立色（回退至 func_key_border_color）
---@field num_hilited_key_back_color? Color # num 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field num_hilited_key_text_color? Color # num 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field num_hilited_key_symbol_color? Color # num 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field delete_key_back_color? Color # delete 键背景独立色（回退至 func_key_back_color）
---@field delete_key_text_color? Color # delete 键文字独立色（回退至 func_key_text_color）
---@field delete_key_symbol_color? Color # delete 键符号独立色（回退至 func_key_symbol_color）
---@field delete_key_border_color? Color # delete 键边框独立色（回退至 func_key_border_color）
---@field delete_hilited_key_back_color? Color # delete 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field delete_hilited_key_text_color? Color # delete 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field delete_hilited_key_symbol_color? Color # delete 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field comma_key_back_color? Color # comma 键背景独立色（回退至 func_key_back_color）
---@field comma_key_text_color? Color # comma 键文字独立色（回退至 func_key_text_color）
---@field comma_key_symbol_color? Color # comma 键符号独立色（回退至 func_key_symbol_color）
---@field comma_key_border_color? Color # comma 键边框独立色（回退至 func_key_border_color）
---@field comma_hilited_key_back_color? Color # comma 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field comma_hilited_key_text_color? Color # comma 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field comma_hilited_key_symbol_color? Color # comma 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field period_key_back_color? Color # period 键背景独立色（回退至 func_key_back_color）
---@field period_key_text_color? Color # period 键文字独立色（回退至 func_key_text_color）
---@field period_key_symbol_color? Color # period 键符号独立色（回退至 func_key_symbol_color）
---@field period_key_border_color? Color # period 键边框独立色（回退至 func_key_border_color）
---@field period_hilited_key_back_color? Color # period 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field period_hilited_key_text_color? Color # period 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field period_hilited_key_symbol_color? Color # period 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field slash_key_back_color? Color # slash 键背景独立色（回退至 func_key_back_color）
---@field slash_key_text_color? Color # slash 键文字独立色（回退至 func_key_text_color）
---@field slash_key_symbol_color? Color # slash 键符号独立色（回退至 func_key_symbol_color）
---@field slash_key_border_color? Color # slash 键边框独立色（回退至 func_key_border_color）
---@field slash_hilited_key_back_color? Color # slash 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field slash_hilited_key_text_color? Color # slash 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field slash_hilited_key_symbol_color? Color # slash 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field semicolon_key_back_color? Color # semicolon 键背景独立色（回退至 func_key_back_color）
---@field semicolon_key_text_color? Color # semicolon 键文字独立色（回退至 func_key_text_color）
---@field semicolon_key_symbol_color? Color # semicolon 键符号独立色（回退至 func_key_symbol_color）
---@field semicolon_key_border_color? Color # semicolon 键边框独立色（回退至 func_key_border_color）
---@field semicolon_hilited_key_back_color? Color # semicolon 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field semicolon_hilited_key_text_color? Color # semicolon 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field semicolon_hilited_key_symbol_color? Color # semicolon 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field ctrl_key_back_color? Color # ctrl 键背景独立色（回退至 func_key_back_color）
---@field ctrl_key_text_color? Color # ctrl 键文字独立色（回退至 func_key_text_color）
---@field ctrl_key_symbol_color? Color # ctrl 键符号独立色（回退至 func_key_symbol_color）
---@field ctrl_key_border_color? Color # ctrl 键边框独立色（回退至 func_key_border_color）
---@field ctrl_hilited_key_back_color? Color # ctrl 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field ctrl_hilited_key_text_color? Color # ctrl 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field ctrl_hilited_key_symbol_color? Color # ctrl 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field alt_key_back_color? Color # alt 键背景独立色（回退至 func_key_back_color）
---@field alt_key_text_color? Color # alt 键文字独立色（回退至 func_key_text_color）
---@field alt_key_symbol_color? Color # alt 键符号独立色（回退至 func_key_symbol_color）
---@field alt_key_border_color? Color # alt 键边框独立色（回退至 func_key_border_color）
---@field alt_hilited_key_back_color? Color # alt 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field alt_hilited_key_text_color? Color # alt 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field alt_hilited_key_symbol_color? Color # alt 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field enter_key_back_color? Color # enter 键背景独立色（回退至 func_key_back_color）
---@field enter_key_text_color? Color # enter 键文字独立色（回退至 func_key_text_color）
---@field enter_key_symbol_color? Color # enter 键符号独立色（回退至 func_key_symbol_color）
---@field enter_key_border_color? Color # enter 键边框独立色（回退至 func_key_border_color）
---@field enter_hilited_key_back_color? Color # enter 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field enter_hilited_key_text_color? Color # enter 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field enter_hilited_key_symbol_color? Color # enter 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field space_key_back_color? Color # space 键背景独立色（回退至 key_back_color）
---@field space_key_text_color? Color # space 键文字独立色（回退至 key_text_color）
---@field space_key_symbol_color? Color # space 键符号独立色（回退至 key_symbol_color）
---@field space_key_border_color? Color # space 键边框独立色（回退至 key_border_color）
---@field space_hilited_key_back_color? Color # space 键高亮背景独立色（回退至 hilited_key_back_color）
---@field space_hilited_key_text_color? Color # space 键高亮文字独立色（回退至 hilited_key_text_color）
---@field space_hilited_key_symbol_color? Color # space 键高亮符号独立色（回退至 hilited_key_symbol_color）
---@field switch_key_back_color? Color # switch 键背景独立色（回退至 func_key_back_color）
---@field switch_key_text_color? Color # switch 键文字独立色（回退至 func_key_text_color）
---@field switch_key_symbol_color? Color # switch 键符号独立色（回退至 func_key_symbol_color）
---@field switch_key_border_color? Color # switch 键边框独立色（回退至 func_key_border_color）
---@field switch_hilited_key_back_color? Color # switch 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field switch_hilited_key_text_color? Color # switch 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field switch_hilited_key_symbol_color? Color # switch 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field tab_key_back_color? Color # tab 键背景独立色（回退至 func_key_back_color）
---@field tab_key_text_color? Color # tab 键文字独立色（回退至 func_key_text_color）
---@field tab_key_symbol_color? Color # tab 键符号独立色（回退至 func_key_symbol_color）
---@field tab_key_border_color? Color # tab 键边框独立色（回退至 func_key_border_color）
---@field tab_hilited_key_back_color? Color # tab 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field tab_hilited_key_text_color? Color # tab 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field tab_hilited_key_symbol_color? Color # tab 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field capslock_key_back_color? Color # capslock 键背景独立色（回退至 func_key_back_color）
---@field capslock_key_text_color? Color # capslock 键文字独立色（回退至 func_key_text_color）
---@field capslock_key_symbol_color? Color # capslock 键符号独立色（回退至 func_key_symbol_color）
---@field capslock_key_border_color? Color # capslock 键边框独立色（回退至 func_key_border_color）
---@field capslock_hilited_key_back_color? Color # capslock 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field capslock_hilited_key_text_color? Color # capslock 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field capslock_hilited_key_symbol_color? Color # capslock 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field escape_key_back_color? Color # escape 键背景独立色（回退至 func_key_back_color）
---@field escape_key_text_color? Color # escape 键文字独立色（回退至 func_key_text_color）
---@field escape_key_symbol_color? Color # escape 键符号独立色（回退至 func_key_symbol_color）
---@field escape_key_border_color? Color # escape 键边框独立色（回退至 func_key_border_color）
---@field escape_hilited_key_back_color? Color # escape 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field escape_hilited_key_text_color? Color # escape 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field escape_hilited_key_symbol_color? Color # escape 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field clear_key_back_color? Color # clear 键背景独立色（回退至 func_key_back_color）
---@field clear_key_text_color? Color # clear 键文字独立色（回退至 func_key_text_color）
---@field clear_key_symbol_color? Color # clear 键符号独立色（回退至 func_key_symbol_color）
---@field clear_key_border_color? Color # clear 键边框独立色（回退至 func_key_border_color）
---@field clear_hilited_key_back_color? Color # clear 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field clear_hilited_key_text_color? Color # clear 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field clear_hilited_key_symbol_color? Color # clear 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field up_key_back_color? Color # up 键背景独立色（回退至 func_key_back_color）
---@field up_key_text_color? Color # up 键文字独立色（回退至 func_key_text_color）
---@field up_key_symbol_color? Color # up 键符号独立色（回退至 func_key_symbol_color）
---@field up_key_border_color? Color # up 键边框独立色（回退至 func_key_border_color）
---@field up_hilited_key_back_color? Color # up 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field up_hilited_key_text_color? Color # up 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field up_hilited_key_symbol_color? Color # up 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field down_key_back_color? Color # down 键背景独立色（回退至 func_key_back_color）
---@field down_key_text_color? Color # down 键文字独立色（回退至 func_key_text_color）
---@field down_key_symbol_color? Color # down 键符号独立色（回退至 func_key_symbol_color）
---@field down_key_border_color? Color # down 键边框独立色（回退至 func_key_border_color）
---@field down_hilited_key_back_color? Color # down 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field down_hilited_key_text_color? Color # down 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field down_hilited_key_symbol_color? Color # down 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field left_key_back_color? Color # left 键背景独立色（回退至 func_key_back_color）
---@field left_key_text_color? Color # left 键文字独立色（回退至 func_key_text_color）
---@field left_key_symbol_color? Color # left 键符号独立色（回退至 func_key_symbol_color）
---@field left_key_border_color? Color # left 键边框独立色（回退至 func_key_border_color）
---@field left_hilited_key_back_color? Color # left 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field left_hilited_key_text_color? Color # left 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field left_hilited_key_symbol_color? Color # left 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field right_key_back_color? Color # right 键背景独立色（回退至 func_key_back_color）
---@field right_key_text_color? Color # right 键文字独立色（回退至 func_key_text_color）
---@field right_key_symbol_color? Color # right 键符号独立色（回退至 func_key_symbol_color）
---@field right_key_border_color? Color # right 键边框独立色（回退至 func_key_border_color）
---@field right_hilited_key_back_color? Color # right 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field right_hilited_key_text_color? Color # right 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field right_hilited_key_symbol_color? Color # right 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field lookup_key_back_color? Color # lookup 键背景独立色（回退至 func_key_back_color）
---@field lookup_key_text_color? Color # lookup 键文字独立色（回退至 func_key_text_color）
---@field lookup_key_symbol_color? Color # lookup 键符号独立色（回退至 func_key_symbol_color）
---@field lookup_key_border_color? Color # lookup 键边框独立色（回退至 func_key_border_color）
---@field lookup_hilited_key_back_color? Color # lookup 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field lookup_hilited_key_text_color? Color # lookup 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field lookup_hilited_key_symbol_color? Color # lookup 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field num_row_key_back_color? Color # num_row 键背景独立色（回退至 func_key_back_color）
---@field num_row_key_text_color? Color # num_row 键文字独立色（回退至 func_key_text_color）
---@field num_row_key_symbol_color? Color # num_row 键符号独立色（回退至 func_key_symbol_color）
---@field num_row_key_border_color? Color # num_row 键边框独立色（回退至 func_key_border_color）
---@field num_row_hilited_key_back_color? Color # num_row 键高亮背景独立色（回退至 func_hilited_key_back_color）
---@field num_row_hilited_key_text_color? Color # num_row 键高亮文字独立色（回退至 func_hilited_key_text_color）
---@field num_row_hilited_key_symbol_color? Color # num_row 键高亮符号独立色（回退至 func_hilited_key_symbol_color）
---@field top_row_key_back_color? Color # top_row 键背景独立色（回退至 mainkey_key_back_color）
---@field top_row_key_text_color? Color # top_row 键文字独立色（回退至 mainkey_key_text_color）
---@field top_row_key_symbol_color? Color # top_row 键符号独立色（回退至 mainkey_key_symbol_color）
---@field top_row_key_border_color? Color # top_row 键边框独立色（回退至 mainkey_key_border_color）
---@field top_row_hilited_key_back_color? Color # top_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field top_row_hilited_key_text_color? Color # top_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field top_row_hilited_key_symbol_color? Color # top_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field home_row_key_back_color? Color # home_row 键背景独立色（回退至 mainkey_key_back_color）
---@field home_row_key_text_color? Color # home_row 键文字独立色（回退至 mainkey_key_text_color）
---@field home_row_key_symbol_color? Color # home_row 键符号独立色（回退至 mainkey_key_symbol_color）
---@field home_row_key_border_color? Color # home_row 键边框独立色（回退至 mainkey_key_border_color）
---@field home_row_hilited_key_back_color? Color # home_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field home_row_hilited_key_text_color? Color # home_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field home_row_hilited_key_symbol_color? Color # home_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field bottom_row_key_back_color? Color # bottom_row 键背景独立色（回退至 mainkey_key_back_color）
---@field bottom_row_key_text_color? Color # bottom_row 键文字独立色（回退至 mainkey_key_text_color）
---@field bottom_row_key_symbol_color? Color # bottom_row 键符号独立色（回退至 mainkey_key_symbol_color）
---@field bottom_row_key_border_color? Color # bottom_row 键边框独立色（回退至 mainkey_key_border_color）
---@field bottom_row_hilited_key_back_color? Color # bottom_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color）
---@field bottom_row_hilited_key_text_color? Color # bottom_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color）
---@field bottom_row_hilited_key_symbol_color? Color # bottom_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color）
---@field mainkey_key_back_color? Color # mainkey 键背景独立色（回退至 key_back_color）
---@field mainkey_key_text_color? Color # mainkey 键文字独立色（回退至 key_text_color）
---@field mainkey_key_symbol_color? Color # mainkey 键符号独立色（回退至 key_symbol_color）
---@field mainkey_key_border_color? Color # mainkey 键边框独立色（回退至 key_border_color）
---@field mainkey_hilited_key_back_color? Color # mainkey 键高亮背景独立色（回退至 hilited_key_back_color）
---@field mainkey_hilited_key_text_color? Color # mainkey 键高亮文字独立色（回退至 hilited_key_text_color）
---@field mainkey_hilited_key_symbol_color? Color # mainkey 键高亮符号独立色（回退至 hilited_key_symbol_color）

---@class Theme
--- 主题根表
---@field name? string # 主题名称
---@field version? string # 主题版本
---@field author? string # 主题作者
---@field extends? string|string[] # 继承的父主题 id，可为字符串或字符串列表
---@field layout_package? string # 默认布局包 id；为空时使用主题 id
---@field style? GeneralStyle # 全局样式
---@field liquid_keyboard? LiquidKeyboard # 液态键盘配置
---@field preset_color_schemes? ColorScheme[] # 配色方案列表
---@field palettes? Palettes # 调色板表：palette 名 → 颜色 token → 颜色值
---@field appearance? Appearance # 默认亮/暗配色方案
---@field key_styles? table<string, KeyStyle> # 按键颜色样式角色
---@field tool_bar? ToolBar # 工具栏
---@field candidates_tool? CandidatesTool # 候选工具栏

---@class LayoutPackage
--- 键盘布局包根表
---@field name? string # 布局包名称
---@field version? string # 布局包版本
---@field author? string # 布局包作者
---@field keyboards table<string, TextKeyboard> # 键盘布局映射表

---@class KeyPreset
--- 工具栏或候选菜单预设按键
---@field id string # 预设按键唯一 id
---@field name? string # 界面显示名称
---@field group? string # 预设分组
---@field action string|ActionSpec # 按键动作
---@field long_press_action? string|ActionSpec # 长按动作
---@field icon? string # 前景图标或文本样式
---@field option_icons? string[] # 双态按钮图标
---@field label? string # 候选菜单显示文本

---@class KeyList
--- 布局按键列表（独立于键盘布局）
---@field toolbar? KeyPreset[] # 顶部工具栏预设按键
---@field candidate_bar? KeyPreset[] # 候选工具栏预设按键
---@field candidate_popup? KeyPreset[] # 候选长按菜单预设

---@class Appearance
--- 主题默认亮/暗配色方案 id
---@field light? string # 亮色模式配色方案 id
---@field dark? string # 暗色模式配色方案 id

---@class ColorScheme
--- 配色方案
---@field id string # 配色方案唯一 id
---@field name? string # 显示名称
---@field appearance? ""|"light"|"dark" # 外观类型：light 或 dark
---@field pair? string # 配对的亮/暗配色方案 id
---@field palette? string # 引用的调色板名
---@field colors? SchemeColors # 语义颜色角色映射

---@class KeyStyle
--- 按键颜色样式角色
---@field extends? string # 继承的按键样式名
---@field back? string # 普通背景色角色
---@field text? string # 普通文字颜色角色
---@field symbol? string # 普通符号颜色角色
---@field border? string # 边框颜色角色
---@field pressed_back? string # 按下背景色角色
---@field pressed_text? string # 按下文字颜色角色
---@field pressed_symbol? string # 按下符号颜色角色
---@field off_back? string # 关闭状态背景色角色
---@field off_text? string # 关闭状态文字颜色角色
---@field off_symbol? string # 关闭状态符号颜色角色
---@field on_back? string # 开启状态背景色角色
---@field on_text? string # 开启状态文字颜色角色
---@field on_symbol? string # 开启状态符号颜色角色

---@class OffsetPoint
--- 二维偏移
---@field x? number # 水平偏移
---@field y? number # 垂直偏移

---@class KeyOffsets
--- 按键各元素偏移
---@field text? OffsetPoint # 按键文字偏移
---@field symbol? OffsetPoint # 按键符号偏移
---@field hint? OffsetPoint # 按键助记偏移
---@field press? OffsetPoint # 按下状态偏移

---@class StyleRoundCorner
--- 全局圆角（只允许 all）
---@field all? number # 四角统一圆角半径

---@class KeyboardRoundCorner
--- 键盘级圆角（只允许 all）
---@field all? number # 四角统一圆角半径（-1 继承全局）

---@class KeyRoundCorner
--- 按键圆角
---@field all? number # 四角统一圆角半径（-1 继承）
---@field top_left? number # 左上角圆角
---@field top_right? number # 右上角圆角
---@field bottom_left? number # 左下角圆角
---@field bottom_right? number # 右下角圆角

---@class StyleShadow
--- 全局阴影
---@field radius? number # 阴影模糊半径
---@field direction? string|string[] # 阴影方向列表：left/right/up/down

---@class KeyboardShadow
--- 键盘级阴影
---@field radius? number # 阴影模糊半径（-1 继承）
---@field direction? string|string[] # 阴影方向列表（缺省继承）

---@class KeyShadow
--- 按键阴影
---@field radius? number # 阴影模糊半径（-1 继承）
---@field direction? string|string[] # 阴影方向列表（缺省继承）

---@class StyleFonts
--- 全局字号
---@field key? number # 按键文字字号
---@field key_long? number # 长文字按键字号
---@field label? number # 标签字号
---@field symbol? number # 符号字号
---@field hint? number # 助记字号
---@field candidate? number # 候选词字号
---@field candidate_label? number # 候选序号字号
---@field comment? number # 编码注释字号
---@field popup? number # 弹出气泡字号
---@field clipboard_category? number # 剪贴板分类字号
---@field clipboard? number # 剪贴板条目字号
---@field sidebar? number # 侧栏字号
---@field liquid_tabs? number # 液态键盘标签字号

---@class KeyFonts
--- 按键字号覆盖
---@field key? number # 按键文字字号（0 继承）
---@field symbol? number # 按键符号字号（0 继承）
---@field hint? number # 按键助记字号（0 继承）

---@class StyleBorder
--- 全局按键边框
---@field width? integer # 边框宽度
---@field color? string # 边框颜色角色

---@class KeyboardBorder
--- 键盘级按键边框
---@field width? integer # 边框宽度（-1 继承）
---@field color? string # 边框颜色角色

---@class KeyBorder
--- 按键边框
---@field width? integer # 边框宽度（-1 继承）
---@field color? string # 边框颜色角色

---@class EnterLabel
--- 回车键文本映射
---@field go? string # 前往
---@field done? string # 完成
---@field next? string # 下一个
---@field pre? string # 上一个
---@field search? string # 搜索
---@field send? string # 发送
---@field default? string # 默认

---@class GeneralStyle
--- 全局样式
---@field fonts? StyleFonts # 全局字号
---@field offset? KeyOffsets # 按键偏移
---@field round_corner? StyleRoundCorner # 按键圆角
---@field shadow? StyleShadow # 按键阴影
---@field border? StyleBorder # 按键边框
---@field candidate_border? integer # 候选边框宽度
---@field candidate_border_round? number # 候选边框圆角
---@field candidate_padding? integer # 候选项内边距
---@field candidate_spacing? number # 候选间距
---@field candidate_text_vertical_bias? number # 候选文字垂直偏移
---@field candidate_view_height? integer # 候选区高度
---@field candidate_corner_radius? number # 候选项圆角半径
---@field comment_height? integer # 编码注释区高度
---@field comment_position? "RIGHT"|"TOP"|"OVERLAY" # 编码注释位置
---@field candidate_label? boolean # 显示候选序号
---@field comment_vertical_bias? number # 注释垂直偏移
---@field horizontal_gap? integer # 键水平间距
---@field keyboard_height? integer # 竖屏键盘高度
---@field keyboard_height_land? integer # 横屏键盘高度
---@field popup_bottom_margin? integer # 弹出气泡底部边距
---@field popup_width? integer # 弹出气泡宽度
---@field popup_height? integer # 弹出气泡高度
---@field popup_key_height? integer # 弹出按键高度
---@field content_padding? integer # 裁切边距
---@field vertical_gap? integer # 键盘行距
---@field background_folder? string # 背景图子目录
---@field enter_labels? EnterLabel # 回车键文本映射
---@field sidebar_round_corner? number # 侧栏圆角（-1 跟随 round_corner）

---@class KeyboardRow
--- 键盘行
---@field height? number # 行高度权重
---@field split? boolean # 是否参与分体键盘拆分
---@field keys? TextKey[] # 按键列表

---@class SwipeActions
--- 滑动手势动作
---@field up? string|ActionSpec # 上滑动作
---@field down? string|ActionSpec # 下滑动作
---@field left? string|ActionSpec # 左滑动作
---@field right? string|ActionSpec # 右滑动作

---@class StateActions
--- 状态相关动作
---@field composing? string|ActionSpec # 输入中动作
---@field has_menu? string|ActionSpec # 有候选时动作
---@field paging? string|ActionSpec # 翻页时动作
---@field ascii? string|ActionSpec # ASCII 模式动作

---@class KeyActions
--- 按键行为动作分组
---@field click? string|ActionSpec # 普通点击
---@field long_click? string|ActionSpec # 长按
---@field double_click? string|ActionSpec # 双击
---@field combo? string|ActionSpec # 多键组合
---@field extra? string|ActionSpec # 扩展弹窗按键
---@field swipe? SwipeActions # 滑动动作
---@field state? StateActions # 状态相关动作

---@class TextKey
--- 按键定义
---@field width? number # 按键宽度权重
---@field spacer? boolean # 是否为空占位键
---@field style? string # 引用的 key_styles 名称；可使用内置常见按键 id（如 q、func、enter 等）或主题自定义样式
---@field label? string|LabelSegment|LabelSegment[] # 按键主标签
---@field ascii_label? string|LabelSegment|LabelSegment[] # ASCII 模式标签
---@field label_symbol? string|LabelSegment|LabelSegment[] # 按键符号标签
---@field hint? string|LabelSegment|LabelSegment[] # 按键助记标签
---@field actions? KeyActions # 按键动作分组
---@field offset? KeyOffsets # 按键偏移覆盖
---@field round_corner? KeyRoundCorner # 按键圆角覆盖
---@field shadow? KeyShadow # 按键阴影覆盖
---@field fonts? KeyFonts # 按键字号覆盖
---@field border? KeyBorder # 按键边框覆盖
---@field send_bindings? boolean # 是否发送组合键绑定
---@field key_text_color? string # 按键文字颜色覆盖
---@field key_back_color? string # 按键背景颜色覆盖
---@field key_symbol_color? string # 按键符号颜色覆盖
---@field hilited_key_text_color? string # 按下文字颜色覆盖
---@field hilited_key_back_color? string # 按下背景颜色覆盖
---@field hilited_key_symbol_color? string # 按下符号颜色覆盖
---@field popup? (string|ActionSpec)[] # 长按弹出按键列表
---@field dynamic? string # 动态键盘输入目标

---@class TextKeyboard
--- 键盘布局
---@field name? string # 键盘名称
---@field author? string # 键盘作者
---@field keyboard_height? integer # 键盘高度
---@field keyboard_height_land? integer # 横屏键盘高度
---@field auto_height_index? integer # 自动高度索引
---@field horizontal_gap? integer # 键水平间距
---@field vertical_gap? integer # 键盘行距
---@field offset? KeyOffsets # 键盘级偏移
---@field round_corner? KeyboardRoundCorner # 键盘级圆角
---@field shadow? KeyboardShadow # 键盘级阴影
---@field border? KeyboardBorder # 键盘级边框
---@field ascii_mode? boolean # 默认 ASCII 模式
---@field label_transform? string # 标签大小写转换：none/uppercase
---@field ascii_keyboard? string # ASCII 模式切换的键盘 id
---@field landscape_keyboard? string # 横屏键盘 id
---@field key_xlit? string # 按键映射表
---@field sound_theme? string # 音效主题
---@field sidebar_mode? boolean # 侧栏模式
---@field sidebar_layout? any # 侧栏布局配置
---@field keyboard_padding_top? integer # 键盘顶部留白
---@field sidebar_width? number # 侧栏宽度比例
---@field sidebar_position? string # 侧栏位置：left/right
---@field sidebar_span_rows? integer # 侧栏跨行数
---@field sidebar_show_items? integer # 侧栏显示项数
---@field sidebar_text_size? number # 侧栏字号
---@field sidebar_symbols? string[] # 侧栏符号表
---@field rows? KeyboardRow[] # 键盘行列表

---@class ActionSpec
--- 动作定义
---@field send? string # 发送键码（支持 Control+a 形式）
---@field command? string # 功能命令
---@field option? string # 命令参数
---@field select? string # 键盘切换目标
---@field toggle? string # 切换的 Rime 开关
---@field commit? string # 直接上屏文本
---@field text? string # 模拟输入文本
---@field sequence? (string|ActionSpec)[] # 多步动作序列
---@field label? string|LabelSegment|LabelSegment[] # 动作标签
---@field ascii_label? string|LabelSegment|LabelSegment[] # ASCII 模式标签
---@field popup_label? string # 弹出标签
---@field preview? string # 预览文本
---@field shift_lock? string # Shift 锁定模式
---@field states? string[] # 开关状态文本
---@field sticky? boolean # 是否为粘滞键
---@field repeatable? boolean # 是否可长按重复
---@field slide_cursor? boolean # 是否启用滑动光标
---@field slide_delete? boolean # 是否启用滑动删除
---@field functional? boolean # 是否为功能键

---@class ButtonBackground
--- 工具栏按钮背景
---@field type? string # 背景类型：rectangle/circle
---@field corner_radius? number # 圆角半径
---@field normal? string # 普通状态颜色
---@field highlight? string # 高亮状态颜色
---@field vertical_inset? integer # 垂直内缩
---@field horizontal_inset? integer # 水平内缩

---@class ButtonForeground
--- 工具栏按钮前景
---@field style? string # 样式或图标文本
---@field option_styles? string[] # 开关状态样式
---@field normal? string # 普通状态颜色
---@field highlight? string # 高亮状态颜色
---@field font_size? number # 字号
---@field padding? integer # 内边距

---@class ToolBarButton
--- 工具栏按钮
---@field background? ButtonBackground # 按钮背景
---@field foreground? ButtonForeground # 按钮前景
---@field action? string|ActionSpec # 按钮动作
---@field long_press_action? string|ActionSpec # 长按动作
---@field size? integer[] # 按钮尺寸

---@class ToolBar
--- 工具栏
---@field primary_button? ToolBarButton # 主按钮
---@field buttons? ToolBarButton[] # 按钮列表
---@field back_style? string # 返回按钮样式

---@class PopupAction
--- 候选长按菜单项
---@field action? string|ActionSpec # 菜单动作
---@field label? string # 菜单文本

---@class TypePopupConfig
--- 按候选类型区分的弹出菜单
---@field popup_width? integer # 菜单宽度
---@field popup? PopupAction[] # 菜单项列表

---@class CandidatesTool
--- 候选工具栏
---@field nav_width? integer # 侧边栏宽度
---@field popup_width? integer # 菜单宽度
---@field popup_text_size? number # 菜单字号
---@field popup_text_color? string # 菜单文字颜色
---@field popup_background_color? string # 菜单背景颜色
---@field background? string # 背景颜色
---@field separator_color? string # 分割线颜色
---@field buttons? ToolBarButton[] # 按钮列表
---@field popup? PopupAction[] # 菜单项列表
---@field popup_by_type? table<string, TypePopupConfig> # 按类型区分的菜单

---@class LiquidKeyItem
--- 液态键盘条目
---@field text? string # 文本
---@field alt_text? string # 替代文本

---@class LiquidKeyboardEntry
--- 液态键盘分类
---@field id? string # 分类 id
---@field type? "SINGLE"|"SYMBOL"|"TABS"|"HISTORY"|"VAR_LENGTH" # 分类类型
---@field name? string # 分类名称
---@field keys? (string|LiquidKeyItem)[] # 按键列表（字符串或对象）

---@class LiquidKeyboard
--- 液态键盘
---@field columns? integer # 列数
---@field rows? integer # 行数
---@field bottom_padding? integer # 底部内边距

---@param t Theme
---@return Theme
function theme(t) return t end

---@param t LayoutPackage
---@return LayoutPackage
function layout_package(t) return t end

---@param t GeneralStyle
---@return GeneralStyle
function style(t) return t end

---@param t TextKeyboard
---@return TextKeyboard
function keyboard(t) return t end

---@param t KeyboardRow
---@return KeyboardRow
function row(t) return t end

---@param t TextKey
---@return TextKey
function key(t) return t end

---@param t ActionSpec
---@return ActionSpec
function action(t) return t end

---@param id string
---@param t ColorScheme
---@return ColorScheme
function scheme(id, t)
  if id == nil then return t end
  return t
end

---@param t Palette
---@return Palette
function palette(t) return t end

---@param t table<string, KeyStyle>
---@return table<string, KeyStyle>
function key_styles(t) return t end

---@param t ToolBar
---@return ToolBar
function toolbar(t) return t end

---@param t ToolBarButton
---@return ToolBarButton
function btn(t) return t end

---@param t ButtonBackground
---@return ButtonBackground
function bg(t) return t end

---@param t ButtonForeground
---@return ButtonForeground
function fg(t) return t end

---@param t LiquidKeyboard
---@return LiquidKeyboard
function liquid(t) return t end

---@param t KeyList
---@return KeyList
function key_list(t) return t end

---@param t LiquidKeyboardEntry[]
---@return LiquidKeyboardEntry[]
function liquid_keyboards(t) return t end

---@generic T
---@param a T
---@param b T
---@return T
function merge(a, b)
  if b == nil then return a end
  return a
end

---@generic T
---@param t T[]
---@param pos integer
---@param val T
---@return T[]
function insert(t, pos, val)
  if pos == nil or val == nil then return t end
  return t
end

---@param name string
---@return any
function require(name) return name end

---@param name string
---@return any
function safe_require(name) return name end
