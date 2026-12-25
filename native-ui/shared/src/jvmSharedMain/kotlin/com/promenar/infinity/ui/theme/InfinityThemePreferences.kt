package com.promenar.infinity.ui.theme

enum class InfinityThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        internal fun fromPreferenceValue(value: String?): InfinityThemeMode =
            values().firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DARK
    }
}

enum class InfinityColorSource {
    INFINITY,
    DYNAMIC;

    companion object {
        internal fun fromPreferenceValue(value: String?): InfinityColorSource =
            values().firstOrNull { it.name.equals(value, ignoreCase = true) } ?: INFINITY
    }
}

/** 触摸锁的解锁方式：长按锁按钮，或把锁滑到轨道尽头。 */
enum class TouchLockUnlock {
    HOLD,
    SLIDE;

    companion object {
        internal fun fromPreferenceValue(value: String?): TouchLockUnlock =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: HOLD
    }
}

/** OLED 待机屏保的触发条件。 */
enum class OledScreensaverTrigger {
    /** 有线或无线充电时触发，停止充电自动退出。 */
    CHARGING,
    /** 仅无线充电时触发，离开底座自动退出。 */
    WIRELESS_CHARGING,
    /** 前台无操作到达时长即触发。 */
    ALWAYS;

    internal fun toPreferenceValue(): String = name.lowercase()

    companion object {
        internal fun fromPreferenceValue(value: String?): OledScreensaverTrigger =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: CHARGING
    }
}

/** OLED 待机屏保的窗口亮度档位。 */
enum class OledScreensaverBrightness {
    /** 极暗：极低窗口亮度与柔和星尘压暗，适合夜间床头无线底座。 */
    ULTRA_DIM,
    /** 柔暗：默认低亮，兼顾暗房护眼与日间桌面辨识。 */
    DIM,
    /** 跟随系统当前亮度，仅保留纯黑底与轻度画面压暗。 */
    SYSTEM;

    internal fun toPreferenceValue(): String = name.lowercase()

    companion object {
        internal fun fromPreferenceValue(value: String?): OledScreensaverBrightness =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: DIM
    }
}

/** 手机端 OLED 待机屏保配置；本机硬件体验，不跨设备备份迁移。 */
data class OledScreensaverPreferences(
    val enabled: Boolean = false,
    val trigger: OledScreensaverTrigger = OledScreensaverTrigger.CHARGING,
    val idleTimeoutMinutes: Int = DEFAULT_IDLE_TIMEOUT_MINUTES,
    val showClock: Boolean = true,
    val brightness: OledScreensaverBrightness = OledScreensaverBrightness.DIM,
) {
    val normalizedIdleTimeoutMinutes: Int
        get() = normalizeIdleTimeoutMinutes(idleTimeoutMinutes)

    companion object {
        const val DEFAULT_IDLE_TIMEOUT_MINUTES = 3
        val ALLOWED_IDLE_TIMEOUT_MINUTES: List<Int> = listOf(1, 3, 5, 10, 15)

        fun normalizeIdleTimeoutMinutes(minutes: Int?): Int =
            if (minutes != null && minutes in ALLOWED_IDLE_TIMEOUT_MINUTES) minutes else DEFAULT_IDLE_TIMEOUT_MINUTES
    }
}

/** 对话流式输出超出一屏后的跟随策略。 */
enum class ChatStreamScrollMode {
    /** 持续跟随最新输出，用户回看历史时暂停。 */
    FOLLOW_TAIL,
    /** 停在阅读起点，由用户滑动或点击回底按钮继续阅读。 */
    STAY_AT_TURN_START;

    internal fun toPreferenceValue(): String = name.lowercase()

    companion object {
        internal fun fromPreferenceValue(value: String?, default: ChatStreamScrollMode): ChatStreamScrollMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: default
    }
}

/** 默认主色：冰蓝预设。 */
val InfinityDefaultPrimaryColor: Long = InfinityIceBlueSeed.value.toLong()

/**
 * 外观偏好。默认值只作用于从未手动设置过的用户：偏好里没有对应键时才回退到这里，已有的值原样保留。
 */
data class InfinityThemePreferences(
    val mode: InfinityThemeMode = InfinityThemeMode.DARK,
    val colorSource: InfinityColorSource = InfinityColorSource.INFINITY,
    /** 主色种子（Compose [androidx.compose.ui.graphics.Color.value]）；null 表示内置淡紫配色。从未选择过时为冰蓝。 */
    val primaryColor: Long? = InfinityDefaultPrimaryColor,
    /** 由种子色生成配色的算法；只对预设色与自定义色生效，跟随系统取色时不用。 */
    val schemeStyle: InfinitySchemeStyle = InfinitySchemeStyle.TONAL_SPOT,
    /** 深色模式下用纯黑背景；从未设置过时开启。 */
    val pureBlack: Boolean = true,
    val textScaleEnabled: Boolean = false,
    val textScale: Float = 1f,
    /** 一轮回复完成后把思考与工具过程收为一行摘要，只单独显示最终正文。 */
    val collapseFinishedTurns: Boolean = true,
    /** 点按、开关、发送与审批等交互的触感反馈；关闭后状态提醒与流式微振也不触发。 */
    val hapticsEnabled: Boolean = true,
    /** 等待审批、较长生成完成或失败时振动一次。 */
    val statusHapticsEnabled: Boolean = true,
    /** 启用 Android 12+ 线性马达多原语组合波形，区分不同交互手感；不支持时自动回退系统标准触感。 */
    val richHapticsEnabled: Boolean = true,
    /** 回复流式输出时通过线性马达提供轻柔高频打字微振（自动限频与防疲劳），可随时单独关闭。 */
    val streamingHapticsEnabled: Boolean = true,
    /** 生成中锁定触摸后的解锁方式；生成期间屏幕始终保持常亮。 */
    val touchLockUnlock: TouchLockUnlock = TouchLockUnlock.HOLD,
    /** 输入框浮岛、生成状态指示与空会话三处动效的样式，颜色都跟随主题色。 */
    val motion: InfinityMotionStyles = InfinityMotionStyles(),
    /** 最近用过的自定义取色（ARGB，最新在前）。 */
    val recentCustomColors: List<Int> = emptyList(),
    /** 聊天壁纸配置；默认关闭，开启后自动提供模糊、遮罩与可选助手半透阅读衬底。 */
    val wallpaper: com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig = com.promenar.infinity.ui.wallpaper.ChatWallpaperConfig(),
    val turnTopAnchorEnabled: Boolean = true,
    val agentStreamScrollMode: ChatStreamScrollMode = ChatStreamScrollMode.FOLLOW_TAIL,
    val chatStreamScrollMode: ChatStreamScrollMode = ChatStreamScrollMode.STAY_AT_TURN_START,
    /** Android 手机端前台 OLED 待机屏保配置。 */
    val oledScreensaver: OledScreensaverPreferences = OledScreensaverPreferences(),
) {
    fun resolveStreamScrollMode(toolsEnabled: Boolean): ChatStreamScrollMode =
        if (toolsEnabled) agentStreamScrollMode else chatStreamScrollMode
}
