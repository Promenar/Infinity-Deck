package com.promenar.infinity.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.estimateTokenCost
import com.promenar.infinity.domain.repository.TokenUsageAggregate
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.DailyTokenStats
import com.promenar.infinity.domain.repository.plus
import com.promenar.infinity.navigation.NavDestinations
import com.promenar.infinity.ui.AdaptiveNavigationSurface
import com.promenar.infinity.ui.AppTab
import com.promenar.infinity.ui.common.LocalInfinitySettingsPaneRoot
import com.promenar.infinity.ui.hub.UserSettingsHomeScreenActions
import com.promenar.infinity.ui.hub.UserSettingsHomeScreenContent
import com.promenar.infinity.ui.hub.UserSettingsHomeScreenState
import com.promenar.infinity.ui.theme.*

private fun sampleUsage(): TokenStatsState {
    fun model(provider: String, model: String, input: Long, output: Long, rate: Int, price: ModelPricing): ModelCostInfo {
        val requests = input / 4800
        val reported = input * 87 / 100
        val cache = CacheUsageAggregate(requests, requests * 94 / 100, reported, reported * rate / 100, reported * 7 / 100)
        val cost = estimateTokenCost(price, TokenUsageAggregate(input, output, cache = cache)).total
        return ModelCostInfo(
            model, "$provider::$model", input, output, cost, true, cache, pricing = price,
            providerName = provider, providerId = provider, remoteModelId = model,
        )
    }
    val models = listOf(
        model("Anthropic", "Claude Sonnet 4", 2990800, 573200, 76, ModelPricing(3.0, 15.0, .30, 3.75, 6.0)),
        model("OpenAI", "GPT-4.1", 1686200, 328800, 65, ModelPricing(2.0, 8.0, .50, 2.0)),
        model("DeepSeek", "DeepSeek Chat", 1189000, 271000, 71, ModelPricing(.27, 1.1, .07, .27)),
        model("OpenAI", "GPT-4.1 mini", 734600, 225400, 59, ModelPricing(.40, 1.60, .1, .40)),
        model("Google", "Gemini 2.5 Flash", 490400, 149600, 49, ModelPricing(.3, 2.5, .075, .30)),
    )
    val providers = models.groupBy { requireNotNull(it.providerId) }.map { (name, rows) ->
        ProviderUsageInfo(
            name, name, null, false, false, rows.sumOf { it.inputTokens }, rows.sumOf { it.outputTokens },
            rows.sumOf { it.costUSD }, rows.size, rows.size, 0,
            rows.fold(CacheUsageAggregate()) { total, row -> total + row.cache }, false,
        )
    }
    val input = listOf(186400L, 387800L, 209500L, 518900L, 344600L, 685300L, 423200L)
    val output = listOf(38100L, 98000L, 59700L, 121500L, 68400L, 144700L, 91800L)
    val hits = listOf(48, 61, 55, 72, 63, 79, 68)
    return TokenStatsState(
        globalInput = models.sumOf { it.inputTokens }, globalOutput = models.sumOf { it.outputTokens },
        globalCostUSD = models.sumOf { it.costUSD }, providerBreakdown = providers, modelBreakdown = models,
        globalCache = providers.fold(CacheUsageAggregate()) { total, row -> total + row.cache },
        dailyTrend = input.mapIndexed { i, n ->
            DailyTokenStats("2026-12-" + (21 + i), n, output[i], CacheUsageAggregate(40, 40, n, n * hits[i] / 100))
        },
    )
}

@Composable
private fun UsagePreview(dark: Boolean, dual: Boolean = false, partial: Boolean = false, black: Boolean = false) {
    val sample = sampleUsage()
    val data = if (partial) sample.copy(
        dailyTrend = sample.dailyTrend.filterIndexed { i, _ -> i != 2 },
        modelBreakdown = sample.modelBreakdown.dropLast(1) + sample.modelBreakdown.last().copy(pricingAvailable = false, costUSD = 0.0),
        providerBreakdown = sample.providerBreakdown.dropLast(1) +
            sample.providerBreakdown.last().copy(pricedModelCount = 0, unpricedModelCount = 1, costUSD = 0.0),
        globalCostUSD = sample.globalCostUSD - sample.modelBreakdown.last().costUSD,
    ) else sample
    InfinityTheme(
        preferences = InfinityThemePreferences(
            appearance = InfinityAppearance.SILVER, pureBlack = black,
            mode = if (dark) InfinityThemeMode.DARK else InfinityThemeMode.LIGHT,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (!dual) {
                TokenUsageScreenContent(data, onSaveCustomPricing = { _, _ -> })
            } else {
                AdaptiveNavigationSurface(expanded = true, selectedTab = AppTab.SETTINGS, onTabSelected = {}) {
                    Row(Modifier.fillMaxSize()) {
                        Box(Modifier.width(SettingsListPaneWidth).fillMaxHeight()) {
                            UserSettingsHomeScreenContent(
                                UserSettingsHomeScreenState(userName = "Infinity Deck", selectedRoute = NavDestinations.TOKEN_USAGE),
                                UserSettingsHomeScreenActions(),
                            )
                        }
                        VerticalDivider()
                        Box(Modifier.weight(1f)) {
                            CompositionLocalProvider(LocalInfinitySettingsPaneRoot provides true) {
                                TokenUsageScreenContent(data, onSaveCustomPricing = { _, _ -> })
                            }
                        }
                    }
                }
            }
        }
    }
}

@PreviewTest
@Preview(name = "云银深色", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun usageNight() = UsagePreview(dark = true)

@PreviewTest
@Preview(name = "云银浅色", widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
fun usageSilver() = UsagePreview(dark = false)

@PreviewTest
@Preview(name = "云银纯黑", widthDp = 360, heightDp = 1680, locale = "zh-rCN")
@Composable
fun usageBlack() = UsagePreview(dark = true, black = true)

@PreviewTest
@Preview(name = "双栏内屏", widthDp = 840, heightDp = 896, locale = "zh-rCN")
@Composable
fun usageFold() = UsagePreview(dark = true, dual = true)

@PreviewTest
@Preview(name = "宽屏浅色", widthDp = 1200, heightDp = 900, locale = "zh-rCN")
@Composable
fun usageTablet() = UsagePreview(dark = false, dual = true)

@PreviewTest
@Preview(name = "缺日与未定价", widthDp = 340, heightDp = 2260, locale = "en", fontScale = 1.3f)
@Composable
fun usagePartial() = UsagePreview(dark = false, partial = true)
