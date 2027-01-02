<!--
SPDX-FileCopyrightText: 2015 - 2026 Rime community
SPDX-FileCopyrightText: 2026 LyraIME Contributors

SPDX-License-Identifier: GPL-3.0-or-later
-->

# 主题字段与默认值

本文件由 `script/generate_theme_schema.py` 根据 `schema/theme-schema.json` 自动生成。

## Theme

主题根表

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | string | `""` | 主题名称 |
| `version` | string | `""` | 主题版本 |
| `author` | string | `""` | 主题作者 |
| `extends` | string | string[] | — | 继承的父主题 id，可为字符串或字符串列表 |
| `style` | GeneralStyle | — | 全局样式 |
| `preset_color_schemes` | ColorScheme[] | `[]` | 配色方案列表 |
| `palettes` | Palettes | `{}` | 调色板表：palette 名 → 颜色 token → 颜色值 |
| `appearance` | Appearance | — | 默认亮/暗配色方案 |
| `key_styles` | map<string, KeyStyle> | `{}` | 按键颜色样式角色 |
| `tool_bar` | ToolBar | — | 工具栏 |
| `candidates_tool` | CandidatesTool | — | 候选工具栏 |

## LayoutPackage

键盘布局包根表

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | string | `""` | 布局包名称 |
| `version` | string | `""` | 布局包版本 |
| `author` | string | `""` | 布局包作者 |
| `keyboards` | map<string, TextKeyboard> | `{}` | 键盘布局映射表 |

## KeyPreset

工具栏或候选菜单预设按键

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | string | — | 预设按键唯一 id |
| `name` | string | `""` | 界面显示名称 |
| `group` | string | `""` | 预设分组（旧数组格式可用；新格式由分组表键提供，default/空值归一化为“默认”） |
| `action` | string | ActionSpec | `""` | 按键动作 |
| `long_press_action` | string | ActionSpec | `""` | 长按动作 |
| `icon` | string | `""` | 前景图标或文本样式 |
| `option_icons` | string[] | `[]` | 双态按钮图标 |
| `label` | string | `""` | 候选菜单显示文本 |
| `default` | bool | `false` | 是否默认启用（候选栏按钮等） |

## KeyList

布局按键列表（独立于键盘布局）

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `toolbar` | KeyPreset[] | `[]` | 顶部工具栏预设按键；支持旧数组格式或组名映射 { ["组名"] = KeyPreset[] }，"default"/空键归一化为“默认”组 |
| `candidate_bar` | KeyPreset[] | `[]` | 候选工具栏预设按键；支持旧数组格式或组名映射 { ["组名"] = KeyPreset[] }，"default"/空键归一化为“默认”组 |
| `candidate_popup` | KeyPreset[] | `[]` | 候选长按菜单预设；支持旧数组格式或组名映射 { ["组名"] = KeyPreset[] }，"default"/空键归一化为“默认”组 |

## Appearance

主题默认亮/暗配色方案 id

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `light` | string | `""` | 亮色模式配色方案 id |
| `dark` | string | `""` | 暗色模式配色方案 id |

## ColorScheme

配色方案

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | string | — | 配色方案唯一 id |
| `name` | string | `""` | 显示名称 |
| `appearance` | `""` | `light` | `dark` | `""` | 外观类型：light 或 dark |
| `pair` | string | `""` | 配对的亮/暗配色方案 id |
| `palette` | string | `""` | 引用的调色板名 |
| `colors` | SchemeColors | `{}` | 语义颜色角色映射 |

## KeyStyle

按键颜色样式角色

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `extends` | string | `""` | 继承的按键样式名 |
| `back` | string | — | 普通背景色角色 |
| `text` | string | — | 普通文字颜色角色 |
| `symbol` | string | — | 普通符号颜色角色 |
| `border` | string | — | 边框颜色角色 |
| `pressed_back` | string | — | 按下背景色角色 |
| `pressed_text` | string | — | 按下文字颜色角色 |
| `pressed_symbol` | string | — | 按下符号颜色角色 |
| `off_back` | string | — | 关闭状态背景色角色 |
| `off_text` | string | — | 关闭状态文字颜色角色 |
| `off_symbol` | string | — | 关闭状态符号颜色角色 |
| `on_back` | string | — | 开启状态背景色角色 |
| `on_text` | string | — | 开启状态文字颜色角色 |
| `on_symbol` | string | — | 开启状态符号颜色角色 |

## OffsetPoint

二维偏移

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `x` | number | `0` | 水平偏移 |
| `y` | number | `0` | 垂直偏移 |

## KeyOffsets

按键各元素偏移

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | OffsetPoint | — | 按键文字偏移 |
| `symbol` | OffsetPoint | — | 按键符号偏移 |
| `hint` | OffsetPoint | — | 按键助记偏移 |
| `press` | OffsetPoint | — | 按下状态偏移 |

## StyleRoundCorner

全局圆角（只允许 all）

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `all` | number | `0` | 四角统一圆角半径 |

## KeyboardRoundCorner

键盘级圆角（只允许 all）

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `all` | number | `-1` | 四角统一圆角半径（-1 继承全局） |

## KeyRoundCorner

按键圆角

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `all` | number | `-1` | 四角统一圆角半径（-1 继承） |
| `top_left` | number | — | 左上角圆角 |
| `top_right` | number | — | 右上角圆角 |
| `bottom_left` | number | — | 左下角圆角 |
| `bottom_right` | number | — | 右下角圆角 |

## StyleShadow

全局阴影

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `radius` | number | `0` | 阴影模糊半径 |
| `direction` | string | string[] | `[]` | 阴影方向列表：left/right/up/down |

## KeyboardShadow

键盘级阴影

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `radius` | number | `-1` | 阴影模糊半径（-1 继承） |
| `direction` | string | string[] | — | 阴影方向列表（缺省继承） |

## KeyShadow

按键阴影

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `radius` | number | `-1` | 阴影模糊半径（-1 继承） |
| `direction` | string | string[] | — | 阴影方向列表（缺省继承） |

## StyleFonts

全局字号

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `key` | number | `15` | 按键文字字号 |
| `key_long` | number | `15` | 长文字按键字号 |
| `label` | number | `0` | 标签字号 |
| `symbol` | number | `0` | 符号字号 |
| `hint` | number | `0` | 助记字号 |
| `candidate` | number | `15` | 候选词字号 |
| `candidate_label` | number | `14` | 候选序号字号 |
| `comment` | number | `10` | 编码注释字号 |
| `popup` | number | `0` | 弹出气泡字号 |
| `clipboard_category` | number | `13` | 剪贴板分类字号 |
| `clipboard` | number | `14` | 剪贴板条目字号 |
| `sidebar` | number | `-1` | 侧栏字号 |
| `liquid_tabs` | number | `-1` | 液态键盘标签字号 |

## KeyFonts

按键字号覆盖

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `key` | number | `0` | 按键文字字号（0 继承） |
| `symbol` | number | `0` | 按键符号字号（0 继承） |
| `hint` | number | `0` | 按键助记字号（0 继承） |

## StyleBorder

全局按键边框

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | int | `0` | 边框宽度 |
| `color` | string | `""` | 边框颜色角色 |

## KeyboardBorder

键盘级按键边框

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | int | `-1` | 边框宽度（-1 继承） |
| `color` | string | `""` | 边框颜色角色 |

## KeyBorder

按键边框

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | int | `-1` | 边框宽度（-1 继承） |
| `color` | string | `""` | 边框颜色角色；优先级高于样式 |

## EnterLabel

回车键文本映射

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `go` | string | `go` | 前往 |
| `done` | string | `done` | 完成 |
| `next` | string | `next` | 下一个 |
| `pre` | string | `pre` | 上一个 |
| `search` | string | `search` | 搜索 |
| `send` | string | `send` | 发送 |
| `default` | string | `default` | 默认 |

## GeneralStyle

全局样式

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `fonts` | StyleFonts | — | 全局字号 |
| `offset` | KeyOffsets | — | 按键偏移 |
| `round_corner` | StyleRoundCorner | — | 按键圆角 |
| `shadow` | StyleShadow | — | 按键阴影 |
| `border` | StyleBorder | — | 按键边框 |
| `horizontal_gap` | int | `0` | 键水平间距 |
| `popup_bottom_margin` | int | `0` | 弹出气泡底部边距 |
| `popup_width` | int | `0` | 弹出气泡宽度 |
| `popup_height` | int | `0` | 弹出气泡高度 |
| `popup_key_height` | int | `0` | 弹出按键高度 |
| `content_padding` | int | `0` | 裁切边距 |
| `vertical_gap` | int | `0` | 键盘行距 |
| `background_folder` | string | `backgrounds` | 背景图子目录（主题目录与全局 backgrounds 均生效） |
| `enter_labels` | EnterLabel | — | 回车键文本映射 |

## KeyboardRow

键盘行

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `height` | number | `0` | 行高度权重 |
| `split` | bool | `false` | 是否参与分体键盘拆分 |
| `keys` | TextKey[] | `[]` | 按键列表 |

## SwipeActions

滑动手势动作

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `up` | string | ActionSpec | `""` | 上滑动作 |
| `down` | string | ActionSpec | `""` | 下滑动作 |
| `left` | string | ActionSpec | `""` | 左滑动作 |
| `right` | string | ActionSpec | `""` | 右滑动作 |

## StateActions

状态相关动作

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `composing` | string | ActionSpec | `""` | 输入中动作 |
| `has_menu` | string | ActionSpec | `""` | 有候选时动作 |
| `paging` | string | ActionSpec | `""` | 翻页时动作 |
| `ascii` | string | ActionSpec | `""` | ASCII 模式动作 |

## KeyActions

按键行为动作分组

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `click` | string | ActionSpec | `""` | 普通点击 |
| `long_click` | string | ActionSpec | `""` | 长按 |
| `double_click` | string | ActionSpec | `""` | 双击 |
| `combo` | string | ActionSpec | `""` | 多键组合 |
| `extra` | string | ActionSpec | `""` | 扩展弹窗按键 |
| `swipe` | SwipeActions | — | 滑动动作 |
| `state` | StateActions | — | 状态相关动作 |

