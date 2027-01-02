/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlson.lyraime.R
import com.carlson.lyraime.data.theme.ThemeCheckIssue
import com.carlson.lyraime.data.theme.ThemeCheckResult
import com.carlson.lyraime.data.theme.ThemeCheckStage
import com.carlson.lyraime.ui.compose.theme.TrimeUiFontFamily
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun ThemeCheckDialog(
    result: ThemeCheckResult,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    OverlayDialog(
        show = true,
        title = stringResource(R.string.theme_check),
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (result.isSuccess) {
                Text(context.getString(R.string.theme_check_ok, result.themeName))
            } else {
                Text(context.getString(R.string.theme_check_failed, result.themeName, result.issues.size))
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    result.issues.forEachIndexed { index, issue ->
                        if (index > 0) Spacer(Modifier.height(12.dp))
                        Text(
                            text = issue.stageTitle(context),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = issue.messageText(context),
                            fontFamily = TrimeUiFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                if (!result.isSuccess) {
                    TextButton(
                        text = stringResource(R.string.theme_check_copy),
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("theme_check", result.toPlainText(context)))
                            Toast.makeText(context, R.string.theme_check_copied, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                TextButton(
                    text = stringResource(android.R.string.ok),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun ThemeCheckResult.toPlainText(context: Context): String = buildString {
    append(context.getString(R.string.theme_check))
    append(": ")
    append(themeName)
    if (isSuccess) {
        append('\n')
        append(context.getString(R.string.theme_check_ok, themeName))
    } else {
        append('\n')
        append(context.getString(R.string.theme_check_failed, themeName, issues.size))
        for (issue in issues) {
            append("\n\n")
            append(issue.stageTitle(context))
            append('\n')
            append(issue.messageText(context))
        }
    }
}

private fun ThemeCheckIssue.stageTitle(context: Context): String = when (stage) {
    ThemeCheckStage.FILE -> context.getString(R.string.theme_check_stage_file)
    ThemeCheckStage.LUA -> context.getString(R.string.theme_check_stage_lua)
    ThemeCheckStage.SCHEMA -> context.getString(R.string.theme_check_stage_schema)
    ThemeCheckStage.REFERENCE -> context.getString(R.string.theme_check_stage_reference)
    ThemeCheckStage.THEME -> context.getString(R.string.theme_check_stage_theme)
    ThemeCheckStage.KEYBOARD -> context.getString(R.string.theme_check_stage_keyboard, detail.orEmpty())
}

private fun ThemeCheckIssue.messageText(context: Context): String = when (stage) {
    ThemeCheckStage.FILE -> context.getString(R.string.theme_check_file_not_found, detail.orEmpty())
    else -> message
}
