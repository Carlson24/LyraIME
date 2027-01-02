-- SPDX-FileCopyrightText: 2015 - 2026 Rime community
-- SPDX-FileCopyrightText: 2026 LyraIME Contributors
--
-- SPDX-License-Identifier: GPL-3.0-or-later
--
-- Catppuccin 布局包的内置预设按键列表

local A = {}

A.KeyboardSettings = action { label = "ic@cogs", send = "Eisu_toggle", select = "settings" }
A.HideKeyboard = action { label = "ic@keyboard-close", send = "BACK" }
A.VoiceSwitch = action {
  label = "ic@microphone",
  toggle = "_voice_assist",
  send = "SWITCH_CHARSET",
  states = { "开始识别", "停止识别" }
}
A.LiquidHistory = action { label = "ic@symbol", command = "liquid_keyboard", option = "history" }
A.WindowClipboard = action { label = "ic@clipboard-list-outline", command = "clipboard_window" }
A.KeyboardEditor = action { label = "ic@cursor-move", send = "Eisu_toggle", select = "editor" }
A.KeyboardNumber = action { label = "ic@numeric", send = "Eisu_toggle", select = "number" }
A.KeyboardDefault = action { label = "ic@keyboard", send = "Eisu_toggle", select = ".default" }
A.SchemeList = action { label = "ic@list-box-outline", send = "MENU" }
A.Settings = action { label = "ic@cog-outline", send = "SETTINGS" }
A.Deploy = action { label = "ic@archive-refresh-outline", command = "apply", option = "DEPLOY" }
A.Sync = action { label = "ic@sync", command = "apply", option = "SYNC_USER_DATA" }
A.Undo = action { label = "ic@rotate-left", send = "Control+z" }
A.Redo = action { label = "ic@rotate-right", send = "Control+y" }
A.Up = action { label = "ic@arrow-up-bold", repeatable = true, send = "Up" }
A.Down = action { label = "ic@arrow-down-bold", repeatable = true, send = "Down" }
A.BackSpace = action { label = "ic@backspace-outline", repeatable = true, send = "BackSpace" }
A.CommitPreedit = action { label = "ic@marker", send = "Control+Return" }
A.CandPin = action { label = "ic@pin", send = "Control+t" }
A.CandUp = action { label = "ic@pan-up", send = "Control+equal" }
A.CandDown = action { label = "ic@pan-down", send = "Control+plus" }
A.CandDelete = action { label = "ic@delete-forever", send = "Control+Delete" }
A.CandTop = action { label = "ic@pin", send = "Control+p" }
A.Copy = action { label = "ic@content-copy", send = "Control+c" }
A.SelectAll = action { label = "ic@select-all", send = "Control+a" }

return key_list {
  toolbar = {
    ["常用"] = {
      { id = "settings", name = "键盘设置", icon = "ic@cogs", action = A.KeyboardSettings },
      { id = "hide_keyboard", name = "隐藏键盘", icon = "ic@keyboard-close", action = A.HideKeyboard },
      { id = "voice_switch", name = "语音输入", icon = "ic@microphone", option_icons = { "ic@microphone", "ic@stop-circle" }, action = A.VoiceSwitch },
      { id = "liquid_history", name = "常用符号", icon = "ic@symbol", action = A.LiquidHistory },
      { id = "window_clipboard", name = "剪贴板", icon = "ic@clipboard-list-outline", action = A.WindowClipboard }
    },
    ["编辑"] = {
      { id = "keyboard_editor", name = "键盘编辑", icon = "ic@cursor-move", action = A.KeyboardEditor },
      { id = "undo", name = "撤销", icon = "ic@rotate-left", action = A.Undo },
      { id = "redo", name = "重做", icon = "ic@rotate-right", action = A.Redo }
    },
    ["键盘切换"] = {
      { id = "keyboard_default", name = "默认键盘", icon = "ic@keyboard", action = A.KeyboardDefault },
      { id = "keyboard_number", name = "数字键盘", icon = "ic@numeric", action = A.KeyboardNumber }
    },
    ["方案与主题"] = {
      { id = "scheme_list", name = "方案列表", icon = "ic@list-box-outline", action = A.SchemeList }
    },
    ["系统"] = {
      { id = "settings_menu", name = "设置菜单", icon = "ic@cog-outline", action = A.Settings },
      { id = "deploy", name = "重新部署", icon = "ic@archive-refresh-outline", action = A.Deploy },
      { id = "sync", name = "同步用户数据", icon = "ic@sync", action = A.Sync }
    }
  },
  candidate_bar = {
    ["default"] = {
      { id = "cand_up", name = "上翻", icon = "ic@arrow-up-bold", action = A.Up },
      { id = "cand_down", name = "下翻", icon = "ic@arrow-down-bold", action = A.Down },
      { id = "cand_backspace", name = "退格", icon = "ic@backspace-outline", action = A.BackSpace },
      { id = "cand_commit", name = "提交预编辑", icon = "ic@keyboard-return", action = A.CommitPreedit }
    }
  },
  candidate_popup = {
    ["default"] = {
      { id = "pin", name = "置顶", label = "置顶", action = A.CandPin },
      { id = "move_up", name = "前移该词", label = "前移该词", action = A.CandUp },
      { id = "move_down", name = "后移该词", label = "后移该词", action = A.CandDown },
      { id = "delete", name = "删除该词", label = "删除该词", action = A.CandDelete },
      { id = "cand_top", name = "置顶候选", label = "置顶候选", action = A.CandTop },
      { id = "copy", name = "复制", label = "复制", action = A.Copy },
      { id = "select_all", name = "全选", label = "全选", action = A.SelectAll }
    }
  }
}
