package com.promenar.infinity.ui.settings

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.DailyTokenStats
import com.promenar.infinity.domain.repository.TokenUsageAggregate
import com.promenar.infinity.domain.repository.ModelTokenStats
import com.promenar.infinity.data.model.ModelPricing
import org.junit.jupiter.api.Test

class TokenUsagePresentationTest {
    @Test
    fun `滚动七天允许八个日期且保留无记录与零值的区别`() {
        val last = DailyTokenStats("2026-03-02", 10, 1)
        val zero = DailyTokenStats("2026-02-25", 0, 0)
        val week = usageTrendSlots(listOf(last, zero, DailyTokenStats("2026-02-23", 20, 3)))
        assertThat(week).hasSize(8)
        assertThat(week[1].date.toString()).isEqualTo("2026-02-24")
        assertThat(week[1].record).isNull()
        assertThat(week[2].record).isEqualTo(zero)
        assertThat(week.last().record).isEqualTo(last)
    }

    @Test
    fun `孤立日期可选中且异常日期不会撑爆画布`() {
        val single = DailyTokenStats("2024-02-29", 0, 15)
        assertThat(usageTrendSlots(emptyList())).isEmpty()
        assertThat(usageTrendSlots(listOf(single, single.copy(day = "invalid"))).single().record).isEqualTo(single)
        assertThat(usageTrendSlots(listOf(single, single.copy(day = "2001-12-01")))).hasSize(8)
    }

    @Test
    fun `缓存缺报不伪造命中率并保留真实零命中`() {
        val noRead = CacheUsageAggregate(requests = 4, reportedRequests = 2, reportedInputTokens = 50, cacheWriteTokens = 9)
        assertThat(noRead.hitRate).isEqualTo(0.0)
        assertThat(noRead.unreadInput).isEqualTo(41)
        assertThat(noRead.copy(cacheWriteTokens = 80).unreadInput).isEqualTo(0)
        assertThat(CacheUsageAggregate(requests = 4).hitRate).isNull()
    }

    @Test
    fun `费用覆盖来自完整提供商集合且真零价格有别于缺价`() {
        val total = UsageMonitorAggregator(emptyList(), emptyList(), emptyList(),
            mapOf("manual" to ModelPricing(0.0, 0.0))).aggregate(
            listOf("manual", "unknown-tide-id").map { ModelTokenStats(it, TokenUsageAggregate(10, 20)) },
        )
        val state = TokenStatsState(globalInput = 20, providerBreakdown = total.providers)
        assertThat(state.priceCoverage).isEqualTo(UsagePriceCoverage.Partial)
        assertThat(state.copy(modelBreakdown = total.models.take(1)).priceCoverage).isEqualTo(UsagePriceCoverage.Partial)
        val model = ModelCostInfo("Test", "manual", 10, 20, 0.0, pricingAvailable = true)
        val legacy = state.copy(providerBreakdown = emptyList(), modelBreakdown = listOf(model))
        assertThat(legacy.priceCoverage).isEqualTo(UsagePriceCoverage.Complete)
        assertThat(legacy.copy(modelBreakdown = listOf(model.copy(pricingAvailable = false))).priceCoverage)
            .isEqualTo(UsagePriceCoverage.None)
    }

    @Test
    fun `媒体状态不会单独启用清除记录`() {
        assertThat(TokenStatsState(mediaUsageUnavailable = true).hasTokenRecords).isFalse()
        assertThat(TokenStatsState(globalOutput = 1).hasTokenRecords).isTrue()
        assertThat(TokenStatsState(globalCache = CacheUsageAggregate(requests = 1)).hasTokenRecords).isTrue()
    }

    @Test
    fun `筛选只向上移动当前可见行并按可用视口留出上方空间`() {
        assertThat(usageProviderScrollPx(634, 760)).isEqualTo(444)
        assertThat(usageProviderScrollPx(180, 760)).isEqualTo(0)
        assertThat(usageProviderScrollPx(-18, 760)).isEqualTo(0)
        assertThat(usageProviderScrollPx(634, 0)).isEqualTo(0)
        assertThat(usageProviderScrollPx(1268, 1520)).isEqualTo(888)
    }

    @Test
    fun `明细列表与筛选行都应等旧文字离场后再淡入新文字`() {
        assertThat(usageFadeOut.durationMillis).isGreaterThan(0)
        assertThat(usageFadeIn.durationMillis).isGreaterThan(0)
        assertThat(usageFadeIn.delay).isAtLeast(usageFadeOut.delay + usageFadeOut.durationMillis)
    }
}
