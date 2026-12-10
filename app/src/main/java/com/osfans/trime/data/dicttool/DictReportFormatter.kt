/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.data.dicttool

import android.content.Context
import com.osfans.trime.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Renders a [DictProcessReport] as the plain text used by the report list and the reports saved
 * under `logs/dicts`.
 */
object DictReportFormatter {
    fun format(
        context: Context,
        report: DictProcessReport,
        fileName: String,
        createdAt: Long,
        outputName: String?,
    ): String = buildString {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        appendLine(context.getString(R.string.dict_tool_report_file_header, fileName))
        appendLine(context.getString(R.string.dict_tool_report_time, dateFormat.format(Date(createdAt))))
        if (report.previewOnly) {
            appendLine(context.getString(R.string.dict_tool_report_preview))
        }
        if (outputName != null) {
            appendLine(context.getString(R.string.dict_tool_report_written, outputName))
        }
        appendLine(
            context.getString(
                R.string.dict_tool_report_summary,
                report.entryCount,
                report.generatedCodeCount,
                report.keptCodeCount,
                report.commentedCount,
            ),
        )

        appendLine()
        appendLine(context.getString(R.string.dict_tool_report_commented))
        if (report.commentedEntries.isEmpty()) {
            appendLine(context.getString(R.string.dict_tool_report_none))
        } else {
            report.commentedEntries.forEach {
                appendLine(
                    context.getString(
                        R.string.dict_tool_report_commented_line,
                        it.lineNumber,
                        it.word,
                        reasonText(context, it.reason),
                    ),
                )
            }
            if (report.commentedEntriesTruncated) {
                appendLine(
                    context.getString(
                        R.string.dict_tool_report_truncated,
                        report.commentedEntries.size,
                    ),
                )
            }
        }

        appendLine()
        appendLine(context.getString(R.string.dict_tool_report_aux))
        if (report.missingAux.isEmpty()) {
            appendLine(context.getString(R.string.dict_tool_report_none))
        } else {
            report.missingAux.forEach {
                appendLine(
                    context.getString(
                        R.string.dict_tool_report_aux_line,
                        it.char.toString(),
                        it.occurrences,
                    ),
                )
            }
        }

        appendLine()
        appendLine(context.getString(R.string.dict_tool_report_auto))
        if (report.autoReadings.isEmpty()) {
            appendLine(context.getString(R.string.dict_tool_report_none))
        } else {
            report.autoReadings.forEach {
                appendLine(
                    context.getString(
                        R.string.dict_tool_report_auto_line,
                        it.lineNumber,
                        it.word,
                        it.char.toString(),
                        it.chosen,
                    ),
                )
            }
            if (report.autoReadingsTruncated) {
                appendLine(
                    context.getString(
                        R.string.dict_tool_report_auto_truncated,
                        report.autoReadingCount,
                        report.autoReadings.size,
                    ),
                )
            }
        }
    }

    private fun reasonText(
        context: Context,
        reason: DictProcessReport.Reason,
    ): String = when (reason) {
        is DictProcessReport.Reason.UnmappedCharacter ->
            context.getString(R.string.dict_tool_reason_unmapped, reason.char.toString())

        is DictProcessReport.Reason.CodeMismatch ->
            context.getString(
                R.string.dict_tool_reason_mismatch,
                reason.syllableCount,
                reason.characterCount,
            )

        DictProcessReport.Reason.UserSkipped -> context.getString(R.string.dict_tool_reason_skipped)

        DictProcessReport.Reason.EmptyWord -> context.getString(R.string.dict_tool_reason_empty)
    }
}
