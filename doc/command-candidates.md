<!--
SPDX-FileCopyrightText: 2015 - 2026 Rime community
SPDX-FileCopyrightText: 2026 LyraIME Contributors

SPDX-License-Identifier: GPL-3.0-or-later
-->

# 命令候选 `$CMD`

命令候选让 Rime 方案在普通文本候选之外提供可点击执行的操作，例如打开页面、发送按键、切换开关、输入日期或插入固定文本。

方案、Lua 脚本或 librime-js 只需生成如下格式的候选文本：

```text
$CMD("显示文本", "命令")
```

候选栏只显示第一个参数 `显示文本`。选中候选时，当前组合文本会被清理，然后执行第二个参数中的命令；`$CMD(...)` 本身不会上屏，也不会记入输入统计。

- 格式不完整的文本按普通候选处理。
- 无法识别的命令会被忽略并记录警告，不会把原始 `$CMD(...)` 文本上屏。
- 点击候选、数字键选择和其他会提交该候选的方式都会执行命令。

> 下文的示例都是 Rime 实际生成的候选文本。在 YAML、Lua 或 JavaScript 中生成这些字符串时，还需要按对应语言的字符串规则转义。

## 候选示例

```text
$CMD("[日志]", "ime.run(com.carlson.lyraime/.ui.main.LogActivity)")
$CMD("[撤销]", "ime.send(Control+z)")
$CMD("date[yyyy年MM月dd日]", "type.date(yyyy年MM月dd日)")
$CMD("[中英]", "ime.toggle(ascii_mode)")
$CMD("[你好]", "type.text(你好\n世界)")
```

## 显示文本中的图标

显示文本支持用单引号包裹的 `'ic@图标名'` 片段，在候选中内联显示图标，图标名前后的文本照常显示：

```text
$CMD("['ic@file-document-outline'日志]", "ime.run(com.carlson.lyraime/.ui.main.LogActivity)")
$CMD("['ic@rotate-left'撤销]", "ime.send(Control+z)")
$CMD("['ic@keyboard-close'中英]", "ime.toggle(ascii_mode)")
```

- 图标名与键盘主题的 `ic@...` 名称一致，使用相同的 Iconics / Community Material 图标体系，例如 `rotate-left`、`keyboard-close`、`archive-refresh-outline`。
- 一个候选可以包含多个图标，图标之间和图标旁边都可以带文本。
- 图标颜色跟随候选文字颜色和主题配色，高亮候选时同样跟随高亮文字颜色。
- 无法识别的图标名会按原始文本显示，不会导致崩溃。

## 命令

### `ime.run(目标)`

打开指定的 Activity、包或 URI，目标格式与键盘动作的 `run` 命令一致：

- `包名/Activity`：`ime.run(com.carlson.lyraime/.ui.main.LogActivity)`
- 包名：`ime.run(com.android.settings)`
- URI：`ime.run(https://example.com)`

### `ime.send(按键组合)`

向当前输入框发送按键。修饰键支持 `Shift`、`Control`、`Alt`、`Lock`，按键名使用 Rime/Android 键名：

```text
ime.send(Control+z)
ime.send(Shift+Left)
ime.send(BackSpace)
```

### `ime.toggle(选项名)`

切换一个 Rime 运行时选项，例如：

```text
ime.toggle(ascii_mode)
ime.toggle(ascii_punct)
```

### `type.date(格式)`

使用当前日期时间，按 ICU `SimpleDateFormat` 模式格式化后上屏。日期候选的第一个参数必须包含完整的 `date[格式]` 标记；候选中该标记会被替换为按命令格式实时解析出的日期结果，标记前后的文本和 `'ic@图标名'` 图标标记会保留：

```text
$CMD("date[yyyy年MM月dd日]", "type.date(yyyy年MM月dd日)")
```

例如当前日期为 2026 年 12 月 30 日时，候选显示 `2026年12月30日`，而不是 `date[yyyy年MM月dd日]`。日期候选在候选刷新时按当前时间重新计算；格式化失败时回退显示原始第一个参数。

日期候选也可以搭配图标：

```text
$CMD("['ic@calendar'date[yyyy年MM月dd日]]", "type.date(yyyy年MM月dd日)")
$CMD("['ic@calendar' 日期: date[yyyy-MM-dd]]", "type.date(yyyy-MM-dd)")
```

分别显示为「日历图标 + `2026年12月30日`」和「日历图标 + ` 日期: 2026-12-30`」。

如果第一个参数缺少完整的 `date[格式]` 标记（例如 `date`、`date[yyyy年MM月dd日` 或 `date[]`），即使命令是 `type.date(...)`，也不会被当作日期显示，候选保留原始的第一个参数。选中候选时仍按 `type.date(...)` 命令执行。

格式模式字符串原样传递，大小写语义遵循 ICU：

| 含义 | 写法 |
| --- | --- |
| 年 | `yyyy` |
| 周年份 | `YYYY` |
| 月 | `M` / `MM` |
| 日 | `d` / `dd` |
| 年内第几天 | `D` / `DD` |
| 星期 | `E` / `EEEE` |
| 24 小时制 | `H` / `HH` |
| 12 小时制 | `h` / `hh` |
| 分 / 秒 | `m` / `s` |
| 时区 | `z` / `Z` / `X` |

示例：

```text
type.date(yyyy年MM月dd日)
type.date(yyyy-MM-dd HH:mm:ss)
type.date(yyyy年M月d日 EEEE)
```

也可以使用单引号包裹字面文本，例如 `yyyy-MM-dd 'at' HH:mm`。区域设置和时区行为与键盘 `date` 命令一致，默认使用系统 Locale 和系统时区。

### `type.text(文本)`

插入一段文本。参数直接取括号内的原始内容，不需要再用双引号包裹，也不会进行第二次转义解析：

```text
type.text(普通文本)
```

转义只由 `$CMD` 外层字符串解析一次：

```text
$CMD("[换行]", "type.text(第一行\n第二行)")
$CMD("[引号]", "type.text(他说\"你好\")")
$CMD("[反斜杠]", "type.text(C:\\path)")
$CMD("[Unicode]", "type.text(\u4F60\u597D)")
```

参数中的空格、逗号和括号都会原样保留，结束位置以命令最外层的 `)` 为准。如果文本本身需要双引号，直接把引号写进参数即可，例如 `type.text(\"文本\")` 会插入带引号的 `"文本"`。

以上候选分别插入：

```text
第一行
第二行
```

```text
他说"你好"
```

```text
C:\path
```

```text
你好
```

`$CMD` 字符串支持的转义序列：

| 转义 | 结果 |
| --- | --- |
| `\\` | 反斜杠 |
| `\"` | 双引号 |
| `\n` | 换行 |
| `\r` | 回车 |
| `\t` | 制表符 |
| `\b` | 退格 |
| `\f` | 换页 |
| `\uXXXX` | Unicode 字符，支持代理对 |

无法识别或未完成的转义序列会按原样保留。显示文本和命令字符串都适用这些转义规则。
