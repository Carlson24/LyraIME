/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings

import android.content.res.ColorStateList
import android.graphics.Color
import android.widget.ImageView
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.carlson.lyraime.R
import com.carlson.lyraime.ime.keyboard.LabelSegment
import com.carlson.lyraime.ime.keyboard.parseLabelSegments
import com.mikepenz.iconics.IconicsDrawable
import com.mikepenz.iconics.utils.sizeDp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.Color as ComposeColor

private const val ICON_SIZE_DP = 20
private const val ICON_BOX_DP = 22

@Stable
class PresetIconState internal constructor(
    val choices: List<String>,
) {
    var selectedIndex by mutableIntStateOf(0)
        private set

    val selectedToken: String? get() = choices.getOrNull(selectedIndex)
    val hasMultiple: Boolean get() = choices.size > 1

    fun next() {
        if (choices.size > 1) {
            selectedIndex = (selectedIndex + 1) % choices.size
        }
    }
}

@Composable
fun rememberPresetIconState(
    icon: String,
    optionIcons: List<String>,
): PresetIconState {
    val choices = remember(icon, optionIcons) {
        when {
            optionIcons.size >= 2 && optionIcons[0].isNotBlank() && optionIcons[1].isNotBlank() -> {
                optionIcons.filter { it.isNotBlank() }
            }

            icon.isNotBlank() -> listOf(icon)

            else -> optionIcons.filter { it.isNotBlank() }
        }
    }
    return remember(choices) { PresetIconState(choices) }
}

@Composable
fun PresetIconPreview(
    icon: String,
    optionIcons: List<String>,
    modifier: Modifier = Modifier,
    tint: ComposeColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    showSwitchButton: Boolean = true,
) {
    val state = rememberPresetIconState(icon, optionIcons)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.selectedToken?.let {
            PresetIconTokenPreview(
                token = it,
                tint = tint,
            )
        }
        if (showSwitchButton) {
            PresetIconSwitchButton(
                state = state,
                tint = tint,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
fun PresetIconTokenPreview(
    token: String,
    modifier: Modifier = Modifier,
    tint: ComposeColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    val segments = remember(token) { token.parseLabelSegments() }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        segments.forEach { segment ->
            when (segment) {
                is LabelSegment.Icon -> IconicsSegment(segment.cmdName, tint)

                is LabelSegment.Text -> Text(
                    text = segment.content,
                    color = tint,
                    fontSize = 15.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun PresetIconSwitchButton(
    state: PresetIconState,
    modifier: Modifier = Modifier,
    tint: ComposeColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
) {
    if (!state.hasMultiple) return
    IconButton(
        onClick = state::next,
        modifier = modifier,
    ) {
        Icon(
            painter = rememberSymbolPainter(MiuixIcons.Symbol.Refresh),
            contentDescription = stringResource(R.string.toolbar_switch_icon),
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun IconicsSegment(
    cmdName: String,
    tint: ComposeColor,
) {
    val context = LocalContext.current
    val drawable = remember(cmdName) {
        runCatching {
            IconicsDrawable(context, cmdName).apply {
                sizeDp = ICON_SIZE_DP
            }
        }.getOrNull()
    }
    if (drawable != null) {
        AndroidView(
            modifier = Modifier.size(ICON_BOX_DP.dp),
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.TRANSPARENT)
                }
            },
            update = { imageView ->
                imageView.setImageDrawable(drawable)
                imageView.imageTintList = ColorStateList.valueOf(tint.toArgb())
            },
        )
    } else {
        val label = if (cmdName.startsWith("cmd_")) "ic@${cmdName.removePrefix("cmd_")}" else cmdName
        Text(
            text = label,
            color = tint,
            fontSize = 15.sp,
            maxLines = 1,
        )
    }
}
