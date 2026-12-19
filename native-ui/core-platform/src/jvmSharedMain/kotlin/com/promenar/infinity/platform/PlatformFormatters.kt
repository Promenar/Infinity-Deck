package com.promenar.infinity.platform

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

object PlatformFormatters {
    fun formatFileSize(bytes: Long): String {
        val nonNegative = bytes.coerceAtLeast(0)
        if (nonNegative < 1024) return "$nonNegative B"
        val units = listOf("KB", "MB", "GB", "TB", "PB", "EB")
        var value = nonNegative.toDouble() / 1024
        var index = 0
        while (value >= 1024 && index < units.lastIndex) { value /= 1024; index++ }
        return String.format(Locale.ROOT, "%.1f %s", value, units[index])
    }

    fun formatRelativeTime(
        timestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val seconds = kotlin.math.abs(nowMillis.toDouble() - timestampMillis.toDouble()) / 1000
        val zh = locale.language == "zh"
        if (seconds < 60) return if (zh) "刚刚" else "just now"
        val (count, unit) = when {
            seconds < 3600 -> (seconds / 60).toLong() to "minute"
            seconds < 86400 -> (seconds / 3600).toLong() to "hour"
            seconds < 2_592_000 -> (seconds / 86400).toLong() to "day"
            seconds < 31_536_000 -> (seconds / 2_592_000).toLong() to "month"
            else -> (seconds / 31_536_000).toLong() to "year"
        }
        val future = timestampMillis > nowMillis
        if (zh) {
            val label = mapOf("minute" to "分钟", "hour" to "小时", "day" to "天", "month" to "个月", "year" to "年").getValue(unit)
            return "$count$label${if (future) "后" else "前"}"
        }
        val duration = "$count $unit${if (count == 1L) "" else "s"}"
        return if (future) "in $duration" else "$duration ago"
    }

    fun formatDateTime(timestampMillis: Long, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale).withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestampMillis))
}
