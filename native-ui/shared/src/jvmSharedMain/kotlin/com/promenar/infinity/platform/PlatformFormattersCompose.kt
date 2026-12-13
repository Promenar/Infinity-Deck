package com.promenar.infinity.platform

import androidx.compose.runtime.Composable
import java.util.Locale

/** 读取当前平台界面系统区域（Android 遵循 Configuration 覆写与多语言预览，Desktop 读取 JVM 默认区域）。 */
@Composable
internal expect fun rememberPlatformSystemLocale(): Locale

/** 按平台习惯格式化短文件大小（Android 复用系统 `Formatter.formatShortFileSize`，Desktop 走 `PlatformFormatters.formatFileSize`）。 */
@Composable
internal expect fun formatPlatformShortFileSize(bytes: Long): String

/** 按平台缩写月日与时间格式展示时间戳（Android 复用 `DateUtils.formatDateTime`，Desktop 按当前语言格式化）。 */
@Composable
internal expect fun formatPlatformAbbrevDateTime(millis: Long, includeYear: Boolean): String
