package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Locale

/** 按语言覆写标签与系统区域解析有效展示 [Locale]；未覆写（`system`）或非法标签回退至 [systemLocale]。 */
fun resolveDisplayLocale(languageTag: String?, systemLocale: Locale = Locale.getDefault()): Locale {
    val trimmed = languageTag?.trim().orEmpty()
    return when {
        trimmed.isEmpty() || trimmed.equals("system", ignoreCase = true) -> systemLocale
        trimmed.equals("zh", ignoreCase = true) -> Locale.forLanguageTag("zh-CN")
        else -> Locale.forLanguageTag(trimmed).takeUnless { it.language.isBlank() } ?: systemLocale
    }
}

/** 读取当前平台界面系统区域（Android 遵循 Configuration 覆写与多语言预览，Desktop 读取 JVM 默认区域）。 */
@Composable
expect fun rememberPlatformSystemLocale(): Locale

/** 根据 [LocalAppLocale] 与平台系统区域解析当前界面展示区域，零业务模块依赖。 */
@Composable
fun rememberPlatformDisplayLocale(): Locale {
    val tag = LocalAppLocale.current
    val systemLocale = rememberPlatformSystemLocale()
    return remember(tag, systemLocale) { resolveDisplayLocale(tag, systemLocale) }
}

/** 按平台习惯格式化短文件大小（Android 复用系统 `Formatter.formatShortFileSize`，Desktop 走 `PlatformFormatters.formatFileSize`）。 */
@Composable
expect fun formatPlatformShortFileSize(bytes: Long): String

/** 按平台缩写月日与时间格式展示时间戳（Android 复用 `DateUtils.formatDateTime`，Desktop 按当前展示语言格式化）。 */
@Composable
expect fun formatPlatformAbbrevDateTime(millis: Long, includeYear: Boolean): String
