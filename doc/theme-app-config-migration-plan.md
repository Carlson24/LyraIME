<!--
SPDX-FileCopyrightText: 2015 - 2026 Rime community

SPDX-License-Identifier: GPL-3.0-or-later
-->

# 主题配置迁入 App 迁移计划

> 状态：阶段一、阶段二（侧栏/液态键盘/工具栏与候选菜单配置）、阶段三内部字段清理、阶段四布局包分离、阶段五 App 设置重组与偏好 key 命名迁移已完成并真机验证；后续可选优化为图形化动作编辑器与进一步清理主题内默认模板
> 范围：主题 Lua DSL / Schema、Kotlin 模型与运行时、AppPrefs、设置页、外部主题迁移与真机验证
> 相关文档：`doc/theme-refactor-plan.md`、`doc/theme-defaults.md`、`doc/theme-dsl.lua`

## 1. 背景与目标

主题系统在 `doc/theme-refactor-plan.md` 完成后已经具备结构化 Lua DSL，但 Schema 中仍把**用户偏好、设备相关参数、布局功能内容**与**视觉设计**混在一起。近期已经把若干纯用户配置迁出主题：

- `d9aaacad`：候选窗口样式迁入 `AppPrefs.Candidates`；
- `2d61338b`：同步输入配置迁入 `AppPrefs.SyncInput`；
- `8f089ba1`：预编辑配置迁入 `AppPrefs.Preedit`；
- `0788596b`：键盘字体列表迁入 `ThemePrefs.themeFontList` / `ThemeFontList`。

本次迁移目标：

1. 按“主题负责视觉设计、App 负责用户偏好”的边界继续收敛字段；
2. 主题中只保留可跨设备复用的视觉设计、配色与资产默认值；
3. 用户行为偏好迁入 `AppPrefs` / `ThemePrefs`，避免改用户习惯需要改主题文件；
4. 对确实存在“主题/布局差异化设计”的视觉几何字段，不直接删除，改为**主题默认 + App 可选覆盖**；
5. 旧主题获得明确的校验/迁移提示，避免静默降级；
6. 每个阶段都完成 schema 生成、单元测试、debug 包构建和真机验证。

### 判定原则

| 类型 | 归属 | 例子 |
|---|---|---|
| 视觉设计、配色、样式角色、资产引用 | 主题 | `palettes`、`preset_color_schemes`、`key_styles`、`background_folder`、按键 `offset`/`round_corner`/`shadow`/`border` |
| 用户行为偏好、设备/无障碍选择 | App 设置 | `keyboard_order`、`auto_caps`、ASCII 重置、导航栏、键盘锁定、分体比例 |
| 主题/布局差异化视觉几何 | 主题默认 + App 覆盖 | 候选区高度/间距/注释位置、侧栏宽度/位置/跨行数 |
| 功能布局内容（按键与动作） | 键盘布局，长期与视觉主题分离 | `preset_keyboards` 的 `rows`/`keys`/`actions` |
| 运行时状态/内部字段 | 不进入主题 Schema | `dynamic_mode`、`dynamic_original`、`import_preset` |

### 关键约束

- 不保留主题字段与 AppPrefs 双份来源：纯用户偏好直接从主题 Schema/模型中删除；
- 对候选区、侧栏等视觉几何采用“跟随主题”的覆盖机制，默认不改变现有主题外观；
- 沿用项目现有严格校验：`themeJsonFormat` 的 `ignoreUnknownKeys = false`，Lua sandbox 与 `ThemeSchemaValidator` 都会校验；
- 所有生成文件必须与 `schema/theme-schema.json` 同步提交；
- 真机验证只操作设备 `$K90PM`（`adb-23fa720b-cTKGBV._adb-tls-connect._tcp`），不要影响另一台已连接设备。

---

## 2. 现状基线

### 2.1 主题 Schema 与生成链

- Schema 唯一来源：`schema/theme-schema.json`
- 生成脚本：`script/generate_theme_schema.py`
- 生成命令：

  ```bash
  ./gradlew :app:generateThemeSchema
  ./gradlew :app:checkThemeSchema
  ```

