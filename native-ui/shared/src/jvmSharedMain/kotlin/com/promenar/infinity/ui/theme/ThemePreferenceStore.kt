package com.promenar.infinity.ui.theme

import com.promenar.infinity.platform.KeyValueStore
import com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig
import com.promenar.infinity.ui.wallpaper.WallpaperSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ThemePreferenceStore(
    private val preferences: KeyValueStore,
    observeScope: CoroutineScope? = null,
    remoteChanges: Flow<Long>? = null,
) {
    companion object {
        const val MODE_KEY = "theme_mode"
        const val APPEARANCE_KEY = "theme_appearance"
        const val COLOR_SOURCE_KEY = "theme_color_source"
        const val PRIMARY_COLOR_KEY = "theme_primary_color"
        const val PURE_BLACK_KEY = "theme_pure_black"
        const val TEXT_SCALE_ENABLED_KEY = "theme_text_scale_enabled"
        const val TEXT_SCALE_KEY = "theme_text_scale"
        const val COLLAPSE_FINISHED_TURNS_KEY = "theme_collapse_finished_turns"
        const val HAPTICS_KEY = "haptic_enabled"
        const val STATUS_HAPTICS_KEY = "haptic_status_enabled"
        const val RICH_HAPTICS_KEY = "haptic_rich_enabled"
        const val STREAMING_HAPTICS_KEY = "haptic_streaming_enabled"
        const val TOUCH_LOCK_UNLOCK_KEY = "chat_touch_lock_unlock"
        const val SCREENSAVER_ENABLED_KEY = "screensaver_enabled"
        const val SCREENSAVER_TRIGGER_KEY = "screensaver_trigger"
        const val SCREENSAVER_DISPLAY_SCOPE_KEY = "screensaver_display_scope"
        const val SCREENSAVER_IDLE_MINUTES_KEY = "screensaver_idle_minutes"
        const val SCREENSAVER_SHOW_CLOCK_KEY = "screensaver_show_clock"
        const val SCREENSAVER_BRIGHTNESS_KEY = "screensaver_brightness"
        const val TURN_TOP_ANCHOR_KEY = "chat_turn_top_anchor"
        const val AGENT_STREAM_SCROLL_MODE_KEY = "chat_agent_stream_scroll_mode"
        const val CHAT_STREAM_SCROLL_MODE_KEY = "chat_pure_stream_scroll_mode"
        const val SCHEME_STYLE_KEY = "theme_scheme_style"
        const val COMPOSER_GLOW_STYLE_KEY = "motion_composer_glow"
        const val INDICATOR_STYLE_KEY = "motion_generation_indicator"
        const val THEATER_COMPOSER_GLOW_STYLE_KEY = "motion_theater_composer_glow"
        const val THEATER_INDICATOR_STYLE_KEY = "motion_theater_generation_indicator"
        const val EMPTY_CHAT_STYLE_KEY = "motion_empty_chat"
        const val RUN_DOCK_SCOPE_KEY = "motion_run_dock_scope"
        const val SCOPE_DIGITS_KEY = "motion_scope_digits"
        const val COMPOSER_SURFACE_KEY = "motion_composer_surface"
        const val GLASS_LIGHT_INFILTRATION_KEY = "motion_glass_light_infiltration"
        const val RECENT_CUSTOM_COLORS_KEY = "theme_recent_custom_colors"
        const val WALLPAPER_KIND_KEY = "wallpaper_kind"
        const val WALLPAPER_PRESET_KEY = "wallpaper_preset"
        const val WALLPAPER_IMAGE_FILE_KEY = "wallpaper_image_file"
        const val WALLPAPER_ACCENT_ARGB_KEY = "wallpaper_accent_argb"
        const val WALLPAPER_BLUR_DP_KEY = "wallpaper_blur_dp"
        const val WALLPAPER_DIM_FRACTION_KEY = "wallpaper_dim_fraction"
        const val WALLPAPER_ASSISTANT_CARD_KEY = "wallpaper_assistant_card"
        const val WALLPAPER_COMPACT_FRAMING_KEY = "wallpaper_compact_framing"
        const val WALLPAPER_WIDE_FRAMING_KEY = "wallpaper_wide_framing"
        /** 主色键里表示“内置淡紫配色”的值：显式写入，和从未选择过（缺键，走冰蓝默认）区分开。 */
        const val BUILT_IN_PRIMARY_COLOR = 0L
        /** 最近使用的自定义色最多保留几个。 */
        const val RECENT_CUSTOM_COLOR_LIMIT = 8
        internal const val PREFERENCES_NAME = "infinity_settings"
        private val THEME_KEYS = setOf(
            MODE_KEY,
            APPEARANCE_KEY,
            COLOR_SOURCE_KEY,
            PRIMARY_COLOR_KEY,
            PURE_BLACK_KEY,
            TEXT_SCALE_ENABLED_KEY,
            TEXT_SCALE_KEY,
            COLLAPSE_FINISHED_TURNS_KEY,
            HAPTICS_KEY,
            STATUS_HAPTICS_KEY,
            RICH_HAPTICS_KEY,
            STREAMING_HAPTICS_KEY,
            TOUCH_LOCK_UNLOCK_KEY,
            SCREENSAVER_ENABLED_KEY,
            SCREENSAVER_TRIGGER_KEY,
            SCREENSAVER_DISPLAY_SCOPE_KEY,
            SCREENSAVER_IDLE_MINUTES_KEY,
            SCREENSAVER_SHOW_CLOCK_KEY,
            SCREENSAVER_BRIGHTNESS_KEY,
            TURN_TOP_ANCHOR_KEY,
            AGENT_STREAM_SCROLL_MODE_KEY,
            CHAT_STREAM_SCROLL_MODE_KEY,
            SCHEME_STYLE_KEY,
            COMPOSER_GLOW_STYLE_KEY,
            INDICATOR_STYLE_KEY,
            THEATER_COMPOSER_GLOW_STYLE_KEY,
            THEATER_INDICATOR_STYLE_KEY,
            EMPTY_CHAT_STYLE_KEY,
            RUN_DOCK_SCOPE_KEY,
            SCOPE_DIGITS_KEY,
            COMPOSER_SURFACE_KEY,
            GLASS_LIGHT_INFILTRATION_KEY,
            RECENT_CUSTOM_COLORS_KEY,
            WALLPAPER_KIND_KEY,
            WALLPAPER_PRESET_KEY,
            WALLPAPER_IMAGE_FILE_KEY,
            WALLPAPER_ACCENT_ARGB_KEY,
            WALLPAPER_BLUR_DP_KEY,
            WALLPAPER_DIM_FRACTION_KEY,
            WALLPAPER_ASSISTANT_CARD_KEY,
            WALLPAPER_COMPACT_FRAMING_KEY,
            WALLPAPER_WIDE_FRAMING_KEY,
        )
    }

    private val _state = MutableStateFlow(readPreferences())
    val state: StateFlow<InfinityThemePreferences> = _state.asStateFlow()

    /** 持有平台弱引用监听器的强引用（例如 Android SharedPreferences 监听器），避免被提前回收。 */
    @Suppress("unused")
    private var retainedPlatformListener: Any? = null

    init {
        observeScope?.launch {
            preferences.observeKeys().collect(::onPreferenceKeyChanged)
        }
        if (remoteChanges != null) observeScope?.launch {
            remoteChanges.collect { onPreferenceKeyChanged(null) }
        }
    }

    internal fun attachPlatformListener(listener: Any) {
        retainedPlatformListener = listener
    }

    internal fun onPreferenceKeyChanged(key: String?) {
        if (key == null || key in THEME_KEYS) {
            _state.value = readPreferences()
        }
    }

    fun setAppearance(appearance: InfinityAppearance) {
        _state.value = _state.value.copy(appearance = appearance)
        preferences.edit().putString(APPEARANCE_KEY, appearance.name.lowercase()).apply()
    }

    fun setMode(mode: InfinityThemeMode) {
        _state.value = _state.value.copy(mode = mode)
        preferences.edit().putString(MODE_KEY, mode.toPreferenceValue()).apply()
    }

    fun setColorSource(source: InfinityColorSource) {
        _state.value = _state.value.copy(colorSource = source)
        preferences.edit().putString(COLOR_SOURCE_KEY, source.toPreferenceValue()).apply()
    }

    fun setPrimaryColor(color: Long?) {
        _state.value = _state.value.copy(primaryColor = color)
        preferences.edit().apply {
            putLong(PRIMARY_COLOR_KEY, color ?: BUILT_IN_PRIMARY_COLOR)
        }.apply()
    }

    fun setPureBlack(enabled: Boolean) {
        _state.value = _state.value.copy(pureBlack = enabled)
        preferences.edit().putBoolean(PURE_BLACK_KEY, enabled).apply()
    }

    fun setTextScale(enabled: Boolean, scale: Float = _state.value.textScale) {
        val boundedScale = scale.coerceIn(0.8f, 1.4f)
        _state.value = _state.value.copy(
            textScaleEnabled = enabled,
            textScale = boundedScale,
        )
        preferences.edit()
            .putBoolean(TEXT_SCALE_ENABLED_KEY, enabled)
            .putFloat(TEXT_SCALE_KEY, boundedScale)
            .apply()
    }

    fun setCollapseFinishedTurns(enabled: Boolean) {
        _state.value = _state.value.copy(collapseFinishedTurns = enabled)
        preferences.edit().putBoolean(COLLAPSE_FINISHED_TURNS_KEY, enabled).apply()
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(hapticsEnabled = enabled)
        preferences.edit().putBoolean(HAPTICS_KEY, enabled).apply()
    }

    fun setStatusHapticsEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(statusHapticsEnabled = enabled)
        preferences.edit().putBoolean(STATUS_HAPTICS_KEY, enabled).apply()
    }

    fun setRichHapticsEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(richHapticsEnabled = enabled)
        preferences.edit().putBoolean(RICH_HAPTICS_KEY, enabled).apply()
    }

    fun setStreamingHapticsEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(streamingHapticsEnabled = enabled)
        preferences.edit().putBoolean(STREAMING_HAPTICS_KEY, enabled).apply()
    }

    fun setTouchLockUnlock(unlock: TouchLockUnlock) {
        _state.value = _state.value.copy(touchLockUnlock = unlock)
        preferences.edit().putString(TOUCH_LOCK_UNLOCK_KEY, unlock.name.lowercase()).apply()
    }

    fun setScreensaverEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(enabled = enabled),
        )
        preferences.edit().putBoolean(SCREENSAVER_ENABLED_KEY, enabled).apply()
    }

    fun setScreensaverTrigger(trigger: OledScreensaverTrigger) {
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(trigger = trigger),
        )
        preferences.edit().putString(SCREENSAVER_TRIGGER_KEY, trigger.toPreferenceValue()).apply()
    }

    fun setScreensaverDisplayScope(scope: DesktopScreensaverDisplayScope) {
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(displayScope = scope),
        )
        preferences.edit().putString(SCREENSAVER_DISPLAY_SCOPE_KEY, scope.toPreferenceValue()).apply()
    }

    fun setScreensaverIdleMinutes(minutes: Int) {
        val normalized = OledScreensaverPreferences.normalizeIdleTimeoutMinutes(minutes)
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(idleTimeoutMinutes = normalized),
        )
        preferences.edit().putInt(SCREENSAVER_IDLE_MINUTES_KEY, normalized).apply()
    }

    fun setScreensaverShowClock(showClock: Boolean) {
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(showClock = showClock),
        )
        preferences.edit().putBoolean(SCREENSAVER_SHOW_CLOCK_KEY, showClock).apply()
    }

    fun setScreensaverBrightness(brightness: OledScreensaverBrightness) {
        _state.value = _state.value.copy(
            oledScreensaver = _state.value.oledScreensaver.copy(brightness = brightness),
        )
        preferences.edit().putString(SCREENSAVER_BRIGHTNESS_KEY, brightness.toPreferenceValue()).apply()
    }

    fun setTurnTopAnchorEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(turnTopAnchorEnabled = enabled)
        preferences.edit().putBoolean(TURN_TOP_ANCHOR_KEY, enabled).apply()
    }

    fun setAgentStreamScrollMode(mode: ChatStreamScrollMode) {
        _state.value = _state.value.copy(agentStreamScrollMode = mode)
        preferences.edit().putString(AGENT_STREAM_SCROLL_MODE_KEY, mode.toPreferenceValue()).apply()
    }

    fun setChatStreamScrollMode(mode: ChatStreamScrollMode) {
        _state.value = _state.value.copy(chatStreamScrollMode = mode)
        preferences.edit().putString(CHAT_STREAM_SCROLL_MODE_KEY, mode.toPreferenceValue()).apply()
    }

    fun setSchemeStyle(style: InfinitySchemeStyle) {
        _state.value = _state.value.copy(schemeStyle = style)
        preferences.edit().putString(SCHEME_STYLE_KEY, style.name.lowercase()).apply()
    }

    fun setComposerGlowStyle(style: ComposerGlowStyle) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(composer = style))
        preferences.edit().putString(COMPOSER_GLOW_STYLE_KEY, style.name.lowercase()).apply()
    }

    fun setGenerationIndicatorStyle(style: GenerationIndicatorStyle) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(indicator = style))
        preferences.edit().putString(INDICATOR_STYLE_KEY, style.name.lowercase()).apply()
    }

    fun setTheaterComposerGlowStyle(style: ComposerGlowStyle?) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(theaterComposer = style))
        preferences.edit().apply {
            if (style == null) remove(THEATER_COMPOSER_GLOW_STYLE_KEY)
            else putString(THEATER_COMPOSER_GLOW_STYLE_KEY, style.name.lowercase())
        }.apply()
    }

    fun setTheaterGenerationIndicatorStyle(style: GenerationIndicatorStyle?) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(theaterIndicator = style))
        preferences.edit().apply {
            if (style == null) remove(THEATER_INDICATOR_STYLE_KEY)
            else putString(THEATER_INDICATOR_STYLE_KEY, style.name.lowercase())
        }.apply()
    }

    fun setEmptyChatStyle(style: EmptyChatStyle) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(emptyChat = style))
        preferences.edit().putString(EMPTY_CHAT_STYLE_KEY, style.name.lowercase()).apply()
    }

    fun setRunDockScope(enabled: Boolean) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(runDockScope = enabled))
        preferences.edit().putBoolean(RUN_DOCK_SCOPE_KEY, enabled).apply()
    }

    fun setScopeDigits(enabled: Boolean) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(scopeDigits = enabled))
        preferences.edit().putBoolean(SCOPE_DIGITS_KEY, enabled).apply()
    }

    fun setComposerSurfaceStyle(style: ComposerSurfaceStyle) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(surface = style))
        preferences.edit().putString(COMPOSER_SURFACE_KEY, style.name.lowercase()).apply()
    }

    fun setGlassLightInfiltration(enabled: Boolean) {
        _state.value = _state.value.copy(motion = _state.value.motion.copy(glassLightInfiltration = enabled))
        preferences.edit().putBoolean(GLASS_LIGHT_INFILTRATION_KEY, enabled).apply()
    }

    /** 把自定义色放到最近使用的最前面，去重后截断到 [RECENT_CUSTOM_COLOR_LIMIT] 个。 */
    fun rememberCustomColor(argb: Int) {
        val recent = pushRecentColor(_state.value.recentCustomColors, argb, RECENT_CUSTOM_COLOR_LIMIT)
        _state.value = _state.value.copy(recentCustomColors = recent)
        preferences.edit().putString(RECENT_CUSTOM_COLORS_KEY, encodeRecentColors(recent)).apply()
    }

    /** 原子写入完整聊天壁纸配置。 */
    fun setWallpaper(config: ChatWallpaperConfig) {
        val normalized = config.copy(
            blurDp = config.clampedBlurDp,
            dimFraction = config.clampedDimFraction,
            compactFraming = config.compactFraming.normalized(),
            wideFraming = config.wideFraming.normalized(),
        )
        _state.value = _state.value.copy(wallpaper = normalized)
        preferences.edit().apply {
            when (val source = normalized.source) {
                WallpaperSource.None -> {
                    putString(WALLPAPER_KIND_KEY, ChatWallpaperConfig.KIND_NONE)
                    remove(WALLPAPER_PRESET_KEY)
                    remove(WALLPAPER_IMAGE_FILE_KEY)
                    remove(WALLPAPER_ACCENT_ARGB_KEY)
                    remove(WALLPAPER_COMPACT_FRAMING_KEY)
                    remove(WALLPAPER_WIDE_FRAMING_KEY)
                }
                is WallpaperSource.Preset -> {
                    putString(WALLPAPER_KIND_KEY, ChatWallpaperConfig.KIND_PRESET)
                    putString(WALLPAPER_PRESET_KEY, source.id.storageKey)
                    remove(WALLPAPER_IMAGE_FILE_KEY)
                    remove(WALLPAPER_ACCENT_ARGB_KEY)
                    remove(WALLPAPER_COMPACT_FRAMING_KEY)
                    remove(WALLPAPER_WIDE_FRAMING_KEY)
                }
                is WallpaperSource.Image -> {
                    putString(WALLPAPER_KIND_KEY, ChatWallpaperConfig.KIND_IMAGE)
                    remove(WALLPAPER_PRESET_KEY)
                    putString(WALLPAPER_IMAGE_FILE_KEY, source.fileName)
                    if (source.extractedAccentArgb != null) putInt(WALLPAPER_ACCENT_ARGB_KEY, source.extractedAccentArgb)
                    else remove(WALLPAPER_ACCENT_ARGB_KEY)
                    putString(WALLPAPER_COMPACT_FRAMING_KEY, normalized.compactFraming.encode())
                    putString(WALLPAPER_WIDE_FRAMING_KEY, normalized.wideFraming.encode())
                }
            }
            putInt(WALLPAPER_BLUR_DP_KEY, normalized.clampedBlurDp)
            putFloat(WALLPAPER_DIM_FRACTION_KEY, normalized.clampedDimFraction)
            putBoolean(WALLPAPER_ASSISTANT_CARD_KEY, normalized.assistantReadingCard)
        }.apply()
    }

    fun resetWallpaper() {
        setWallpaper(ChatWallpaperConfig())
    }

    private fun readPreferences(): InfinityThemePreferences {
        val snapshot = preferences.all()
        return InfinityThemePreferences(
            appearance = InfinityAppearance.fromPreferenceValue(snapshot[APPEARANCE_KEY] as? String),
            mode = InfinityThemeMode.fromPreferenceValue(snapshot.preference(MODE_KEY)),
            colorSource = InfinityColorSource.fromPreferenceValue(snapshot.preference(COLOR_SOURCE_KEY)),
            // 缺键才回退冰蓝；选过内置淡紫的写的是 BUILT_IN_PRIMARY_COLOR。
            primaryColor = if (PRIMARY_COLOR_KEY in snapshot) {
                snapshot.preference<Long>(PRIMARY_COLOR_KEY)?.takeIf { it != BUILT_IN_PRIMARY_COLOR }
            } else {
                InfinityDefaultPrimaryColor
            },
            // 纯黑背景缺省开启；只有用户显式关闭后才写入 false。
            pureBlack = snapshot.preference<Boolean>(PURE_BLACK_KEY) ?: true,
            textScaleEnabled = snapshot.preference<Boolean>(TEXT_SCALE_ENABLED_KEY) ?: false,
            textScale = (snapshot.preference<Float>(TEXT_SCALE_KEY) ?: 1f).coerceIn(0.8f, 1.4f),
            collapseFinishedTurns = snapshot.preference<Boolean>(COLLAPSE_FINISHED_TURNS_KEY) ?: true,
            // 触感、状态提醒、线性马达精细波形与流式打字感均缺省开启，支持逐项手动关闭。
            hapticsEnabled = snapshot.preference<Boolean>(HAPTICS_KEY) ?: true,
            statusHapticsEnabled = snapshot.preference<Boolean>(STATUS_HAPTICS_KEY) ?: true,
            richHapticsEnabled = snapshot.preference<Boolean>(RICH_HAPTICS_KEY) ?: true,
            streamingHapticsEnabled = snapshot.preference<Boolean>(STREAMING_HAPTICS_KEY) ?: true,
            touchLockUnlock = TouchLockUnlock.fromPreferenceValue(snapshot.preference(TOUCH_LOCK_UNLOCK_KEY)),
            oledScreensaver = OledScreensaverPreferences(
                enabled = snapshot.preference<Boolean>(SCREENSAVER_ENABLED_KEY) ?: false,
                trigger = OledScreensaverTrigger.fromPreferenceValue(snapshot.preference(SCREENSAVER_TRIGGER_KEY)),
                displayScope = DesktopScreensaverDisplayScope.fromPreferenceValue(
                    snapshot.preference(SCREENSAVER_DISPLAY_SCOPE_KEY),
                ),
                idleTimeoutMinutes = OledScreensaverPreferences.normalizeIdleTimeoutMinutes(
                    snapshot.preference<Int>(SCREENSAVER_IDLE_MINUTES_KEY),
                ),
                showClock = snapshot.preference<Boolean>(SCREENSAVER_SHOW_CLOCK_KEY) ?: true,
                brightness = OledScreensaverBrightness.fromPreferenceValue(snapshot.preference(SCREENSAVER_BRIGHTNESS_KEY)),
            ),
            turnTopAnchorEnabled = snapshot.preference<Boolean>(TURN_TOP_ANCHOR_KEY) ?: true,
            agentStreamScrollMode = ChatStreamScrollMode.fromPreferenceValue(
                snapshot.preference(AGENT_STREAM_SCROLL_MODE_KEY),
                ChatStreamScrollMode.FOLLOW_TAIL,
            ),
            chatStreamScrollMode = ChatStreamScrollMode.fromPreferenceValue(
                snapshot.preference(CHAT_STREAM_SCROLL_MODE_KEY),
                ChatStreamScrollMode.STAY_AT_TURN_START,
            ),
            schemeStyle = InfinitySchemeStyle.fromPreferenceValue(snapshot.preference(SCHEME_STYLE_KEY)),
            motion = InfinityMotionStyles(
                composer = ComposerGlowStyle.fromPreferenceValue(snapshot.preference(COMPOSER_GLOW_STYLE_KEY)),
                indicator = GenerationIndicatorStyle.fromPreferenceValue(snapshot.preference(INDICATOR_STYLE_KEY)),
                theaterComposer = ComposerGlowStyle.fromOptionalPreferenceValue(
                    snapshot.preference(THEATER_COMPOSER_GLOW_STYLE_KEY),
                ),
                theaterIndicator = GenerationIndicatorStyle.fromOptionalPreferenceValue(
                    snapshot.preference(THEATER_INDICATOR_STYLE_KEY),
                ),
                emptyChat = EmptyChatStyle.fromPreferenceValue(snapshot.preference(EMPTY_CHAT_STYLE_KEY)),
                surface = ComposerSurfaceStyle.fromPreferenceValue(snapshot.preference(COMPOSER_SURFACE_KEY)),
                glassLightInfiltration = snapshot.preference<Boolean>(GLASS_LIGHT_INFILTRATION_KEY) ?: true,
                // 缺省显示；选过旧“点阵波形屏”流光的用户迁成仅材质光，点阵屏照样在运行坞里。
                runDockScope = snapshot.preference<Boolean>(RUN_DOCK_SCOPE_KEY) ?: true,
                scopeDigits = snapshot.preference<Boolean>(SCOPE_DIGITS_KEY) ?: true,
            ),
            recentCustomColors = decodeRecentColors(snapshot.preference(RECENT_CUSTOM_COLORS_KEY)),
            wallpaper = ChatWallpaperConfig.fromPersisted(
                kind = snapshot.preference(WALLPAPER_KIND_KEY),
                presetKey = snapshot.preference(WALLPAPER_PRESET_KEY),
                imageFileName = snapshot.preference(WALLPAPER_IMAGE_FILE_KEY),
                extractedAccentArgb = if (WALLPAPER_ACCENT_ARGB_KEY in snapshot) {
                    snapshot.preference<Int>(WALLPAPER_ACCENT_ARGB_KEY) ?: 0
                } else {
                    null
                },
                blurDp = snapshot.preference<Int>(WALLPAPER_BLUR_DP_KEY) ?: ChatWallpaperConfig.DEFAULT_PRESET_BLUR_DP,
                dimFraction = snapshot.preference<Float>(WALLPAPER_DIM_FRACTION_KEY) ?: ChatWallpaperConfig.DEFAULT_PHOTO_DIM_DARK,
                assistantReadingCard = snapshot.preference<Boolean>(WALLPAPER_ASSISTANT_CARD_KEY) ?: true,
                compactFramingEncoded = snapshot.preference(WALLPAPER_COMPACT_FRAMING_KEY),
                wideFramingEncoded = snapshot.preference(WALLPAPER_WIDE_FRAMING_KEY),
            ),
        )
    }

    private inline fun <reified T : Any> Map<String, Any?>.preference(key: String): T? =
        this[key]?.let { it as T }
}

internal fun InfinityThemeMode.toPreferenceValue(): String = name.lowercase()

internal fun InfinityColorSource.toPreferenceValue(): String = name.lowercase()

internal fun pushRecentColor(recent: List<Int>, argb: Int, limit: Int): List<Int> =
    (listOf(argb) + recent.filter { it != argb }).take(limit)

/** 最近使用的颜色以逗号分隔的 8 位十六进制 ARGB 存储；无法解析的项跳过。 */
internal fun encodeRecentColors(colors: List<Int>): String = colors.joinToString(",") { "%08X".format(it) }

internal fun decodeRecentColors(value: String?): List<Int> =
    value.orEmpty().split(',').mapNotNull { it.trim().takeIf(String::isNotEmpty)?.toLongOrNull(16)?.toInt() }
