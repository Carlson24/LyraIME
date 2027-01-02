/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.ime.core

import android.annotation.SuppressLint
import android.content.res.Resources
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.ArrayAdapter
import android.widget.ListPopupWindow
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.graphics.drawable.toDrawable
import androidx.core.text.bold
import androidx.core.text.buildSpannedString
import androidx.core.text.color
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.carlson.lyraime.R
import com.carlson.lyraime.core.KeyModifiers
import com.carlson.lyraime.core.RimeKeyEvent
import com.carlson.lyraime.core.RimeKeyMapping
import com.carlson.lyraime.core.RimeMessage
import com.carlson.lyraime.daemon.RimeSession
import com.carlson.lyraime.daemon.launchOnReady
import com.carlson.lyraime.data.prefs.AppPrefs
import com.carlson.lyraime.data.theme.ColorManager
import com.carlson.lyraime.data.theme.FontManager
import com.carlson.lyraime.data.theme.KeyActionManager
import com.carlson.lyraime.data.theme.Theme
import com.carlson.lyraime.data.theme.ThemeManager
import com.carlson.lyraime.data.theme.ThemePrefs
import com.carlson.lyraime.data.theme.ToolbarConfigResolver
import com.carlson.lyraime.data.theme.model.ActionValue
import com.carlson.lyraime.ime.icon.buildIconText
import com.carlson.lyraime.ime.keyboard.InputFeedbackManager
import com.carlson.lyraime.ime.keyboard.KeyCode
import com.carlson.lyraime.ime.keyboard.KeyboardWindow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import splitties.dimensions.dp
import splitties.views.dsl.core.withTheme
import kotlin.math.max

