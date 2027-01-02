/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.ui.main

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.R
import com.carlson.lyraime.data.db.ClipboardHelper
import com.carlson.lyraime.ui.compose.theme.TrimeComposeTheme
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField

class ClipEditActivity : ComponentActivity() {
    private var beanId: Int = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.attributes.gravity = Gravity.TOP
        val attributes = window.attributes
        attributes.height = ViewGroup.LayoutParams.WRAP_CONTENT
        window.attributes = attributes
        beanId = intent.getIntExtra(BEAN_ID, -1)
        setContent {
            TrimeComposeTheme(fillMaxSize = false) {
                ClipEditScreen(
                    beanId = beanId,
                    onCancel = { finish() },
                    onConfirm = { text ->
                        beanId.takeIf { it >= 0 }?.let { id ->
                            lifecycleScope.launch { ClipboardHelper.updateText(id, text) }
                        }
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        beanId = intent.getIntExtra(BEAN_ID, -1)
    }

    override fun onStop() {
        super.onStop()
        finish()
    }

    companion object {
        const val BEAN_ID = "id"
    }
}

@Composable
private fun ClipEditScreen(
    beanId: Int,
    onCancel: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var initialText by remember(beanId) { mutableStateOf<String?>(null) }
    LaunchedEffect(beanId) {
        initialText = beanId.takeIf { it >= 0 }?.let { ClipboardHelper.get(it)?.text }.orEmpty()
    }
    val text = initialText ?: return
    val state = rememberTextFieldState(text)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(state) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    Column(modifier = Modifier.fillMaxWidth().padding(20.dp)) {
        TextField(
            state = state,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4, maxHeightInLines = 8),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(
                text = stringResource(android.R.string.cancel),
                onClick = onCancel,
            )
            TextButton(
                text = stringResource(android.R.string.ok),
                onClick = { onConfirm(state.text.toString()) },
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        }
    }
}