## TextKey

按键定义

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `width` | number | `0` | 按键宽度权重 |
| `spacer` | bool | `false` | 是否为空占位键 |
| `style` | string | `""` | 按键样式名；省略或留空时根据 actions.click 自动派生（如 q、num1、colon），显式声明（含 default）优先；逐键独立颜色优先于样式 |
| `label` | string | LabelSegment | LabelSegment[] | — | 按键主标签 |
| `ascii_label` | string | LabelSegment | LabelSegment[] | — | ASCII 模式标签 |
| `label_symbol` | string | LabelSegment | LabelSegment[] | — | 按键符号标签 |
| `hint` | string | LabelSegment | LabelSegment[] | — | 按键助记标签 |
| `actions` | KeyActions | — | 按键动作分组 |
| `offset` | KeyOffsets | — | 按键偏移覆盖 |
| `round_corner` | KeyRoundCorner | — | 按键圆角覆盖 |
| `shadow` | KeyShadow | — | 按键阴影覆盖 |
| `fonts` | KeyFonts | — | 按键字号覆盖 |
| `border` | KeyBorder | — | 按键边框覆盖 |
| `send_bindings` | bool | `true` | 是否发送组合键绑定 |
| `key_text_color` | string | `""` | 按键文字颜色覆盖；优先级高于样式 |
| `key_back_color` | string | `""` | 按键背景颜色覆盖；优先级高于样式 |
| `key_symbol_color` | string | `""` | 按键符号颜色覆盖；优先级高于样式 |
| `hilited_key_text_color` | string | `""` | 按下文字颜色覆盖；优先级高于样式 |
| `hilited_key_back_color` | string | `""` | 按下背景颜色覆盖；优先级高于样式 |
| `hilited_key_symbol_color` | string | `""` | 按下符号颜色覆盖；优先级高于样式 |
| `popup` | (string | ActionSpec)[] | `[]` | 长按弹出按键列表 |
| `dynamic` | string | `""` | 动态键盘输入目标 |

## TextKeyboard

键盘布局

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `name` | string | `""` | 键盘名称 |
| `author` | string | `""` | 键盘作者 |
| `auto_height_index` | int | `-1` | 自动高度索引 |
| `horizontal_gap` | int | `0` | 键水平间距 |
| `vertical_gap` | int | `0` | 键盘行距 |
| `offset` | KeyOffsets | — | 键盘级偏移 |
| `round_corner` | KeyboardRoundCorner | — | 键盘级圆角 |
| `shadow` | KeyboardShadow | — | 键盘级阴影 |
| `border` | KeyboardBorder | — | 键盘级边框 |
| `ascii_mode` | bool | `true` | 默认 ASCII 模式 |
| `label_transform` | string | — | 标签大小写转换：none/uppercase |
| `ascii_keyboard` | string | `""` | ASCII 模式切换的键盘 id |
| `landscape_keyboard` | string | `""` | 横屏键盘 id |
| `key_xlit` | string | `""` | 按键映射表 |
| `sound_theme` | string | `""` | 音效主题 |
| `navbar` | bool | `false` | 显示键盘导航栏 |
| `sidebar_mode` | bool | `false` | 侧栏模式 |
| `sidebar_layout` | any | — | 侧栏布局配置 |
| `keyboard_padding_top` | int | `0` | 键盘顶部留白 |
| `sidebar_width` | number | `0.15` | 侧栏宽度比例 |
| `sidebar_position` | string | `left` | 侧栏位置：left/right |
| `sidebar_span_rows` | int | `3` | 侧栏跨行数 |
| `sidebar_show_items` | int | `4` | 侧栏显示项数 |
| `sidebar_text_size` | number | `0` | 侧栏字号 |
| `sidebar_symbols` | string[] | `[]` | 侧栏符号表 |
| `dynamic_original` | string | `""` | 动态键盘的原始布局 id；填写后该布局视为内部动态布局，布局选择器与顺序只展示该原始布局 |
| `rows` | KeyboardRow[] | `[]` | 键盘行列表 |
| `sidebar_round_corner` | number | `-1` | 侧栏圆角（-1 跟随全局圆角） |

## ActionSpec

动作定义

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `send` | string | `""` | 发送键码（支持 Control+a 形式） |
| `command` | string | `""` | 功能命令 |
| `option` | string | `""` | 命令参数 |
| `select` | string | `""` | 键盘切换目标 |
| `toggle` | string | `""` | 切换的 Rime 开关 |
| `commit` | string | `""` | 直接上屏文本 |
| `text` | string | `""` | 模拟输入文本 |
| `sequence` | (string | ActionSpec)[] | `[]` | 多步动作序列 |
| `label` | string | LabelSegment | LabelSegment[] | — | 动作标签 |
| `ascii_label` | string | LabelSegment | LabelSegment[] | — | ASCII 模式标签 |
| `popup_label` | string | `""` | 弹出标签 |
| `preview` | string | — | 预览文本 |
| `shift_lock` | string | `""` | Shift 锁定模式 |
| `states` | string[] | `[]` | 开关状态文本 |
| `sticky` | bool | `false` | 是否为粘滞键 |
| `repeatable` | bool | `false` | 是否可长按重复 |
| `slide_cursor` | bool | `false` | 是否启用滑动光标 |
| `slide_delete` | bool | `false` | 是否启用滑动删除 |
| `functional` | bool | `false` | 是否为功能键 |

## ButtonBackground

工具栏按钮背景

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `type` | string | `rectangle` | 背景类型：rectangle/circle |
| `corner_radius` | number | `10` | 圆角半径 |
| `normal` | string | `""` | 普通状态颜色 |
| `highlight` | string | `""` | 高亮状态颜色 |
| `vertical_inset` | int | `4` | 垂直内缩 |
| `horizontal_inset` | int | `4` | 水平内缩 |

## ButtonForeground

工具栏按钮前景

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `style` | string | `""` | 样式或图标文本 |
| `option_styles` | string[] | `[]` | 开关状态样式 |
| `normal` | string | `""` | 普通状态颜色 |
| `highlight` | string | `""` | 高亮状态颜色 |
| `font_size` | number | `18` | 字号 |
| `padding` | int | `4` | 内边距 |

## ToolBarButton

工具栏按钮

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `background` | ButtonBackground | — | 按钮背景 |
| `foreground` | ButtonForeground | — | 按钮前景 |
| `action` | string | ActionSpec | `""` | 按钮动作（主题样式模板中留空，由 key_list 预设提供） |
| `long_press_action` | string | ActionSpec | `""` | 长按动作（主题样式模板中留空，由 key_list 预设提供） |
| `size` | int[] | `[]` | 按钮尺寸 |

## ToolBar

工具栏

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `primary_button` | ToolBarButton | — | 主按钮样式模板 |
| `buttons` | ToolBarButton[] | `[]` | 按钮样式模板列表（动作/图标由布局包 key_list 提供） |
| `back_style` | string | `ic@arrow-left` | 返回按钮样式 |

## CandidatesTool

候选工具栏

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `nav_width` | int | `44` | 侧边栏宽度 |
| `popup_text_size` | number | `0` | 菜单字号 |
| `popup_text_color` | string | `""` | 菜单文字颜色 |
| `popup_background_color` | string | `""` | 菜单背景颜色 |
| `background` | string | `""` | 背景颜色 |
| `separator_color` | string | `""` | 分割线颜色 |
| `buttons` | ToolBarButton[] | `[]` | 候选按钮样式模板列表（动作/图标由布局包 key_list 提供） |

## LiquidKeyItem

液态键盘条目

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `text` | string | `""` | 文本 |
| `alt_text` | string | `""` | 替代文本 |

## LiquidKeyboardEntry

液态键盘分类

| 字段 | 类型 | 默认值 | 说明 |
|---|---|---|---|
| `id` | string | `""` | 分类 id |
| `type` | `SINGLE` | `SYMBOL` | `TABS` | `HISTORY` | `VAR_LENGTH` | — | 分类类型 |
| `name` | string | `""` | 分类名称 |
| `keys` | (string | LiquidKeyItem)[] | `[]` | 按键列表（字符串或对象） |

## SchemeColors

语义颜色角色表；`colors` 中允许额外自定义角色（例如逐键配色角色）。

