/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.main

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.R
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.soundeffect.SoundEffectManager
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import com.carlson.lyraime.ui.navigation.SettingsNavHost
import com.carlson.lyraime.ui.navigation.SettingsRoute
import com.carlson.lyraime.ui.navigation.toSettingsRoute
import com.carlson.lyraime.ui.setup.SetupActivity
import com.carlson.lyraime.util.parcelable
import com.carlson.lyraime.util.startActivity
import com.hjq.permissions.Permission
import com.hjq.permissions.XXPermissions
import top.yukonga.miuix.kmp.nav.core.rememberNavController

class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val uiMode by AppPrefs.defaultInstance().advanced.uiMode

    private var testPanelVisible by mutableStateOf(false)

    private var pendingRoute by mutableStateOf<NavigationRoute?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val mode = when (uiMode) {
            AppPrefs.Advanced.UiMode.AUTO -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            AppPrefs.Advanced.UiMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            AppPrefs.Advanced.UiMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
        }
        AppCompatDelegate.setDefaultNightMode(mode)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        setContent {
            TrimeComposeTheme {
                val nav = rememberNavController<SettingsRoute>(SettingsRoute.Main)
                val route = pendingRoute
                LaunchedEffect(route) {
                    if (route != null) {
                        nav.popUntil { it is SettingsRoute.Main }
                        val target = route.toSettingsRoute()
                        if (target !is SettingsRoute.Main) nav.push(target)
                        pendingRoute = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    SettingsNavHost(
                        nav = nav,
                        onExit = { moveTaskToBack(false) },
                        onDeploy = { viewModel.rime.launchOnReady { it.deploy() } },
                        onTestInput = { testPanelVisible = true },
                    )
                    BackHandler(enabled = testPanelVisible) { testPanelVisible = false }
                    TestInputPanel(
                        visible = testPanelVisible,
                        onDismiss = { testPanelVisible = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        processIntent(intent)
        checkNotificationPermission()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        processIntent(intent)
    }

    private fun processIntent(intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            Intent.ACTION_MAIN -> if (SetupActivity.shouldSetup()) {
                startActivity<SetupActivity>()
            }

            Intent.ACTION_RUN -> {
                pendingRoute = intent.parcelable<NavigationRoute>(EXTRA_SETTINGS_ROUTE)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SoundEffectManager.init()
    }

    override fun onStop() {
        super.onStop()
        testPanelVisible = false
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (XXPermissions.isGranted(this, Permission.POST_NOTIFICATIONS)) {
            return
        }
        AlertDialog
            .Builder(this)
            .setIconAttribute(android.R.attr.alertDialogIcon)
            .setTitle(R.string.notification_permission_title)
            .setMessage(R.string.notification_permission_message)
            .setPositiveButton(R.string.grant_permission) { _, _ ->
                XXPermissions
                    .with(this)
                    .permission(Permission.POST_NOTIFICATIONS)
                    .request(null)
            }.setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        const val EXTRA_SETTINGS_ROUTE = "${BuildConfig.APPLICATION_ID}.EXTRA_SETTINGS_ROUTE"
    }
}
