package com.promenar.infinity.ui.settings

import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.DailyTokenStats
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.max

internal data class UsageDay(val date: LocalDate, val record: DailyTokenStats?)

/** 只移动到视口上方四分之一处，保留选中行和它上方的上下文。 */
internal fun usageProviderScrollPx(rowOffset: Int, viewportHeight: Int): Int =
    if (viewportHeight <= 0) 0 else (rowOffset - viewportHeight / 4).coerceAtLeast(0)

/** 仓库的 168 小时窗口可能跨八个 UTC 日期。空白日不能当作零用量参与插值。 */
internal fun usageTrendSlots(trend: List<DailyTokenStats>): List<UsageDay> {
    val records = trend.mapNotNull { row ->
        try {
            LocalDate.parse(row.day) to row
        } catch (_: DateTimeParseException) {
            null
        }
    }.toMap()
    val end = records.keys.maxOrNull()?.toEpochDay() ?: return emptyList()
    val start = max(records.keys.minOf { it.toEpochDay() }, end - 7)
    return (start..end).map { day ->
        val date = LocalDate.ofEpochDay(day)
        UsageDay(date, records[date])
    }
}

internal val TokenStatsState.hasTokenRecords: Boolean
    get() = globalInput > 0 || globalOutput > 0 || globalCache.requests > 0 ||
        modelBreakdown.isNotEmpty() || providerBreakdown.isNotEmpty() ||
        dailyTrend.isNotEmpty() || topSessions.isNotEmpty() ||
        categoryBreakdown.any { it.calls > 0 || it.usage.totalTokens > 0 }

internal enum class UsagePriceCoverage { None, Partial, Complete }

/** 提供商筛选只改变模型列表，摘要始终按完整计价范围计算。 */
internal val TokenStatsState.priceCoverage: UsagePriceCoverage
    get() {
        val byProvider = providerBreakdown.isNotEmpty()
        val priced = if (byProvider) providerBreakdown.any { it.pricedModelCount > 0 }
            else modelBreakdown.any { it.pricingAvailable }
        val missing = if (byProvider) providerBreakdown.any { it.unpricedModelCount > 0 }
            else modelBreakdown.any { !it.pricingAvailable }
        return when {
            !priced && globalCostUSD <= 0 -> UsagePriceCoverage.None
            missing -> UsagePriceCoverage.Partial
            else -> UsagePriceCoverage.Complete
        }
    }

internal val CacheUsageAggregate.unreadInput: Long
    get() = (reportedInputTokens - cacheReadTokens - cacheWriteTokens).coerceAtLeast(0)

internal fun compactUsageCount(count: Long): String = when {
    count >= 1_000_000_000 -> String.format(Locale.US, "%.2fB", count / 1e9)
    count >= 1_000_000 -> String.format(Locale.US, "%.2fM", count / 1e6)
    count >= 1_000 -> String.format(Locale.US, "%.1fK", count / 1e3)
    else -> count.toString()
}

internal fun usageCost(value: Double): String =
    if (value in 0.0001..9999.9999) String.format(Locale.US, "$%.4f", value)
    else formatUsdCostCompact(value)