- 生成产物：
  - `app/src/main/builtin-assets/theme/theme_schema.lua`
  - `app/src/main/builtin-assets/theme/theme_schema.json`
  - `doc/theme-dsl.lua`
  - `doc/theme-defaults.md`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeBuiltinFallbacks.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeBuiltinKeyStyles.kt`

### 2.2 主题加载、缓存与校验

- 加载：`ThemeLoader` / `ThemeManager` / `ThemeLoader.CACHE_VERSION = 3`
- 缓存：`<externalFilesDir>/themes/build/<id>.json`
- 严格模型：`ThemeJson.kt` 中 `ignoreUnknownKeys = false`
- 校验：
  - Lua 沙箱执行阶段：`theme_schema.lua`（由 Schema 生成）
  - Kotlin 侧：`ThemeSchemaValidator`（由 `theme_schema.json` 驱动）
  - `ThemeChecker` 负责展示错误，并在 schema 变更后通过 `migrations` 提示迁移
- 动态键盘：`KeyboardWindow` 中 `DynamicController` 使用 `dynamic_mode` / `dynamic_original`
- 布局别名解析：`KeyboardWindow.selectKeyboardConfig` 使用 `import_preset`
- 布局顺序：`Theme.keyboardOrder` → `ThemeManager.parseResolvedTheme` 中 `orderKeyboardNames(...)`

### 2.3 外部验证主题现状

验证主题目录：`/home/carlson/Projects/rime-config/themes`。

需要特别关注的实际内容：

- `NekoCatppuccin/theme.lua`
  - `keyboard_order = require("keyboard_order")`
  - `style = merge(require("style.general"), style { keyboard_height = 255, keyboard_height_land = 150 })`
- `NekoCatppuccin/keyboard_order.lua`
  - 18 个布局 id 的用户排列顺序
- `NekoCatppuccin/style/general.lua`
  - 行为字段：`enter_label_mode = 3`、`auto_caps = false`、`reset_ascii_mode_on_focus_change = false`
  - 候选区字段：`candidate_view_height = 35`、`candidate_padding = 7`、`candidate_spacing = 1.0`、`candidate_text_vertical_bias = 0.85`、`candidate_border = 0`、`candidate_border_round = 0`、`candidate_corner_radius = 10`、`candidate_label = true`、`comment_height = 3`、`comment_vertical_bias = 0.1`、`comment_position = "OVERLAY"`
  - 主题文案：`enter_labels = { ... }`（使用 `ic@*` 图标文本）
  - 侧栏：`sidebar_round_corner = -1`
  - 其他视觉字段：`horizontal_gap`、`vertical_gap`、`content_padding`、`popup_*`、`fonts`、`shadow`、`border`、`round_corner`
- `NekoCatppuccinPad.lua`
  - `extends = "NekoCatppuccin"`
  - `style = { keyboard_height = 285, keyboard_height_land = 150, candidate_view_height = 40 }`
- `NekoCatppuccin/layouts/factory.lua`
  - `lock = false`
- `NekoCatppuccin/layouts/special/settings.lua`
  - `navbar = true`
- `NekoCatppuccin/layouts/lssp/dynamic_first.lua`
  - `dynamic_mode = true`、`dynamic_original = "wanlssp"`
- `NekoCatppuccin/layouts/base/14keys_num_sidebar.lua`
  - `sidebar_mode = true`、`sidebar_layout = "keyboard"`、`sidebar_width = F.width.sidebar_small`、`sidebar_text_size = 14`、`sidebar_position = "left"`、`sidebar_span_rows = 4`、`sidebar_show_items = 4`、`sidebar_symbols = {...}`
- `NekoCatppuccin/layouts/base/t9.lua`
  - `sidebar_mode = true`、`sidebar_layout = { keys = "keyboard", segment_alias = true }`、`sidebar_width = F.width.sidebar`、`sidebar_position = "left"`、`sidebar_span_rows = 3`、`sidebar_show_items = 4`、`sidebar_symbols = {...}`
- `NekoCatppuccin/ui/toolbar.lua`、`ui/candidates.lua`、`ui/liquid.lua`
  - 工具栏按钮、候选菜单、液态键盘分类/网格配置
- 内建主题 `app/src/main/builtin-assets/themes/catppuccin.lua`
  - 候选区/行为字段使用另一套默认值（如 `candidate_view_height = 28`、`candidate_corner_radius = 5`、`comment_position = "RIGHT"` 等）

**结论**：候选区/注释区与侧栏几何不能简单彻底删除——`NekoCatppuccin`、`NekoCatppuccinPad`、内建 `catppuccin` 乃至不同布局之间存在明确差异。因此采用分层迁移策略：

1. 纯用户行为偏好：彻底迁入 AppPrefs，从 Schema 删除；
2. 视觉几何/显示字段：主题与布局保留默认值，AppPrefs 提供可选的“跟随主题/自定义”覆盖；
3. 功能内容（工具栏/液态键盘等）：后续阶段再做结构化迁移。

---

## 3. 迁移阶段总览

| 阶段 | 内容 | 目标 |
|---|---|---|
| 阶段一 | `keyboard_order`、行为开关、候选/注释覆盖层 | `ThemePrefs` / `AppPrefs` + 覆盖解析 |
| 阶段二 | 侧栏覆盖层、工具栏/候选栏功能内容、液态键盘网格 | App 覆盖/用户配置 |
| 阶段三 | `dynamic_mode`/`dynamic_original`/`import_preset` 清理，布局与视觉主题分离 | 结构解耦 |
| 始终留在主题 | 配色、`key_styles`、`appearance`、背景资产、按键视觉几何 | 不变 |

每个阶段独立成 PR，独立通过测试与真机验证。

---

## 4. 阶段一：高优先级迁移

### 4.1 彻底迁移到 App 的字段

#### 4.1.1 `keyboard_order`

| 项目 | 内容 |
|---|---|
| 现在 | `Theme.keyboard_order`，默认 `[]`；`ThemeManager.parseResolvedTheme` 读取 `theme.keyboardOrder` |
| 迁移后 | `AppPrefs.Keyboard.keyboardOrder`，key `keyboard_layout_order`，存储 JSON 字符串列表（阶段五重命名迁移） |
| 默认值 | 空列表（自然布局顺序） |
| Schema | 从 `Theme` shape 删除 `keyboard_order`；`Theme.migrations` 增加提示 |
| 模型 | `Theme.kt` 删除 `keyboardOrder` |
| 运行时 | `ThemeManager` 读取 `ThemePrefs`；`orderKeyboardNames` 保留纯函数；移除 `ThemeChecker` 中的 `findKeyboardOrderIssue(resolved)` 调用 |
| 校验 | `findKeyboardOrderIssue` 改造成 AppPrefs 值解析/校验，未知/重复 id 防御性忽略 |
| 监听刷新 | 在 `ThemePrefs` 注册 `KEYBOARD_ORDER` 变化监听，重新计算 `keyboardJsons` 顺序并通知界面 |
| 旧逻辑 | `ThemeKeyboardOrder.kt` 中面向主题 JSON 的 issue 检测不再用于主题校验 |
| UI | 在布局选择器/主题设置提供布局排序能力；`ThemeSettingsScreen` 的 `excludedPreferenceKeys` 排除应排除的新 key 以避免重复展示 |

外部主题迁移：

- `NekoCatppuccin/theme.lua` 删除 `keyboard_order = require("keyboard_order")`；
- 通过新布局排序 UI（或一次性迁移）把 `NekoCatppuccin/keyboard_order.lua` 的 18 项顺序写入 `ThemePrefs.keyboardOrder`，然后删除 `keyboard_order.lua` 引用和文件；
- 更新 `rime-config/themes/README.md` 中关于主题 `keyboard_order` 的示例和说明；
- 真机验证 `.prior` / `.next`、布局选择器与智能匹配的布局遍历顺序与旧行为一致。

#### 4.1.2 键盘行为开关

| 旧主题字段 | 默认值 | 新归属 | 新 key | 主要替换点 |
|---|---|---|---|---|
| `style.auto_caps` | `false` | `AppPrefs.Keyboard` | `keyboard_auto_caps` | `KeyboardWindow.kt`（焦点/大写逻辑，约 660 行） |
| `style.reset_ascii_mode_on_focus_change` | `false` | `AppPrefs.Keyboard` | `keyboard_reset_ascii_on_focus` | `KeyboardWindow.kt`（约 647 行） |
| `style.enter_label_mode` | `0` | `AppPrefs.Keyboard` | `keyboard_enter_label_mode` | `EnterKeyDisplayDelegate.kt`（`Mode.entries[...]`） |
| `TextKeyboard.lock` | `false` | `AppPrefs.Keyboard` | `keyboard_lock_on_app_switch` | `Keyboard.kt`、`KeyboardWindow.kt`（`isLock` / `lastLockKeyboardId`） |
| `TextKeyboard.reset_ascii_mode` | `false` | `AppPrefs.Keyboard` | `keyboard_reset_ascii_on_switch` | `Keyboard.kt`、`KeyboardWindow.kt` |
| `TextKeyboard.navbar` | `false` | `AppPrefs.Advanced` | `keyboard_show_navbar` | `KeyboardWindow.kt`（`navbar` 分支） |
| `TextKeyboard.landscape_split_percent` | `0` | 复用 `AppPrefs.Keyboard.splitSpacePercent`（`keyboard_split_space`） | 不新增 key | `Keyboard.kt` 中 `preferredSplitPercent` / `landscapePercent` |

说明：

- `landscape_split_percent` 当前主题默认 `0` 时会回退到 `preferredSplitPercent`（默认 100），迁移后保持有效默认值为 100；删除 `selfConfig?.landscapeSplitPercent` 分支，统一读取现有分体比例偏好。
- `style.enter_labels` **暂时保留在主题**：它是图标/文案映射，属于主题内容与本地化资源（`NekoCatppuccin` 使用 `ic@web`、`ic@check` 等），不属于第一阶段要迁入 App 的用户偏好。如果后续需要允许用户自定义每个回车文案，再增加 App 覆盖层，避免第一阶段引入 7 个文本项编辑 UI。
- `TextKeyboard.ascii_mode`、`ascii_keyboard`、`landscape_keyboard` 保留在布局模型：它们描述具体键盘布局的默认模式与布局引用，属于布局语义。

模型/校验修改：

- `schema/theme-schema.json`：
  - `GeneralStyle` 删除 `auto_caps`、`reset_ascii_mode_on_focus_change`、`enter_label_mode`；
  - `TextKeyboard` 删除 `lock`、`reset_ascii_mode`、`navbar`、`landscape_split_percent`；
  - 在对应 shape 的 `migrations` 中添加逐项提示（如 `"auto_caps has been moved to app settings; remove it from the theme"`）。
- `GeneralStyle.kt`：删除对应属性（保留 `enterLabels`/`enterLabel` 及候选/注释/侧栏字段）。
- `TextKeyboard.kt`：
  - 数据类删除对应属性；
  - `serializeKeyboard` 写回 map 时移除这些键；
  - `TextKeyboardSerializer.deserialize` 移除读取逻辑；
  - `ThemeModelFields.textKeyboardAllowed` 删除这些键；
  - `ThemeModelFields.textKeyboardLegacy` 增加迁移提示；
  - `isStructurallyIdenticalTo` 同步更新。
- `EnterKeyDisplayDelegate`：`mode` 改为从 `AppPrefs.Keyboard.enterLabelMode` 读取；关注偏好变化刷新或每次使用 delegate 读取。
- `Keyboard.kt` / `KeyboardWindow.kt`：把构造时缓存的 `val` 改为偏好属性/delegate；注意偏好变化后需要刷新或重建键盘窗口，不能出现“设置已改但键盘未刷新”。
- `KeyboardWindow` 中 `lock` / `reset_ascii_mode` / `navbar` 相关逻辑改为读取偏好；`navbar` 可能需要在偏好变化时 attach/detach `inputBarDelegate.navBar`。

### 4.2 候选区/注释区：主题默认 + App 覆盖

#### 4.2.1 迁移字段

保留在主题 Schema 与 `GeneralStyle` 中，但运行时从解析层读取有效值：

| 旧 `GeneralStyle` 字段 | 默认值 | App 覆盖 key（`AppPrefs.Candidates`） | 覆盖项类型 |
|---|---|---|---|
| `candidate_border` | `0` | `candidate_bar_border` | Int dp，0–16 |
| `candidate_border_round` | `0` | `candidate_bar_border_round` | Float dp，0–32 |
| `candidate_padding` | `0` | `candidate_bar_padding` | Int dp，0–32 |
| `candidate_spacing` | `0` | `candidate_bar_spacing` | Float dp，0–32 |
| `candidate_text_vertical_bias` | `1` | `candidate_bar_text_vertical_bias` | Float，0–2，步长 0.1 |
| `candidate_view_height` | `28` | `candidate_bar_height` | Int dp，16–80 |
| `candidate_corner_radius` | `5` | `candidate_item_corner_radius` | Float dp，0–32 |
| `candidate_label` | `false` | `candidate_show_label` | Switch |
| `comment_height` | `12` | `candidate_comment_height` | Int dp，0–60 |
| `comment_position` | `RIGHT` | `candidate_comment_position` | Enum `RIGHT/TOP/OVERLAY` |
| `comment_vertical_bias` | `0` | `candidate_comment_vertical_bias` | Float，-1–1，步长 0.1 |

“覆盖项”语义：每个字段新增“跟随主题”状态（默认未设置）。可用以下任一实现：

- 数值字段使用哨兵值（例如 `-1` / `Float.NaN` / `""`）表示跟随主题；
- 或统一通过 `SharedPreferences.contains(key)` / 自定义 nullable delegate 判断是否手动设置；
- 枚举字段使用空字符串/`FOLLOW_THEME` 枚举表示跟随主题。

#### 4.2.2 解析层与运行时

新增统一解析层（建议 `rawValue.resolver` 风格的 `CandidateStyleResolver`，放在 `data/theme` 或 `data/theme/runtime`）：

```text
AppPrefs 已设置的覆盖值
  > 当前主题 GeneralStyle 字段（含继承合并后的值）
  > schema 默认值
