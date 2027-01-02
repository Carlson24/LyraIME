<!--
SPDX-FileCopyrightText: 2015 - 2026 Rime community
SPDX-FileCopyrightText: 2026 LyraIME Contributors

SPDX-License-Identifier: GPL-3.0-or-later
-->

# 侧栏拼音布局与原生拼音索引

侧栏模式由键盘主题的 `sidebar_mode`、`sidebar_layout`、`key_xlit` 等字段配置，格式见 `doc/theme-dsl.jsonnet`。

侧栏候选优先使用 librime 的原生拼音索引：

- `librime` 的 `SyllableGraphProcessor` 扩展点与 `key_xlit` 运行时映射
- `librime-disambiguation` 插件提供的 `disambiguation` 模块和 `disambiguation_processor`

## 启用原生选音

在 schema 的 `engine.processors` 中加入 `disambiguation_processor`，并放在 `express_editor` 之前：

```yaml
engine:
  processors:
    - disambiguation_processor
    - speller
    - selector
    - express_editor
```

如果 schema 有多个 script translator，可以把 processor 的 namespace 限定到对应 translator：

```yaml
engine:
  processors:
    - disambiguation_processor@translator
    - express_editor
```

可选地清理词典中的音节辅助码，例如 `ni;ab` 归一为 `ni`：

```yaml
disambiguation:
  syllable_code_strip_pattern: ';.*$'
```

该配置也支持正则列表，按顺序应用：

```yaml
disambiguation:
  syllable_code_strip_pattern:
    - ';.*$'
    - ',.*$'
```

## 原生路径与回退

启用 `disambiguation_processor` 时，侧栏通过原生 API 获取当前输入图的音节选择，并直接提交选择、撤销与清空操作，不再需要手工改写 raw input：

- 完整音节和首字母作为侧栏候选项展示；
- 点击候选会调用原生的音节图选择接口；
- 回退使用原生撤销接口；
- 清空、提交或切换 schema 时清理原生选择状态。

当 schema 未启用 `disambiguation_processor`、原生模块不可用或当前输入没有候选时，侧栏自动回退到主题侧的 `SidebarLayout` / `SidebarLayoutConfig` 逻辑。回退路径继续使用 `key_xlit` 派生键位，并保留自定义双拼方案表与显式 `segment_alias` 配置。
