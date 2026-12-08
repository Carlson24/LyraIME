/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.ui.main.settings

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceGroup
import com.osfans.trime.R
import com.osfans.trime.data.stats.InputStatsRepository
import com.osfans.trime.data.stats.InputStatsSnapshot
import com.osfans.trime.data.stats.InputStatsTotals
import com.osfans.trime.ui.common.PaddingPreferenceFragment
import com.osfans.trime.ui.common.confirmDialog
import com.osfans.trime.util.addCategory
import com.osfans.trime.util.formatDateTime
import com.osfans.trime.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class InputStatsFragment : PaddingPreferenceFragment() {
    private val numberFormat = NumberFormat.getIntegerInstance()

    private var pendingExportFile: File? = null

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                handleExportSave(uri)
            } else {
                pendingExportFile?.delete()
                pendingExportFile = null
            }
        }

    private val importLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) handleImportOpen(uri)
        }

    private var keyboardTotalPref: Preference? = null
    private var keyboardTodayPref: Preference? = null
    private var keyboardSpeedPref: Preference? = null
    private var activeDaysPref: Preference? = null
    private val bucketPrefs = mutableMapOf<Int, Preference>()
    private var voiceBuiltinPref: Preference? = null
    private var voiceAidlPref: Preference? = null
    private lateinit var schemaCategory: PreferenceCategory

    override fun onCreatePreferences(
        savedInstanceState: Bundle?,
        rootKey: String?,
    ) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext()).apply {
            addCategory(R.string.stats_keyboard_category) {
                isIconSpaceReserved = false
                keyboardTotalPref = addStatPreference(R.string.stats_input_total)
                keyboardTodayPref = addStatPreference(R.string.stats_today_input)
                keyboardSpeedPref = addStatPreference(R.string.stats_speed)
                activeDaysPref = addStatPreference(R.string.stats_active_days)
            }

            addCategory(R.string.stats_length_category) {
                isIconSpaceReserved = false
                bucketPrefs[1] = addStatPreference(R.string.stats_bucket_single)
                bucketPrefs[2] = addStatPreference(R.string.stats_bucket_two)
                bucketPrefs[3] = addStatPreference(R.string.stats_bucket_three)
                bucketPrefs[4] = addStatPreference(R.string.stats_bucket_four)
                bucketPrefs[5] = addStatPreference(R.string.stats_bucket_more)
            }

            addCategory(R.string.stats_voice_category) {
                isIconSpaceReserved = false
                voiceBuiltinPref = addStatPreference(R.string.stats_voice_builtin)
                voiceAidlPref = addStatPreference(R.string.stats_voice_aidl)
            }

            schemaCategory = PreferenceCategory(requireContext()).apply {
                setTitle(R.string.stats_schema_category)
                isIconSpaceReserved = false
            }
            addPreference(schemaCategory)

            addCategory(R.string.stats_data_category) {
                isIconSpaceReserved = false
                addPreference(
                    Preference(requireContext()).apply {
                        isIconSpaceReserved = false
                        isSingleLineTitle = false
                        setTitle(R.string.stats_export)
                        setSummary(R.string.stats_export_summary)
                        setOnPreferenceClickListener {
                            startExport()
                            true
                        }
                    },
                )
                addPreference(
                    Preference(requireContext()).apply {
                        isIconSpaceReserved = false
                        isSingleLineTitle = false
                        setTitle(R.string.stats_import)
                        setSummary(R.string.stats_import_summary)
                        setOnPreferenceClickListener {
                            importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            true
                        }
                    },
                )
                addPreference(
                    Preference(requireContext()).apply {
                        isIconSpaceReserved = false
                        isSingleLineTitle = false
                        setTitle(R.string.stats_clear)
                        setSummary(R.string.stats_clear_summary)
                        setOnPreferenceClickListener {
                            requireContext().confirmDialog(
                                title = R.string.stats_clear,
                                message = R.string.stats_clear_confirm,
                                onConfirm = {
                                    InputStatsRepository.clear()
                                    requireContext().toast(R.string.stats_cleared)
                                },
                            )
                            true
                        }
                    },
                )
            }
        }
    }

    private fun startExport() {
        val context = requireContext()
        lifecycleScope.launch {
            val exportFile = withContext(Dispatchers.IO) {
                File(context.cacheDir, "input_stats_export.json").apply { delete() }
            }
            val result = withContext(Dispatchers.IO) {
                InputStatsRepository.exportToFile(exportFile)
            }
            if (result.isFailure) {
                exportFile.delete()
                context.toast(R.string.stats_export_failure)
                return@launch
            }
            pendingExportFile = exportFile
            exportLauncher.launch(suggestedFileName())
        }
    }

    private fun suggestedFileName(): String {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
        return "input_stats_$timestamp.json"
    }

    private fun handleExportSave(uri: Uri) {
        val context = requireContext()
        val exportFile = pendingExportFile
        pendingExportFile = null
        if (exportFile == null || !exportFile.isFile) {
            context.toast(R.string.stats_export_failure)
            return
        }
        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        exportFile.inputStream().use { input -> input.copyTo(output) }
                    } ?: error("Cannot open output stream")
                }.isSuccess
            }
            exportFile.delete()
            context.toast(if (success) R.string.stats_export_success else R.string.stats_export_failure)
        }
    }

    private fun handleImportOpen(uri: Uri) {
        val context = requireContext()
        lifecycleScope.launch {
            val importFile = withContext(Dispatchers.IO) {
                runCatching {
                    File(context.cacheDir, "input_stats_import.json").also { target ->
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        } ?: error("Cannot open input stream")
                    }
                }.getOrNull()
            }
            if (importFile == null || !importFile.isFile || importFile.length() == 0L) {
                importFile?.delete()
                context.toast(R.string.stats_import_invalid)
                return@launch
            }
            context.confirmDialog(
                title = R.string.stats_import,
                message = R.string.stats_import_confirm,
                onConfirm = {
                    lifecycleScope.launch {
                        val result = withContext(Dispatchers.IO) {
                            InputStatsRepository.importFromFile(importFile)
                        }
                        importFile.delete()
                        context.toast(
                            if (result.isSuccess) R.string.stats_import_success else R.string.stats_import_failure,
                        )
                    }
                },
                onCancel = { importFile.delete() },
            )
        }
    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)
        InputStatsRepository.flushAsync()
        viewLifecycleOwner.lifecycleScope.launch {
            InputStatsRepository.refreshExternalStats()
            InputStatsRepository.observeSnapshot().collect { snapshot ->
                render(snapshot)
            }
        }
    }

    private fun PreferenceGroup.addStatPreference(
        @StringRes title: Int,
    ): Preference = Preference(context).apply {
        isIconSpaceReserved = false
        isSelectable = false
        isEnabled = false
        setShouldDisableView(false)
        isSingleLineTitle = false
        setTitle(title)
        setSummary(R.string.stats_empty_value)
    }.also { addPreference(it) }

    private fun render(snapshot: InputStatsSnapshot) {
        keyboardTotalPref?.summary = getString(
            R.string.stats_input_total_summary,
            formatNumber(snapshot.keyboard.chars),
            formatNumber(snapshot.keyboard.entries),
        )
        keyboardTodayPref?.summary = getString(
            R.string.stats_input_total_summary,
            formatNumber(snapshot.keyboardToday.chars),
            formatNumber(snapshot.keyboardToday.entries),
        )
        keyboardSpeedPref?.summary = snapshot.keyboardSpeedCharsPerMinute?.let { speed ->
            getString(
                R.string.stats_speed_value,
                String.format(Locale.getDefault(), "%.1f", speed),
            )
        } ?: getString(R.string.stats_empty_value)
        activeDaysPref?.summary = getString(
            R.string.stats_days_value,
            formatNumber(snapshot.activeDays.toLong()),
        )

        for (bucket in 1..5) {
            val totals = snapshot.buckets[bucket] ?: InputStatsTotals()
            bucketPrefs[bucket]?.summary = getString(
                R.string.stats_bucket_summary,
                formatNumber(totals.chars),
                formatNumber(totals.entries),
                formatPercent(totals.chars, snapshot.keyboard.chars),
            )
        }

        voiceBuiltinPref?.summary = formatVoiceSummary(
            totals = snapshot.voiceBuiltin,
            today = snapshot.voiceBuiltinToday,
        )
        voiceAidlPref?.summary = formatVoiceSummary(
            totals = snapshot.voiceAidl,
            today = snapshot.voiceAidlToday,
        )

        renderSchemas(snapshot)
    }

    private fun formatVoiceSummary(
        totals: InputStatsTotals,
        today: InputStatsTotals,
    ): String = getString(
        R.string.stats_voice_summary,
        formatNumber(totals.entries),
        formatNumber(totals.chars),
        formatNumber(today.entries),
        formatNumber(today.chars),
    )

    private fun renderSchemas(snapshot: InputStatsSnapshot) {
        schemaCategory.removeAll()
        if (snapshot.schemas.isEmpty()) {
            schemaCategory.addPreference(
                Preference(requireContext()).apply {
                    isIconSpaceReserved = false
                    isSelectable = false
                    isEnabled = false
                    setShouldDisableView(false)
                    isSingleLineTitle = false
                    setTitle(R.string.stats_no_schema_data)
                },
            )
            return
        }
        snapshot.schemas.forEach { schema ->
            schemaCategory.addPreference(
                Preference(requireContext()).apply {
                    isIconSpaceReserved = false
                    isSelectable = false
                    isEnabled = false
                    setShouldDisableView(false)
                    isSingleLineTitle = false
                    title = schema.schemaName.ifBlank { schema.schemaId }
                    summary = getString(
                        R.string.stats_schema_summary,
                        formatNumber(schema.entryCount),
                        formatNumber(schema.charCount),
                        formatDateTime(schema.lastUsedAt),
                    )
                },
            )
        }
    }

    private fun formatNumber(value: Long): String = numberFormat.format(value)

    private fun formatPercent(
        part: Long,
        total: Long,
    ): String {
        if (total <= 0L) return "0.00"
        return String.format(Locale.getDefault(), "%.2f", part * 100.0 / total)
    }
}
