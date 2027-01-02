/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.bench

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.carlson.lyraime.BuildConfig
import com.carlson.lyraime.data.base.DataManager
import com.carlson.lyraime.data.bench.BenchSchema
import com.carlson.lyraime.data.packaging.SchemaPackageManager
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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
        val userBaseDir = intent.getStringExtra(EXTRA_USER_BASE_DIR)
            ?: File(fallbackExternal, "user").absolutePath
        val schemas = intent.getStringExtra(EXTRA_SCHEMAS)
            ?.let { raw ->
                runCatching {
                    benchJson.decodeFromString<List<BenchSchema>>(raw)
                }.getOrDefault(emptyList())
            }
            .orEmpty()
        val appContext = applicationContext
        val versionName = BuildConfig.BUILD_VERSION_NAME
        setContent {
            TrimeComposeTheme {
                val viewModel: BenchViewModel = viewModel(
                    factory = BenchViewModel.factory(
                        context = appContext,
                        sharedDir = sharedDir,
                        userBaseDir = userBaseDir,
                        schemas = schemas,
                        versionName = versionName,
                    ),
                )
                BenchScreen(viewModel = viewModel, onBack = { finish() })
            }
        }
    }

    companion object {
        private const val EXTRA_SHARED_DIR = "shared_dir"
        private const val EXTRA_USER_BASE_DIR = "user_base_dir"
        private const val EXTRA_SCHEMAS = "schemas"
        private val benchJson = Json { ignoreUnknownKeys = true }

        fun launch(context: Context) {
            val schemas = SchemaPackageManager.getAllSchemas().map { (schema, pkg) ->
                BenchSchema(
                    id = schema.id,
                    name = SchemaPackageManager.getSchemaDisplayName(schema.id, schema.name),
                    packageId = pkg.id,
                )
            }
            val intent = Intent(context, BenchActivity::class.java).apply {
                putExtra(EXTRA_SHARED_DIR, DataManager.sharedDataDir.absolutePath)
                putExtra(EXTRA_USER_BASE_DIR, DataManager.userDataBaseDir.absolutePath)
                putExtra(EXTRA_SCHEMAS, benchJson.encodeToString(schemas))
            }
            context.startActivity(intent)
        }
    }
}
