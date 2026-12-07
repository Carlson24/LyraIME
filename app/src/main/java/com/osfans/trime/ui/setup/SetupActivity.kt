// SPDX-FileCopyrightText: 2015 - 2026 Rime community
//
// SPDX-License-Identifier: GPL-3.0-or-later

package com.osfans.trime.ui.setup

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.core.app.NotificationCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import com.osfans.trime.R
import com.osfans.trime.databinding.ActivitySetupBinding
import com.osfans.trime.util.InputMethodUtils
import com.osfans.trime.util.appContext
import com.osfans.trime.util.createNotificationChannel
import splitties.systemservices.notificationManager

class SetupActivity : FragmentActivity() {
    private lateinit var binding: ActivitySetupBinding

    companion object {
        private var binaryCount = false
        private const val CHANNEL_ID = "setup"
        private const val NOTIFY_ID = 87463

        fun shouldSetup() = !binaryCount &&
            (!InputMethodUtils.checkIsTrimeEnabled() || !InputMethodUtils.checkIsTrimeSelected())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivitySetupBinding.inflate(layoutInflater)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, windowInsets ->
            val sysBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.root.setPadding(
                sysBars.left,
                sysBars.top,
                sysBars.right,
                sysBars.bottom,
            )
            windowInsets
        }
        setContentView(binding.root)

        binding.enableButton.setOnClickListener {
            InputMethodUtils.showImeEnablerActivity(this)
        }
        binding.selectButton.setOnClickListener {
            InputMethodUtils.showImePicker()
        }
        binding.skipButton.setOnClickListener {
            showSkipDialog()
        }

        binaryCount = true
        createNotificationChannel(
            CHANNEL_ID,
            appContext.getString(R.string.setup_channel),
        )
    }

    override fun onResume() {
        super.onResume()
        notificationManager.cancel(NOTIFY_ID)
        refreshState()
    }

    override fun onPause() {
        if (!InputMethodUtils.checkIsTrimeEnabled() || !InputMethodUtils.checkIsTrimeSelected()) {
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_trime_status)
                .setContentTitle(getText(R.string.trime_app_name))
                .setContentText(getText(R.string.setup__notify_hint))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, javaClass),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).setAutoCancel(true)
                .build()
                .let { notificationManager.notify(NOTIFY_ID, it) }
        }
        super.onPause()
    }

    private fun refreshState() {
        val enabled = InputMethodUtils.checkIsTrimeEnabled()
        val selected = InputMethodUtils.checkIsTrimeSelected()

        binding.enableStatus.setText(
            if (enabled) R.string.setup__enabled else R.string.setup__not_enabled,
        )
        binding.enableButton.isEnabled = !enabled
        binding.selectStatus.setText(
            if (selected) R.string.setup__selected else R.string.setup__not_selected,
        )
        binding.selectButton.isEnabled = enabled && !selected

        if (enabled && selected) {
            finish()
        }
    }

    private fun showSkipDialog() {
        AlertDialog
            .Builder(this)
            .setMessage(R.string.setup__skip_hint)
            .setPositiveButton(R.string.setup__skip_hint_yes) { _, _ ->
                finish()
            }.setNegativeButton(R.string.setup__skip_hint_no, null)
            .show()
    }
}