```

改造调用点：

| 文件 | 使用字段 |
|---|---|
| `ime/bar/InputBarDelegate.kt` | `candidateViewHeight + commentHeight`、`candidateBorder`、`candidateBorderRound` |
| `ime/bar/ui/ButtonsBarUi.kt` | 按钮默认尺寸（`candidateViewHeight + commentHeight`） |
| `ime/bar/ui/KeyboardNavBar.kt` | 导航栏尺寸 |
| `ime/bar/ui/TabUi.kt` | 标签默认尺寸 |
| `ime/bar/ui/CandidateUi.kt` | `candidatePadding` |
| `ime/candidates/CandidateItemUi.kt` | `commentPosition`、`commentVerticalBias`、`candidateTextVerticalBias`、`candidateViewHeight`、`candidateCornerRadius`、`candidatePadding` |
| `ime/candidates/compact/CompactCandidateDelegate.kt` | `candidateSpacing` |
| `ime/candidates/compact/CompactCandidateViewAdapter.kt` | `candidateLabel` |
| `ime/candidates/unrolled/UnrolledCandidateLayout.kt` | `candidateBorder`、`candidateBorderRound` |
| `ime/candidates/unrolled/nav/CandidatesToolView.kt` | `candidateSpacing` |
| `ime/candidates/unrolled/window/BaseUnrolledCandidateWindow.kt` | `candidateSpacing` |
| `ime/candidates/unrolled/window/FlexboxUnrolledCandidateWindow.kt` | 项目高度（`candidateViewHeight + commentHeight`） |
| `ime/candidates/popup/LabeledCandidateItemUi.kt` | 当前读取 `candidateCornerRadius`；明确改为新覆盖项 `candidateItemCornerRadius` 或复用窗口圆角，二选一并写入迁移说明 |
| `ime/segments/SegmentsWindow.kt` | 窗口尺寸 |
| `ime/switches/SwitchOptionWindow.kt` | 窗口尺寸 |
| `ime/symbol/LiquidTabsUi.kt` | `candidatePadding` |

刷新机制：

- `TrimeInputMethodService.kt` 已对 `prefs.candidates` 注册 `registerOnChangeListener(recreateCandidatesViewListener)`；
- 确认候选条内嵌在 `InputBarDelegate` 时也能响应偏好变化：必要时新增 `candidates` 监听，更新输入栏高度/边框/内边距，或触发重建路径；
- 避免 `private val` 只在构造时读取一次主题字段导致偏好变化不刷新。

#### 4.2.3 设置 UI

- `SimpleSettingsScreens.kt` 的 `CandidatesSettingsScreen` 已有 `candidateWindowBehaviorKeys` 与 `candidateWindowStyleKeys` 分组；
- 新增 `candidateBarStyleKeys`（覆盖层 key 集合）与“候选栏样式”分组，与“悬浮候选窗样式”区分；
- 每个覆盖项的 UI 需要显示当前是“跟随主题”还是自定义值，并支持恢复跟随主题；
- 新增字符串资源到：
  - `app/src/main/res/values/strings.xml`
  - `app/src/main/res/values-zh-rCN/strings.xml`
  - `app/src/main/res/values-zh-rTW/strings.xml`
- `candidate_comment_position` 的枚举 UI 按项目 `PreferenceDelegateEnum` / `list` 模式实现。

### 4.3 缓存与旧主题迁移

- `ThemeLoader.CACHE_VERSION` 从 `3` 升到 `4`：旧 `build/<id>.json` 失效，强制从 Lua 重新生成缓存；
- `schema/theme-schema.json` 增加迁移提示：
  - `Theme.migrations`：`keyboard_order`
  - `GeneralStyle.migrations`：`auto_caps`、`reset_ascii_mode_on_focus_change`、`enter_label_mode`
  - `TextKeyboard.migrations`：`lock`、`reset_ascii_mode`、`navbar`、`landscape_split_percent`
- 提示信息说明字段已移至 App 设置，旧主题需要删除该字段；
- `script/theme-migrate.py` 增加对这些字段的检查与清理：
  - `--check` 报告需要清理的字段；
  - `--write` 删除旧表字段并尽量保留注释；
  - 不保证保留所有复杂格式，无法安全改写时输出 TODO 列表；
- 内建主题 `app/src/main/builtin-assets/themes/catppuccin.lua` 删除已迁字段，并核对剩余默认值与现有 `AppPrefs` 默认值/当前行为一致。

### 4.4 阶段一外部主题修改清单

路径：`/home/carlson/Projects/rime-config/themes`

1. `NekoCatppuccin/theme.lua`
   - 删除 `keyboard_order = require("keyboard_order")`；
   - 保留 `style` 中候选/注释字段、`enter_labels`、`sidebar_round_corner`；
   - 删除 `style/general.lua` 中 `enter_label_mode`、`auto_caps`、`reset_ascii_mode_on_focus_change`。
2. `NekoCatppuccin/keyboard_order.lua`
   - 顺序迁入 `ThemePrefs.keyboardOrder` 后删除文件（或至少停止被主题 `require`）。
3. `NekoCatppuccin/layouts/factory.lua`
   - 删除 `lock = false`。
4. `NekoCatppuccin/layouts/special/settings.lua`
   - 删除 `navbar = true`，改为全局 App 设置控制，并在真机验证设置键盘行为。
5. `NekoCatppuccinPad.lua`
   - 保留 `candidate_view_height = 40`；不改动，验证覆盖层默认跟随主题后高度为 40。
6. `NekoCatppuccin/style/general.lua`
   - 保留 `candidate_*`、`comment_*`、`sidebar_round_corner`、`enter_labels`、`fonts`、`shadow`、`border`、`round_corner`、`horizontal_gap`、`vertical_gap`、`content_padding`、`popup_*` 等；
   - 仅删除上述纯行为字段。
7. `README.md`
   - 更新“布局排序 `keyboard_order`”章节：说明已迁移到 App 设置；更新 DSL 速览示例移除 `keyboard_order`。
8. `doc/theme-dsl.lua`
   - 用 LyraIME 重新生成的 `doc/theme-dsl.lua` 同步覆盖。

不改动：`fcitx5-latte/`、`fcitx5-mocha/`、`old-theme.tar.zst`（与 LyraIME 运行时无关的桌面主题/归档）。

### 4.5 阶段一涉及文件清单

- Schema/生成：`schema/theme-schema.json`，以及 2.1 节列出的生成产物；
- 模型/加载/校验：
  - `app/src/main/java/com/carlson/lyraime/data/theme/Theme.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/model/GeneralStyle.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/model/TextKeyboard.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeManager.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeLoader.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeKeyboardOrder.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemeChecker.kt`
- 偏好/设置：
  - `app/src/main/java/com/carlson/lyraime/data/prefs/AppPrefs.kt`
  - `app/src/main/java/com/carlson/lyraime/data/theme/ThemePrefs.kt`
  - `app/src/main/java/com/carlson/lyraime/ui/settings/KeyboardAndThemeScreens.kt`
  - `app/src/main/java/com/carlson/lyraime/ui/settings/SimpleSettingsScreens.kt`
  - `app/src/main/res/values*/strings.xml`
- 运行时：4.1.2 与 4.2.2 列出的文件，以及 `ime/core/TrimeInputMethodService.kt`
- 主题/脚本：
  - `app/src/main/builtin-assets/themes/catppuccin.lua`
  - `script/theme-migrate.py`
  - `/home/carlson/Projects/rime-config/themes` 下对应文件
- 测试：
  - `GeneralStyleTest.kt`
  - `ThemeKeyboardOrderTest.kt`
  - `ThemeSchemaConsistencyTest.kt`
  - `ThemeSchemaGeneratedTest.kt`
  - `ThemeCheckerTest.kt`
  - `TextKeyboardStructureTest.kt`
  - 新增候选覆盖解析层单元测试（纯逻辑测试即可）

---

## 5. 阶段二：覆盖层扩展与功能配置

### 5.1 侧栏几何：主题/布局默认 + App 覆盖

保留在 `TextKeyboard` / `GeneralStyle` 中的字段（作为布局/主题默认值）：

- `TextKeyboard.sidebar_width`
- `TextKeyboard.sidebar_position`
- `TextKeyboard.sidebar_span_rows`
- `TextKeyboard.sidebar_show_items`
- `TextKeyboard.sidebar_text_size`
- `TextKeyboard.sidebar_symbols`
- `style.sidebar_round_corner`

新增 `AppPrefs` 覆盖项（默认“跟随布局/主题”）：

- `sidebar_width`、`sidebar_position`、`sidebar_span_rows`、`sidebar_show_items`、`sidebar_text_size`、`sidebar_symbols`、`sidebar_round_corner` 对应偏好 key；
- 枚举/字符串列表字段按现有 preference 机制或自定义 serializable delegate 实现。

保持不变：

- `sidebar_mode`、`sidebar_layout`、`sidebar_layout_config`：决定键盘布局结构，由具体布局定义；
- 不删除外部主题中 `NekoCatppuccin/layouts/base/14keys_num_sidebar.lua`、`t9.lua` 的侧栏默认值；
- `sidebar_round_corner` 的“跟随主题”解析规则保持原逻辑（`< 0` 跟随 `roundCorner`）。

运行时改造点：

- `Keyboard.kt`：`sidebarWidth`、`sidebarPosition`、`sidebarSpanRows`、`sidebarShowItems`、`sidebarSymbols`、`sidebarTextSize`、`sidebarRoundCorner` 改为通过解析层获取；
- `KeyboardView.kt`：侧栏宽度/位置计算；
- `SidebarView.kt`：默认符号表、位置、显示项数、字号；
- 偏好变化后重建键盘/侧栏或即时刷新；
- 更新 `TextKeyboardSidebarLayoutTest`、`TextKeyboardSidebarTextSizeTest`（若仍保留模型字段，则测试布局默认值；新增覆盖解析测试）。

### 5.2 工具栏 / 候选栏功能内容与样式分离

当前 `ToolBar` 与 `CandidatesTool` 把功能内容与样式混在一起：

- 功能内容：
  - `tool_bar.primary_button` 的 action/long_press_action
  - `tool_bar.buttons` 列表及每个按钮的 `action`、`long_press_action`
  - `candidates_tool.buttons`、`candidates_tool.popup`、`candidates_tool.popup_by_type`
- 视觉样式：
  - 颜色、背景、前后景样式、按钮尺寸/圆角/内缩、`tool_bar.back_style` 等

迁移方向：

1. 主题保留视觉样式模板和未配置时的默认按钮/菜单；
2. 新增 App 用户配置（建议 `AppPrefs.Toolbar` 或独立序列化数据文件）保存按钮动作列表、菜单动作配置；
3. 运行时合并：用户配置存在时覆盖主题的功能内容，视觉样式仍按主题；
4. 新增工具栏设置页（允许增删/排序/编辑动作，可先做预设方案切换，再扩展自定义）；
5. 涉及：
   - `model/ToolBar.kt`、`model/CandidatesTool.kt`
   - `ime/bar/**`（`InputBarDelegate`、`ButtonsBarUi`、`ToolButton`、`ToolButton` 相关）
   - 设置导航 `ui/navigation/SettingsRoute.kt`、`SettingsNavHost.kt`、`HomeScreen` 入口
6. 外部主题 `NekoCatppuccin/ui/toolbar.lua`、`ui/candidates.lua` 保留作为默认模板；真机验证 App 覆盖与恢复默认。

当前实现说明：`AppPrefs.Toolbar` 保存 `toolbar_config_json` / `toolbar_candidates_config_json` 两个可选覆盖字段（留空跟随主题），通过 `ToolbarConfigResolver` 解析并合并主题样式；设置入口在「输入 → 候选与预编辑 → 工具栏与候选菜单」。「跟随主题」与 JSON 覆盖已真机验证，后续可在此基础上提供图形化按钮/动作编辑界面。

### 5.3 液态键盘网格参数

- 迁入 App 设置：
  - `liquid_keyboard.columns`
  - `liquid_keyboard.rows`
  - `liquid_keyboard.bottom_padding`
- 主题保留：
  - `liquid_keyboard.keyboards` 分类与键值数据（或后续迁移为用户数据）；
- 涉及：
  - `model/LiquidKeyboard.kt`
  - `ime/symbol/LiquidLayout.kt`
  - `ime/symbol/LiquidData.kt`
  - `ime/symbol/LiquidTabsUi.kt`
  - 外部主题 `NekoCatppuccin/ui/liquid.lua`（保留 `keyboards` 数据；网格参数作为默认值或按最终模型同步）
- 偏好变化后重建/刷新液态键盘布局。

### 5.4 字号与绝对尺寸（可选覆盖）

- `style.fonts.*` 继续作为主题设计默认；
- 可增加 App 全局字号缩放/无障碍覆盖（例如 `font_scale` 百分比，渲染时乘系数）；
- `keyboard_height`、`keyboard_height_land`、`horizontal_gap`、`vertical_gap`、`content_padding`、`popup_*` 等先提供 App 覆盖层，不删除主题字段；
- 该部分不在阶段二强制完成，根据用户反馈排期。

---

## 6. 阶段三：清理与结构解耦

### 6.1 移除运行时/内部字段

| 字段 | 现状使用 | 处理 |
|---|---|---|
| `TextKeyboard.dynamic_mode` | `KeyboardWindow` → `DynamicController.configure` | 运行时状态迁移后从 Schema/模型/序列化器删除；布局若需要声明动态能力，改为内部布局元数据或运行时推导 |
| `TextKeyboard.dynamic_original` | 同上 | 同上 |
| `TextKeyboard.import_preset` | `KeyboardWindow.selectKeyboardConfig` 递归解析别名 | 评估后移至布局加载器/内部元数据，或移出公开 Schema；保留运行时兼容解析 |

外部主题 `NekoCatppuccin/layouts/lssp/dynamic_first.lua` 中的 `dynamic_mode = true`、`dynamic_original = "wanlssp"` 随本阶段迁移/清理，真机验证动态布局（`wanlssp`、动态三页等）仍可正常切换和输入。

### 6.2 视觉主题与键盘布局分离（已完成）

`preset_keyboards`（`rows` / `keys` / `actions`）已从主题 Schema、模型与运行时的主题解析路径中移除，改为独立键盘布局包：

- **主题仅保留视觉/体验字段**：配色、样式、字体默认、背景资产以及仍作为默认模板的工具栏/候选菜单/液态键盘配置；可选字段 `layout_package` 可指定默认布局包 id；
- **独立布局包与目录分离**：
  - 运行时目录：`<files>/themes/` 与 `<files>/layouts/` 为同级目录；
  - 用户路径：`<files>/layouts/<id>/layouts.lua`；
  - 内置路径：APK assets `layouts/<id>/layouts.lua`（已拆分内置 `catppuccin` 布局包）；
  - 入口返回 `layout_package { name = ..., keyboards = { ... } }`，使用新的 `LayoutPackage` Schema 校验；
  - 布局包可 `require` 包目录及子目录模块，也可 `require` `<layouts>/lib` 下的共享模块；
- **共享模块**：外部主题的 `actions` 与布局几何常量放到 `<layouts>/lib/actions`、`<layouts>/lib/layout_metrics.lua`，主题与布局包共享；原生初始化通过 `nativeInit(layoutsDir, themesDir, ...)` 同时建立 `<layouts>/lib` 与 `<themes>/lib` 共享搜索路径；
- **独立选择**：`AppPrefs.Keyboard.layoutPackage`（key `keyboard_layout_package`）留空跟随主题；设置页「输入 → 键盘与布局 → 键盘布局包」可在「跟随主题」与各布局包之间切换并即时刷新键盘；
- **主题与布局分别缓存**：
  - 主题缓存：`<files>/themes/build/<id>.json`，`ThemeLoader.CACHE_VERSION = 5`，依赖 stamp 覆盖 `<themes>` 文件与 `<layouts>/lib` 共享模块；
  - 布局缓存：`<files>/layouts/build/<id>.json`，`LayoutPackageLoader.CACHE_VERSION = 1`，依赖 stamp 覆盖 `<layouts>/<id>` 与 `<layouts>/lib` 共享模块；
  - 内存缓存 `themeCache` 与 `layoutPackageCache` 独立；强制重载主题不再清空布局包缓存，切换布局包只刷新布局包；`ThemeChecker` 绕过两者磁盘缓存直接校验源文件；
- **加载与校验**：新增原生 `nativeLoadLayoutPackage` / `nativeLoadLayoutPackageFromBytes` 与 `LayoutPackageLoader`；`ThemeChecker` 同时检查主题引用的布局包存在性与加载结果；
- **迁移提示**：主题根中的 `preset_keyboards` 会触发 Schema 迁移提示；`script/theme-migrate.py --check` 同时报告遗留 `preset_keyboards`；
- **外部主题迁移**：
  - `NekoCatppuccin/theme.lua` 删除 `preset_keyboards` 并声明 `layout_package = "NekoCatppuccin"`；
  - 仓库使用同级 `rime-config/themes/` 与 `rime-config/layouts/`；布局迁移到 `layouts/NekoCatppuccin/layouts.lua` 与 `layouts/NekoCatppuccin/layouts/`，动作与布局度量迁移到 `layouts/lib/`；
  - `NekoCatppuccinPad.lua` 声明 `layout_package = "NekoCatppuccin"`；
  - `themes/README.md` 更新结构与字段说明；外部 `themes/doc/theme-dsl.lua` 按约定保持不动；
- **真机验证**：`NekoCatppuccin` 与 `Catppuccin` 布局包出现在选择列表并可切换；选择 `Catppuccin` 布局包时视觉主题仍保持 `NekoCatppuccin` 且键盘渲染切换；恢复「跟随主题」生效；`ThemeChecker` 检查 `NekoCatppuccin` 输出「加载正常，未发现问题」；`themes/build` 与 `layouts/build` 各自生成独立缓存；logcat 无主题/布局包加载错误。

后续可选优化：工具栏/候选菜单默认模板与液态键盘数据仍保留在主题中（属于视觉默认模板）；图形化按钮/动作编辑器可在现有 JSON 覆盖层之上继续构建。

### 6.3 阶段五：App 设置重组与偏好 key 命名迁移（已完成）

- **导航结构**：保留底部 4 Tab（配置 / 输入 / 工具 / 设置）；输入 Tab 整理为 4 个分组子页：
  - 键盘与布局：布局包、布局顺序、手动布局模式、键盘行为、尺寸/侧栏/液态键盘覆盖、按键反馈入口
  - 外观与主题：主题、配色、字体、主题检查、跟随系统夜间模式/导航栏背景
  - 候选与预编辑：候选窗行为、悬浮候选窗样式、候选栏样式、预编辑区、同步输入框、工具栏与候选菜单入口
  - 语音与语法：语音输入、语法模型
- **偏好归属与 key 命名**：
  - 用户可见偏好统一按领域前缀命名：`general_*`、`key_feedback_*`、`voice_*`、`preedit_*`、`sync_input_*`、`keyboard_*`、`candidate_*`、`theme_*`、`toolbar_*`、`profile_*`、`clipboard_*` / `clipboard_sync_*`、`advanced_*`；
  - 布局相关偏好迁入 `AppPrefs.Keyboard`（`keyboard_layout_package`、`keyboard_layout_order`、`keyboard_manual_layout_mode`）；
  - 导航栏设置迁入 `AppPrefs.Keyboard`（`keyboard_show_navbar`）；横向候选模式/最大跨列数迁入 `AppPrefs.Candidates`；
- **兼容迁移**：
  - `PreferenceKeyMigrations` 在 `AppPrefs.initDefault` 前一次性迁移旧 key（保留类型，新 key 已存在时不覆盖，随后清理旧 key）；
  - `BackupData.CURRENT_VERSION = 5`，`BackupManager.migrateBackup` 将旧备份 preference key 自动映射到新 key，再走校验恢复；
- **验证**：真机升级旧 debug 偏好后 `keyboard_order`/`selected_theme` 成功迁移为 `keyboard_layout_order`/`theme_selected`，旧 key 清除且内部状态保留；输入 Tab 四个分组页面、布局包切换、主题/键盘加载及 `nihao` 输入正常，logcat 无崩溃。

---

## 7. 外部主题迁移与同步

验证与迁移目录：`/home/carlson/Projects/rime-config/themes`

### 7.1 各阶段修改汇总

| 文件 | 阶段 | 修改 |
|---|---|---|
| `NekoCatppuccin/theme.lua` | 一 | 删除 `keyboard_order` 引用；保留候选/注释字段与 `enter_labels` |
| `NekoCatppuccin/keyboard_order.lua` | 一 | 顺序迁入 `ThemePrefs` 后删除/停用 |
| `NekoCatppuccin/style/general.lua` | 一 | 删除 `enter_label_mode`、`auto_caps`、`reset_ascii_mode_on_focus_change`；其余保留 |
| `NekoCatppuccin/layouts/factory.lua` | 一 | 删除 `lock = false` |
| `NekoCatppuccin/layouts/special/settings.lua` | 一 | 删除 `navbar = true` |
| `NekoCatppuccinPad.lua` | 一 | 不改；保留 `candidate_view_height = 40` |
| `NekoCatppuccin/layouts/base/14keys_num_sidebar.lua` | 二 | 侧栏默认值保留；由 App 覆盖层读取 |
| `NekoCatppuccin/layouts/base/t9.lua` | 二 | 侧栏默认值保留；由 App 覆盖层读取 |
| `NekoCatppuccin/ui/toolbar.lua` | 二 | 保留默认模板；验证 App 功能配置覆盖 |
| `NekoCatppuccin/ui/candidates.lua` | 二 | 保留默认模板；验证 App 功能配置覆盖 |
| `NekoCatppuccin/ui/liquid.lua` | 二 | 网格参数迁移/同步；分类数据保留 |
| `NekoCatppuccin/layouts/lssp/dynamic_first.lua` | 三 | 清理 `dynamic_mode` / `dynamic_original`，验证动态布局 |
| `README.md` | 一/后续 | 更新 DSL 示例与 `keyboard_order` 说明 |
| `doc/theme-dsl.lua` | 每阶段 | 从 LyraIME 同步最新生成文件 |

### 7.2 外部仓库注意事项

- 修改前确认当前外部仓库状态，避免覆盖无关改动；
- 不改 `fcitx5-latte/`、`fcitx5-mocha/`、`old-theme.tar.zst`；
- 如果使用旧主题 `old-theme.tar.zst` 做兼容性验证，应在临时目录解压并放入 debug 包 themes 目录，以测试旧字段错误提示，不覆盖正式主题。

---

## 8. 构建、测试与真机验证

### 8.1 环境约定

- Gradle 缓存已全局设置，不再显式指定 `GRADLE_USER_HOME`；
- 真机设备：`$K90PM`（`adb-23fa720b-cTKGBV._adb-tls-connect._tcp`）；
- 当前另一台设备 `adb-HA2FZHG7-07I89F._adb-tls-connect._tcp` 不在本任务使用范围；
- debug 包名：`com.carlson.lyraime.debug`；
- debug 输入法组件：`com.carlson.lyraime.debug/com.carlson.lyraime.ime.core.TrimeInputMethodService`；
- debug 主界面：`com.carlson.lyraime.debug/com.carlson.lyraime.ui.main.MainActivity`；
- 真机主题目录：`/sdcard/Android/data/com.carlson.lyraime.debug/files/themes`；
- release 包 `com.carlson.lyraime` 与 debug 包并存，验证时注意确认当前输入法/主题目录属于 debug 包。

### 8.2 每阶段固定命令

```bash
# 1. 生成 schema 与校验
./gradlew :app:generateThemeSchema
./gradlew :app:checkThemeSchema

# 2. 单元测试
./gradlew :app:test

# 3. 构建 debug APK
./gradlew :app:assembleDebug

# 4. 安装到目标真机
adb -s "$K90PM" install -r app/build/outputs/apk/debug/*-arm64-v8a-debug.apk

# 5. 启动 debug App（首次启动后创建外部文件目录）
adb -s "$K90PM" shell am start -n \
  com.carlson.lyraime.debug/com.carlson.lyraime.ui.main.MainActivity

# 6. 推送迁移后的主题资源
adb -s "$K90PM" push /home/carlson/Projects/rime-config/themes/NekoCatppuccin \
  /sdcard/Android/data/com.carlson.lyraime.debug/files/themes/
adb -s "$K90PM" push /home/carlson/Projects/rime-config/themes/NekoCatppuccinPad.lua \
  /sdcard/Android/data/com.carlson.lyraime.debug/files/themes/
adb -s "$K90PM" push /home/carlson/Projects/rime-config/themes/backgrounds \
  /sdcard/Android/data/com.carlson.lyraime.debug/files/themes/

# 7. 启用/切换到 debug 输入法
adb -s "$K90PM" shell ime enable \
  com.carlson.lyraime.debug/com.carlson.lyraime.ime.core.TrimeInputMethodService
adb -s "$K90PM" shell ime set \
  com.carlson.lyraime.debug/com.carlson.lyraime.ime.core.TrimeInputMethodService

# 8. 日志与截图
adb -s "$K90PM" logcat -c
adb -s "$K90PM" logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime|Theme|Lua|Trime"
adb -s "$K90PM" exec-out screencap -p > /tmp/lyraime-phase.png
```

> 说明：`adb push` 目标为 Android/data 下的应用专属外部目录；若系统限制 shell 写入，先确保 debug App 已启动一次创建目录，必要时通过 App 内文件浏览器或 `adb shell run-as com.carlson.lyraime.debug` 处理。

### 8.3 阶段一真机检查清单

- [ ] 迁移后的 `NekoCatppuccin`、`NekoCatppuccinPad` 在 `ThemeChecker` 中无错误；
- [ ] 构造一个仍含 `auto_caps` 或 `keyboard_order` 的临时测试主题，确认 `ThemeChecker` 输出字段路径和迁移提示；
- [ ] `keyboard_order` 顺序与旧 `keyboard_order.lua` 的 18 项一致；`.prior` / `.next`、布局选择器、重启后顺序均正确；
- [ ] 设置页出现所有行为开关与候选覆盖项，文案在三套 locale 中显示正常；
- [ ] `auto_caps`、`reset_ascii_mode_on_focus_change`、`enter_label_mode`、`lock`、`reset_ascii_mode`、`navbar`、分体比例逐项修改后生效；
- [ ] 主题 `NekoCatppuccin` 的 `enter_labels` 图标（`ic@web` 等）在 `enter_label_mode = 3` 下渲染正常；
- [ ] 候选区默认跟随主题：
  - `NekoCatppuccin`：高度 35、圆角 10、`candidate_label=true`、注释 `OVERLAY`、`comment_height=3`；
  - `NekoCatppuccinPad`：高度 40；
  - 切换不同主题时各自默认值正确；
- [ ] App 覆盖候选区所有字段后实时生效；恢复“跟随主题”后恢复当前主题默认；
- [ ] 旋转屏幕、切换布局、切换主题、输入过程中无崩溃、无布局错位；
- [ ] `logcat` 无 `FATAL EXCEPTION`、无主题解析/校验错误。

### 8.4 阶段二真机检查清单

- [ ] 侧栏默认跟随布局：`t9` 与 `14keys_num_sidebar` 的宽度、跨行数、字号、符号表保持差异；
- [ ] App 覆盖侧栏宽度/位置/跨行数/显示项数/符号表/字号/圆角后生效；恢复跟随布局后恢复默认；
- [ ] 切换 `sidebar_mode` / `sidebar_layout` 布局时结构正确；
- [ ] 工具栏按钮/候选长按菜单动作可按 App 配置工作，并可恢复主题默认；
- [ ] 液态键盘列数/行数/底部边距修改后布局变化，分类内容仍正常显示；
- [ ] 所有偏好重启 App 后持久化；
- [ ] 外部主题 `ui/toolbar.lua`、`ui/candidates.lua`、`ui/liquid.lua` 与 App 配置兼容；
- [ ] `logcat` 无异常。

### 8.5 阶段三真机检查清单

- [ ] 保留旧 `build/*.json` 缓存升级启动，确认缓存版本失效并重建；
- [ ] 旧字段测试主题在 `ThemeChecker` 中得到明确迁移/移除提示；
- [ ] 动态布局（`wanlssp` 及动态三页）正常切换和输入；
- [ ] `import_preset` 相关别名解析正常；
- [x] 若完成布局包分离：切换主题不丢布局、布局可独立加载、`keyboard_order` 仍正确排序；
- [x] `logcat` 无异常。

### 8.6 阶段四真机检查清单（布局包分离）

- [x] 内置 `layouts/catppuccin/layouts.lua` 与外部 `layouts/NekoCatppuccin/layouts.lua` 均可在选择列表看到，名称分别为 `Catppuccin`、`NekoCatppuccin`；
- [x] 主题 `NekoCatppuccin` 下显式选择 `Catppuccin` 布局包，视觉主题不变而键盘布局切换为 Catppuccin 26 键；
- [x] 恢复「跟随主题」后布局包偏好清空，键盘恢复主题默认布局包；
- [x] 主题检查 `NekoCatppuccin` 正常完成并检查布局包；
- [x] 真机运行输入 `nihao` 候选与布局正常，`logcat` 无加载错误/崩溃；
- [x] 旧缓存版本（v4）启动自动失效并生成 v5 缓存；
- [x] `files/themes` 与 `files/layouts` 同级分离，旧 `files/themes/layouts`、`files/themes/lib` 不再使用；
- [x] 主题缓存 `files/themes/build/<id>.json`（v5）与布局缓存 `files/layouts/build/<id>.json`（v1）分别生成；
- [x] 共享模块 `layouts/lib` 可同时被主题默认 UI 模板与布局包加载。

---

## 9. PR 拆分与执行顺序

建议按以下 PR 顺序实施，每个 PR 都包含 Schema/生成物/模型/测试，并完成对应真机验证：

1. **PR 1（小）**：`keyboard_order` 迁移
   - Schema 删除字段、`ThemePrefs.keyboardOrder`、`ThemeManager` 读取、布局排序 UI/偏好、外部主题 `keyboard_order` 迁移、测试；
2. **PR 2（中）**：键盘行为开关迁移
   - `auto_caps`、`reset_ascii_mode_on_focus_change`、`enter_label_mode`、`lock`、`reset_ascii_mode`、`navbar`、`landscape_split_percent`；
   - 更新外部主题 `style/general.lua`、`factory.lua`、`settings.lua`；
3. **PR 3（中）**：候选区/注释区覆盖层
   - `AppPrefs.Candidates` 覆盖项、解析层、全部候选/输入栏 UI 改造、设置页分组、测试；
   - 外部主题只验证不改候选字段；
4. **PR 4（中）**：侧栏覆盖层
   - 侧栏字段覆盖解析、运行时改造、设置 UI、外部主题 t9/sidebar 验证；
5. **PR 5（大）**：工具栏/候选栏功能内容与液态键盘网格
   - 功能内容 App 配置、样式默认保留、设置页、外部主题默认模板验证；
6. **PR 6（大）**：内部字段清理与布局包分离
   - `dynamic_mode` / `dynamic_original` / `import_preset` 清理，动态布局验证，长期布局/主题拆分。

每个 PR 完成后立即执行：
- `./gradlew :app:generateThemeSchema :app:checkThemeSchema :app:test`
- `./gradlew :app:assembleDebug`
- 安装 debug 包到 `$K90PM`
- 同步迁移后的 `rime-config/themes` 到 debug 包外部目录
- 完成对应章节真机检查清单并保留日志/截图

---

## 10. 风险与回滚

### 风险

1. **旧主题兼容性**：删除字段后严格校验会使旧主题报错；必须提供清晰迁移提示、迁移脚本和文档，并在发布说明说明需要删除已迁字段。
2. **偏好刷新遗漏**：多个 UI 类在构造时缓存主题字段；改为偏好读取时容易遗漏监听或刷新，导致“设置已改、键盘未变”。需要在改造前梳理全部引用点并逐项真机验证。
3. **候选覆盖值边界**：`NekoCatppuccin`、`NekoCatppuccinPad`、内建 `catppuccin` 的默认值不同，覆盖层必须默认跟随主题，不能把某个主题值硬编码为全局默认。
4. **布局差异**：侧栏在 `t9` 与 `14keys_num_sidebar` 间差异明显，覆盖层默认必须跟随布局/主题，不能直接全局硬编码。
5. **缓存残留**：必须递增 `ThemeLoader.CACHE_VERSION`，否则旧 `build/*.json` 仍含旧字段并可能绕过新校验。
6. **adb 多设备**：当前连接两台设备，所有 adb 命令必须使用 `-s "$K90PM"`，避免误装/误操作另一台设备；debug 包与 release 包并存，注意确认包名与外部目录。

### 回滚策略

- 各阶段按 PR 独立提交，出问题时可按阶段回退；
- 已迁入 AppPrefs 的偏好 key 独立于主题文件，回退代码版本不会破坏旧主题文件；
- 外部主题仓库改动与 LyraIME 代码分开提交，可单独回退；
- 布局/主题结构解耦放在最后阶段，若实施风险过大可保持当前模型并停止在该阶段，不影响前两阶段收益。

---

## 11. 验收标准

- [ ] 阶段一 Schema 中不再包含纯行为字段：`keyboard_order`、`auto_caps`、`reset_ascii_mode_on_focus_change`、`enter_label_mode`、`lock`、`reset_ascii_mode`、`navbar`、`landscape_split_percent`；
- [ ] 生成的 Lua 校验器、JSON Schema、`doc/theme-dsl.lua`、`doc/theme-defaults.md`、Kotlin 模型与 Schema 完全一致；
- [ ] 旧字段主题在 `ThemeChecker` 中可定位字段并获得迁移提示；
- [ ] `NekoCatppuccin`、`NekoCatppuccinPad` 与内建 `catppuccin` 在 debug 包正常加载与渲染；
- [ ] 候选区、注释区、侧栏、工具栏、液态键盘各阶段覆盖/配置在真机生效且可恢复默认；
- [ ] `./gradlew :app:test`、`./gradlew :app:checkThemeSchema`、`./gradlew :app:assembleDebug` 全部通过；
- [ ] 每阶段在 `$K90PM` 真机完成 checklist，logcat 无崩溃和主题校验错误；
- [ ] 外部 `rime-config/themes` 与文档同步更新，且不影响无关桌面主题/归档。
