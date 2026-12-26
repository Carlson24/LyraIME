/*
 * SPDX-FileCopyrightText: 2015 - 2025 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.prefs

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import androidx.annotation.Keep
import com.osfans.trime.R
import com.osfans.trime.data.base.DataManager
import com.osfans.trime.data.clipboard.SyncClipboardPrefs
import com.osfans.trime.data.packaging.BUILTIN_PACKAGE_ID
import com.osfans.trime.ime.candidates.compact.CompactCandidateMode
import com.osfans.trime.ime.candidates.popup.PopupCandidatesLayout
import com.osfans.trime.ime.candidates.popup.PopupCandidatesMode
import com.osfans.trime.ime.composition.PopupPosition
import com.osfans.trime.ime.composition.PreeditPosition
import com.osfans.trime.ime.core.InlinePreeditMode
import com.osfans.trime.util.InputMethodUtils
import com.osfans.trime.util.appContext
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ArrowDown
import top.yukonga.miuix.kmp.icon.symbol.Camera1
import top.yukonga.miuix.kmp.icon.symbol.CloudFill
import top.yukonga.miuix.kmp.icon.symbol.ControlCenter
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Data
import top.yukonga.miuix.kmp.icon.symbol.DigitalStatistics
import top.yukonga.miuix.kmp.icon.symbol.Document
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Extract
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.FitToScreen
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.GesturePassword
import top.yukonga.miuix.kmp.icon.symbol.GridView
import top.yukonga.miuix.kmp.icon.symbol.HapticIntensity
import top.yukonga.miuix.kmp.icon.symbol.Help
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Layers
import top.yukonga.miuix.kmp.icon.symbol.Link
import top.yukonga.miuix.kmp.icon.symbol.ListView
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.Lock
import top.yukonga.miuix.kmp.icon.symbol.Messages
import top.yukonga.miuix.kmp.icon.symbol.Mic
import top.yukonga.miuix.kmp.icon.symbol.Microphone
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Music2
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Paste
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.RotateLeft
import top.yukonga.miuix.kmp.icon.symbol.Router
import top.yukonga.miuix.kmp.icon.symbol.Schedule
import top.yukonga.miuix.kmp.icon.symbol.SmallWindow
import top.yukonga.miuix.kmp.icon.symbol.SoundWave
import top.yukonga.miuix.kmp.icon.symbol.Speaker
import top.yukonga.miuix.kmp.icon.symbol.SpeedPlayback1x
import top.yukonga.miuix.kmp.icon.symbol.Steps
import top.yukonga.miuix.kmp.icon.symbol.Stopwatch
import top.yukonga.miuix.kmp.icon.symbol.SwapSmallWindows
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.TimeLapse
import top.yukonga.miuix.kmp.icon.symbol.Timer
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.icon.symbol.VolumeUp
import java.lang.ref.WeakReference

/**
 * Helper class for an organized access to the shared preferences.
 */
