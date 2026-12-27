package com.promenar.infinity.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.formatCacheHitRate
import com.promenar.infinity.ui.theme.usageColors
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import java.text.NumberFormat

@Composable
internal fun usageNumber(value: Long): String {
    val locale = rememberAppDisplayLocale()
    return remember(value, locale) { NumberFormat.getIntegerInstance(locale).format(value) }
}

@Composable
internal fun usageRate(value: Double?): String {
    val locale = rememberAppDisplayLocale()
    return remember(value, locale) { value?.let { formatCacheHitRate(it, locale) } ?: "—" }
}

@Composable
internal fun UsageText(
    text: String,
    size: Int,
    color: Color = MaterialTheme.colorScheme.onSurface,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    lines: Int = 1,
    fit: Boolean = false,
    tracking: Float = 0f,
) {
    val style = MaterialTheme.typography.bodyMedium.copy(
        color = color, fontSize = size.sp, fontWeight = weight, fontFeatureSettings = "tnum",
        lineHeight = (size * 1.32f).sp, letterSpacing = tracking.sp,
    )
    BasicText(
        text, modifier, style, maxLines = lines, softWrap = lines > 1, overflow = TextOverflow.Ellipsis,
        autoSize = if (fit) TextAutoSize.StepBased(10.sp, size.sp, .5.sp) else null,
    )
}

@Composable
internal fun TokenUsageOverview(state: TokenStatsState, wide: Boolean, openCache: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val colors = MaterialTheme.usageColors
    val hasCache = state.globalCache.requests > 0
    val split = wide && state.dailyTrend.isNotEmpty()
    val coverage = state.priceCoverage

    @Composable
    fun Summary() {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UsageText(stringResource(Res.string.usage_total), 14, muted, FontWeight.Medium)
            if (state.globalHasEstimated) UsageText(stringResource(Res.string.usage_estimated), 11, colors.output)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            UsageText(
                usageNumber(state.globalInput + state.globalOutput), if (wide) 48 else 37,
                weight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false), fit = true, tracking = -1.6f,
            )
            UsageText(stringResource(Res.string.token_tokens), 13, muted, modifier = Modifier.padding(start = 9.dp, top = 10.dp))
        }
    }
    @Composable
    fun Metrics() {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            UsagePair(stringResource(Res.string.token_input_label), compactUsageCount(state.globalInput), colors.input, Modifier.weight(1f))
            UsagePair(stringResource(Res.string.token_output_label), compactUsageCount(state.globalOutput), colors.output, Modifier.weight(1f))
            UsagePair(
                stringResource(if (coverage == UsagePriceCoverage.Partial) Res.string.usage_priced else Res.string.usage_estimate),
                if (coverage == UsagePriceCoverage.None) stringResource(Res.string.usage_no_rates) else usageCost(state.globalCostUSD),
                null, Modifier.weight(1.22f),
            )
        }
    }
    if (split) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            Column(Modifier.weight(1.63f)) {
                Summary()
                Spacer(Modifier.height(16.dp))
                TokenUsageTrend(state.dailyTrend, true)
            }
            Column(Modifier.weight(1f)) {
                Metrics()
                if (hasCache) {
                    Spacer(Modifier.height(21.dp))
                    UsageCacheSummary(state.globalCache, true, openCache)
                }
            }
        }
    } else {
        Summary()
        Spacer(Modifier.height(10.dp))
        Metrics()
        if (state.dailyTrend.isNotEmpty()) {
            Spacer(Modifier.height(21.dp))
            TokenUsageTrend(state.dailyTrend, false)
        }
        if (hasCache) {
            Spacer(Modifier.height(13.dp))
            UsageCacheSummary(state.globalCache, false, openCache)
        }
    }
    if (state.globalCacheDiscountMissing) {
        UsageText(stringResource(Res.string.usage_discount), 12, muted, modifier = Modifier.padding(top = 10.dp), lines = 3)
    }
}

@Composable
private fun UsagePair(label: String, value: String, accent: Color?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (accent != null) Box(Modifier.size(7.dp).background(accent, CircleShape))
            UsageText(label, 12, MaterialTheme.colorScheme.onSurfaceVariant, fit = true)
        }
        UsageText(value, 17, weight = FontWeight.Medium, fit = true, tracking = -.35f)
    }
}

