/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.bench

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.osfans.trime.BuildConfig
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import java.io.File

/**
 * Hosts the schema benchmark UI in its own `:bench` process so librime can be
 * initialized independently from the IME process.
 */
class BenchActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val fallbackExternal = getExternalFilesDir(null) ?: filesDir
        val sharedDir = intent.getStringExtra(EXTRA_SHARED_DIR)
            ?: File(fallbackExternal, "shared").absolutePath
        val userDir = intent.getStringExtra(EXTRA_USER_DIR)
            ?: File(fallbackExternal, "user").absolutePath
        val appContext = applicationContext
        val versionName = BuildConfig.BUILD_VERSION_NAME
        setContent {
            TrimeComposeTheme {
                val viewModel: BenchViewModel = viewModel(
                    factory = BenchViewModel.factory(
                        context = appContext,
                        sharedDir = sharedDir,
                        userDir = userDir,
                        versionName = versionName,
                    ),
                )
                BenchScreen(viewModel = viewModel, onBack = { finish() })
            }
        }
    }

    companion object {
        private const val EXTRA_SHARED_DIR = "shared_dir"
        private const val EXTRA_USER_DIR = "user_dir"

        fun launch(context: Context) {
            val intent = Intent(context, BenchActivity::class.java).apply {
                putExtra(EXTRA_SHARED_DIR, DataManager.sharedDataDir.absolutePath)
                putExtra(EXTRA_USER_DIR, DataManager.userDataDir.absolutePath)
            }
            context.startActivity(intent)
        }
    }
}
