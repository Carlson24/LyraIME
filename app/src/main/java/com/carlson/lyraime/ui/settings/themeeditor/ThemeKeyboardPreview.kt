/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ui.settings.themeeditor

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.carlson.lyraime.R
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.CandidateStyleResolver
import com.carlson.lyraime.data.theme.PreviewColorSource
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.model.ColorScheme
import com.carlson.lyraime.data.theme.model.TextKeyboard
import com.carlson.lyraime.ime.composition.PreeditPosition
import com.carlson.lyraime.ime.keyboard.Key
import com.carlson.lyraime.ime.keyboard.Keyboard
import com.carlson.lyraime.ime.keyboard.KeyboardActionListener
import com.carlson.lyraime.ime.keyboard.KeyboardHeightResolver
import com.carlson.lyraime.ime.keyboard.KeyboardView
import com.carlson.lyraime.ime.keyboard.PreviewLongPressBehavior
import com.carlson.lyraime.util.isLandscape
import splitties.dimensions.dp
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private object PreviewActionListener : KeyboardActionListener {
    override fun onPress(keyEventCode: Int) = Unit

    override fun onRelease(keyEventCode: Int) = Unit

    override fun onAction(
        action: com.carlson.lyraime.ime.keyboard.KeyAction,
        key: Key?,
        behavior: com.carlson.lyraime.ime.keyboard.KeyBehavior,
        repeatContinuation: Boolean,
    ) = Unit

    override fun onKey(
        keyEventCode: Int,
        metaState: Int,
    ) = Unit

    override fun onText(input: String) = Unit
}

private class PreviewKeyboardHost(context: Context) : FrameLayout(context) {
    private var scene: View? = null

    fun setScene(
        scene: View,
        sceneWidth: Int,
        sceneHeight: Int,
    ) {
        removeAllViews()
        clipChildren = false
        addView(scene, LayoutParams(sceneWidth, sceneHeight))
        this.scene = scene
    }

    fun applyTransform(
        scale: Float,
        offsetX: Float,
    ) {
        scene?.let {
            it.scaleX = scale
            it.scaleY = scale
            it.translationX = offsetX
        }
    }
}

private data class PreviewKeyPath(
    val row: Int,
    val key: Int,
)

private data class PreviewDropTarget(
    val row: Int,
    val index: Int,
)

private data class PreviewDragState(
    val source: PreviewKeyPath,
    val pointer: Offset,
    val label: String,
    val sourceRect: Rect,
    val target: PreviewDropTarget?,
)

private fun computePreviewDropTarget(
    pointer: Offset,
    keyboard: Keyboard,
    layout: TextKeyboard,
): PreviewDropTarget? {
    if (keyboard.rowBounds.isEmpty()) return null
    val row =
        keyboard.rowBounds
            .minByOrNull { bounds ->
                when {
                    pointer.y < bounds.top -> bounds.top - pointer.y
                    pointer.y > bounds.bottom -> pointer.y - bounds.bottom
                    else -> 0f
                }
            }?.row ?: return null
    val layoutRow = layout.rows.getOrNull(row) ?: return null
    val rowKeys = keyboard.keys.filter { it.row == row }.sortedBy { it.layoutColumn }
    if (rowKeys.isEmpty()) return PreviewDropTarget(row, 0)
    var insertIndex = 0
    for (key in rowKeys) {
        val centerX = key.x + key.width / 2f
        if (pointer.x > centerX) {
            insertIndex = key.layoutColumn + 1
        } else if (pointer.x >= key.x) {
            insertIndex = key.layoutColumn
            break
        } else {
            break
        }
    }
    return PreviewDropTarget(row, insertIndex.coerceIn(0, layoutRow.keys.size))
}

private fun previewInsertionX(
    keyboard: Keyboard,
    target: PreviewDropTarget,
): Float? {
    val keys = keyboard.keys.filter { it.row == target.row }.sortedBy { it.layoutColumn }
    if (keys.isEmpty()) return null
    keys.firstOrNull { it.layoutColumn == target.index }?.let { return it.x.toFloat() }
    keys.lastOrNull { it.layoutColumn < target.index }?.let { return (it.x + it.width).toFloat() }
    return keys.first().x.toFloat()
}

