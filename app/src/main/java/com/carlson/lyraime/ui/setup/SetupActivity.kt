/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.setup

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carlson.lyraime.R
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.settings.ConfirmDialog
import com.carlson.lyraime.util.InputMethodUtils
import com.carlson.lyraime.util.appContext
import com.carlson.lyraime.util.createNotificationChannel
import splitties.systemservices.notificationManager
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

class SetupActivity : ComponentActivity() {
    private var enabled by mutableStateOf(false)
    private var selected by mutableStateOf(false)
    private var showSkip by mutableStateOf(false)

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
        setContent {
            TrimeComposeTheme {
                SetupScreen(
                    enabled = enabled,
                    selected = selected,
                    onEnable = { InputMethodUtils.showImeEnablerActivity(this) },
                    onSelect = {
                        InputMethodUtils.showImePicker()
                        window.decorView.postDelayed({ refreshState() }, 500L)
                    },
                    onSkip = { showSkip = true },
                )
                if (showSkip) {
                    ConfirmDialog(
                        title = stringResource(R.string.setup__skip),
                        message = stringResource(R.string.setup__skip_hint),
                        confirmText = stringResource(R.string.setup__skip_hint_yes),
                        onConfirm = { finish() },
                        onDismiss = { showSkip = false },
                    )
                }
                MiuixPopupHost()
            }
        }
        binaryCount = true
        createNotificationChannel(CHANNEL_ID, appContext.getString(R.string.setup_channel))
    }

    override fun onResume() {
        super.onResume()
        notificationManager.cancel(NOTIFY_ID)
        refreshState()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshState()
    }

    override fun onPause() {
        if (!InputMethodUtils.checkIsTrimeEnabled() || !InputMethodUtils.checkIsTrimeSelected()) {
            androidx.core.app.NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_trime_status)
                .setContentTitle(getText(R.string.trime_app_name))
                .setContentText(getText(R.string.setup__notify_hint))
                .setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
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
        enabled = InputMethodUtils.checkIsTrimeEnabled()
        selected = InputMethodUtils.checkIsTrimeSelected()
        if (enabled && selected) finish()
    }
}

@Composable
private fun SetupScreen(
    enabled: Boolean,
    selected: Boolean,
    onEnable: () -> Unit,
    onSelect: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(64.dp))
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(colorResource(R.color.ic_app_icon_background)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_app_icon_foreground),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(8.dp),
            )
        }
        Text(
            text = stringResource(R.string.setup__title),
            modifier = Modifier.padding(top = 24.dp),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.setup__hint),
            modifier = Modifier.padding(top = 12.dp),
            textAlign = TextAlign.Center,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(40.dp))
        Button(
            onClick = onEnable,
            enabled = !enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.setup__enable_ime))
        }
        Text(
            text = stringResource(if (enabled) R.string.setup__enabled else R.string.setup__not_enabled),
            modifier = Modifier.padding(top = 8.dp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSelect,
            enabled = enabled && !selected,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.setup__select_ime))
        }
        Text(
            text = stringResource(if (selected) R.string.setup__selected else R.string.setup__not_selected),
            modifier = Modifier.padding(top = 8.dp),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.weight(1f))
        TextButton(
            text = stringResource(R.string.setup__skip),
            onClick = onSkip,
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}
