package com.promenar.infinity.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.rag.KgUsageStore
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.DailyTokenStats
import com.promenar.infinity.domain.repository.SessionTokenUsage
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.kg_usage_calls
import com.promenar.infinity.resources.kg_usage_estimated
import com.promenar.infinity.resources.kg_usage_other_models
import com.promenar.infinity.resources.media_usage_load_failed
import com.promenar.infinity.resources.settings_retrieval_data_section
import com.promenar.infinity.resources.shared_btn_retry
import com.promenar.infinity.resources.token_7day_trend
import com.promenar.infinity.resources.token_by_model
import com.promenar.infinity.resources.token_by_provider
import com.promenar.infinity.resources.token_cache_coverage
import com.promenar.infinity.resources.token_cache_hit_short
import com.promenar.infinity.resources.token_cache_none_reported
import com.promenar.infinity.resources.token_cache_title
import com.promenar.infinity.resources.token_cache_unreported_requests
import com.promenar.infinity.resources.token_category_counts
import com.promenar.infinity.resources.token_clear_confirm_desc
import com.promenar.infinity.resources.token_clear_confirm_title
import com.promenar.infinity.resources.token_clear_failed
import com.promenar.infinity.resources.token_clear_history
import com.promenar.infinity.resources.token_cost_partial_cache_discount
import com.promenar.infinity.resources.token_est_cost
import com.promenar.infinity.resources.token_filter_active
import com.promenar.infinity.resources.token_filter_clear
import com.promenar.infinity.resources.token_in_out
import com.promenar.infinity.ui.common.InfinityOpticalVeilContainer
import com.promenar.infinity.ui.common.InfinityStripActionButton
import com.promenar.infinity.ui.common.InfinityStripActionRow
import com.promenar.infinity.ui.common.InfinityStripActionTone
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.resources.token_in_short
import com.promenar.infinity.resources.token_input_label
import com.promenar.infinity.resources.token_load_failed
import com.promenar.infinity.resources.token_no_data
import com.promenar.infinity.resources.token_out_short
import com.promenar.infinity.resources.token_output_label
import com.promenar.infinity.resources.token_pricing_custom_badge
import com.promenar.infinity.resources.token_pricing_reset_done
import com.promenar.infinity.resources.token_pricing_saved
import com.promenar.infinity.resources.token_pricing_set_action
import com.promenar.infinity.resources.token_pricing_unavailable
import com.promenar.infinity.resources.token_provider_deleted
import com.promenar.infinity.resources.token_provider_legacy_note
import com.promenar.infinity.resources.token_provider_models_count
import com.promenar.infinity.resources.token_provider_partial_pricing
import com.promenar.infinity.resources.token_provider_unattributed
import com.promenar.infinity.resources.token_title
import com.promenar.infinity.resources.token_tokens
import com.promenar.infinity.resources.token_top_sessions
import com.promenar.infinity.resources.token_total_usage
import com.promenar.infinity.resources.token_trend_cache_read
import com.promenar.infinity.resources.token_usage_categories
import com.promenar.infinity.resources.token_usage_chat
import com.promenar.infinity.resources.token_usage_kg
import com.promenar.infinity.resources.token_usage_pet
import com.promenar.infinity.resources.token_usage_subagent
import com.promenar.infinity.ui.common.CacheSegmentBar
import com.promenar.infinity.ui.common.CacheSegmentColors
import com.promenar.infinity.ui.common.InfinityButton
import com.promenar.infinity.ui.common.InfinityButtonSize
import com.promenar.infinity.ui.common.InfinityButtonVariant
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityConfirmDialog
import com.promenar.infinity.ui.common.InfinityGroupDivider
import com.promenar.infinity.ui.common.InfinityMetaLine
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.InfinitySettingsGroup
import com.promenar.infinity.ui.common.InfinitySettingsItem
import com.promenar.infinity.ui.common.InfinitySettingsPageLayout
import com.promenar.infinity.ui.common.InfinitySettingsRowLayout
import com.promenar.infinity.ui.common.InfinitySettingsSection
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.ModelBrandResolver
import com.promenar.infinity.ui.common.ModelBrandTile
import com.promenar.infinity.ui.common.SettingsSectionHeader
import com.promenar.infinity.ui.common.formatCacheHitRate
import com.promenar.infinity.ui.theme.InfinityShapeTokens
import java.text.NumberFormat
import java.util.Locale
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** 跨端用量监控主入口：直接绑定 [TokenUsageViewModel]，供桌面端与 Android 薄壳共用。 */
@Composable
fun TokenUsageScreen(
    viewModel: TokenUsageViewModel,
    onNavigateBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    if (state.showClearConfirm) {
        InfinityConfirmDialog(
            title = stringResource(Res.string.token_clear_confirm_title),
            message = stringResource(Res.string.token_clear_confirm_desc),
            confirmText = stringResource(Res.string.token_clear_history),
            onConfirm = { viewModel.clearStats() },
            onCancel = { viewModel.dismissClearConfirm() },
            onDismissRequest = { viewModel.dismissClearConfirm() },
            isDestructive = true,
        )
    }

    val noticeHost = LocalInfinityNoticeController.current
    val pricingSavedMsg = stringResource(Res.string.token_pricing_saved)
    val pricingResetMsg = stringResource(Res.string.token_pricing_reset_done)

    TokenUsageScreenContent(
        state = state,
        onNavigateBack = onNavigateBack,
        onRetry = {
            when (state.error) {
                TokenStatsErrorCode.LOAD_FAILED -> viewModel.loadStats()
                TokenStatsErrorCode.CLEAR_FAILED -> viewModel.clearStats()
                null -> Unit
            }
        },
        onClear = viewModel::showClearConfirm,
        onRetryMediaUsage = viewModel::retryMediaUsage,
        onSelectProvider = viewModel::selectProviderFilter,
        onSaveCustomPricing = { modelId, pricing ->
            viewModel.saveCustomModelPricing(modelId, pricing)
            noticeHost?.show(
                InfinityNoticeSeverity.SUCCESS,
                if (pricing != null) pricingSavedMsg else pricingResetMsg,
            )
        },
    )
}

