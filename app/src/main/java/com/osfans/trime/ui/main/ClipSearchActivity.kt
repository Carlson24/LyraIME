/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.ui.main

import android.content.ClipData
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.osfans.trime.R
import com.osfans.trime.data.db.DatabaseBean
import com.osfans.trime.ui.compose.theme.TrimeComposeTheme
import com.osfans.trime.ui.main.clipsearch.ClipSearchScreen
import com.osfans.trime.util.AppUtils
import splitties.systemservices.clipboardManager

class ClipSearchActivity : ComponentActivity() {
    private var launchingEditor = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes.gravity = Gravity.TOP
        val attributes = window.attributes
        attributes.height = ViewGroup.LayoutParams.WRAP_CONTENT
        window.attributes = attributes
        setContent {
            TrimeComposeTheme(fillMaxSize = false) {
                ClipSearchScreen(
                    onCancel = { finish() },
                    onCopy = { entry -> copyAndFinish(entry) },
                    onEdit = { id ->
                        launchingEditor = true
                        AppUtils.launchClipEdit(this, id)
                    },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!launchingEditor) finish()
        launchingEditor = false
    }

    private fun copyAndFinish(entry: DatabaseBean) {
        clipboardManager.setPrimaryClip(ClipData.newPlainText(null, entry.text))
        Toast.makeText(this, R.string.copy_done, Toast.LENGTH_SHORT).show()
        finish()
    }
}