@Composable
private fun UsageCacheSummary(cache: CacheUsageAggregate, wide: Boolean, openCache: () -> Unit) {
    val colors = MaterialTheme.usageColors
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().testTag(TOKEN_USAGE_CACHE_CARD_TAG)
            .clip(RoundedCornerShape(17.dp)).background(colors.panel)
            .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.token_cache_title), onClick = openCache)
            .padding(horizontal = if (wide) 20.dp else 16.dp, vertical = if (wide) 20.dp else 13.dp),
        verticalArrangement = Arrangement.spacedBy(if (wide) 15.dp else 9.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                UsageText(stringResource(Res.string.cache_hit_rate), 14, weight = FontWeight.Medium)
                Spacer(Modifier.width(8.dp))
                UsageText(usageRate(cache.hitRate), if (wide) 22 else 17, colors.input, FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.align(Alignment.CenterVertically)) {
                UsageText(
                    if (cache.hitRate == null) stringResource(Res.string.cache_not_reported)
                    else stringResource(Res.string.usage_cover, usageRate(cache.coverage)), 12, muted,
                )
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(18.dp), tint = muted)
            }
        }
        CacheTicks(cache, if (wide) 30 else 13)
        if (wide) {
            MetricRow(stringResource(Res.string.cache_segment_read), compactUsageCount(cache.cacheReadTokens))
            MetricRow(stringResource(Res.string.cache_segment_write), compactUsageCount(cache.cacheWriteTokens))
            MetricRow(stringResource(Res.string.usage_requests), requestCount(cache))
        }
    }
}

@Composable
private fun requestCount(cache: CacheUsageAggregate) =
    usageNumber(cache.reportedRequests) + " / " + usageNumber(cache.requests)

@Composable
private fun MetricRow(name: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        UsageText(name, 13, MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), lines = 2)
        Box(Modifier.weight(1.2f), contentAlignment = Alignment.CenterEnd) {
            UsageText(value, 14, color, FontWeight.Medium, fit = true)
        }
    }
}

/** 以已报告输入为分母，缺失报告时仅显示空刻度。 */
@Composable
private fun CacheTicks(cache: CacheUsageAggregate, height: Int) {
    val colors = MaterialTheme.usageColors
    val hit = cache.hitRate
    val writes = if (hit == null) 0.0 else cache.cacheWriteTokens.toDouble() / cache.reportedInputTokens
    Canvas(Modifier.fillMaxWidth().height(height.dp)) {
        val count = (size.width / 4.dp.toPx()).toInt().coerceIn(50, 125)
        val step = size.width / count
        for (i in 0 until count) {
            val r = (i + .5) / count
            val tint = when {
                hit == null -> colors.divider
                r <= hit -> colors.input
                r <= hit + writes -> colors.output
                else -> colors.divider
            }
            val x = (i + .5f) * step
            val y = if (height > 20 && i % 5 != 0) size.height * .2f else 0f
            drawLine(tint, Offset(x, y), Offset(x, size.height), step * .57f)
        }
    }
}

@Composable
internal fun UsageCacheDetails(cache: CacheUsageAggregate) {
    val colors = MaterialTheme.usageColors
    UsageHeading(stringResource(Res.string.token_cache_title), stringResource(Res.string.token_cache_hit_short, usageRate(cache.hitRate)))
    Column(Modifier.fillMaxWidth().padding(top = 9.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        if (cache.requests == 0L) {
            UsageText(stringResource(Res.string.usage_no_cache), 14)
            return@Column
        }
        if (cache.hitRate == null) {
            UsageText(stringResource(Res.string.token_cache_none_reported), 14, lines = 2)
        } else {
            CacheTicks(cache, 26)
            MetricRow(stringResource(Res.string.usage_reads), usageNumber(cache.cacheReadTokens), colors.input)
        }
        if (cache.hitRate != null || cache.cacheWriteTokens > 0) {
            MetricRow(stringResource(Res.string.usage_writes), usageNumber(cache.cacheWriteTokens), colors.output)
        }
        if (cache.hitRate != null) MetricRow(stringResource(Res.string.usage_ordinary), usageNumber(cache.unreadInput))
        HorizontalDivider(color = colors.divider)
        MetricRow(stringResource(Res.string.usage_reported), usageNumber(cache.reportedInputTokens))
        MetricRow(stringResource(Res.string.usage_coverage), usageRate(cache.coverage))
        MetricRow(stringResource(Res.string.usage_requests), requestCount(cache))
        val unknown = (cache.requests - cache.reportedRequests).coerceAtLeast(0).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (unknown > 0) UsageText(pluralStringResource(Res.plurals.token_cache_unreported_requests, unknown, unknown), 12, lines = 2)
    }
}