abstract class BaseInputView(
    val service: TrimeInputMethodService,
    val rime: RimeSession,
    val theme: Theme,
) : ConstraintLayout(service) {
    protected abstract fun handleRimeMessage(it: RimeMessage<*>)

    private var messageHandlerJob: Job? = null

    private fun setupRimeMessageHandler() {
        messageHandlerJob =
            service.lifecycleScope.launch {
                rime.run { messageFlow }.collect {
                    handleRimeMessage(it)
                }
            }
    }

    var handleMessages = false
        set(value) {
            field = value
            if (field) {
                if (messageHandlerJob == null) {
                    setupRimeMessageHandler()
                }
            } else {
                messageHandlerJob?.cancel()
                messageHandlerJob = null
            }
        }

    val themedContext = context.withTheme(android.R.style.Theme_DeviceDefault_Settings)

    /** 用户从候选长按菜单选择“异体字”。由具体输入视图打开面板。 */
    protected open fun onVariantActionRequested() {}

    private var candidateActionMenu: ListPopupWindow? = null

    fun showCandidateActionMenu(idx: Int, text: String, view: View, global: Boolean, type: String = "") {
        candidateActionMenu?.dismiss()
        candidateActionMenu = null
        val tool = ToolbarConfigResolver.resolveCandidatesTool(theme)
        val typeConfig = tool?.popupByType?.get(type)
        val defaultPopupWidth = AppPrefs.defaultInstance().toolbar.candidatePopupWidth.getValue()
        val popupWidthDp = ToolbarConfigResolver.resolveCandidatePopupWidth(typeConfig, defaultPopupWidth)
        val highlightColor = ColorManager.getColor("hilited_candidate_text_color")
        val density = resources.displayMetrics.density
        val textPaint =
            TextPaint().apply {
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, themedContext.resources.displayMetrics)
            }
        val availWidthPx = (popupWidthDp - 24) * density
        val richText = buildIconText(themedContext, text)
        val title = buildSpannedString {
            bold {
                color(highlightColor) {
                    append(truncateText(richText, popupWidthDp, textPaint, availWidthPx))
                }
            }
        }
        val popupActions = typeConfig?.popup?.takeIf { it.isNotEmpty() } ?: tool?.popup
        val popupTextSize = tool?.popupTextSize ?: 0f
        val popupTextColorKey = tool?.popupTextColor?.takeIf { it.isNotEmpty() } ?: "candidate_text_color"
        val popupTextColor = ColorManager.getColor(popupTextColorKey)
        val popupBackgroundColorKey = tool?.popupBackgroundColor?.takeIf { it.isNotEmpty() } ?: "candidate_background"
        val popupBackgroundColor = ColorManager.getColor(popupBackgroundColorKey)
        val popupTypeface = FontManager.getTypeface()
            .takeIf { it != Typeface.DEFAULT }
        service.lifecycleScope.launch {
            InputFeedbackManager.keyPressVibrate(view, longPress = true)
            val variantAvailable =
                runCatching {
                    rime.runOnReady { canShowVariantAction() }
                }.getOrDefault(false)
            val items = mutableListOf<CharSequence>()
            items.add(title)
            if (variantAvailable) {
                items.add(themedContext.getString(R.string.variant_character))
            }
            if (popupActions.isNullOrEmpty()) {
                items.add(themedContext.getString(R.string.forget_this_word))
            } else {
                popupActions.forEach { popupAction ->
                    val rawLabel = popupAction.label.ifEmpty {
                        KeyboardWindow.currentKeyboard.let { kb ->
                            KeyActionManager.getAction(popupAction.action).getLabel(kb)
                        }
                    }
                    items.add(truncateText(rawLabel, popupWidthDp, textPaint, availWidthPx))
                }
            }
            candidateActionMenu = ListPopupWindow(themedContext).apply {
                anchorView = view
                if (popupBackgroundColor != 0) {
                    setBackgroundDrawable(popupBackgroundColor.toDrawable())
                }
                if (popupWidthDp > 0) setContentWidth(dp(popupWidthDp))
                setAdapter(object : ArrayAdapter<CharSequence>(themedContext, 0, items) {
                    override fun isEnabled(position: Int) = position != 0
                    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                        val view = (convertView as? TextView) ?: TextView(themedContext).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                            )
                            gravity = android.view.Gravity.CENTER
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                        }
                        view.text = getItem(position)
                        val hPad = dp(8)
                        val vPad = if (position == 0) dp(8) else dp(6)
                        view.setPadding(hPad, vPad, hPad, vPad)
                        if (popupTextSize > 0f) {
                            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, popupTextSize)
                        }
                        view.setTextColor(popupTextColor)
                        if (popupTypeface != null) {
                            view.typeface = popupTypeface
                        }
                        return view
                    }
                })
                setOnItemClickListener { _, _, position, _ ->
                    dismissCandidateActionMenu()
                    if (variantAvailable && position == 1) {
                        onVariantActionRequested()
                    } else {
                        val actionPosition = position - 1 - if (variantAvailable) 1 else 0
                        if (popupActions.isNullOrEmpty()) {
                            rime.runIfReady { deleteCandidate(idx, global) }
                        } else {
                            handlePopupAction(popupActions[actionPosition].action, idx, global)
                        }
                    }
                }
                setOnDismissListener {
                    candidateActionMenu = null
                }
                show()
            }
        }
    }

    private fun truncateText(
        text: CharSequence,
        maxWidthDp: Int,
        paint: TextPaint,
        availWidthPx: Float,
    ): CharSequence {
        if (maxWidthDp <= 0 || availWidthPx <= 0) return text
        return TextUtils.ellipsize(text, paint, availWidthPx, TextUtils.TruncateAt.END)
    }

    private fun handlePopupAction(action: ActionValue, idx: Int, global: Boolean) {
        val keyAction = KeyActionManager.getAction(action)
        val rimeKeyVal = RimeKeyMapping
            .keyCodeToVal(keyAction.code)
            .takeIf { it != RimeKeyMapping.RimeKey_VoidSymbol }
            ?: RimeKeyEvent.getKeycodeByName(KeyCode.codeToKeyName(keyAction.code) ?: "VoidSymbol")
        val rimeMods = KeyModifiers.fromMetaState(keyAction.modifier)
        rime.launchOnReady { rimeApi ->
            rimeApi.processKey(rimeKeyVal, rimeMods.modifiers)
        }
    }

    private val navBarBackground by ThemeManager.prefs.navbarBackground

    private val navBarFrameHeight: Int
        get() {
            @SuppressLint("DiscouragedApi")
            val resId = resources.getIdentifier("navigation_bar_frame_height", "dimen", "android")
            return try {
                resources.getDimensionPixelSize(resId)
            } catch (_: Resources.NotFoundException) {
                dp(FALLBACK_NAVBAR_HEIGHT)
            }
        }

    private val ignoreSystemGestureInsets by AppPrefs.defaultInstance().advanced.ignoreSystemGestureInsets

    private val customGestureInsetHeight by AppPrefs.defaultInstance().advanced.customGestureInsetHeight

    protected fun getNavBarBottomInset(windowInsets: WindowInsets): Int {
        val customHeight = dp(customGestureInsetHeight)
        if (customHeight > 0) {
            return customHeight
        }
        if (navBarBackground != ThemePrefs.NavbarBackground.FULL) {
            return 0
        }
        val insets = WindowInsetsCompat.toWindowInsetsCompat(windowInsets)
        var mask = WindowInsetsCompat.Type.navigationBars()
        if (!ignoreSystemGestureInsets) {
            mask = mask or WindowInsetsCompat.Type.mandatorySystemGestures() or
                WindowInsetsCompat.Type.systemGestures()
        }
        val insetsBottom = insets.getInsets(mask).bottom
        return if (insetsBottom > 0) max(insetsBottom, navBarFrameHeight) else insetsBottom
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // on API 35+, we must call requestApplyInsets() manually after replacing views,
        // otherwise View#onApplyWindowInsets won't be called. ¯\_(ツ)_/¯
        requestApplyInsets()
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (!hasWindowFocus) {
            dismissCandidateActionMenu()
        }
    }

    override fun onDetachedFromWindow() {
        handleMessages = false
        dismissCandidateActionMenu()
        super.onDetachedFromWindow()
    }

    internal fun dismissCandidateActionMenu() {
        candidateActionMenu?.dismiss()
        candidateActionMenu = null
    }

    companion object {
        private const val FALLBACK_NAVBAR_HEIGHT = 48
    }
}