@Composable
fun ThemeKeyboardPreview(
    theme: Theme,
    scheme: ColorScheme,
    themeId: String,
    layout: TextKeyboard?,
    revision: Int,
    onKeyClick: (Key) -> Unit,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false,
    onKeyLongClick: ((Key) -> Unit)? = null,
    onKeyMove: ((fromRow: Int, fromKey: Int, toRow: Int, insertIndex: Int) -> Unit)? = null,
    longPressBehavior: PreviewLongPressBehavior = PreviewLongPressBehavior.IGNORE,
    topBarMode: PreviewTopBarMode = PreviewTopBarMode.TOOLBAR,
) {
    if (layout == null) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(text = stringResource(R.string.theme_editor_preview_no_keyboard), color = Color.White.copy(alpha = 0.8f))
        }
        return
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val sidePaddingDp = remember(context) {
        val prefs = AppPrefs.defaultInstance().keyboard
        if (context.resources.configuration.isLandscape()) {
            prefs.keyboardSidePaddingLandscape.getValue()
        } else {
            prefs.keyboardSidePadding.getValue()
        }
    }
    val sidePaddingPx = remember(density, sidePaddingDp) { with(density) { sidePaddingDp.dp.roundToPx() } }

    val colorSource = remember(theme, scheme, themeId) { PreviewColorSource(theme, scheme, themeId) }
    val haptic = LocalHapticFeedback.current
    val latestKeyClick = rememberUpdatedState(onKeyClick)
    val latestKeyLongClick = rememberUpdatedState(onKeyLongClick)
    val latestKeyMove = rememberUpdatedState(onKeyMove)
    val dragState = remember { mutableStateOf<PreviewDragState?>(null) }

    LaunchedEffect(layout, revision) {
        dragState.value = null
    }

    val preview =
        remember(theme, scheme, themeId, layout, revision, colorSource, longPressBehavior, sidePaddingPx, topBarMode) {
            val keyboard = Keyboard(context, theme, layout, KeyboardHeightResolver.resolvePx(context), colorSource)
            val view =
                KeyboardView(
                    context = context,
                    theme = theme,
                    keyboard = keyboard,
                    popup = null,
                    service = null,
                    keyboardActionListener = PreviewActionListener,
                    enterKeyDisplay = null,
                    sidebarController = null,
                    autoFitTextEnabled = false,
                    colorSource = colorSource,
                    previewMode = true,
                    previewEnterLabel = theme.generalStyle.enterLabel.default,
                    previewLongPressBehavior = longPressBehavior,
                    onPreviewKeyClick = { key -> latestKeyClick.value(key) },
                    onPreviewKeyLongClick = { key -> latestKeyLongClick.value?.invoke(key) },
                    onPreviewKeyDragStart = { key, x, y ->
                        if (latestKeyMove.value == null) {
                            false
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val layoutKey = layout.rows.getOrNull(key.row)?.keys?.getOrNull(key.layoutColumn)
                            val label =
                                layoutKey?.label?.joinToString("") { it.text }?.takeIf { it.isNotBlank() }
                                    ?: "#${key.layoutColumn + 1}"
                            val pointer = Offset(x, y)
                            dragState.value =
                                PreviewDragState(
                                    source = PreviewKeyPath(key.row, key.layoutColumn),
                                    pointer = pointer,
                                    label = label,
                                    sourceRect = Rect(
                                        key.x.toFloat(),
                                        key.y.toFloat(),
                                        (key.x + key.width).toFloat(),
                                        (key.y + key.height).toFloat(),
                                    ),
                                    target = computePreviewDropTarget(pointer, keyboard, layout),
                                )
                            true
                        }
                    },
                    onPreviewKeyDrag = { x, y ->
                        val current = dragState.value
                        if (current != null) {
                            val pointer = Offset(x, y)
                            val target = computePreviewDropTarget(pointer, keyboard, layout)
                            if (target != current.target) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            dragState.value = current.copy(pointer = pointer, target = target)
                        }
                    },
                    onPreviewKeyDragEnd = { x, y ->
                        val current = dragState.value
                        if (current != null) {
                            val target = computePreviewDropTarget(Offset(x, y), keyboard, layout)
                            dragState.value = null
                            if (target != null) {
                                latestKeyMove.value?.invoke(
                                    current.source.row,
                                    current.source.key,
                                    target.row,
                                    target.index,
                                )
                            }
                        }
                    },
                    onPreviewKeyDragCancel = { dragState.value = null },
                )
            val widthSpec = View.MeasureSpec.makeMeasureSpec(
                context.resources.displayMetrics.widthPixels,
                View.MeasureSpec.AT_MOST,
            )
            view.measure(widthSpec, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val width = view.measuredWidth.coerceAtLeast(1)
            val height = view.measuredHeight.coerceAtLeast(1)
            val background: Drawable? = runCatching {
                colorSource.getDrawable("keyboard_background")
            }.getOrNull() ?: ColorDrawable(runCatching { colorSource.getColor("keyboard_back_color") }.getOrDefault(android.graphics.Color.BLACK))

            val toolbarHeightPx =
                with(context) {
                    dp(CandidateStyleResolver.resolve(theme).let { it.viewHeight + it.commentHeight })
                }
            val toolbarView = createPreviewTopBarView(context, theme, colorSource, topBarMode)
            val preeditUi = createPreviewPreeditUi(context, colorSource)
            val sceneWidth = width + sidePaddingPx * 2
            preeditUi.root.measure(
                View.MeasureSpec.makeMeasureSpec(sceneWidth, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            )
            val preeditHeight = preeditUi.root.measuredHeight.coerceAtLeast(1)
            val sceneHeight = preeditHeight + toolbarHeightPx + height
            val scene =
                FrameLayout(context).apply {
                    layoutParams = FrameLayout.LayoutParams(sceneWidth, sceneHeight)
                    clipChildren = false
                    pivotX = 0f
                    pivotY = 0f
                }
            val preeditRow = FrameLayout(context)
            val preeditGravity =
                if (AppPrefs.defaultInstance().preedit.preeditPosition.getValue() == PreeditPosition.CENTER) {
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL
                } else {
                    Gravity.TOP or Gravity.START
                }
            preeditRow.addView(
                preeditUi.root,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    preeditGravity,
                ),
            )
            scene.addView(
                preeditRow,
                FrameLayout.LayoutParams(sceneWidth, preeditHeight).apply {
                    gravity = Gravity.TOP
                },
            )
            val keyboardContainer =
                FrameLayout(context).apply {
                    this.background = background
                    clipChildren = false
                }
            keyboardContainer.addView(
                toolbarView,
                FrameLayout.LayoutParams(width, toolbarHeightPx).apply {
                    gravity = Gravity.TOP
                },
            )
            keyboardContainer.addView(
                view,
                FrameLayout.LayoutParams(width, height).apply {
                    topMargin = toolbarHeightPx
                },
            )
            scene.addView(
                keyboardContainer,
                FrameLayout.LayoutParams(width, toolbarHeightPx + height).apply {
                    leftMargin = sidePaddingPx
                    topMargin = preeditHeight
                },
            )
            PreviewBuilt(
                view = view,
                width = width,
                height = height,
                background = background,
                keyboard = keyboard,
                scene = scene,
                sceneWidth = sceneWidth,
                sceneHeight = sceneHeight,
                preeditHeight = preeditHeight,
                toolbarHeight = toolbarHeightPx,
            )
        }

    val sceneWidth = preview.sceneWidth
    val sceneHeight = preview.sceneHeight

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val containerWidthPx = constraints.maxWidth
        val scale = if (fullscreen) 1f else containerWidthPx.toFloat() / sceneWidth.toFloat()
        val offsetX = if (fullscreen) (containerWidthPx - sceneWidth * scale).coerceAtLeast(0f) / 2f else 0f
        val previewHeight = with(density) { (sceneHeight * scale).toInt().coerceAtLeast(1).toDp() }
        val drag = dragState.value
        key(preview, sceneWidth, sceneHeight, fullscreen) {
            AndroidView(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight),
                factory = { ctx ->
                    PreviewKeyboardHost(ctx).also { host ->
                        host.setScene(
                            scene = preview.scene,
                            sceneWidth = sceneWidth,
                            sceneHeight = sceneHeight,
                        )
                        host.applyTransform(scale, offsetX)
                    }
                },
                update = { host ->
                    host.applyTransform(scale, offsetX)
                },
            )
        }
        if (drag != null) {
            val primary = MiuixTheme.colorScheme.primary
            val chromeOffsetY = preview.preeditHeight + preview.toolbarHeight
            Canvas(modifier = Modifier.matchParentSize()) {
                drag.target?.let { target ->
                    val rowBounds = preview.keyboard.rowBounds.firstOrNull { it.row == target.row }
                    if (rowBounds != null) {
                        val top = (chromeOffsetY + rowBounds.top) * scale
                        val bottom = (chromeOffsetY + rowBounds.bottom) * scale
                        val left = offsetX + sidePaddingPx * scale
                        val right = left + preview.width * scale
                        drawRoundRect(
                            color = primary.copy(alpha = 0.08f),
                            topLeft = Offset(left, top),
                            size = Size(right - left, bottom - top),
                            cornerRadius = CornerRadius(8.dp.toPx()),
                        )
                        val insertionX = previewInsertionX(preview.keyboard, target)
                        if (insertionX != null) {
                            val lineX = offsetX + (sidePaddingPx + insertionX) * scale
                            drawLine(
                                color = primary,
                                start = Offset(lineX, top),
                                end = Offset(lineX, bottom),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        } else {
                            val centerY = (top + bottom) / 2f
                            drawLine(
                                color = primary,
                                start = Offset(left + 16.dp.toPx(), centerY),
                                end = Offset(right - 16.dp.toPx(), centerY),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }
                }
                val source = drag.sourceRect
                val left = offsetX + (sidePaddingPx + source.left) * scale
                val top = (chromeOffsetY + source.top) * scale
                val width = source.width * scale
                val height = source.height * scale
                val radius = CornerRadius(12.dp.toPx())
                drawRoundRect(
                    color = primary.copy(alpha = 0.10f),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = primary.copy(alpha = 0.85f),
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = radius,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
            PreviewDragGhost(
                label = drag.label,
                modifier = Modifier.offset {
                    val pointerX = offsetX + (sidePaddingPx + drag.pointer.x) * scale
                    val pointerY = (chromeOffsetY + drag.pointer.y) * scale
                    IntOffset(
                        (pointerX - 80.dp.toPx()).roundToInt(),
                        (pointerY - 24.dp.toPx()).roundToInt(),
                    )
                },
            )
        }
    }
}

private data class PreviewBuilt(
    val view: KeyboardView,
    val width: Int,
    val height: Int,
    val background: Drawable?,
    val keyboard: Keyboard,
    val scene: FrameLayout,
    val sceneWidth: Int,
    val sceneHeight: Int,
    val preeditHeight: Int,
    val toolbarHeight: Int,
)

@Composable
private fun PreviewDragGhost(
    label: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .width(160.dp)
            .shadow(6.dp, shape)
            .background(MiuixTheme.colorScheme.surface, shape)
            .border(1.dp, MiuixTheme.colorScheme.primary.copy(alpha = 0.5f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PreviewFrame(
    modifier: Modifier = Modifier,
    gestureExclusion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val frameModifier =
        modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .let { if (gestureExclusion) it.systemGestureExclusion() else it }
    Box(modifier = frameModifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MiuixTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                ).padding(6.dp),
        ) {
            content()
        }
    }
}

@Composable
fun ThemeFullscreenPreview(
    theme: Theme,
    scheme: ColorScheme,
    themeId: String,
    layout: TextKeyboard?,
    revision: Int,
    onKeyClick: (Key) -> Unit,
    onClose: () -> Unit,
    onKeyLongClick: ((Key) -> Unit)? = null,
    onKeyMove: ((fromRow: Int, fromKey: Int, toRow: Int, insertIndex: Int) -> Unit)? = null,
    longPressBehavior: PreviewLongPressBehavior = PreviewLongPressBehavior.IGNORE,
    topBarMode: PreviewTopBarMode = PreviewTopBarMode.TOOLBAR,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            ThemeKeyboardPreview(
                theme = theme,
                scheme = scheme,
                themeId = themeId,
                layout = layout,
                revision = revision,
                onKeyClick = {
                    onClose()
                    onKeyClick(it)
                },
                modifier = Modifier.align(Alignment.BottomCenter),
                fullscreen = true,
                onKeyLongClick = onKeyLongClick,
                onKeyMove = onKeyMove,
                longPressBehavior = longPressBehavior,
                topBarMode = topBarMode,
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(8.dp),
            ) {
                Icon(
                    painter = rememberSymbolPainter(MiuixIcons.Symbol.Close1),
                    contentDescription = null,
                    tint = Color.White,
                )
            }
        }
    }
}
