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

---@class Theme
--- 主题根表
---@field name? string # 主题名称
---@field version? string # 主题版本
---@field author? string # 主题作者
---@field extends? string|string[] # 继承的父主题 id，可为字符串或字符串列表
---@field style? GeneralStyle # 全局样式
---@field liquid_keyboard? LiquidKeyboard # 液态键盘配置
---@field preset_color_schemes? ColorScheme[] # 配色方案列表
---@field palettes? table<string, table<string, string>> # 调色板表：palette 名 → 颜色 token → 颜色值
---@field appearance? Appearance # 默认亮/暗配色方案
---@field key_styles? table<string, KeyStyle> # 按键颜色样式角色
---@field tool_bar? ToolBar # 工具栏
---@field candidates_tool? CandidatesTool # 候选工具栏
---@field preset_keyboards? table<string, TextKeyboard> # 预设键盘布局表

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
---@field colors? table<string, string> # 语义颜色角色映射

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
---@field auto_caps? boolean # 自动句首大写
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
---@field reset_ascii_mode_on_focus_change? boolean # 焦点变更时重置 ascii 模式
---@field content_padding? integer # 裁切边距
---@field vertical_gap? integer # 键盘行距
---@field background_folder? string # 背景图子目录
---@field enter_label_mode? integer # 回车键文本模式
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
---@field style? string # 引用的 key_styles 名称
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
---@field popup? string|ActionSpec[] # 长按弹出按键列表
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
---@field reset_ascii_mode? boolean # 重置 ASCII 模式
---@field label_transform? string # 标签大小写转换：none/uppercase
---@field lock? boolean # 切换应用时锁定键盘
---@field ascii_keyboard? string # ASCII 模式切换的键盘 id
---@field landscape_keyboard? string # 横屏键盘 id
---@field key_xlit? string # 按键映射表
---@field sound_theme? string # 音效主题
---@field landscape_split_percent? integer # 横屏分体比例
---@field import_preset? string # 导入预设键盘
---@field navbar? boolean # 显示系统导航栏
---@field sidebar_mode? boolean # 侧栏模式
---@field sidebar_layout? any # 侧栏布局配置
---@field keyboard_padding_top? integer # 键盘顶部留白
---@field sidebar_width? number # 侧栏宽度比例
---@field sidebar_position? string # 侧栏位置：left/right
---@field sidebar_span_rows? integer # 侧栏跨行数
---@field sidebar_show_items? integer # 侧栏显示项数
---@field sidebar_text_size? number # 侧栏字号
---@field sidebar_symbols? string[] # 侧栏符号表
---@field dynamic_mode? boolean # 动态键盘模式
---@field dynamic_original? string # 动态键盘原始键盘 id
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
---@field sequence? string|ActionSpec[] # 多步动作序列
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
---@field keys? string|LiquidKeyboardItem[] # 按键列表（字符串或对象）

---@class LiquidKeyboard
--- 液态键盘
---@field columns? integer # 列数
---@field rows? integer # 行数
---@field bottom_padding? integer # 底部内边距
---@field keyboards? LiquidKeyboardEntry[] # 分类列表

---@param t Theme
---@return Theme
function theme(t) end

---@param t GeneralStyle
---@return GeneralStyle
function style(t) end

---@param t TextKeyboard
---@return TextKeyboard
function keyboard(t) end

---@param t KeyboardRow
---@return KeyboardRow
function row(t) end

---@param t TextKey
---@return TextKey
function key(t) end

---@param t ActionSpec
---@return ActionSpec
function action(t) end

---@param id string
---@param t ColorScheme
---@return ColorScheme
function scheme(id, t) end

---@param t Palette
---@return Palette
function palette(t) end

---@param t table<string, KeyStyle>
---@return table<string, KeyStyle>
function key_styles(t) end

---@param t ToolBar
---@return ToolBar
function toolbar(t) end

---@param t ToolBarButton
---@return ToolBarButton
function btn(t) end

---@param t ButtonBackground
---@return ButtonBackground
function bg(t) end

---@param t ButtonForeground
---@return ButtonForeground
function fg(t) end

---@param t LiquidKeyboard
---@return LiquidKeyboard
function liquid(t) end

---@generic T
---@param a T
---@param b T
---@return T
function merge(a, b) end

---@generic T
---@param t T[]
---@param pos integer
---@param val T
---@return T[]
function insert(t, pos, val) end

---@param name string
---@return any
function require(name) end

---@param name string
---@return any
function safe_require(name) end
