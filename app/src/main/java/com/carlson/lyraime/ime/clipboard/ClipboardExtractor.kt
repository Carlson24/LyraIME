/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.clipboard

import android.content.Context
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.ime.core.TrimeInputMethodService
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import com.carlson.lyraime.ime.window.BoardWindowManager
import com.carlson.lyraime.ui.common.buildDialog
import com.carlson.lyraime.util.extractAll
import kotlin.text.Regex

class ClipboardExtractor(
    private val context: Context,
    private val service: TrimeInputMethodService,
    private val windowManager: BoardWindowManager,
) {
    private val prefs = AppPrefs.defaultInstance().clipboard
    private val clipboardReturnAfterPaste by prefs.clipboardReturnAfterPaste

    val extractRules: Set<Regex> by lazy {
        val rules by prefs.clipboardExtractRules
        rules
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull {
                try {
                    Regex(it)
                } catch (e: Exception) {
                    null
                }
            }
            .toSet()
    }

    fun showExtractDialog(text: String) {
        val extracted = text.extractAll(extractRules)
        if (extracted.isEmpty()) {
            val dialog = context.buildDialog()
                .setMessage(R.string.no_extraction_results)
                .setPositiveButton(R.string.ok, null)
                .create()
            service.showDialog(dialog)
            return
        }
        val dialog = context.buildDialog(R.string.select_extracted_content)
            .setItems(extracted.toTypedArray()) { _, which ->
                service.commitText(extracted[which])
                if (clipboardReturnAfterPaste) {
                    windowManager.attachWindow(KeyboardWindow)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .create()
        service.showDialog(dialog)
    }
}