@Composable
internal fun TokenUsageScreenContent(
    state: TokenStatsState,
    onNavigateBack: () -> Unit = {},
    onRetry: () -> Unit = {},
    onClear: () -> Unit = {},
    onRetryMediaUsage: () -> Unit = {},
    onSelectProvider: (String?) -> Unit = {},
    onSaveCustomPricing: ((String, ModelPricing?) -> Unit)? = null,
) {
    var editingPricingModelId by rememberSaveable { mutableStateOf<String?>(null) }
    val editingModel = editingPricingModelId?.let { id ->
        state.modelBreakdown.firstOrNull { it.modelId == id }
    }
    if (editingModel != null && onSaveCustomPricing != null) {
        val providerLabel = localizedModelProviderLabel(editingModel)
        ModelPricingEditorSheet(
            modelName = editingModel.name,
            brandModelId = editingModel.remoteModelId,
            providerLabel = providerLabel,
            currentPricing = editingModel.pricing,
            pricingSource = editingModel.pricingSource,
            hasCustomOverride = editingModel.hasCustomPricing,
            onDismiss = { editingPricingModelId = null },
            onSave = { pricing ->
                onSaveCustomPricing(editingModel.modelId, pricing)
                editingPricingModelId = null
            },
        )
    }

    InfinitySettingsPageLayout(
        title = stringResource(Res.string.token_title),
        onBack = onNavigateBack,
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            state.error?.let { error ->
                TokenUsageErrorBanner(
                    message = stringResource(
                        when (error) {
                            TokenStatsErrorCode.LOAD_FAILED -> Res.string.token_load_failed
                            TokenStatsErrorCode.CLEAR_FAILED -> Res.string.token_clear_failed
                        },
                    ),
                    onRetry = onRetry,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            if (state.operation == TokenStatsOperation.LOADING) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    InfinityCircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                    )
                }
            } else {
                GlobalStatsCard(state)

                if (state.mediaUsageUnavailable) {
                    TokenUsageErrorBanner(
                        message = stringResource(Res.string.media_usage_load_failed),
                        onRetry = onRetryMediaUsage,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                if (state.mediaUsage.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    MediaUsageSection(state.mediaUsage)
                }

                if (state.globalCache.requests > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    CacheUsageCard(state.globalCache)
                }

                if (state.categoryBreakdown.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(20.dp))
                    InfinitySettingsSection(
                        title = stringResource(Res.string.token_usage_categories),
                        footer = if (state.categoryBreakdown.any { it.usage.estimated }) stringResource(Res.string.kg_usage_estimated) else null,
                    ) {
                        state.categoryBreakdown.forEach { category ->
                            InfinitySettingsRowLayout(
                                title = stringResource(
                                    when (category.category) {
                                        "kg" -> Res.string.token_usage_kg
                                        "subagent" -> Res.string.token_usage_subagent
                                        "pet" -> Res.string.token_usage_pet
                                        else -> Res.string.token_usage_chat
                                    },
                                ),
                                subtitle = stringResource(
                                    Res.string.token_category_counts,
                                    formatTokenCount(category.usage.inputTokens),
                                    formatTokenCount(category.usage.outputTokens),
                                ),
                                trailingContent = {
                                    if (category.category == "kg") Text(
                                        stringResource(Res.string.kg_usage_calls, category.calls),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                },
                            )
                        }
                    }
                }

                if (state.categoryBreakdown.isEmpty()) Spacer(modifier = Modifier.height(24.dp))

                if (state.topSessions.isNotEmpty()) {
                    InfinitySettingsSection(title = stringResource(Res.string.token_top_sessions)) {
                        state.topSessions.forEachIndexed { index, session -> SessionRankingRow(index + 1, session) }
                    }
                }

                if (state.dailyTrend.isNotEmpty()) {
                    SettingsSectionHeader(stringResource(Res.string.token_7day_trend))
                    TrendChart(state.dailyTrend)
                    Spacer(modifier = Modifier.height(20.dp))
                }

                if (state.providerBreakdown.isNotEmpty()) {
                    InfinitySettingsSection(
                        title = stringResource(Res.string.token_by_provider),
                    ) {
                        state.providerBreakdown.forEachIndexed { index, provider ->
                            ProviderBreakdownRow(
                                provider = provider,
                                selected = provider.providerId == state.selectedProviderFilterId,
                                showDivider = index < state.providerBreakdown.lastIndex,
                                onClick = { onSelectProvider(provider.providerId) },
                            )
                        }
                    }
                }

                if (state.modelBreakdown.isNotEmpty()) {
                    val activeProvider = state.selectedProviderFilterId?.let { filterId ->
                        state.providerBreakdown.firstOrNull { it.providerId == filterId }
                    }
                    val activeProviderName = activeProvider?.let { localizedProviderDisplayName(it) }
                    val modelHeaderSegments = listOfNotNull(
                        stringResource(Res.string.token_by_model),
                        activeProviderName,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        InfinityMetaLine(
                            segments = modelHeaderSegments,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        AnimatedVisibility(
                            visible = activeProvider != null,
                            enter = fadeIn() + expandHorizontally(),
                            exit = fadeOut() + shrinkHorizontally(),
                        ) {
                            InfinityButton(
                                text = stringResource(Res.string.token_filter_clear),
                                onClick = { onSelectProvider(null) },
                                variant = InfinityButtonVariant.Surface,
                                size = InfinityButtonSize.Compact,
                                icon = Icons.Rounded.Close,
                            )
                        }
                    }
                    InfinitySettingsGroup {
                        state.modelBreakdown.forEachIndexed { index, model ->
                            val editable = onSaveCustomPricing != null &&
                                model.modelId != KgUsageStore.OTHER_MODEL_ID
                            ModelBreakdownRow(
                                model = model,
                                hideProviderLabel = activeProvider != null,
                                showDivider = index < state.modelBreakdown.lastIndex,
                                onClick = if (editable) {
                                    { editingPricingModelId = model.modelId }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                if (state.globalInput == 0L && state.globalOutput == 0L) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        ),
                        shape = InfinityShapeTokens.Medium,
                    ) {
                        Text(
                            text = stringResource(Res.string.token_no_data),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            if (state.operation != TokenStatsOperation.LOADING) {
                val precededBySection = !(state.globalInput == 0L && state.globalOutput == 0L) &&
                    (state.modelBreakdown.isNotEmpty() || state.providerBreakdown.isNotEmpty() ||
                        (state.dailyTrend.isEmpty() && (state.topSessions.isNotEmpty() || state.categoryBreakdown.isNotEmpty())))
                if (!precededBySection) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
                InfinitySettingsSection(title = stringResource(Res.string.settings_retrieval_data_section)) {
                    InfinitySettingsItem(
                        icon = Icons.Rounded.DeleteOutline,
                        title = stringResource(Res.string.token_clear_history),
                        titleColor = MaterialTheme.colorScheme.error,
                        onClick = onClear,
                        enabled = state.operation == TokenStatsOperation.READY,
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenUsageErrorBanner(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val domain = MaterialTheme.infinityDomainColors
    val accent = if (domain.isDark) domain.ragError else scheme.error
    InfinityOpticalVeilContainer(
        accent = accent,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.padding(top = 2.dp).size(15.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        InfinityStripActionRow(modifier = Modifier.padding(start = 22.dp)) {
            InfinityStripActionButton(
                text = stringResource(Res.string.shared_btn_retry),
                onClick = onRetry,
                tone = InfinityStripActionTone.Primary,
                icon = Icons.Rounded.Refresh,
            )
        }
    }
}

@Composable
private fun GlobalStatsCard(state: TokenStatsState) {
    val totalTokens = state.globalInput + state.globalOutput

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(Res.string.token_total_usage),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                if (state.globalHasEstimated) {
                    Text(
                        text = "≈ ",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    )
                }
                Text(
                    text = formatTokenCount(totalTokens),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.token_tokens),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(Res.string.token_in_short, formatTokenCount(state.globalInput)),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = stringResource(Res.string.token_out_short, formatTokenCount(state.globalOutput)),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            if (state.globalCostUSD > 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        Res.string.token_est_cost,
                        String.format(Locale.US, "%.4f", state.globalCostUSD),
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 1,
                    softWrap = false,
                )
                if (state.globalCacheDiscountMissing) {
                    Text(
                        text = stringResource(Res.string.token_cost_partial_cache_discount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** 主模型输入缓存：命中率、读取 / 写入 / 未缓存分段条与报告覆盖情况。 */
@Composable
private fun CacheUsageCard(cache: CacheUsageAggregate) {
    val colors = MaterialTheme.colorScheme
    val locale = rememberAppDisplayLocale()
    Card(
        modifier = Modifier.fillMaxWidth().testTag(TOKEN_USAGE_CACHE_CARD_TAG),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(Res.string.token_cache_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                val coverage = cache.coverage
                if (coverage != null && cache.reportedRequests in 1 until cache.requests) {
                    Text(
                        text = stringResource(Res.string.token_cache_coverage, NumberFormat.getPercentInstance(locale).format(coverage)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            val rate = cache.hitRate
            if (rate == null) {
                Text(
                    text = stringResource(Res.string.token_cache_none_reported),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
                return@Column
            }
            val rateText = formatCacheHitRate(rate, locale)
            val rateDescription = stringResource(Res.string.token_cache_hit_short, rateText)
            Text(
                text = rateText,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold),
                color = colors.primary,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clearAndSetSemantics { contentDescription = rateDescription },
            )
            CacheSegmentBar(
                readTokens = cache.cacheReadTokens,
                writeTokens = cache.cacheWriteTokens,
                uncachedTokens = (cache.reportedInputTokens - cache.cacheReadTokens - cache.cacheWriteTokens).coerceAtLeast(0),
                formatCount = ::formatTokenCount,
            )
            val unreported = (cache.requests - cache.reportedRequests).coerceAtLeast(0)
            if (unreported > 0) {
                Text(
                    text = pluralStringResource(Res.plurals.token_cache_unreported_requests, unreported.toInt(), unreported.toInt()),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SessionRankingRow(rank: Int, session: SessionTokenUsage) {
    InfinitySettingsRowLayout(
        title = session.title ?: session.sessionId.take(8),
        subtitle = stringResource(Res.string.token_in_out, formatTokenCount(session.inputTokens), formatTokenCount(session.outputTokens)),
        leadingContent = {
            Text(
                rank.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
            )
        },
        trailingContent = {
            Text(
                text = formatTokenCount(session.totalTokens),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
            )
        },
    )
}

@Composable
private fun TrendChart(dailyTrend: List<DailyTokenStats>) {
    if (dailyTrend.isEmpty()) return

    val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val onSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val cacheColor = CacheSegmentColors.read()
    val hasCache = dailyTrend.any { it.cache.reportedRequests > 0 }
    val locale = rememberAppDisplayLocale()
    val hitLabels = dailyTrend.map { day -> day.cache.hitRate?.let { NumberFormat.getPercentInstance(locale).format(it) } }
    val textMeasurer = rememberTextMeasurer(cacheSize = 16)
    val density = LocalDensity.current
    val axisTextStyle = androidx.compose.ui.text.TextStyle(
        color = onSurfaceVariantColor.copy(alpha = 0.7f),
        fontSize = with(density) { 10.dp.toSp() },
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    )
    val hitTextStyle = axisTextStyle.copy(color = primaryColor)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .padding(16.dp),
            ) {
                val maxTokens = dailyTrend.maxOf { it.totalTokens }.coerceAtLeast(1)
                val chartWidth = size.width
                val chartHeight = size.height - 24.dp.toPx()

                val stepX = if (dailyTrend.size > 1) chartWidth / (dailyTrend.size - 1) else chartWidth

                for (i in 1..4) {
                    val y = chartHeight - (chartHeight * i / 4f)
                    drawLine(
                        color = outlineVariantColor.copy(alpha = 0.3f),
                        start = Offset(0f, y),
                        end = Offset(chartWidth, y),
                        strokeWidth = 1f,
                    )
                }

                val inputPath = Path()
                val outputPath = Path()
                dailyTrend.forEachIndexed { index, stats ->
                    val x = if (dailyTrend.size > 1) index * stepX else chartWidth / 2f
                    val inputY = chartHeight - (stats.inputTokens.toFloat() / maxTokens * chartHeight)
                    val outputY = chartHeight - (stats.outputTokens.toFloat() / maxTokens * chartHeight)
                    if (index == 0) {
                        inputPath.moveTo(x, inputY)
                        outputPath.moveTo(x, outputY)
                    } else {
                        inputPath.lineTo(x, inputY)
                        outputPath.lineTo(x, outputY)
                    }
                }

                // 缓存读取与输入同一刻度，画成输入线下方的面积；只连接报告了缓存的日子。
                if (hasCache) {
                    // 未报告缓存的日子断开面积，避免画成“缓存为 0”。
                    var run = mutableListOf<Offset>()
                    fun flush() {
                        if (run.isNotEmpty()) {
                            val path = Path().apply {
                                moveTo(run.first().x, chartHeight)
                                run.forEach { lineTo(it.x, it.y) }
                                lineTo(run.last().x, chartHeight)
                                close()
                            }
                            if (run.size == 1) {
                                drawLine(cacheColor.copy(alpha = 0.4f), Offset(run[0].x, chartHeight), run[0], strokeWidth = 4.dp.toPx())
                            } else {
                                drawPath(path = path, color = cacheColor.copy(alpha = 0.22f))
                            }
                        }
                        run = mutableListOf()
                    }
                    dailyTrend.forEachIndexed { index, stats ->
                        if (stats.cache.reportedRequests == 0L) {
                            flush()
                        } else {
                            val x = if (dailyTrend.size > 1) index * stepX else chartWidth / 2f
                            run.add(Offset(x, chartHeight - (stats.cache.cacheReadTokens.toFloat() / maxTokens * chartHeight)))
                        }
                    }
                    flush()
                }

                drawPath(
                    path = outputPath,
                    color = tertiaryColor.copy(alpha = 0.6f),
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawPath(
                    path = inputPath,
                    color = primaryColor,
                    style = Stroke(width = 2.dp.toPx()),
                )

                dailyTrend.forEachIndexed { index, stats ->
                    val x = if (dailyTrend.size > 1) index * stepX else chartWidth / 2f
                    val inputY = chartHeight - (stats.inputTokens.toFloat() / maxTokens * chartHeight)
                    drawCircle(
                        color = primaryColor,
                        radius = 3.dp.toPx(),
                        center = Offset(x, inputY),
                    )
                }

                dailyTrend.forEachIndexed { index, stats ->
                    val x = if (dailyTrend.size > 1) index * stepX else chartWidth / 2f
                    val day = stats.day.takeLast(5)
                    val measured = textMeasurer.measure(text = day, style = axisTextStyle, maxLines = 1)
                    val labelWidth = measured.size.width.toFloat()
                    val left = (x - labelWidth / 2f).coerceIn(0f, (chartWidth - labelWidth).coerceAtLeast(0f))
                    val top = (size.height - measured.firstBaseline).coerceAtLeast(0f)
                    drawText(textLayoutResult = measured, topLeft = Offset(left, top))
                }
                // 当日命中率标在输入点上方。
                dailyTrend.forEachIndexed { index, stats ->
                    val label = hitLabels[index] ?: return@forEachIndexed
                    val x = if (dailyTrend.size > 1) index * stepX else chartWidth / 2f
                    val inputY = chartHeight - (stats.inputTokens.toFloat() / maxTokens * chartHeight)
                    val measured = textMeasurer.measure(text = label, style = hitTextStyle, maxLines = 1)
                    val labelWidth = measured.size.width.toFloat()
                    val left = (x - labelWidth / 2f).coerceIn(0f, (chartWidth - labelWidth).coerceAtLeast(0f))
                    val baselineY = (inputY - 6.dp.toPx()).coerceAtLeast(10.dp.toPx())
                    val top = (baselineY - measured.firstBaseline).coerceAtLeast(0f)
                    drawText(textLayoutResult = measured, topLeft = Offset(left, top))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(primaryColor),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(Res.string.token_input_label),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = onSurfaceVariantColor,
                )
                Spacer(modifier = Modifier.width(16.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tertiaryColor.copy(alpha = 0.6f)),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(Res.string.token_output_label),
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = onSurfaceVariantColor,
                )
                if (hasCache) {
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(cacheColor.copy(alpha = 0.4f)),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(Res.string.token_trend_cache_read),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                        color = onSurfaceVariantColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun localizedProviderDisplayName(provider: ProviderUsageInfo): String = when {
    provider.isUnattributed -> stringResource(Res.string.token_provider_unattributed)
    provider.isDeletedProvider -> stringResource(Res.string.token_provider_deleted)
    else -> provider.providerName
}

@Composable
private fun localizedModelProviderLabel(model: ModelCostInfo): String? = when {
    model.providerId == null || model.providerId == UNATTRIBUTED_PROVIDER_ID -> null
    model.isDeletedProvider -> stringResource(Res.string.token_provider_deleted)
    else -> model.providerName?.takeIf { it.isNotBlank() }
}

internal fun providerBrandHint(provider: ProviderUsageInfo): String? {
    if (provider.isUnattributed) return null
    if (!provider.isDeletedProvider && ModelBrandResolver.brandKey(provider.providerName) != null) {
        return provider.providerName
    }
    return when (provider.protocolType) {
        ProtocolType.Google_Gemini, ProtocolType.Google_VertexAI -> "gemini"
        ProtocolType.Anthropic_Messages -> "claude"
        ProtocolType.OpenAI_Responses, ProtocolType.OpenAI_ChatCompletions -> "gpt"
        ProtocolType.DeepSeek -> "deepseek"
        ProtocolType.Zhipu_GLM -> "glm"
        ProtocolType.Qwen_DashScope -> "qwen"
        ProtocolType.Moonshot_Kimi -> "kimi"
        ProtocolType.Doubao_ByteDance -> "doubao"
        ProtocolType.Mistral_Chat -> "mistral"
        ProtocolType.Cohere_Chat -> "cohere"
        ProtocolType.Yi_ZeroOne -> "yi"
        ProtocolType.Baichuan -> "baichuan"
        else -> provider.providerName
    }
}

@Composable
private fun ProviderBreakdownRow(
    provider: ProviderUsageInfo,
    selected: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val locale = rememberAppDisplayLocale()
    val displayName = localizedProviderDisplayName(provider)
    val cacheHit = provider.cache.hitRate?.let {
        stringResource(Res.string.token_cache_hit_short, formatCacheHitRate(it, locale))
    }
    val subtitleSegments = listOfNotNull(
        stringResource(Res.string.token_provider_models_count, provider.modelCount),
        if (provider.isUnattributed) stringResource(Res.string.token_provider_legacy_note) else cacheHit,
    )
    val costText = when {
        provider.pricedModelCount == 0 -> stringResource(Res.string.token_pricing_unavailable)
        provider.costUSD > 0.0 -> formatUsdCostCompact(provider.costUSD)
        provider.unpricedModelCount > 0 -> stringResource(Res.string.token_provider_partial_pricing)
        else -> formatUsdCostCompact(0.0)
    }
    val costMuted = provider.pricedModelCount == 0 || (provider.costUSD <= 0.0 && provider.unpricedModelCount > 0)
    val rowBg = if (selected) scheme.primary.copy(alpha = 0.10f) else Color.Transparent

    Column(modifier = Modifier.fillMaxWidth().background(rowBg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelBrandTile(
                modelId = providerBrandHint(provider),
                size = 34.dp,
                shape = RoundedCornerShape(10.dp),
                fallbackIcon = if (provider.isUnattributed) Icons.AutoMirrored.Rounded.HelpOutline else Icons.Rounded.Cloud,
                withHairlineBorder = true,
                secondarySource = displayName,
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = if (selected) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (selected) {
                        UsageMicroTag(
                            text = stringResource(Res.string.token_filter_active),
                            containerColor = scheme.primary.copy(alpha = 0.16f),
                            contentColor = scheme.primary,
                        )
                    }
                }
                InfinityMetaLine(
                    segments = subtitleSegments,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = formatTokenCount(provider.totalTokens),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = costText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = if (costMuted) FontWeight.Normal else FontWeight.Medium,
                    ),
                    color = if (costMuted) scheme.onSurfaceVariant else scheme.tertiary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (showDivider) {
            InfinityGroupDivider(startInset = 62.dp)
        }
    }
}

@Composable
private fun ModelBreakdownRow(
    model: ModelCostInfo,
    hideProviderLabel: Boolean,
    showDivider: Boolean,
    onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val locale = rememberAppDisplayLocale()
    val title = if (model.modelId == KgUsageStore.OTHER_MODEL_ID) {
        stringResource(Res.string.kg_usage_other_models)
    } else {
        model.name
    }
    val providerLabel = if (hideProviderLabel) null else localizedModelProviderLabel(model)
    val cacheHit = model.cache.hitRate?.let {
        stringResource(Res.string.token_cache_hit_short, formatCacheHitRate(it, locale))
    }
    val metaSegments = listOfNotNull(providerLabel, cacheHit)
    val ioLine = stringResource(
        Res.string.token_in_out,
        formatTokenCount(model.inputTokens),
        formatTokenCount(model.outputTokens),
    )
    val costText = when {
        model.pricingAvailable -> formatUsdCostCompact(model.costUSD)
        onClick != null -> stringResource(Res.string.token_pricing_set_action)
        else -> stringResource(Res.string.token_pricing_unavailable)
    }
    val costColor = when {
        model.pricingAvailable -> scheme.tertiary
        onClick != null -> scheme.primary
        else -> scheme.onSurfaceVariant
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (model.hasCustomPricing) {
                        UsageMicroTag(
                            text = stringResource(Res.string.token_pricing_custom_badge),
                            containerColor = scheme.primary.copy(alpha = 0.14f),
                            contentColor = scheme.primary,
                        )
                    }
                }
                if (metaSegments.isNotEmpty()) {
                    InfinityMetaLine(
                        segments = metaSegments,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = ioLine,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 11.5.sp,
                    ),
                    color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = formatTokenCount(model.inputTokens + model.outputTokens),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = costText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = costColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        if (showDivider) {
            InfinityGroupDivider(startInset = 16.dp)
        }
    }
}

internal const val TOKEN_USAGE_CACHE_CARD_TAG = "TOKEN_USAGE_CACHE_CARD"

private fun formatTokenCount(count: Long): String {
    return when {
        count >= 1_000_000 -> "%.1fM".format(count / 1_000_000.0)
        count >= 1_000 -> "%.1fK".format(count / 1_000.0)
        else -> count.toString()
    }
}