class AppPrefs(
    private val shared: SharedPreferences,
) {
    private val applicationContext: WeakReference<Context> = WeakReference(appContext)

    private val providers = mutableListOf<PreferenceDelegateProvider>()

    fun <T : PreferenceDelegateProvider> registerProvider(providerF: (SharedPreferences) -> T): T {
        val provider = providerF(shared)
        providers.add(provider)
        return provider
    }

    private fun <T : PreferenceDelegateProvider> T.register() = this.apply {
        registerProvider { this }
    }

    /**
     * 验证偏好键和类型是否有效
     * @param key 偏好键
     * @param backupTypeName 备份中的类型名称
     * @return 验证结果，包含是否有效和期望的类型
     */
    data class PreferenceValidationResult(
        val isValid: Boolean,
        val expectedTypeName: String? = null,
        val message: String = "",
    )

    fun validatePreference(key: String, backupTypeName: String): PreferenceValidationResult {
        // 查找包含该键的 provider
        for (provider in providers) {
            val delegate = provider.getPreferenceDelegate(key)
            if (delegate != null) {
                // 找到该键，检查类型是否匹配
                val expectedTypeName = provider.inferStorageTypeName(delegate)
                return if (expectedTypeName.equals(backupTypeName, ignoreCase = true)) {
                    PreferenceValidationResult(
                        isValid = true,
                        expectedTypeName = expectedTypeName,
                        message = "Key and type are valid",
                    )
                } else {
                    PreferenceValidationResult(
                        isValid = false,
                        expectedTypeName = expectedTypeName,
                        message = "Type mismatch: expected $expectedTypeName, but got $backupTypeName",
                    )
                }
            }
        }

        // 未找到该键
        return PreferenceValidationResult(
            isValid = false,
            expectedTypeName = null,
            message = "Unknown preference key: $key",
        )
    }

    val internal = Internal(shared)
    val general = General(shared).register()
    val voiceInput = VoiceInput(shared).register()
    val grammar = Grammar(shared).register()
    val profile = Profile(shared).register()
    val keyboard = Keyboard(shared).register()
    val keyFeedback = KeyFeedback(shared).register()
    val preedit = Preedit(shared).register()
    val syncInput = SyncInput(shared).register()
    val candidates = Candidates(shared).register()
    val toolbar = Toolbar(shared).register()
    val clipboard = Clipboard(shared).register()
    val advanced = Advanced(shared).register()

    @Keep
    private val onSharedPreferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null) return@OnSharedPreferenceChangeListener
            providers.forEach {
                it.notifyChange(key)
            }
        }

    companion object {
        private var defaultInstance: AppPrefs? = null

        fun initDefault(sharedPreferences: SharedPreferences): AppPrefs {
            PreferenceKeyMigrations.migrateLegacyKeys(sharedPreferences)
            val instance = AppPrefs(sharedPreferences)
            defaultInstance = instance
            sharedPreferences.registerOnSharedPreferenceChangeListener(
                defaultInstance().onSharedPreferenceChangeListener,
            )
            return instance
        }

        fun defaultInstance(): AppPrefs = defaultInstance
            ?: throw UninitializedPropertyAccessException(
                """
                    Default preferences not initialized! Make sure to call initDefault()
                    before accessing the default preferences.
                """.trimIndent(),
            )
    }

    class Internal(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared) {
        companion object {
            const val PID = "general__pid"
            const val PREVIOUS_KEYBOARD_IDS = "internal__previous_keyboard_ids"
            const val INITIALIZE_KEYBOARD_ID = "internal__initialize_keyboard_id"
            const val MANUAL_KEYBOARD_ID = "internal__manual_keyboard_id"
            const val FLOATING_KEYBOARD_WIDTH = "floating_keyboard_width"
            const val FLOATING_KEYBOARD_HEIGHT = "floating_keyboard_height"
            const val FLOATING_KEYBOARD_X_PORTRAIT = "floating_keyboard_x_portrait"
            const val FLOATING_KEYBOARD_Y_PORTRAIT = "floating_keyboard_y_portrait"
            const val FLOATING_KEYBOARD_X_LANDSCAPE = "floating_keyboard_x_landscape"
            const val FLOATING_KEYBOARD_Y_LANDSCAPE = "floating_keyboard_y_landscape"
            const val ONE_HAND_ON_RIGHT_PORTRAIT = "one_hand_on_right_portrait"
            const val ONE_HAND_ON_RIGHT_LANDSCAPE = "one_hand_on_right_landscape"
            const val ONE_HAND_WIDTH_PX = "one_hand_width_px"
        }

        val pid = int(PID, 0)
        val previousKeyboardIds = string(PREVIOUS_KEYBOARD_IDS, "")
        val initializeKeyboardId = string(INITIALIZE_KEYBOARD_ID, "")
        val manualKeyboardId = string(MANUAL_KEYBOARD_ID, "")
        val floatingKeyboardWidth = int(FLOATING_KEYBOARD_WIDTH, 0)
        val floatingKeyboardHeight = int(FLOATING_KEYBOARD_HEIGHT, 0)
        val floatingKeyboardXPortrait = int(FLOATING_KEYBOARD_X_PORTRAIT, -1)
        val floatingKeyboardYPortrait = int(FLOATING_KEYBOARD_Y_PORTRAIT, -1)
        val floatingKeyboardXLandscape = int(FLOATING_KEYBOARD_X_LANDSCAPE, -1)
        val floatingKeyboardYLandscape = int(FLOATING_KEYBOARD_Y_LANDSCAPE, -1)
        val oneHandOnRightPortrait = bool(ONE_HAND_ON_RIGHT_PORTRAIT, true)
        val oneHandOnRightLandscape = bool(ONE_HAND_ON_RIGHT_LANDSCAPE, true)
        val oneHandWidthPx = int(ONE_HAND_WIDTH_PX, 0)
    }

    class General(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.general) {
        companion object {
            const val INLINE_PREEDIT_MODE = "general_inline_preedit_mode"
            const val ASCII_SWITCH_TIPS = "general_ascii_switch_tips"
            const val INLINE_SUGGESTIONS = "general_inline_suggestions"
            const val PREFERRED_VOICE_INPUT = "voice_preferred_input"
            const val TEST_INPUT_VISIBLE = "test_input_visible"
            const val TEST_INPUT_EXPANDED = "test_input_expanded"
            const val HIDE_STATIC_SWITCHER = "general_hide_static_switcher"
            const val INPUT_STATISTICS = "general_input_statistics"
        }

        val inlinePreeditMode = enum(
            R.string.inline_preedit_mode,
            INLINE_PREEDIT_MODE,
            InlinePreeditMode.DISABLE,
            icon = MiuixIcons.Symbol.Edit,
        )
        val asciiSwitchTips = switch(R.string.ascii_switch_tips, ASCII_SWITCH_TIPS, true, icon = MiuixIcons.Symbol.Help)
        val inlineSuggestions = switch(
            R.string.inline_suggestions,
            INLINE_SUGGESTIONS,
            true,
            icon = MiuixIcons.Symbol.Notes,
        )
        val testInputVisible = bool(TEST_INPUT_VISIBLE, true)
        val testInputExpanded = bool(TEST_INPUT_EXPANDED, true)
        val hideStaticSwitcher = bool(HIDE_STATIC_SWITCHER, false)
        val inputStatistics = switch(
            R.string.input_statistics,
            INPUT_STATISTICS,
            true,
            R.string.input_statistics_summary,
            icon = MiuixIcons.Symbol.DigitalStatistics,
        )
    }

    class VoiceInput(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.voice_input) {
        companion object {
            const val ASRKB_AIDL_VOICE_INPUT = "voice_aidl_enabled"
            const val PREFERRED_VOICE_INPUT = "voice_preferred_input"
            const val VOICE_ANIMATION_STYLE = "voice_animation_style"
            const val VOICE_SENSITIVITY = "voice_sensitivity"
            const val VOICE_CHUNK_SIZE = "voice_chunk_size"
        }

        enum class VoiceAnimationStyle(override val stringRes: Int) : PreferenceDelegateEnum {
            PARTICLE(R.string.voice_animation_particle),
            SPHERE(R.string.voice_animation_sphere),
        }

        enum class VoiceChunkSize(override val stringRes: Int, val ms: Int) : PreferenceDelegateEnum {
            CHUNK_160(R.string.voice_chunk_size_160, 160),
            CHUNK_480(R.string.voice_chunk_size_480, 480),
            CHUNK_960(R.string.voice_chunk_size_960, 960),
            CHUNK_1920(R.string.voice_chunk_size_1920, 1920),
        }

        val asrkbAidlVoiceInputEnabled = switch(
            R.string.asrkb_aidl_voice_input,
            ASRKB_AIDL_VOICE_INPUT,
            false,
            R.string.asrkb_aidl_voice_input_summary,
            icon = MiuixIcons.Symbol.Mic,
        )

        val voiceAnimationStyle = enum(
            R.string.voice_animation_style,
            VOICE_ANIMATION_STYLE,
            VoiceAnimationStyle.PARTICLE,
            icon = MiuixIcons.Symbol.SoundWave,
        )

        val preferredVoiceInput = list(
            R.string.preferred_voice_input,
            PREFERRED_VOICE_INPUT,
            InputMethodUtils.BUILTIN_VOICE_INPUT,
            { listOf(InputMethodUtils.BUILTIN_VOICE_INPUT) + InputMethodUtils.voiceInputMethods().map { it.first.packageName } },
            { ctx ->
                listOf(ctx.getString(R.string.builtin_voice_input)) + InputMethodUtils.voiceInputMethods().map { it.first.loadLabel(ctx.packageManager) }
            },
            enableUiOn = { !asrkbAidlVoiceInputEnabled.getValue() },
            icon = MiuixIcons.Symbol.Microphone,
        )

        val voiceSensitivity = int(
            R.string.voice_sensitivity,
            VOICE_SENSITIVITY,
            5,
            1,
            10,
            enableUiOn = { !asrkbAidlVoiceInputEnabled.getValue() },
            icon = MiuixIcons.Symbol.Tune,
        )
        val voiceChunkSize = enum(
            R.string.voice_chunk_size,
            VOICE_CHUNK_SIZE,
            VoiceChunkSize.CHUNK_480,
            enableUiOn = { !asrkbAidlVoiceInputEnabled.getValue() },
            icon = MiuixIcons.Symbol.Layers,
        )
    }

    class Grammar(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.grammar_model_title) {
        companion object {
            const val SELECTED_MODEL = "grammar_selected_model"
        }

        val selectedModel = string(SELECTED_MODEL, "")
    }

    class Preedit(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.preedit_area) {
        companion object {
            const val USE_SOFT_CURSOR = "preedit_use_soft_cursor"
            const val PREEDIT_POSITION = "preedit_position"
            const val HORIZONTAL_PADDING = "preedit_horizontal_padding"
            const val TOP_END_RADIUS = "preedit_top_end_radius"
            const val ALPHA = "preedit_alpha"
            const val FONT_SIZE = "preedit_font_size"
        }

        val useSoftCursor = switch(
            R.string.use_soft_cursor,
            USE_SOFT_CURSOR,
            true,
            icon = MiuixIcons.Symbol.ControlCenter,
        )

        val preeditPosition = enum(
            R.string.preedit_position,
            PREEDIT_POSITION,
            PreeditPosition.START,
            icon = MiuixIcons.Symbol.ControlCenter,
        )

        val horizontalPadding = int(
            R.string.preedit_horizontal_padding,
            HORIZONTAL_PADDING,
            8,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )

        val topEndRadius = int(
            R.string.preedit_top_end_radius,
            TOP_END_RADIUS,
            0,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )

        val alpha = int(
            R.string.preedit_alpha,
            ALPHA,
            80,
            0,
            100,
            "%",
            icon = MiuixIcons.Symbol.Layers,
        )

        val fontSize = int(
            R.string.preedit_font_size,
            FONT_SIZE,
            16,
            8,
            48,
            "sp",
            icon = MiuixIcons.Symbol.Notes,
        )
    }

    class SyncInput(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.sync_input) {
        companion object {
            const val FLOATING_SYNC_INPUT = "sync_input_floating"
            const val FONT_SIZE = "sync_input_font_size"
            const val ALPHA = "sync_input_alpha"
            const val CORNER_RADIUS = "sync_input_corner_radius"
            const val HORIZONTAL_PADDING = "sync_input_horizontal_padding"
            const val VERTICAL_PADDING = "sync_input_vertical_padding"
        }

        val floatingSyncInput = switch(
            R.string.floating_sync_input,
            FLOATING_SYNC_INPUT,
            true,
            R.string.floating_sync_input_summary,
            icon = MiuixIcons.Symbol.Update,
        )

        val fontSize = int(
            R.string.sync_input_font_size,
            FONT_SIZE,
            16,
            8,
            48,
            "sp",
            icon = MiuixIcons.Symbol.Notes,
        )

        val alpha = int(
            R.string.sync_input_alpha,
            ALPHA,
            80,
            0,
            100,
            "%",
            icon = MiuixIcons.Symbol.Layers,
        )

        val cornerRadius = int(
            R.string.sync_input_corner_radius,
            CORNER_RADIUS,
            8,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )

        val horizontalPadding = int(
            R.string.sync_input_horizontal_padding,
            HORIZONTAL_PADDING,
            8,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )

        val verticalPadding = int(
            R.string.sync_input_vertical_padding,
            VERTICAL_PADDING,
            6,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )
    }

    class KeyFeedback(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.key_feedback) {
        companion object {
            const val SOUND_ON_KEYPRESS = "key_feedback_sound_on_keypress"
            const val KEY_SOUND_VOLUME = "key_feedback_sound_volume"
            const val USE_CUSTOM_SOUND_EFFECT = "key_feedback_custom_sound_effect_enabled"
            const val CUSTOM_SOUND_EFFECT = "key_feedback_custom_sound_effect_name"
            const val VIBRATE_ON_KEY_PRESS = "key_feedback_vibrate_on_key_press"
            const val VIBRATE_ON_KEY_RELEASE = "key_feedback_vibrate_on_key_release"
            const val VIBRATE_ON_KEY_REPEAT = "key_feedback_vibrate_on_key_repeat"
            const val VIBRATION_DURATION = "key_feedback_vibration_duration"
            const val VIBRATION_AMPLITUDE = "key_feedback_vibration_amplitude"
        }

        val soundOnKeyPress = switch(
            R.string.sound_on_keypress,
            SOUND_ON_KEYPRESS,
            true,
            icon = MiuixIcons.Symbol.Music1,
        )
        val soundVolume = int(
            R.string.sound_volume,
            KEY_SOUND_VOLUME,
            10,
            0,
            100,
            "%",
            defaultLabel = R.string.system_default,
            icon = MiuixIcons.Symbol.VolumeUp,
        ) { soundOnKeyPress.getValue() }

        val useCustomSoundEffect = switch(
            R.string.custom_sound_effect_enabled,
            USE_CUSTOM_SOUND_EFFECT,
            false,
            icon = MiuixIcons.Symbol.Music1,
        ) { soundOnKeyPress.getValue() }
        val customSoundEffect = string(
            R.string.custom_sound_effect_name,
            CUSTOM_SOUND_EFFECT,
            "",
            icon = MiuixIcons.Symbol.Music2,
        ) { soundOnKeyPress.getValue() && useCustomSoundEffect.getValue() }

        val vibrateOnKeyPress = switch(
            R.string.vibrate_on_key_press,
            VIBRATE_ON_KEY_PRESS,
            true,
            icon = MiuixIcons.Symbol.HapticIntensity,
        )
        val vibrateOnKeyRelease = switch(
            R.string.vibrate_on_key_release,
            VIBRATE_ON_KEY_RELEASE,
            false,
            icon = MiuixIcons.Symbol.HapticIntensity,
        ) { vibrateOnKeyPress.getValue() }

        val vibrateOnKeyRepeat = switch(
            R.string.vibrate_on_key_repeat,
            VIBRATE_ON_KEY_REPEAT,
            true,
            icon = MiuixIcons.Symbol.HapticIntensity,
        ) { vibrateOnKeyPress.getValue() }

        val vibrationDuration = int(
            R.string.vibration_duration,
            VIBRATION_DURATION,
            0,
            0,
            100,
            "ms",
            defaultLabel = R.string.system_default,
            icon = MiuixIcons.Symbol.Stopwatch,
        ) { vibrateOnKeyPress.getValue() }

        val vibrationAmplitude = int(
            R.string.vibration_amplitude,
            VIBRATION_AMPLITUDE,
            0,
            0,
            255,
            defaultLabel = R.string.system_default,
            icon = MiuixIcons.Symbol.Tune,
        ) { vibrateOnKeyPress.getValue() }
    }

    /**
     *  Wrapper class of keyboard settings.
     */
    class Keyboard(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.virtual_keyboard) {
        companion object {
            const val LANDSCAPE_MODE = "keyboard_landscape_mode"
            const val SPLIT_SPACE_PERCENT = "keyboard_split_space"

            const val HIDE_INPUT_BAR = "keyboard_hide_input_bar"

            const val SPEAK_ON_KEYPRESS = "keyboard_speak_on_keypress"
            const val SPEAK_ON_COMMIT = "keyboard_speak_on_commit"
            const val POPUP_ON_KEY_PRESS = "keyboard_show_key_popup"
            const val EXPAND_KEYPRESS_AREA = "keyboard_expand_keypress_area"
            const val SWIPE_TRAVEL = "keyboard_swipe_travel"
            const val SWIPE_VELOCITY = "keyboard_swipe_velocity"
            const val LONG_PRESS_TIMEOUT = "keyboard_long_press_timeout"
            const val REPEAT_INTERVAL = "keyboard_repeat_interval"
            const val DOUBLE_TAP_TIMEOUT = "keyboard_double_tap_timeout"
            const val SLIDE_STEP_SIZE = "keyboard_slide_step_size"

            const val KEYBOARD_SIDE_PADDING = "keyboard_side_padding"
            const val KEYBOARD_SIDE_PADDING_LANDSCAPE = "keyboard_side_padding_landscape"
            const val KEYBOARD_BOTTOM_PADDING = "keyboard_bottom_padding"

            const val AUTO_FLOAT_LANDSCAPE = "keyboard_auto_float_landscape"
            const val LAYOUT_PACKAGE = "keyboard_layout_package"
            const val KEYBOARD_ORDER = "keyboard_layout_order"
            const val MANUAL_LAYOUT_MODE = "keyboard_manual_layout_mode"
            const val KEYBOARD_SHOW_NAVBAR = "keyboard_show_navbar"

            const val AUTO_CAPS = "keyboard_auto_caps"
            const val RESET_ASCII_ON_FOCUS = "keyboard_reset_ascii_on_focus"
            const val ENTER_LABEL_MODE = "keyboard_enter_label_mode"
            const val LOCK_ON_APP_SWITCH = "keyboard_lock_on_app_switch"
            const val RESET_ASCII_ON_SWITCH = "keyboard_reset_ascii_on_switch"

            const val SIDEBAR_WIDTH = "keyboard_sidebar_width"
            const val SIDEBAR_POSITION = "keyboard_sidebar_position"
            const val SIDEBAR_SPAN_ROWS = "keyboard_sidebar_span_rows"
            const val SIDEBAR_SHOW_ITEMS = "keyboard_sidebar_show_items"
            const val SIDEBAR_TEXT_SIZE = "keyboard_sidebar_text_size"
            const val SIDEBAR_SYMBOLS = "keyboard_sidebar_symbols"
            const val SIDEBAR_ROUND_CORNER = "keyboard_sidebar_round_corner"

            const val LIQUID_COLUMNS = "keyboard_liquid_columns"
            const val LIQUID_ROWS = "keyboard_liquid_rows"
            const val LIQUID_BOTTOM_PADDING = "keyboard_liquid_bottom_padding"

            const val FOLLOW_THEME_VALUE = -1
            const val FOLLOW_THEME_FLOAT_VALUE = -1f
        }

        enum class SidebarPosition(override val stringRes: Int) : PreferenceDelegateEnum {
            FOLLOW_THEME(R.string.follow_theme),
            LEFT(R.string.sidebar_position_left),
            RIGHT(R.string.sidebar_position_right),
        }

        enum class LandscapeMode(override val stringRes: Int) : PreferenceDelegateEnum {
            NEVER(R.string.never),
            LANDSCAPE(R.string.landscape_only),
            WIDE(R.string.wide_or_landscape),
            ALWAYS(R.string.always),
        }

        enum class EnterLabelMode(override val stringRes: Int) : PreferenceDelegateEnum {
            ACTION_LABEL_NEVER(R.string.enter_label_mode_never),
            ACTION_LABEL_ONLY(R.string.enter_label_mode_action_only),
            ACTION_LABEL_PREFERRED(R.string.enter_label_mode_action_preferred),
            CUSTOM_PREFERRED(R.string.enter_label_mode_custom_preferred),
        }

        val landscapeMode = enum(
            R.string.enable_landscape_mode,
            LANDSCAPE_MODE,
            LandscapeMode.NEVER,
            icon = MiuixIcons.Symbol.RotateLeft,
        )
        val autoFloatLandscape = switch(
            R.string.auto_float_landscape,
            AUTO_FLOAT_LANDSCAPE,
            false,
            icon = MiuixIcons.Symbol.SmallWindow,
        )
        val splitSpacePercent = int(
            R.string.split_space_percent,
            SPLIT_SPACE_PERCENT,
            100,
            0,
            200,
            "%",
            icon = MiuixIcons.Symbol.Keyboard,
        )

        val hideInputBar = switch(R.string.hide_input_bar, HIDE_INPUT_BAR, false, icon = MiuixIcons.Symbol.Hide)

        val speakOnKeyPress = switch(
            R.string.speak_on_keypress,
            SPEAK_ON_KEYPRESS,
            false,
            icon = MiuixIcons.Symbol.Speaker,
        )
        val speakOnCommit = switch(R.string.speak_on_commit, SPEAK_ON_COMMIT, false, icon = MiuixIcons.Symbol.Speaker)
        val popupOnKeyPress = switch(
            R.string.popup_on_key_press,
            POPUP_ON_KEY_PRESS,
            false,
            icon = MiuixIcons.Symbol.Messages,
        )
        val expandKeypressArea = switch(
            R.string.expand_keypress_area_to_edge,
            EXPAND_KEYPRESS_AREA,
            false,
            icon = MiuixIcons.Symbol.FitToScreen,
        )
        val swipeTravel = int(
            R.string.key_swipe_travel,
            SWIPE_TRAVEL,
            60,
            0,
            400,
            "dp",
            10,
            R.string.disable,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.GesturePassword,
        )

        val swipeVelocity = int(
            R.string.key_swipe_velocity,
            SWIPE_VELOCITY,
            0,
            0,
            10000,
            "dp/s",
            100,
            R.string.disable,
            icon = MiuixIcons.Symbol.SpeedPlayback1x,
        )

        val longPressTimeout = int(
            R.string.key_long_press_timeout,
            LONG_PRESS_TIMEOUT,
            300,
            100,
            1000,
            "ms",
            10,
            icon = MiuixIcons.Symbol.Timer,
        )

        val repeatInterval = int(
            R.string.key_repeat_interval,
            REPEAT_INTERVAL,
            30,
            10,
            100,
            "ms",
            10,
            icon = MiuixIcons.Symbol.Refresh,
        )

        val doubleTapTimeout = int(
            R.string.key_double_tap_timeout,
            DOUBLE_TAP_TIMEOUT,
            300,
            100,
            1000,
            "ms",
            10,
            icon = MiuixIcons.Symbol.TimeLapse,
        )

        val slideStepSize = int(
            R.string.key_slide_step_size,
            SLIDE_STEP_SIZE,
            24,
            1,
            100,
            "dp",
            icon = MiuixIcons.Symbol.Steps,
        )

        val keyboardSidePadding = int(
            R.string.keyboard_side_padding,
            KEYBOARD_SIDE_PADDING,
            0,
            0,
            100,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )

        val keyboardSidePaddingLandscape = int(
            R.string.keyboard_side_padding_landscape,
            KEYBOARD_SIDE_PADDING_LANDSCAPE,
            40,
            0,
            100,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )

        val keyboardBottomPadding = int(
            R.string.keyboard_bottom_padding,
            KEYBOARD_BOTTOM_PADDING,
            0,
            0,
            100,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )

        val autoCaps = switch(
            R.string.keyboard_auto_caps,
            AUTO_CAPS,
            false,
            icon = MiuixIcons.Symbol.Edit,
        )

        val resetAsciiModeOnFocusChange = switch(
            R.string.keyboard_reset_ascii_on_focus,
            RESET_ASCII_ON_FOCUS,
            false,
            icon = MiuixIcons.Symbol.Keyboard,
        )

        val enterLabelMode = enum(
            R.string.keyboard_enter_label_mode,
            ENTER_LABEL_MODE,
            EnterLabelMode.ACTION_LABEL_NEVER,
            icon = MiuixIcons.Symbol.Keyboard,
        )

        val lockOnAppSwitch = switch(
            R.string.keyboard_lock_on_app_switch,
            LOCK_ON_APP_SWITCH,
            false,
            icon = MiuixIcons.Symbol.Lock,
        )

        val resetAsciiModeOnSwitch = switch(
            R.string.keyboard_reset_ascii_on_switch,
            RESET_ASCII_ON_SWITCH,
            false,
            icon = MiuixIcons.Symbol.Refresh,
        )

        val sidebarWidth = int(
            R.string.sidebar_width,
            SIDEBAR_WIDTH,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            60,
            "%",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.Tune,
        )
        val sidebarPosition = enum(
            R.string.sidebar_position,
            SIDEBAR_POSITION,
            SidebarPosition.FOLLOW_THEME,
            icon = MiuixIcons.Symbol.Location,
        )
        val sidebarSpanRows = int(
            R.string.sidebar_span_rows,
            SIDEBAR_SPAN_ROWS,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            10,
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.GridView,
        )
        val sidebarShowItems = int(
            R.string.sidebar_show_items,
            SIDEBAR_SHOW_ITEMS,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            20,
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.GridView,
        )
        val sidebarTextSize = float(
            R.string.sidebar_text_size,
            SIDEBAR_TEXT_SIZE,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            48f,
            "sp",
            1f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Notes,
        )
        val sidebarSymbols = editText(
            R.string.sidebar_symbols,
            SIDEBAR_SYMBOLS,
            "",
            icon = MiuixIcons.Symbol.Edit,
        )
        val sidebarRoundCorner = float(
            R.string.sidebar_round_corner,
            SIDEBAR_ROUND_CORNER,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            32f,
            "dp",
            1f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )

        val liquidColumns = int(
            R.string.liquid_columns,
            LIQUID_COLUMNS,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            12,
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.GridView,
        )
        val liquidRows = int(
            R.string.liquid_rows,
            LIQUID_ROWS,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            10,
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.GridView,
        )
        val liquidBottomPadding = int(
            R.string.liquid_bottom_padding,
            LIQUID_BOTTOM_PADDING,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            64,
            "dp",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.FitToScreen,
        )

        val layoutPackage = string(
            R.string.layout_package,
            LAYOUT_PACKAGE,
            "",
            R.string.layout_package_summary,
            icon = MiuixIcons.Symbol.Keyboard,
        )

        val keyboardOrder = string(KEYBOARD_ORDER, "")

        val manualLayoutMode = switch(
            R.string.manual_layout_mode,
            MANUAL_LAYOUT_MODE,
            false,
            R.string.manual_layout_mode_summary,
            icon = MiuixIcons.Symbol.Keyboard,
        )

        val keyboardShowNavbar = switch(
            R.string.keyboard_show_navbar,
            KEYBOARD_SHOW_NAVBAR,
            false,
            icon = MiuixIcons.Symbol.SwapSmallWindows,
        )
    }

    class Candidates(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.candidates_window) {
        companion object {
            const val MODE = "candidate_mode"
            const val LAYOUT = "candidate_layout"
            const val POSITION = "candidate_position"
            const val DISABLE_WINDOW_ON_LANDSCAPE = "candidate_disable_window_on_landscape"
            const val REVERSE_VERTICAL = "candidate_reverse_vertical"
            const val HORIZONTAL_CANDIDATE_MODE = "candidate_horizontal_mode"
            const val MAX_SPAN_COUNT = "candidate_max_span_count"
            const val WINDOW_PADDING_VERTICAL = "candidate_window_padding_vertical"
            const val WINDOW_PADDING_HORIZONTAL = "candidate_window_padding_horizontal"
            const val WINDOW_ITEM_PADDING_VERTICAL = "candidate_window_item_padding_vertical"
            const val WINDOW_ITEM_PADDING_HORIZONTAL = "candidate_window_item_padding_horizontal"
            const val WINDOW_MIN_WIDTH = "candidate_window_min_width"
            const val WINDOW_CORNER_RADIUS = "candidate_window_corner_radius"
            const val WINDOW_BORDER = "candidate_window_border"
            const val WINDOW_SHADOW = "candidate_window_shadow"
            const val WINDOW_ALPHA = "candidate_window_alpha"
            const val WINDOW_LABEL_FONT_SIZE = "candidate_window_label_font_size"
            const val WINDOW_TEXT_FONT_SIZE = "candidate_window_text_font_size"
            const val WINDOW_COMMENT_FONT_SIZE = "candidate_window_comment_font_size"

            const val CANDIDATE_BAR_BORDER = "candidate_bar_border"
            const val CANDIDATE_BAR_BORDER_ROUND = "candidate_bar_border_round"
            const val CANDIDATE_BAR_PADDING = "candidate_bar_padding"
            const val CANDIDATE_BAR_SPACING = "candidate_bar_spacing"
            const val CANDIDATE_BAR_TEXT_VERTICAL_BIAS = "candidate_bar_text_vertical_bias"
            const val CANDIDATE_BAR_HEIGHT = "candidate_bar_height"
            const val CANDIDATE_ITEM_CORNER_RADIUS = "candidate_item_corner_radius"
            const val CANDIDATE_SHOW_LABEL = "candidate_show_label"
            const val CANDIDATE_COMMENT_HEIGHT = "candidate_comment_height"
            const val CANDIDATE_COMMENT_POSITION = "candidate_comment_position"
            const val CANDIDATE_COMMENT_VERTICAL_BIAS = "candidate_comment_vertical_bias"

            /** Sentinel used by optional candidate style overrides to follow theme defaults. */
            const val FOLLOW_THEME_VALUE = -1
            const val FOLLOW_THEME_FLOAT_VALUE = -1f
        }

        enum class CandidateShowLabel(override val stringRes: Int) : PreferenceDelegateEnum {
            FOLLOW_THEME(R.string.follow_theme),
            SHOW(R.string.candidate_show_label_show),
            HIDE(R.string.candidate_show_label_hide),
        }

        enum class CandidateCommentPosition(override val stringRes: Int) : PreferenceDelegateEnum {
            FOLLOW_THEME(R.string.follow_theme),
            RIGHT(R.string.comment_position_right),
            TOP(R.string.comment_position_top),
            OVERLAY(R.string.comment_position_overlay),
        }

        val mode = enum(
            R.string.show_candidates_window,
            MODE,
            PopupCandidatesMode.SYSTEM_DEFAULT,
            icon = MiuixIcons.Symbol.ListView,
        )
        val layout = enum(
            R.string.candidates_layout,
            LAYOUT,
            PopupCandidatesLayout.AUTOMATIC,
            icon = MiuixIcons.Symbol.GridView,
        )
        val position = enum(
            R.string.candidates_window_position,
            POSITION,
            PopupPosition.BOTTOM_LEFT,
            icon = MiuixIcons.Symbol.Location,
        )
        val disableWindowOnLandscape = switch(
            R.string.disable_window_on_landscape,
            DISABLE_WINDOW_ON_LANDSCAPE,
            false,
            icon = MiuixIcons.Symbol.RotateLeft,
        )
        val reverseVertical = switch(
            R.string.vertical_reverse,
            REVERSE_VERTICAL,
            false,
            icon = MiuixIcons.Symbol.SwapSmallWindows,
        )
        val horizontalCandidateMode = enum(
            R.string.horizontal_candidate_style,
            HORIZONTAL_CANDIDATE_MODE,
            CompactCandidateMode.AUTO_FILL,
            icon = MiuixIcons.Symbol.ListView,
        )
        val maxSpanCount = int(
            R.string.max_span_count,
            MAX_SPAN_COUNT,
            5,
            1,
            10,
            icon = MiuixIcons.Symbol.GridView,
        )
        val windowPaddingVertical = int(
            R.string.candidate_window_padding_vertical,
            WINDOW_PADDING_VERTICAL,
            4,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )
        val windowPaddingHorizontal = int(
            R.string.candidate_window_padding_horizontal,
            WINDOW_PADDING_HORIZONTAL,
            4,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.FitToScreen,
        )
        val windowItemPaddingVertical = int(
            R.string.candidate_window_item_padding_vertical,
            WINDOW_ITEM_PADDING_VERTICAL,
            2,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )
        val windowItemPaddingHorizontal = int(
            R.string.candidate_window_item_padding_horizontal,
            WINDOW_ITEM_PADDING_HORIZONTAL,
            4,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )
        val windowMinWidth = int(
            R.string.candidate_window_min_width,
            WINDOW_MIN_WIDTH,
            0,
            0,
            240,
            "dp",
            icon = MiuixIcons.Symbol.SmallWindow,
        )
        val windowCornerRadius = int(
            R.string.candidate_window_corner_radius,
            WINDOW_CORNER_RADIUS,
            0,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )
        val windowBorder = int(
            R.string.candidate_window_border,
            WINDOW_BORDER,
            0,
            0,
            16,
            "dp",
            icon = MiuixIcons.Symbol.Tune,
        )
        val windowShadow = int(
            R.string.candidate_window_shadow,
            WINDOW_SHADOW,
            0,
            0,
            32,
            "dp",
            icon = MiuixIcons.Symbol.Layers,
        )
        val windowAlpha = int(
            R.string.candidate_window_alpha,
            WINDOW_ALPHA,
            100,
            0,
            100,
            "%",
            icon = MiuixIcons.Symbol.Layers,
        )
        val windowLabelFontSize = int(
            R.string.candidate_window_label_font_size,
            WINDOW_LABEL_FONT_SIZE,
            20,
            8,
            48,
            "sp",
            icon = MiuixIcons.Symbol.Notes,
        )
        val windowTextFontSize = int(
            R.string.candidate_window_text_font_size,
            WINDOW_TEXT_FONT_SIZE,
            20,
            8,
            48,
            "sp",
            icon = MiuixIcons.Symbol.Notes,
        )
        val windowCommentFontSize = int(
            R.string.candidate_window_comment_font_size,
            WINDOW_COMMENT_FONT_SIZE,
            20,
            8,
            48,
            "sp",
            icon = MiuixIcons.Symbol.Notes,
        )

        val candidateBarBorder = int(
            R.string.candidate_bar_border,
            CANDIDATE_BAR_BORDER,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            16,
            "dp",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.Tune,
        )
        val candidateBarBorderRound = float(
            R.string.candidate_bar_border_round,
            CANDIDATE_BAR_BORDER_ROUND,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            32f,
            "dp",
            1f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )
        val candidateBarPadding = int(
            R.string.candidate_bar_padding,
            CANDIDATE_BAR_PADDING,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            32,
            "dp",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.FitToScreen,
        )
        val candidateBarSpacing = float(
            R.string.candidate_bar_spacing,
            CANDIDATE_BAR_SPACING,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            32f,
            "dp",
            1f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )
        val candidateBarTextVerticalBias = float(
            R.string.candidate_bar_text_vertical_bias,
            CANDIDATE_BAR_TEXT_VERTICAL_BIAS,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            2f,
            "",
            0.05f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )
        val candidateBarHeight = int(
            R.string.candidate_bar_height,
            CANDIDATE_BAR_HEIGHT,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            80,
            "dp",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.Notes,
        )
        val candidateItemCornerRadius = float(
            R.string.candidate_item_corner_radius,
            CANDIDATE_ITEM_CORNER_RADIUS,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            32f,
            "dp",
            1f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )
        val candidateShowLabel = enum(
            R.string.candidate_show_label,
            CANDIDATE_SHOW_LABEL,
            CandidateShowLabel.FOLLOW_THEME,
            icon = MiuixIcons.Symbol.ListView,
        )
        val candidateCommentHeight = int(
            R.string.candidate_comment_height,
            CANDIDATE_COMMENT_HEIGHT,
            FOLLOW_THEME_VALUE,
            FOLLOW_THEME_VALUE,
            60,
            "dp",
            defaultLabel = R.string.follow_theme,
            useMinAsDefault = true,
            icon = MiuixIcons.Symbol.Notes,
        )
        val candidateCommentPosition = enum(
            R.string.candidate_comment_position,
            CANDIDATE_COMMENT_POSITION,
            CandidateCommentPosition.FOLLOW_THEME,
            icon = MiuixIcons.Symbol.Location,
        )
        val candidateCommentVerticalBias = float(
            R.string.candidate_comment_vertical_bias,
            CANDIDATE_COMMENT_VERTICAL_BIAS,
            FOLLOW_THEME_FLOAT_VALUE,
            FOLLOW_THEME_FLOAT_VALUE,
            1f,
            "",
            0.05f,
            R.string.follow_theme,
            true,
            MiuixIcons.Symbol.Tune,
        )
    }

    class Toolbar(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.toolbar_settings) {
        companion object {
            const val TOOLBAR_CONFIG = "toolbar_config_json"
            const val CANDIDATES_TOOL_CONFIG = "toolbar_candidates_config_json"
        }

        val toolbarConfig = editText(
            R.string.toolbar_config,
            TOOLBAR_CONFIG,
            "",
            R.string.toolbar_config_message,
            icon = MiuixIcons.Symbol.Edit,
            onBindEditText = {},
            summaryCountFormat = R.string.toolbar_config_lines,
        )

        val candidatesToolConfig = editText(
            R.string.candidates_tool_config,
            CANDIDATES_TOOL_CONFIG,
            "",
            R.string.candidates_tool_config_message,
            icon = MiuixIcons.Symbol.Notes,
            onBindEditText = {},
            summaryCountFormat = R.string.toolbar_config_lines,
        )
    }

    /**
     *  Wrapper class of profile settings.
     */
    class Profile(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared) {
        companion object {
            const val ACTIVE_PACKAGE_ID = "profile_active_package_id"
            const val USER_DATA_DIR = "profile_user_data_dir"
            const val PERIODIC_BACKGROUND_SYNC = "profile_periodic_background_sync"
            const val PERIODIC_BACKGROUND_SYNC_TIME = "profile_periodic_background_sync_time"
            const val LAST_BACKGROUND_SYNC_STATUS = "last_background_sync_status"
            const val LAST_BACKGROUND_SYNC_TIME = "last_background_sync_time"
            const val LAST_SYNC_SETTINGS_HASH = "last_sync_settings_hash"
            const val LAST_SYNC_STATS_HASH = "last_sync_stats_hash"
            const val WEBDAV_ENABLED = "profile_webdav_enabled"
            const val WEBDAV_URL = "profile_webdav_url"
            const val WEBDAV_USERNAME = "profile_webdav_username"
            const val WEBDAV_PASSWORD = "profile_webdav_password"
            const val WEBDAV_REMOTE_PATH = "profile_webdav_remote_path"
        }

        val userDataDir = string(USER_DATA_DIR, DataManager.defaultDataDir.path)
        val activePackageId = string(ACTIVE_PACKAGE_ID, BUILTIN_PACKAGE_ID)
        val periodicBackgroundSync = bool(PERIODIC_BACKGROUND_SYNC, false)
        val periodicBackgroundSyncTime = string(PERIODIC_BACKGROUND_SYNC_TIME, "02:00")
        val lastBackgroundSyncStatus = bool(LAST_BACKGROUND_SYNC_STATUS, false)
        val lastBackgroundSyncTime = long(LAST_BACKGROUND_SYNC_TIME, 0L)
        val lastSyncSettingsHash = string(LAST_SYNC_SETTINGS_HASH, "")
        val lastSyncStatsHash = string(LAST_SYNC_STATS_HASH, "")
        val webdavEnabled = bool(WEBDAV_ENABLED, false)
        val webdavUrl = string(WEBDAV_URL, "")
        val webdavUsername = string(WEBDAV_USERNAME, "")
        val webdavPassword = string(WEBDAV_PASSWORD, "")
        val webdavRemotePath = string(WEBDAV_REMOTE_PATH, "Rime")
    }

    class Clipboard(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.clipboard),
        SyncClipboardPrefs {
        enum class SyncServerType(override val stringRes: Int) : PreferenceDelegateEnum {
            SYNC_CLIPBOARD(R.string.sync_clipboard_server_type_syncclipboard),
            WEBDAV(R.string.sync_clipboard_server_type_webdav),
            S3(R.string.sync_clipboard_server_type_s3),
        }

        companion object {
            const val CLIPBOARD_LISTENING = "clipboard_listening"
            const val CLIPBOARD_LIMIT = "clipboard_limit"
            const val CLIPBOARD_COMPARE_RULES = "clipboard_compare"
            const val CLIPBOARD_OUTPUT_RULES = "clipboard_output"
            const val CLIPBOARD_EXTRACT_RULES = "clipboard_extract_rules"
            const val CLIPBOARD_SUGGESTION = "clipboard_suggestion"
            const val CLIPBOARD_SUGGESTION_TIMEOUT = "clipboard_suggestion_timeout"
            const val CLIPBOARD_RETURN_AFTER_PASTE = "clipboard_return_after_paste"
            const val CLIPBOARD_SCREENSHOT_WATCH = "clipboard_screenshot_watch"
            const val CLIPBOARD_MASK_SENSITIVE = "clipboard_mask_sensitive"
            const val CLIPBOARD_SENSITIVE_KEYWORDS = "clipboard_sensitive_keywords"
            const val SYNC_CLIPBOARD_ENABLED = "clipboard_sync_enabled"
            const val SYNC_CLIPBOARD_SERVER_BASE = "clipboard_sync_server_base"
            const val SYNC_CLIPBOARD_USERNAME = "clipboard_sync_username"
            const val SYNC_CLIPBOARD_PASSWORD = "clipboard_sync_password"
            const val SYNC_CLIPBOARD_AUTO_PULL = "clipboard_sync_auto_pull"
            const val SYNC_CLIPBOARD_PULL_INTERVAL_SEC = "clipboard_sync_pull_interval_sec"
            const val SYNC_CLIPBOARD_LAST_UPLOADED_HASH = "clipboard_sync_last_uploaded_hash"
            const val SYNC_CLIPBOARD_LAST_FILE_NAME = "clipboard_sync_last_file_name"
            const val SYNC_CLIPBOARD_SERVER_TYPE = "clipboard_sync_server_type"
            const val SYNC_CLIPBOARD_S3_REGION = "clipboard_sync_s3_region"
            const val SYNC_CLIPBOARD_S3_BUCKET = "clipboard_sync_s3_bucket"
            const val SYNC_CLIPBOARD_S3_OBJECT_PREFIX = "clipboard_sync_s3_object_prefix"
            const val SYNC_CLIPBOARD_S3_FORCE_PATH_STYLE = "clipboard_sync_s3_force_path_style"
            const val SYNC_CLIPBOARD_SIGNALR_ENABLED = "clipboard_sync_signalr_enabled"
            const val SYNC_CLIPBOARD_AUTO_DOWNLOAD_MAX_SIZE = "clipboard_sync_auto_download_max_size"
            const val SYNC_CLIPBOARD_WEBDAV_REMOTE_PATH = "clipboard_sync_webdav_remote_path"
        }
        val clipboardListening = switch(
            R.string.clipboard_listening,
            CLIPBOARD_LISTENING,
            true,
            icon = MiuixIcons.Symbol.Copy,
        )
        val clipboardLimit = int(
            R.string.clipboard_limit,
            CLIPBOARD_LIMIT,
            1024,
            icon = MiuixIcons.Symbol.Data,
        ) { clipboardListening.getValue() }
        val clipboardCompareRules = editText(
            R.string.clipboard_compare_rules,
            CLIPBOARD_COMPARE_RULES,
            "",
            R.string.a_regular_expression_per_line,
            onBindEditText = {
                it.typeface = Typeface.MONOSPACE
                it.textSize = 15f
            },
            enableUiOn = { clipboardListening.getValue() },
            summaryCountFormat = R.string.clipboard_rules_count,
            icon = MiuixIcons.Symbol.Filter,
        )
        val clipboardOutputRules = editText(
            R.string.clipboard_output_rules,
            CLIPBOARD_OUTPUT_RULES,
            "",
            R.string.a_regular_expression_per_line,
            onBindEditText = {
                it.typeface = Typeface.MONOSPACE
                it.textSize = 15f
            },
            enableUiOn = { clipboardListening.getValue() },
            summaryCountFormat = R.string.clipboard_rules_count,
            icon = MiuixIcons.Symbol.Document,
        )
        val clipboardExtractRules = editText(
            R.string.clipboard_extract_rules,
            CLIPBOARD_EXTRACT_RULES,
            "",
            R.string.a_regular_expression_per_line,
            onBindEditText = {
                it.typeface = Typeface.MONOSPACE
                it.textSize = 15f
            },
            enableUiOn = { clipboardListening.getValue() },
            summaryCountFormat = R.string.clipboard_rules_count,
            icon = MiuixIcons.Symbol.Extract,
        )
        val clipboardSuggestion = switch(
            R.string.clipboard_suggestion,
            CLIPBOARD_SUGGESTION,
            true,
            icon = MiuixIcons.Symbol.Paste,
        ) { clipboardListening.getValue() }
        val clipboardSuggestionTimeout = int(
            R.string.clipboard_suggestion_timeout,
            CLIPBOARD_SUGGESTION_TIMEOUT,
            60,
            0,
            100,
            "s",
            icon = MiuixIcons.Symbol.Timer,
        ) { clipboardListening.getValue() && clipboardSuggestion.getValue() }
        val clipboardReturnAfterPaste = switch(
            R.string.clipboard_return_after_paste,
            CLIPBOARD_RETURN_AFTER_PASTE,
            true,
            icon = MiuixIcons.Symbol.ArrowDown,
        ) { clipboardListening.getValue() }
        val clipboardScreenshotWatch = switch(
            R.string.clipboard_screenshot_watch,
            CLIPBOARD_SCREENSHOT_WATCH,
            false,
            icon = MiuixIcons.Symbol.Camera1,
        ) { clipboardListening.getValue() }
        val clipboardMaskSensitive = switch(
            R.string.clipboard_mask_sensitive,
            CLIPBOARD_MASK_SENSITIVE,
            true,
            icon = MiuixIcons.Symbol.Lock,
        ) { clipboardListening.getValue() }
        val clipboardSensitiveKeywords = editText(
            R.string.clipboard_sensitive_keywords,
            CLIPBOARD_SENSITIVE_KEYWORDS,
            "",
            R.string.a_regular_expression_per_line,
            onBindEditText = {
                it.typeface = Typeface.MONOSPACE
                it.textSize = 15f
            },
            enableUiOn = { clipboardMaskSensitive.getValue() },
            summaryCountFormat = R.string.clipboard_rules_count,
            icon = MiuixIcons.Symbol.Tags,
        )

        val syncEnabled = switch(
            R.string.sync_clipboard_enabled,
            SYNC_CLIPBOARD_ENABLED,
            false,
            R.string.sync_clipboard_enabled_summary,
            icon = MiuixIcons.Symbol.CloudFill,
        )
        val syncServerType = enum(
            R.string.sync_clipboard_server_type,
            SYNC_CLIPBOARD_SERVER_TYPE,
            SyncServerType.SYNC_CLIPBOARD,
            enableUiOn = { syncEnabled.getValue() },
            icon = MiuixIcons.Symbol.Router,
        )
        val syncServerBase = editText(
            R.string.sync_clipboard_server_base,
            SYNC_CLIPBOARD_SERVER_BASE,
            "",
            enableUiOn = { syncEnabled.getValue() },
            icon = MiuixIcons.Symbol.Link,
        )
        val syncUsername = editText(
            R.string.sync_clipboard_username,
            SYNC_CLIPBOARD_USERNAME,
            "",
            enableUiOn = { syncEnabled.getValue() },
            icon = MiuixIcons.Symbol.Profile,
        )
        val syncPassword = editText(
            R.string.sync_clipboard_password,
            SYNC_CLIPBOARD_PASSWORD,
            "",
            enableUiOn = { syncEnabled.getValue() },
            password = true,
            icon = MiuixIcons.Symbol.Lock,
        )
        val syncWebdavRemotePath = editText(
            R.string.sync_clipboard_webdav_remote_path,
            SYNC_CLIPBOARD_WEBDAV_REMOTE_PATH,
            "",
            enableUiOn = {
                syncEnabled.getValue() && syncServerType.getValue() == SyncServerType.WEBDAV
            },
            icon = MiuixIcons.Symbol.Folder,
        )
        val syncAutoPullEnabled = switch(
            R.string.sync_clipboard_auto_pull,
            SYNC_CLIPBOARD_AUTO_PULL,
            true,
            R.string.sync_clipboard_auto_pull_summary,
            enableUiOn = { syncEnabled.getValue() },
            icon = MiuixIcons.Symbol.Refresh,
        )
        val syncPullIntervalSec = int(
            R.string.sync_clipboard_pull_interval,
            SYNC_CLIPBOARD_PULL_INTERVAL_SEC,
            60,
            1,
            600,
            "s",
            enableUiOn = { syncEnabled.getValue() && syncAutoPullEnabled.getValue() },
            icon = MiuixIcons.Symbol.Schedule,
        )
        val syncLastUploadedHash = string(SYNC_CLIPBOARD_LAST_UPLOADED_HASH, "")
        val syncLastFileName = string(SYNC_CLIPBOARD_LAST_FILE_NAME, "")
        val syncS3Region = string(SYNC_CLIPBOARD_S3_REGION, "")
        val syncS3BucketName = string(SYNC_CLIPBOARD_S3_BUCKET, "")
        val syncS3ObjectPrefix = string(SYNC_CLIPBOARD_S3_OBJECT_PREFIX, "")
        val syncS3ForcePathStyle = bool(SYNC_CLIPBOARD_S3_FORCE_PATH_STYLE, false)
        val syncSignalREnabled = bool(SYNC_CLIPBOARD_SIGNALR_ENABLED, true)
        val syncAutoDownloadMaxSize = int(SYNC_CLIPBOARD_AUTO_DOWNLOAD_MAX_SIZE, 5)

        override val syncClipboardEnabled: Boolean get() = syncEnabled.getValue()
        override val syncClipboardServerBase: String get() = syncServerBase.getValue()
        override val syncClipboardUsername: String get() = syncUsername.getValue()
        override val syncClipboardPassword: String get() = syncPassword.getValue()
        override val syncClipboardAutoPullEnabled: Boolean get() = syncAutoPullEnabled.getValue()
        override val syncClipboardPullIntervalSec: Int get() = syncPullIntervalSec.getValue()
        override var syncClipboardLastUploadedHash: String
            get() = syncLastUploadedHash.getValue()
            set(value) = syncLastUploadedHash.setValue(value)
        override var syncClipboardLastFileName: String
            get() = syncLastFileName.getValue()
            set(value) = syncLastFileName.setValue(value)
        override val syncClipboardServerType: String get() = syncServerType.getValue().name.lowercase()
        override val syncClipboardS3Region: String get() = syncS3Region.getValue()
        override val syncClipboardS3BucketName: String get() = syncS3BucketName.getValue()
        override val syncClipboardS3ObjectPrefix: String get() = syncS3ObjectPrefix.getValue()
        override val syncClipboardS3ForcePathStyle: Boolean get() = syncS3ForcePathStyle.getValue()
        override val syncClipboardSignalREnabled: Boolean get() = syncSignalREnabled.getValue()
        override val syncClipboardAutoDownloadMaxSize: Long get() = syncAutoDownloadMaxSize.getValue().toLong()
        override val syncClipboardWebdavRemotePath: String get() = syncWebdavRemotePath.getValue()
    }

    class Advanced(
        shared: SharedPreferences,
    ) : PreferenceDelegateOwner(shared, R.string.advanced) {
        companion object {
            const val UI_MODE = "advanced_ui_mode"
            const val SHOW_APP_ICON = "advanced_show_app_icon"
            const val IGNORE_SYSTEM_GESTURE_INSETS = "advanced_ignore_system_gesture_insets"
            const val CUSTOM_GESTURE_INSET_HEIGHT = "advanced_custom_gesture_inset_height"
        }

        enum class UiMode(override val stringRes: Int) : PreferenceDelegateEnum {
            AUTO(R.string.automatic),
            LIGHT(R.string.light),
            DARK(R.string.dark),
        }

        val uiMode = enum(R.string.ui_mode, UI_MODE, UiMode.AUTO, icon = MiuixIcons.Symbol.Theme)
        val showAppIcon = switch(
            R.string.show_app_icon,
            SHOW_APP_ICON,
            true,
            R.string.only_available_on_some_roms,
            icon = MiuixIcons.Symbol.HomeScreen,
        )
        val ignoreSystemGestureInsets = switch(
            R.string.ignore_system_gesture_insets,
            IGNORE_SYSTEM_GESTURE_INSETS,
            false,
            icon = MiuixIcons.Symbol.GesturePassword,
        )
        val customGestureInsetHeight = int(
            R.string.custom_gesture_inset_height,
            CUSTOM_GESTURE_INSET_HEIGHT,
            0,
            0,
            50,
            "dp",
            defaultLabel = R.string.custom_gesture_inset_height_summary,
            enableUiOn = { !ignoreSystemGestureInsets.getValue() },
            icon = MiuixIcons.Symbol.Tune,
        )
    }
}