| 颜色键 | 说明 |
|---|---|
| `text_color` | 编码文字颜色（必须定义） |
| `back_color` | 候选区背景（必须定义） |
| `border_color` | 边框颜色（回退至 back_color） |
| `candidate_separator_color` | 候选分割线（回退至 border_color） |
| `candidate_separator_color_unrolled` | 展开候选分割线（回退至 candidate_separator_color） |
| `candidate_text_color` | 候选文字（回退至 text_color） |
| `comment_text_color` | 编码注释（回退至 candidate_text_color） |
| `label_color` | 候选序号/标签（回退至 candidate_text_color） |
| `hilited_text_color` | 标明的编码文字（回退至 text_color） |
| `hilited_back_color` | 标明的编码背景（回退至 back_color） |
| `hilited_candidate_text_color` | 标明的候选文字（回退至 hilited_text_color） |
| `hilited_candidate_back_color` | 标明的候选背景（回退至 hilited_back_color） |
| `hilited_candidate_button_color` | 标明的候选按钮（回退至 hilited_candidate_back_color） |
| `hilited_label_color` | 标明的标签（回退至 hilited_candidate_text_color） |
| `hilited_comment_text_color` | 标明的注释（回退至 comment_text_color） |
| `key_back_color` | 按键背景（回退至 back_color） |
| `key_text_color` | 按键文字（回退至 candidate_text_color） |
| `key_symbol_color` | 按键符号（回退至 comment_text_color） |
| `key_border_color` | 按键边框（回退至 border_color） |
| `hilited_key_back_color` | 标明的按键背景（回退至 hilited_candidate_back_color） |
| `hilited_key_text_color` | 标明的按键文字（回退至 hilited_candidate_text_color） |
| `hilited_key_symbol_color` | 标明的按键符号（回退至 hilited_comment_text_color） |
| `off_key_back_color` | 关闭状态按键背景（回退至 key_back_color） |
| `off_key_text_color` | 关闭状态按键文字（回退至 key_text_color） |
| `off_key_symbol_color` | 关闭状态按键符号（回退至 key_symbol_color） |
| `on_key_back_color` | 打开状态按键背景（回退至 hilited_key_back_color） |
| `on_key_text_color` | 打开状态按键文字（回退至 hilited_key_text_color） |
| `on_key_symbol_color` | 打开状态按键符号（回退至 hilited_key_symbol_color） |
| `hilited_off_key_back_color` | 标明-关闭按键背景（回退至 hilited_key_back_color） |
| `hilited_off_key_text_color` | 标明-关闭按键文字（回退至 hilited_key_text_color） |
| `hilited_off_key_symbol_color` | 标明-关闭按键符号（回退至 hilited_key_symbol_color） |
| `hilited_on_key_back_color` | 标明-打开按键背景（回退至 hilited_key_back_color） |
| `hilited_on_key_text_color` | 标明-打开按键文字（回退至 hilited_key_text_color） |
| `hilited_on_key_symbol_color` | 标明-打开按键符号（回退至 hilited_key_symbol_color） |
| `preview_back_color` | 按键预览/弹出背景（回退至 key_back_color） |
| `preview_text_color` | 按键预览/弹出文字（回退至 key_text_color） |
| `hilited_preview_back_color` | 标明预览背景（回退至 hilited_key_back_color） |
| `hilited_preview_text_color` | 标明预览文字（回退至 hilited_key_text_color） |
| `popup_back_color` | 弹窗背景（回退至 key_back_color） |
| `popup_text_color` | 弹窗文字（回退至 key_text_color） |
| `hilited_popup_back_color` | 标明弹窗背景（回退至 hilited_key_back_color） |
| `hilited_popup_text_color` | 标明弹窗文字（回退至 hilited_key_text_color） |
| `shadow_color` | 阴影颜色（回退至 border_color） |
| `key_shadow_color` | 按键阴影颜色（回退至 shadow_color） |
| `root_background` | 全局/根背景（回退至 back_color） |
| `candidate_background` | 候选区背景（回退至 back_color） |
| `candidate_border_color` | 候选边框（回退至 border_color） |
| `keyboard_back_color` | 键盘背景色（回退至 border_color） |
| `keyboard_background` | 键盘背景（回退至 keyboard_back_color） |
| `liquid_keyboard_background` | 液态键盘背景（回退至 keyboard_back_color） |
| `liquid_keyboard_board` | 液态键盘边框（回退至 key_border_color） |
| `liquid_keyboard_divider_color` | 液态键盘分割线颜色（回退至 candidate_separator_color） |
| `text_back_color` | 编码区背景（回退至 back_color） |
| `long_text_color` | 长文本/剪贴板文字（回退至 key_text_color） |
| `long_text_back_color` | 长文本/剪贴板背景（回退至 key_back_color） |
| `clipboard_category_back_color` | 剪贴板分类标签背景（回退至 key_back_color） |
| `clipboard_category_selected_back_color` | 剪贴板选中标签背景（回退至 hilited_candidate_back_color） |
| `clipboard_category_selected_text_color` | 剪贴板选中标签文字（回退至 hilited_candidate_text_color） |
| `clipboard_entry_back_color` | 剪贴板条目背景（回退至 key_back_color） |
| `hilited_clipboard_entry_back_color` | 剪贴板选中条目背景（回退至 hilited_candidate_back_color） |
| `clipboard_checkbox_color` | 剪贴板复选框颜色（回退至 key_text_color） |
| `sidebar_back_color` | 侧栏背景（回退至 key_back_color） |
| `sidebar_hilited_back_color` | 侧栏高亮背景（回退至 hilited_key_back_color） |
| `sidebar_text_color` | 侧栏文字（回退至 key_text_color） |
| `sidebar_border_color` | 侧栏边框（回退至 key_border_color） |
| `sidebar_spacing_color` | 侧栏间距颜色（回退至 key_border_color） |
| `a_key_back_color?` | a 键背景独立色（回退至 home_row_key_back_color） |
| `a_key_text_color?` | a 键文字独立色（回退至 home_row_key_text_color） |
| `a_key_symbol_color?` | a 键符号独立色（回退至 home_row_key_symbol_color） |
| `a_key_border_color?` | a 键边框独立色（回退至 home_row_key_border_color） |
| `a_hilited_key_back_color?` | a 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `a_hilited_key_text_color?` | a 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `a_hilited_key_symbol_color?` | a 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `b_key_back_color?` | b 键背景独立色（回退至 bottom_row_key_back_color） |
| `b_key_text_color?` | b 键文字独立色（回退至 bottom_row_key_text_color） |
| `b_key_symbol_color?` | b 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `b_key_border_color?` | b 键边框独立色（回退至 bottom_row_key_border_color） |
| `b_hilited_key_back_color?` | b 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `b_hilited_key_text_color?` | b 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `b_hilited_key_symbol_color?` | b 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `c_key_back_color?` | c 键背景独立色（回退至 bottom_row_key_back_color） |
| `c_key_text_color?` | c 键文字独立色（回退至 bottom_row_key_text_color） |
| `c_key_symbol_color?` | c 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `c_key_border_color?` | c 键边框独立色（回退至 bottom_row_key_border_color） |
| `c_hilited_key_back_color?` | c 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `c_hilited_key_text_color?` | c 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `c_hilited_key_symbol_color?` | c 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `d_key_back_color?` | d 键背景独立色（回退至 home_row_key_back_color） |
| `d_key_text_color?` | d 键文字独立色（回退至 home_row_key_text_color） |
| `d_key_symbol_color?` | d 键符号独立色（回退至 home_row_key_symbol_color） |
| `d_key_border_color?` | d 键边框独立色（回退至 home_row_key_border_color） |
| `d_hilited_key_back_color?` | d 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `d_hilited_key_text_color?` | d 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `d_hilited_key_symbol_color?` | d 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `e_key_back_color?` | e 键背景独立色（回退至 top_row_key_back_color） |
| `e_key_text_color?` | e 键文字独立色（回退至 top_row_key_text_color） |
| `e_key_symbol_color?` | e 键符号独立色（回退至 top_row_key_symbol_color） |
| `e_key_border_color?` | e 键边框独立色（回退至 top_row_key_border_color） |
| `e_hilited_key_back_color?` | e 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `e_hilited_key_text_color?` | e 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `e_hilited_key_symbol_color?` | e 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `f_key_back_color?` | f 键背景独立色（回退至 home_row_key_back_color） |
| `f_key_text_color?` | f 键文字独立色（回退至 home_row_key_text_color） |
| `f_key_symbol_color?` | f 键符号独立色（回退至 home_row_key_symbol_color） |
| `f_key_border_color?` | f 键边框独立色（回退至 home_row_key_border_color） |
| `f_hilited_key_back_color?` | f 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `f_hilited_key_text_color?` | f 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `f_hilited_key_symbol_color?` | f 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `g_key_back_color?` | g 键背景独立色（回退至 home_row_key_back_color） |
| `g_key_text_color?` | g 键文字独立色（回退至 home_row_key_text_color） |
| `g_key_symbol_color?` | g 键符号独立色（回退至 home_row_key_symbol_color） |
| `g_key_border_color?` | g 键边框独立色（回退至 home_row_key_border_color） |
| `g_hilited_key_back_color?` | g 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `g_hilited_key_text_color?` | g 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `g_hilited_key_symbol_color?` | g 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `h_key_back_color?` | h 键背景独立色（回退至 home_row_key_back_color） |
| `h_key_text_color?` | h 键文字独立色（回退至 home_row_key_text_color） |
| `h_key_symbol_color?` | h 键符号独立色（回退至 home_row_key_symbol_color） |
| `h_key_border_color?` | h 键边框独立色（回退至 home_row_key_border_color） |
| `h_hilited_key_back_color?` | h 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `h_hilited_key_text_color?` | h 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `h_hilited_key_symbol_color?` | h 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `i_key_back_color?` | i 键背景独立色（回退至 top_row_key_back_color） |
| `i_key_text_color?` | i 键文字独立色（回退至 top_row_key_text_color） |
| `i_key_symbol_color?` | i 键符号独立色（回退至 top_row_key_symbol_color） |
| `i_key_border_color?` | i 键边框独立色（回退至 top_row_key_border_color） |
| `i_hilited_key_back_color?` | i 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `i_hilited_key_text_color?` | i 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `i_hilited_key_symbol_color?` | i 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `j_key_back_color?` | j 键背景独立色（回退至 home_row_key_back_color） |
| `j_key_text_color?` | j 键文字独立色（回退至 home_row_key_text_color） |
| `j_key_symbol_color?` | j 键符号独立色（回退至 home_row_key_symbol_color） |
| `j_key_border_color?` | j 键边框独立色（回退至 home_row_key_border_color） |
| `j_hilited_key_back_color?` | j 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `j_hilited_key_text_color?` | j 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `j_hilited_key_symbol_color?` | j 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `k_key_back_color?` | k 键背景独立色（回退至 home_row_key_back_color） |
| `k_key_text_color?` | k 键文字独立色（回退至 home_row_key_text_color） |
| `k_key_symbol_color?` | k 键符号独立色（回退至 home_row_key_symbol_color） |
| `k_key_border_color?` | k 键边框独立色（回退至 home_row_key_border_color） |
| `k_hilited_key_back_color?` | k 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `k_hilited_key_text_color?` | k 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `k_hilited_key_symbol_color?` | k 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `l_key_back_color?` | l 键背景独立色（回退至 home_row_key_back_color） |
| `l_key_text_color?` | l 键文字独立色（回退至 home_row_key_text_color） |
| `l_key_symbol_color?` | l 键符号独立色（回退至 home_row_key_symbol_color） |
| `l_key_border_color?` | l 键边框独立色（回退至 home_row_key_border_color） |
| `l_hilited_key_back_color?` | l 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `l_hilited_key_text_color?` | l 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `l_hilited_key_symbol_color?` | l 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `m_key_back_color?` | m 键背景独立色（回退至 bottom_row_key_back_color） |
| `m_key_text_color?` | m 键文字独立色（回退至 bottom_row_key_text_color） |
| `m_key_symbol_color?` | m 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `m_key_border_color?` | m 键边框独立色（回退至 bottom_row_key_border_color） |
| `m_hilited_key_back_color?` | m 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `m_hilited_key_text_color?` | m 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `m_hilited_key_symbol_color?` | m 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `n_key_back_color?` | n 键背景独立色（回退至 bottom_row_key_back_color） |
| `n_key_text_color?` | n 键文字独立色（回退至 bottom_row_key_text_color） |
| `n_key_symbol_color?` | n 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `n_key_border_color?` | n 键边框独立色（回退至 bottom_row_key_border_color） |
| `n_hilited_key_back_color?` | n 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `n_hilited_key_text_color?` | n 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `n_hilited_key_symbol_color?` | n 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `o_key_back_color?` | o 键背景独立色（回退至 top_row_key_back_color） |
| `o_key_text_color?` | o 键文字独立色（回退至 top_row_key_text_color） |
| `o_key_symbol_color?` | o 键符号独立色（回退至 top_row_key_symbol_color） |
| `o_key_border_color?` | o 键边框独立色（回退至 top_row_key_border_color） |
| `o_hilited_key_back_color?` | o 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `o_hilited_key_text_color?` | o 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `o_hilited_key_symbol_color?` | o 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `p_key_back_color?` | p 键背景独立色（回退至 top_row_key_back_color） |
| `p_key_text_color?` | p 键文字独立色（回退至 top_row_key_text_color） |
| `p_key_symbol_color?` | p 键符号独立色（回退至 top_row_key_symbol_color） |
| `p_key_border_color?` | p 键边框独立色（回退至 top_row_key_border_color） |
| `p_hilited_key_back_color?` | p 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `p_hilited_key_text_color?` | p 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `p_hilited_key_symbol_color?` | p 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `q_key_back_color?` | q 键背景独立色（回退至 top_row_key_back_color） |
| `q_key_text_color?` | q 键文字独立色（回退至 top_row_key_text_color） |
| `q_key_symbol_color?` | q 键符号独立色（回退至 top_row_key_symbol_color） |
| `q_key_border_color?` | q 键边框独立色（回退至 top_row_key_border_color） |
| `q_hilited_key_back_color?` | q 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `q_hilited_key_text_color?` | q 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `q_hilited_key_symbol_color?` | q 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `r_key_back_color?` | r 键背景独立色（回退至 top_row_key_back_color） |
| `r_key_text_color?` | r 键文字独立色（回退至 top_row_key_text_color） |
| `r_key_symbol_color?` | r 键符号独立色（回退至 top_row_key_symbol_color） |
| `r_key_border_color?` | r 键边框独立色（回退至 top_row_key_border_color） |
| `r_hilited_key_back_color?` | r 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `r_hilited_key_text_color?` | r 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `r_hilited_key_symbol_color?` | r 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `s_key_back_color?` | s 键背景独立色（回退至 home_row_key_back_color） |
| `s_key_text_color?` | s 键文字独立色（回退至 home_row_key_text_color） |
| `s_key_symbol_color?` | s 键符号独立色（回退至 home_row_key_symbol_color） |
| `s_key_border_color?` | s 键边框独立色（回退至 home_row_key_border_color） |
| `s_hilited_key_back_color?` | s 键高亮背景独立色（回退至 home_row_hilited_key_back_color） |
| `s_hilited_key_text_color?` | s 键高亮文字独立色（回退至 home_row_hilited_key_text_color） |
| `s_hilited_key_symbol_color?` | s 键高亮符号独立色（回退至 home_row_hilited_key_symbol_color） |
| `t_key_back_color?` | t 键背景独立色（回退至 top_row_key_back_color） |
| `t_key_text_color?` | t 键文字独立色（回退至 top_row_key_text_color） |
| `t_key_symbol_color?` | t 键符号独立色（回退至 top_row_key_symbol_color） |
| `t_key_border_color?` | t 键边框独立色（回退至 top_row_key_border_color） |
| `t_hilited_key_back_color?` | t 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `t_hilited_key_text_color?` | t 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `t_hilited_key_symbol_color?` | t 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `u_key_back_color?` | u 键背景独立色（回退至 top_row_key_back_color） |
| `u_key_text_color?` | u 键文字独立色（回退至 top_row_key_text_color） |
| `u_key_symbol_color?` | u 键符号独立色（回退至 top_row_key_symbol_color） |
| `u_key_border_color?` | u 键边框独立色（回退至 top_row_key_border_color） |
| `u_hilited_key_back_color?` | u 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `u_hilited_key_text_color?` | u 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `u_hilited_key_symbol_color?` | u 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `v_key_back_color?` | v 键背景独立色（回退至 bottom_row_key_back_color） |
| `v_key_text_color?` | v 键文字独立色（回退至 bottom_row_key_text_color） |
| `v_key_symbol_color?` | v 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `v_key_border_color?` | v 键边框独立色（回退至 bottom_row_key_border_color） |
| `v_hilited_key_back_color?` | v 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `v_hilited_key_text_color?` | v 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `v_hilited_key_symbol_color?` | v 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `w_key_back_color?` | w 键背景独立色（回退至 top_row_key_back_color） |
| `w_key_text_color?` | w 键文字独立色（回退至 top_row_key_text_color） |
| `w_key_symbol_color?` | w 键符号独立色（回退至 top_row_key_symbol_color） |
| `w_key_border_color?` | w 键边框独立色（回退至 top_row_key_border_color） |
| `w_hilited_key_back_color?` | w 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `w_hilited_key_text_color?` | w 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `w_hilited_key_symbol_color?` | w 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `x_key_back_color?` | x 键背景独立色（回退至 bottom_row_key_back_color） |
| `x_key_text_color?` | x 键文字独立色（回退至 bottom_row_key_text_color） |
| `x_key_symbol_color?` | x 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `x_key_border_color?` | x 键边框独立色（回退至 bottom_row_key_border_color） |
| `x_hilited_key_back_color?` | x 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `x_hilited_key_text_color?` | x 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `x_hilited_key_symbol_color?` | x 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `y_key_back_color?` | y 键背景独立色（回退至 top_row_key_back_color） |
| `y_key_text_color?` | y 键文字独立色（回退至 top_row_key_text_color） |
| `y_key_symbol_color?` | y 键符号独立色（回退至 top_row_key_symbol_color） |
| `y_key_border_color?` | y 键边框独立色（回退至 top_row_key_border_color） |
| `y_hilited_key_back_color?` | y 键高亮背景独立色（回退至 top_row_hilited_key_back_color） |
| `y_hilited_key_text_color?` | y 键高亮文字独立色（回退至 top_row_hilited_key_text_color） |
| `y_hilited_key_symbol_color?` | y 键高亮符号独立色（回退至 top_row_hilited_key_symbol_color） |
| `z_key_back_color?` | z 键背景独立色（回退至 bottom_row_key_back_color） |
| `z_key_text_color?` | z 键文字独立色（回退至 bottom_row_key_text_color） |
| `z_key_symbol_color?` | z 键符号独立色（回退至 bottom_row_key_symbol_color） |
| `z_key_border_color?` | z 键边框独立色（回退至 bottom_row_key_border_color） |
| `z_hilited_key_back_color?` | z 键高亮背景独立色（回退至 bottom_row_hilited_key_back_color） |
| `z_hilited_key_text_color?` | z 键高亮文字独立色（回退至 bottom_row_hilited_key_text_color） |
| `z_hilited_key_symbol_color?` | z 键高亮符号独立色（回退至 bottom_row_hilited_key_symbol_color） |
| `num0_key_back_color?` | num0 键背景独立色（回退至 num_row_key_back_color） |
| `num0_key_text_color?` | num0 键文字独立色（回退至 num_row_key_text_color） |
| `num0_key_symbol_color?` | num0 键符号独立色（回退至 num_row_key_symbol_color） |
| `num0_key_border_color?` | num0 键边框独立色（回退至 num_row_key_border_color） |
| `num0_hilited_key_back_color?` | num0 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num0_hilited_key_text_color?` | num0 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num0_hilited_key_symbol_color?` | num0 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num1_key_back_color?` | num1 键背景独立色（回退至 num_row_key_back_color） |
| `num1_key_text_color?` | num1 键文字独立色（回退至 num_row_key_text_color） |
| `num1_key_symbol_color?` | num1 键符号独立色（回退至 num_row_key_symbol_color） |
| `num1_key_border_color?` | num1 键边框独立色（回退至 num_row_key_border_color） |
| `num1_hilited_key_back_color?` | num1 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num1_hilited_key_text_color?` | num1 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num1_hilited_key_symbol_color?` | num1 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num2_key_back_color?` | num2 键背景独立色（回退至 num_row_key_back_color） |
| `num2_key_text_color?` | num2 键文字独立色（回退至 num_row_key_text_color） |
| `num2_key_symbol_color?` | num2 键符号独立色（回退至 num_row_key_symbol_color） |
| `num2_key_border_color?` | num2 键边框独立色（回退至 num_row_key_border_color） |
| `num2_hilited_key_back_color?` | num2 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num2_hilited_key_text_color?` | num2 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num2_hilited_key_symbol_color?` | num2 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num3_key_back_color?` | num3 键背景独立色（回退至 num_row_key_back_color） |
| `num3_key_text_color?` | num3 键文字独立色（回退至 num_row_key_text_color） |
| `num3_key_symbol_color?` | num3 键符号独立色（回退至 num_row_key_symbol_color） |
| `num3_key_border_color?` | num3 键边框独立色（回退至 num_row_key_border_color） |
| `num3_hilited_key_back_color?` | num3 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num3_hilited_key_text_color?` | num3 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num3_hilited_key_symbol_color?` | num3 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num4_key_back_color?` | num4 键背景独立色（回退至 num_row_key_back_color） |
| `num4_key_text_color?` | num4 键文字独立色（回退至 num_row_key_text_color） |
| `num4_key_symbol_color?` | num4 键符号独立色（回退至 num_row_key_symbol_color） |
| `num4_key_border_color?` | num4 键边框独立色（回退至 num_row_key_border_color） |
| `num4_hilited_key_back_color?` | num4 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num4_hilited_key_text_color?` | num4 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num4_hilited_key_symbol_color?` | num4 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num5_key_back_color?` | num5 键背景独立色（回退至 num_row_key_back_color） |
| `num5_key_text_color?` | num5 键文字独立色（回退至 num_row_key_text_color） |
| `num5_key_symbol_color?` | num5 键符号独立色（回退至 num_row_key_symbol_color） |
| `num5_key_border_color?` | num5 键边框独立色（回退至 num_row_key_border_color） |
| `num5_hilited_key_back_color?` | num5 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num5_hilited_key_text_color?` | num5 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num5_hilited_key_symbol_color?` | num5 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num6_key_back_color?` | num6 键背景独立色（回退至 num_row_key_back_color） |
| `num6_key_text_color?` | num6 键文字独立色（回退至 num_row_key_text_color） |
| `num6_key_symbol_color?` | num6 键符号独立色（回退至 num_row_key_symbol_color） |
| `num6_key_border_color?` | num6 键边框独立色（回退至 num_row_key_border_color） |
| `num6_hilited_key_back_color?` | num6 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num6_hilited_key_text_color?` | num6 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num6_hilited_key_symbol_color?` | num6 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num7_key_back_color?` | num7 键背景独立色（回退至 num_row_key_back_color） |
| `num7_key_text_color?` | num7 键文字独立色（回退至 num_row_key_text_color） |
| `num7_key_symbol_color?` | num7 键符号独立色（回退至 num_row_key_symbol_color） |
| `num7_key_border_color?` | num7 键边框独立色（回退至 num_row_key_border_color） |
| `num7_hilited_key_back_color?` | num7 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num7_hilited_key_text_color?` | num7 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num7_hilited_key_symbol_color?` | num7 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num8_key_back_color?` | num8 键背景独立色（回退至 num_row_key_back_color） |
| `num8_key_text_color?` | num8 键文字独立色（回退至 num_row_key_text_color） |
| `num8_key_symbol_color?` | num8 键符号独立色（回退至 num_row_key_symbol_color） |
| `num8_key_border_color?` | num8 键边框独立色（回退至 num_row_key_border_color） |
| `num8_hilited_key_back_color?` | num8 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num8_hilited_key_text_color?` | num8 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num8_hilited_key_symbol_color?` | num8 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `num9_key_back_color?` | num9 键背景独立色（回退至 num_row_key_back_color） |
| `num9_key_text_color?` | num9 键文字独立色（回退至 num_row_key_text_color） |
| `num9_key_symbol_color?` | num9 键符号独立色（回退至 num_row_key_symbol_color） |
| `num9_key_border_color?` | num9 键边框独立色（回退至 num_row_key_border_color） |
| `num9_hilited_key_back_color?` | num9 键高亮背景独立色（回退至 num_row_hilited_key_back_color） |
| `num9_hilited_key_text_color?` | num9 键高亮文字独立色（回退至 num_row_hilited_key_text_color） |
| `num9_hilited_key_symbol_color?` | num9 键高亮符号独立色（回退至 num_row_hilited_key_symbol_color） |
| `kp0_key_back_color?` | kp0 键背景独立色（回退至 mainkey_key_back_color） |
| `kp0_key_text_color?` | kp0 键文字独立色（回退至 mainkey_key_text_color） |
| `kp0_key_symbol_color?` | kp0 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp0_key_border_color?` | kp0 键边框独立色（回退至 mainkey_key_border_color） |
| `kp0_hilited_key_back_color?` | kp0 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp0_hilited_key_text_color?` | kp0 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp0_hilited_key_symbol_color?` | kp0 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp1_key_back_color?` | kp1 键背景独立色（回退至 mainkey_key_back_color） |
| `kp1_key_text_color?` | kp1 键文字独立色（回退至 mainkey_key_text_color） |
| `kp1_key_symbol_color?` | kp1 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp1_key_border_color?` | kp1 键边框独立色（回退至 mainkey_key_border_color） |
| `kp1_hilited_key_back_color?` | kp1 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp1_hilited_key_text_color?` | kp1 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp1_hilited_key_symbol_color?` | kp1 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp2_key_back_color?` | kp2 键背景独立色（回退至 mainkey_key_back_color） |
| `kp2_key_text_color?` | kp2 键文字独立色（回退至 mainkey_key_text_color） |
| `kp2_key_symbol_color?` | kp2 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp2_key_border_color?` | kp2 键边框独立色（回退至 mainkey_key_border_color） |
| `kp2_hilited_key_back_color?` | kp2 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp2_hilited_key_text_color?` | kp2 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp2_hilited_key_symbol_color?` | kp2 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp3_key_back_color?` | kp3 键背景独立色（回退至 mainkey_key_back_color） |
| `kp3_key_text_color?` | kp3 键文字独立色（回退至 mainkey_key_text_color） |
| `kp3_key_symbol_color?` | kp3 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp3_key_border_color?` | kp3 键边框独立色（回退至 mainkey_key_border_color） |
| `kp3_hilited_key_back_color?` | kp3 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp3_hilited_key_text_color?` | kp3 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp3_hilited_key_symbol_color?` | kp3 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp4_key_back_color?` | kp4 键背景独立色（回退至 mainkey_key_back_color） |
| `kp4_key_text_color?` | kp4 键文字独立色（回退至 mainkey_key_text_color） |
| `kp4_key_symbol_color?` | kp4 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp4_key_border_color?` | kp4 键边框独立色（回退至 mainkey_key_border_color） |
| `kp4_hilited_key_back_color?` | kp4 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp4_hilited_key_text_color?` | kp4 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp4_hilited_key_symbol_color?` | kp4 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp5_key_back_color?` | kp5 键背景独立色（回退至 mainkey_key_back_color） |
| `kp5_key_text_color?` | kp5 键文字独立色（回退至 mainkey_key_text_color） |
| `kp5_key_symbol_color?` | kp5 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp5_key_border_color?` | kp5 键边框独立色（回退至 mainkey_key_border_color） |
| `kp5_hilited_key_back_color?` | kp5 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp5_hilited_key_text_color?` | kp5 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp5_hilited_key_symbol_color?` | kp5 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp6_key_back_color?` | kp6 键背景独立色（回退至 mainkey_key_back_color） |
| `kp6_key_text_color?` | kp6 键文字独立色（回退至 mainkey_key_text_color） |
| `kp6_key_symbol_color?` | kp6 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp6_key_border_color?` | kp6 键边框独立色（回退至 mainkey_key_border_color） |
| `kp6_hilited_key_back_color?` | kp6 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp6_hilited_key_text_color?` | kp6 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp6_hilited_key_symbol_color?` | kp6 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp7_key_back_color?` | kp7 键背景独立色（回退至 mainkey_key_back_color） |
| `kp7_key_text_color?` | kp7 键文字独立色（回退至 mainkey_key_text_color） |
| `kp7_key_symbol_color?` | kp7 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp7_key_border_color?` | kp7 键边框独立色（回退至 mainkey_key_border_color） |
| `kp7_hilited_key_back_color?` | kp7 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp7_hilited_key_text_color?` | kp7 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp7_hilited_key_symbol_color?` | kp7 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp8_key_back_color?` | kp8 键背景独立色（回退至 mainkey_key_back_color） |
| `kp8_key_text_color?` | kp8 键文字独立色（回退至 mainkey_key_text_color） |
| `kp8_key_symbol_color?` | kp8 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp8_key_border_color?` | kp8 键边框独立色（回退至 mainkey_key_border_color） |
| `kp8_hilited_key_back_color?` | kp8 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp8_hilited_key_text_color?` | kp8 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp8_hilited_key_symbol_color?` | kp8 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `kp9_key_back_color?` | kp9 键背景独立色（回退至 mainkey_key_back_color） |
| `kp9_key_text_color?` | kp9 键文字独立色（回退至 mainkey_key_text_color） |
| `kp9_key_symbol_color?` | kp9 键符号独立色（回退至 mainkey_key_symbol_color） |
| `kp9_key_border_color?` | kp9 键边框独立色（回退至 mainkey_key_border_color） |
| `kp9_hilited_key_back_color?` | kp9 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `kp9_hilited_key_text_color?` | kp9 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `kp9_hilited_key_symbol_color?` | kp9 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `func_key_back_color?` | func 键背景独立色（回退至 key_back_color） |
| `func_key_text_color?` | func 键文字独立色（回退至 key_text_color） |
| `func_key_symbol_color?` | func 键符号独立色（回退至 key_symbol_color） |
| `func_key_border_color?` | func 键边框独立色（回退至 key_border_color） |
| `func_hilited_key_back_color?` | func 键高亮背景独立色（回退至 hilited_key_back_color） |
| `func_hilited_key_text_color?` | func 键高亮文字独立色（回退至 hilited_key_text_color） |
| `func_hilited_key_symbol_color?` | func 键高亮符号独立色（回退至 hilited_key_symbol_color） |
| `shift_key_back_color?` | shift 键背景独立色（回退至 func_key_back_color） |
| `shift_key_text_color?` | shift 键文字独立色（回退至 func_key_text_color） |
| `shift_key_symbol_color?` | shift 键符号独立色（回退至 func_key_symbol_color） |
| `shift_key_border_color?` | shift 键边框独立色（回退至 func_key_border_color） |
| `shift_hilited_key_back_color?` | shift 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `shift_hilited_key_text_color?` | shift 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `shift_hilited_key_symbol_color?` | shift 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `backspace_key_back_color?` | backspace 键背景独立色（回退至 func_key_back_color） |
| `backspace_key_text_color?` | backspace 键文字独立色（回退至 func_key_text_color） |
| `backspace_key_symbol_color?` | backspace 键符号独立色（回退至 func_key_symbol_color） |
| `backspace_key_border_color?` | backspace 键边框独立色（回退至 func_key_border_color） |
| `backspace_hilited_key_back_color?` | backspace 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `backspace_hilited_key_text_color?` | backspace 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `backspace_hilited_key_symbol_color?` | backspace 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `num_key_back_color?` | num 键背景独立色（回退至 func_key_back_color） |
| `num_key_text_color?` | num 键文字独立色（回退至 func_key_text_color） |
| `num_key_symbol_color?` | num 键符号独立色（回退至 func_key_symbol_color） |
| `num_key_border_color?` | num 键边框独立色（回退至 func_key_border_color） |
| `num_hilited_key_back_color?` | num 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `num_hilited_key_text_color?` | num 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `num_hilited_key_symbol_color?` | num 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `delete_key_back_color?` | delete 键背景独立色（回退至 func_key_back_color） |
| `delete_key_text_color?` | delete 键文字独立色（回退至 func_key_text_color） |
| `delete_key_symbol_color?` | delete 键符号独立色（回退至 func_key_symbol_color） |
| `delete_key_border_color?` | delete 键边框独立色（回退至 func_key_border_color） |
| `delete_hilited_key_back_color?` | delete 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `delete_hilited_key_text_color?` | delete 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `delete_hilited_key_symbol_color?` | delete 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `comma_key_back_color?` | comma 键背景独立色（回退至 func_key_back_color） |
| `comma_key_text_color?` | comma 键文字独立色（回退至 func_key_text_color） |
| `comma_key_symbol_color?` | comma 键符号独立色（回退至 func_key_symbol_color） |
| `comma_key_border_color?` | comma 键边框独立色（回退至 func_key_border_color） |
| `comma_hilited_key_back_color?` | comma 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `comma_hilited_key_text_color?` | comma 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `comma_hilited_key_symbol_color?` | comma 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `period_key_back_color?` | period 键背景独立色（回退至 func_key_back_color） |
| `period_key_text_color?` | period 键文字独立色（回退至 func_key_text_color） |
| `period_key_symbol_color?` | period 键符号独立色（回退至 func_key_symbol_color） |
| `period_key_border_color?` | period 键边框独立色（回退至 func_key_border_color） |
| `period_hilited_key_back_color?` | period 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `period_hilited_key_text_color?` | period 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `period_hilited_key_symbol_color?` | period 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `slash_key_back_color?` | slash 键背景独立色（回退至 func_key_back_color） |
| `slash_key_text_color?` | slash 键文字独立色（回退至 func_key_text_color） |
| `slash_key_symbol_color?` | slash 键符号独立色（回退至 func_key_symbol_color） |
| `slash_key_border_color?` | slash 键边框独立色（回退至 func_key_border_color） |
| `slash_hilited_key_back_color?` | slash 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `slash_hilited_key_text_color?` | slash 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `slash_hilited_key_symbol_color?` | slash 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `semicolon_key_back_color?` | semicolon 键背景独立色（回退至 func_key_back_color） |
| `semicolon_key_text_color?` | semicolon 键文字独立色（回退至 func_key_text_color） |
| `semicolon_key_symbol_color?` | semicolon 键符号独立色（回退至 func_key_symbol_color） |
| `semicolon_key_border_color?` | semicolon 键边框独立色（回退至 func_key_border_color） |
| `semicolon_hilited_key_back_color?` | semicolon 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `semicolon_hilited_key_text_color?` | semicolon 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `semicolon_hilited_key_symbol_color?` | semicolon 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `exclam_key_back_color?` | exclam 键背景独立色（回退至 func_key_back_color） |
| `exclam_key_text_color?` | exclam 键文字独立色（回退至 func_key_text_color） |
| `exclam_key_symbol_color?` | exclam 键符号独立色（回退至 func_key_symbol_color） |
| `exclam_key_border_color?` | exclam 键边框独立色（回退至 func_key_border_color） |
| `exclam_hilited_key_back_color?` | exclam 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `exclam_hilited_key_text_color?` | exclam 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `exclam_hilited_key_symbol_color?` | exclam 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `quotedbl_key_back_color?` | quotedbl 键背景独立色（回退至 func_key_back_color） |
| `quotedbl_key_text_color?` | quotedbl 键文字独立色（回退至 func_key_text_color） |
| `quotedbl_key_symbol_color?` | quotedbl 键符号独立色（回退至 func_key_symbol_color） |
| `quotedbl_key_border_color?` | quotedbl 键边框独立色（回退至 func_key_border_color） |
| `quotedbl_hilited_key_back_color?` | quotedbl 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `quotedbl_hilited_key_text_color?` | quotedbl 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `quotedbl_hilited_key_symbol_color?` | quotedbl 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `numbersign_key_back_color?` | numbersign 键背景独立色（回退至 func_key_back_color） |
| `numbersign_key_text_color?` | numbersign 键文字独立色（回退至 func_key_text_color） |
| `numbersign_key_symbol_color?` | numbersign 键符号独立色（回退至 func_key_symbol_color） |
| `numbersign_key_border_color?` | numbersign 键边框独立色（回退至 func_key_border_color） |
| `numbersign_hilited_key_back_color?` | numbersign 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `numbersign_hilited_key_text_color?` | numbersign 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `numbersign_hilited_key_symbol_color?` | numbersign 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `dollar_key_back_color?` | dollar 键背景独立色（回退至 func_key_back_color） |
| `dollar_key_text_color?` | dollar 键文字独立色（回退至 func_key_text_color） |
| `dollar_key_symbol_color?` | dollar 键符号独立色（回退至 func_key_symbol_color） |
| `dollar_key_border_color?` | dollar 键边框独立色（回退至 func_key_border_color） |
| `dollar_hilited_key_back_color?` | dollar 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `dollar_hilited_key_text_color?` | dollar 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `dollar_hilited_key_symbol_color?` | dollar 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `percent_key_back_color?` | percent 键背景独立色（回退至 func_key_back_color） |
| `percent_key_text_color?` | percent 键文字独立色（回退至 func_key_text_color） |
| `percent_key_symbol_color?` | percent 键符号独立色（回退至 func_key_symbol_color） |
| `percent_key_border_color?` | percent 键边框独立色（回退至 func_key_border_color） |
| `percent_hilited_key_back_color?` | percent 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `percent_hilited_key_text_color?` | percent 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `percent_hilited_key_symbol_color?` | percent 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `ampersand_key_back_color?` | ampersand 键背景独立色（回退至 func_key_back_color） |
| `ampersand_key_text_color?` | ampersand 键文字独立色（回退至 func_key_text_color） |
| `ampersand_key_symbol_color?` | ampersand 键符号独立色（回退至 func_key_symbol_color） |
| `ampersand_key_border_color?` | ampersand 键边框独立色（回退至 func_key_border_color） |
| `ampersand_hilited_key_back_color?` | ampersand 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `ampersand_hilited_key_text_color?` | ampersand 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `ampersand_hilited_key_symbol_color?` | ampersand 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `apostrophe_key_back_color?` | apostrophe 键背景独立色（回退至 func_key_back_color） |
| `apostrophe_key_text_color?` | apostrophe 键文字独立色（回退至 func_key_text_color） |
| `apostrophe_key_symbol_color?` | apostrophe 键符号独立色（回退至 func_key_symbol_color） |
| `apostrophe_key_border_color?` | apostrophe 键边框独立色（回退至 func_key_border_color） |
| `apostrophe_hilited_key_back_color?` | apostrophe 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `apostrophe_hilited_key_text_color?` | apostrophe 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `apostrophe_hilited_key_symbol_color?` | apostrophe 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `parenleft_key_back_color?` | parenleft 键背景独立色（回退至 func_key_back_color） |
| `parenleft_key_text_color?` | parenleft 键文字独立色（回退至 func_key_text_color） |
| `parenleft_key_symbol_color?` | parenleft 键符号独立色（回退至 func_key_symbol_color） |
| `parenleft_key_border_color?` | parenleft 键边框独立色（回退至 func_key_border_color） |
| `parenleft_hilited_key_back_color?` | parenleft 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `parenleft_hilited_key_text_color?` | parenleft 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `parenleft_hilited_key_symbol_color?` | parenleft 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `parenright_key_back_color?` | parenright 键背景独立色（回退至 func_key_back_color） |
| `parenright_key_text_color?` | parenright 键文字独立色（回退至 func_key_text_color） |
| `parenright_key_symbol_color?` | parenright 键符号独立色（回退至 func_key_symbol_color） |
| `parenright_key_border_color?` | parenright 键边框独立色（回退至 func_key_border_color） |
| `parenright_hilited_key_back_color?` | parenright 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `parenright_hilited_key_text_color?` | parenright 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `parenright_hilited_key_symbol_color?` | parenright 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `asterisk_key_back_color?` | asterisk 键背景独立色（回退至 func_key_back_color） |
| `asterisk_key_text_color?` | asterisk 键文字独立色（回退至 func_key_text_color） |
| `asterisk_key_symbol_color?` | asterisk 键符号独立色（回退至 func_key_symbol_color） |
| `asterisk_key_border_color?` | asterisk 键边框独立色（回退至 func_key_border_color） |
| `asterisk_hilited_key_back_color?` | asterisk 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `asterisk_hilited_key_text_color?` | asterisk 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `asterisk_hilited_key_symbol_color?` | asterisk 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `plus_key_back_color?` | plus 键背景独立色（回退至 func_key_back_color） |
| `plus_key_text_color?` | plus 键文字独立色（回退至 func_key_text_color） |
| `plus_key_symbol_color?` | plus 键符号独立色（回退至 func_key_symbol_color） |
| `plus_key_border_color?` | plus 键边框独立色（回退至 func_key_border_color） |
| `plus_hilited_key_back_color?` | plus 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `plus_hilited_key_text_color?` | plus 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `plus_hilited_key_symbol_color?` | plus 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `minus_key_back_color?` | minus 键背景独立色（回退至 func_key_back_color） |
| `minus_key_text_color?` | minus 键文字独立色（回退至 func_key_text_color） |
| `minus_key_symbol_color?` | minus 键符号独立色（回退至 func_key_symbol_color） |
| `minus_key_border_color?` | minus 键边框独立色（回退至 func_key_border_color） |
| `minus_hilited_key_back_color?` | minus 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `minus_hilited_key_text_color?` | minus 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `minus_hilited_key_symbol_color?` | minus 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `colon_key_back_color?` | colon 键背景独立色（回退至 func_key_back_color） |
| `colon_key_text_color?` | colon 键文字独立色（回退至 func_key_text_color） |
| `colon_key_symbol_color?` | colon 键符号独立色（回退至 func_key_symbol_color） |
| `colon_key_border_color?` | colon 键边框独立色（回退至 func_key_border_color） |
| `colon_hilited_key_back_color?` | colon 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `colon_hilited_key_text_color?` | colon 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `colon_hilited_key_symbol_color?` | colon 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `less_key_back_color?` | less 键背景独立色（回退至 func_key_back_color） |
| `less_key_text_color?` | less 键文字独立色（回退至 func_key_text_color） |
| `less_key_symbol_color?` | less 键符号独立色（回退至 func_key_symbol_color） |
| `less_key_border_color?` | less 键边框独立色（回退至 func_key_border_color） |
| `less_hilited_key_back_color?` | less 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `less_hilited_key_text_color?` | less 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `less_hilited_key_symbol_color?` | less 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `equal_key_back_color?` | equal 键背景独立色（回退至 func_key_back_color） |
| `equal_key_text_color?` | equal 键文字独立色（回退至 func_key_text_color） |
| `equal_key_symbol_color?` | equal 键符号独立色（回退至 func_key_symbol_color） |
| `equal_key_border_color?` | equal 键边框独立色（回退至 func_key_border_color） |
| `equal_hilited_key_back_color?` | equal 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `equal_hilited_key_text_color?` | equal 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `equal_hilited_key_symbol_color?` | equal 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `greater_key_back_color?` | greater 键背景独立色（回退至 func_key_back_color） |
| `greater_key_text_color?` | greater 键文字独立色（回退至 func_key_text_color） |
| `greater_key_symbol_color?` | greater 键符号独立色（回退至 func_key_symbol_color） |
| `greater_key_border_color?` | greater 键边框独立色（回退至 func_key_border_color） |
| `greater_hilited_key_back_color?` | greater 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `greater_hilited_key_text_color?` | greater 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `greater_hilited_key_symbol_color?` | greater 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `question_key_back_color?` | question 键背景独立色（回退至 func_key_back_color） |
| `question_key_text_color?` | question 键文字独立色（回退至 func_key_text_color） |
| `question_key_symbol_color?` | question 键符号独立色（回退至 func_key_symbol_color） |
| `question_key_border_color?` | question 键边框独立色（回退至 func_key_border_color） |
| `question_hilited_key_back_color?` | question 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `question_hilited_key_text_color?` | question 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `question_hilited_key_symbol_color?` | question 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `at_key_back_color?` | at 键背景独立色（回退至 func_key_back_color） |
| `at_key_text_color?` | at 键文字独立色（回退至 func_key_text_color） |
| `at_key_symbol_color?` | at 键符号独立色（回退至 func_key_symbol_color） |
| `at_key_border_color?` | at 键边框独立色（回退至 func_key_border_color） |
| `at_hilited_key_back_color?` | at 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `at_hilited_key_text_color?` | at 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `at_hilited_key_symbol_color?` | at 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `bracketleft_key_back_color?` | bracketleft 键背景独立色（回退至 func_key_back_color） |
| `bracketleft_key_text_color?` | bracketleft 键文字独立色（回退至 func_key_text_color） |
| `bracketleft_key_symbol_color?` | bracketleft 键符号独立色（回退至 func_key_symbol_color） |
| `bracketleft_key_border_color?` | bracketleft 键边框独立色（回退至 func_key_border_color） |
| `bracketleft_hilited_key_back_color?` | bracketleft 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `bracketleft_hilited_key_text_color?` | bracketleft 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `bracketleft_hilited_key_symbol_color?` | bracketleft 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `backslash_key_back_color?` | backslash 键背景独立色（回退至 func_key_back_color） |
| `backslash_key_text_color?` | backslash 键文字独立色（回退至 func_key_text_color） |
| `backslash_key_symbol_color?` | backslash 键符号独立色（回退至 func_key_symbol_color） |
| `backslash_key_border_color?` | backslash 键边框独立色（回退至 func_key_border_color） |
| `backslash_hilited_key_back_color?` | backslash 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `backslash_hilited_key_text_color?` | backslash 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `backslash_hilited_key_symbol_color?` | backslash 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `bracketright_key_back_color?` | bracketright 键背景独立色（回退至 func_key_back_color） |
| `bracketright_key_text_color?` | bracketright 键文字独立色（回退至 func_key_text_color） |
| `bracketright_key_symbol_color?` | bracketright 键符号独立色（回退至 func_key_symbol_color） |
| `bracketright_key_border_color?` | bracketright 键边框独立色（回退至 func_key_border_color） |
| `bracketright_hilited_key_back_color?` | bracketright 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `bracketright_hilited_key_text_color?` | bracketright 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `bracketright_hilited_key_symbol_color?` | bracketright 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `asciicircum_key_back_color?` | asciicircum 键背景独立色（回退至 func_key_back_color） |
| `asciicircum_key_text_color?` | asciicircum 键文字独立色（回退至 func_key_text_color） |
| `asciicircum_key_symbol_color?` | asciicircum 键符号独立色（回退至 func_key_symbol_color） |
| `asciicircum_key_border_color?` | asciicircum 键边框独立色（回退至 func_key_border_color） |
| `asciicircum_hilited_key_back_color?` | asciicircum 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `asciicircum_hilited_key_text_color?` | asciicircum 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `asciicircum_hilited_key_symbol_color?` | asciicircum 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `underscore_key_back_color?` | underscore 键背景独立色（回退至 func_key_back_color） |
| `underscore_key_text_color?` | underscore 键文字独立色（回退至 func_key_text_color） |
| `underscore_key_symbol_color?` | underscore 键符号独立色（回退至 func_key_symbol_color） |
| `underscore_key_border_color?` | underscore 键边框独立色（回退至 func_key_border_color） |
| `underscore_hilited_key_back_color?` | underscore 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `underscore_hilited_key_text_color?` | underscore 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `underscore_hilited_key_symbol_color?` | underscore 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `grave_key_back_color?` | grave 键背景独立色（回退至 func_key_back_color） |
| `grave_key_text_color?` | grave 键文字独立色（回退至 func_key_text_color） |
| `grave_key_symbol_color?` | grave 键符号独立色（回退至 func_key_symbol_color） |
| `grave_key_border_color?` | grave 键边框独立色（回退至 func_key_border_color） |
| `grave_hilited_key_back_color?` | grave 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `grave_hilited_key_text_color?` | grave 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `grave_hilited_key_symbol_color?` | grave 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `braceleft_key_back_color?` | braceleft 键背景独立色（回退至 func_key_back_color） |
| `braceleft_key_text_color?` | braceleft 键文字独立色（回退至 func_key_text_color） |
| `braceleft_key_symbol_color?` | braceleft 键符号独立色（回退至 func_key_symbol_color） |
| `braceleft_key_border_color?` | braceleft 键边框独立色（回退至 func_key_border_color） |
| `braceleft_hilited_key_back_color?` | braceleft 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `braceleft_hilited_key_text_color?` | braceleft 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `braceleft_hilited_key_symbol_color?` | braceleft 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `bar_key_back_color?` | bar 键背景独立色（回退至 func_key_back_color） |
| `bar_key_text_color?` | bar 键文字独立色（回退至 func_key_text_color） |
| `bar_key_symbol_color?` | bar 键符号独立色（回退至 func_key_symbol_color） |
| `bar_key_border_color?` | bar 键边框独立色（回退至 func_key_border_color） |
| `bar_hilited_key_back_color?` | bar 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `bar_hilited_key_text_color?` | bar 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `bar_hilited_key_symbol_color?` | bar 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `braceright_key_back_color?` | braceright 键背景独立色（回退至 func_key_back_color） |
| `braceright_key_text_color?` | braceright 键文字独立色（回退至 func_key_text_color） |
| `braceright_key_symbol_color?` | braceright 键符号独立色（回退至 func_key_symbol_color） |
| `braceright_key_border_color?` | braceright 键边框独立色（回退至 func_key_border_color） |
| `braceright_hilited_key_back_color?` | braceright 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `braceright_hilited_key_text_color?` | braceright 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `braceright_hilited_key_symbol_color?` | braceright 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `asciitilde_key_back_color?` | asciitilde 键背景独立色（回退至 func_key_back_color） |
| `asciitilde_key_text_color?` | asciitilde 键文字独立色（回退至 func_key_text_color） |
| `asciitilde_key_symbol_color?` | asciitilde 键符号独立色（回退至 func_key_symbol_color） |
| `asciitilde_key_border_color?` | asciitilde 键边框独立色（回退至 func_key_border_color） |
| `asciitilde_hilited_key_back_color?` | asciitilde 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `asciitilde_hilited_key_text_color?` | asciitilde 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `asciitilde_hilited_key_symbol_color?` | asciitilde 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `ctrl_key_back_color?` | ctrl 键背景独立色（回退至 func_key_back_color） |
| `ctrl_key_text_color?` | ctrl 键文字独立色（回退至 func_key_text_color） |
| `ctrl_key_symbol_color?` | ctrl 键符号独立色（回退至 func_key_symbol_color） |
| `ctrl_key_border_color?` | ctrl 键边框独立色（回退至 func_key_border_color） |
| `ctrl_hilited_key_back_color?` | ctrl 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `ctrl_hilited_key_text_color?` | ctrl 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `ctrl_hilited_key_symbol_color?` | ctrl 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `alt_key_back_color?` | alt 键背景独立色（回退至 func_key_back_color） |
| `alt_key_text_color?` | alt 键文字独立色（回退至 func_key_text_color） |
| `alt_key_symbol_color?` | alt 键符号独立色（回退至 func_key_symbol_color） |
| `alt_key_border_color?` | alt 键边框独立色（回退至 func_key_border_color） |
| `alt_hilited_key_back_color?` | alt 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `alt_hilited_key_text_color?` | alt 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `alt_hilited_key_symbol_color?` | alt 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `enter_key_back_color?` | enter 键背景独立色（回退至 func_key_back_color） |
| `enter_key_text_color?` | enter 键文字独立色（回退至 func_key_text_color） |
| `enter_key_symbol_color?` | enter 键符号独立色（回退至 func_key_symbol_color） |
| `enter_key_border_color?` | enter 键边框独立色（回退至 func_key_border_color） |
| `enter_hilited_key_back_color?` | enter 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `enter_hilited_key_text_color?` | enter 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `enter_hilited_key_symbol_color?` | enter 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `space_key_back_color?` | space 键背景独立色（回退至 key_back_color） |
| `space_key_text_color?` | space 键文字独立色（回退至 key_text_color） |
| `space_key_symbol_color?` | space 键符号独立色（回退至 key_symbol_color） |
| `space_key_border_color?` | space 键边框独立色（回退至 key_border_color） |
| `space_hilited_key_back_color?` | space 键高亮背景独立色（回退至 hilited_key_back_color） |
| `space_hilited_key_text_color?` | space 键高亮文字独立色（回退至 hilited_key_text_color） |
| `space_hilited_key_symbol_color?` | space 键高亮符号独立色（回退至 hilited_key_symbol_color） |
| `switch_key_back_color?` | switch 键背景独立色（回退至 func_key_back_color） |
| `switch_key_text_color?` | switch 键文字独立色（回退至 func_key_text_color） |
| `switch_key_symbol_color?` | switch 键符号独立色（回退至 func_key_symbol_color） |
| `switch_key_border_color?` | switch 键边框独立色（回退至 func_key_border_color） |
| `switch_hilited_key_back_color?` | switch 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `switch_hilited_key_text_color?` | switch 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `switch_hilited_key_symbol_color?` | switch 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `tab_key_back_color?` | tab 键背景独立色（回退至 func_key_back_color） |
| `tab_key_text_color?` | tab 键文字独立色（回退至 func_key_text_color） |
| `tab_key_symbol_color?` | tab 键符号独立色（回退至 func_key_symbol_color） |
| `tab_key_border_color?` | tab 键边框独立色（回退至 func_key_border_color） |
| `tab_hilited_key_back_color?` | tab 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `tab_hilited_key_text_color?` | tab 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `tab_hilited_key_symbol_color?` | tab 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `capslock_key_back_color?` | capslock 键背景独立色（回退至 func_key_back_color） |
| `capslock_key_text_color?` | capslock 键文字独立色（回退至 func_key_text_color） |
| `capslock_key_symbol_color?` | capslock 键符号独立色（回退至 func_key_symbol_color） |
| `capslock_key_border_color?` | capslock 键边框独立色（回退至 func_key_border_color） |
| `capslock_hilited_key_back_color?` | capslock 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `capslock_hilited_key_text_color?` | capslock 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `capslock_hilited_key_symbol_color?` | capslock 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `escape_key_back_color?` | escape 键背景独立色（回退至 func_key_back_color） |
| `escape_key_text_color?` | escape 键文字独立色（回退至 func_key_text_color） |
| `escape_key_symbol_color?` | escape 键符号独立色（回退至 func_key_symbol_color） |
| `escape_key_border_color?` | escape 键边框独立色（回退至 func_key_border_color） |
| `escape_hilited_key_back_color?` | escape 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `escape_hilited_key_text_color?` | escape 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `escape_hilited_key_symbol_color?` | escape 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `clear_key_back_color?` | clear 键背景独立色（回退至 func_key_back_color） |
| `clear_key_text_color?` | clear 键文字独立色（回退至 func_key_text_color） |
| `clear_key_symbol_color?` | clear 键符号独立色（回退至 func_key_symbol_color） |
| `clear_key_border_color?` | clear 键边框独立色（回退至 func_key_border_color） |
| `clear_hilited_key_back_color?` | clear 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `clear_hilited_key_text_color?` | clear 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `clear_hilited_key_symbol_color?` | clear 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `up_key_back_color?` | up 键背景独立色（回退至 func_key_back_color） |
| `up_key_text_color?` | up 键文字独立色（回退至 func_key_text_color） |
| `up_key_symbol_color?` | up 键符号独立色（回退至 func_key_symbol_color） |
| `up_key_border_color?` | up 键边框独立色（回退至 func_key_border_color） |
| `up_hilited_key_back_color?` | up 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `up_hilited_key_text_color?` | up 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `up_hilited_key_symbol_color?` | up 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `down_key_back_color?` | down 键背景独立色（回退至 func_key_back_color） |
| `down_key_text_color?` | down 键文字独立色（回退至 func_key_text_color） |
| `down_key_symbol_color?` | down 键符号独立色（回退至 func_key_symbol_color） |
| `down_key_border_color?` | down 键边框独立色（回退至 func_key_border_color） |
| `down_hilited_key_back_color?` | down 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `down_hilited_key_text_color?` | down 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `down_hilited_key_symbol_color?` | down 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `left_key_back_color?` | left 键背景独立色（回退至 func_key_back_color） |
| `left_key_text_color?` | left 键文字独立色（回退至 func_key_text_color） |
| `left_key_symbol_color?` | left 键符号独立色（回退至 func_key_symbol_color） |
| `left_key_border_color?` | left 键边框独立色（回退至 func_key_border_color） |
| `left_hilited_key_back_color?` | left 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `left_hilited_key_text_color?` | left 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `left_hilited_key_symbol_color?` | left 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `right_key_back_color?` | right 键背景独立色（回退至 func_key_back_color） |
| `right_key_text_color?` | right 键文字独立色（回退至 func_key_text_color） |
| `right_key_symbol_color?` | right 键符号独立色（回退至 func_key_symbol_color） |
| `right_key_border_color?` | right 键边框独立色（回退至 func_key_border_color） |
| `right_hilited_key_back_color?` | right 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `right_hilited_key_text_color?` | right 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `right_hilited_key_symbol_color?` | right 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `lookup_key_back_color?` | lookup 键背景独立色（回退至 func_key_back_color） |
| `lookup_key_text_color?` | lookup 键文字独立色（回退至 func_key_text_color） |
| `lookup_key_symbol_color?` | lookup 键符号独立色（回退至 func_key_symbol_color） |
| `lookup_key_border_color?` | lookup 键边框独立色（回退至 func_key_border_color） |
| `lookup_hilited_key_back_color?` | lookup 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `lookup_hilited_key_text_color?` | lookup 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `lookup_hilited_key_symbol_color?` | lookup 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `num_row_key_back_color?` | num_row 键背景独立色（回退至 func_key_back_color） |
| `num_row_key_text_color?` | num_row 键文字独立色（回退至 func_key_text_color） |
| `num_row_key_symbol_color?` | num_row 键符号独立色（回退至 func_key_symbol_color） |
| `num_row_key_border_color?` | num_row 键边框独立色（回退至 func_key_border_color） |
| `num_row_hilited_key_back_color?` | num_row 键高亮背景独立色（回退至 func_hilited_key_back_color） |
| `num_row_hilited_key_text_color?` | num_row 键高亮文字独立色（回退至 func_hilited_key_text_color） |
| `num_row_hilited_key_symbol_color?` | num_row 键高亮符号独立色（回退至 func_hilited_key_symbol_color） |
| `top_row_key_back_color?` | top_row 键背景独立色（回退至 mainkey_key_back_color） |
| `top_row_key_text_color?` | top_row 键文字独立色（回退至 mainkey_key_text_color） |
| `top_row_key_symbol_color?` | top_row 键符号独立色（回退至 mainkey_key_symbol_color） |
| `top_row_key_border_color?` | top_row 键边框独立色（回退至 mainkey_key_border_color） |
| `top_row_hilited_key_back_color?` | top_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `top_row_hilited_key_text_color?` | top_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `top_row_hilited_key_symbol_color?` | top_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `home_row_key_back_color?` | home_row 键背景独立色（回退至 mainkey_key_back_color） |
| `home_row_key_text_color?` | home_row 键文字独立色（回退至 mainkey_key_text_color） |
| `home_row_key_symbol_color?` | home_row 键符号独立色（回退至 mainkey_key_symbol_color） |
| `home_row_key_border_color?` | home_row 键边框独立色（回退至 mainkey_key_border_color） |
| `home_row_hilited_key_back_color?` | home_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `home_row_hilited_key_text_color?` | home_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `home_row_hilited_key_symbol_color?` | home_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `bottom_row_key_back_color?` | bottom_row 键背景独立色（回退至 mainkey_key_back_color） |
| `bottom_row_key_text_color?` | bottom_row 键文字独立色（回退至 mainkey_key_text_color） |
| `bottom_row_key_symbol_color?` | bottom_row 键符号独立色（回退至 mainkey_key_symbol_color） |
| `bottom_row_key_border_color?` | bottom_row 键边框独立色（回退至 mainkey_key_border_color） |
| `bottom_row_hilited_key_back_color?` | bottom_row 键高亮背景独立色（回退至 mainkey_hilited_key_back_color） |
| `bottom_row_hilited_key_text_color?` | bottom_row 键高亮文字独立色（回退至 mainkey_hilited_key_text_color） |
| `bottom_row_hilited_key_symbol_color?` | bottom_row 键高亮符号独立色（回退至 mainkey_hilited_key_symbol_color） |
| `mainkey_key_back_color?` | mainkey 键背景独立色（回退至 key_back_color） |
| `mainkey_key_text_color?` | mainkey 键文字独立色（回退至 key_text_color） |
| `mainkey_key_symbol_color?` | mainkey 键符号独立色（回退至 key_symbol_color） |
| `mainkey_key_border_color?` | mainkey 键边框独立色（回退至 key_border_color） |
| `mainkey_hilited_key_back_color?` | mainkey 键高亮背景独立色（回退至 hilited_key_back_color） |
| `mainkey_hilited_key_text_color?` | mainkey 键高亮文字独立色（回退至 hilited_key_text_color） |
| `mainkey_hilited_key_symbol_color?` | mainkey 键高亮符号独立色（回退至 hilited_key_symbol_color） |
