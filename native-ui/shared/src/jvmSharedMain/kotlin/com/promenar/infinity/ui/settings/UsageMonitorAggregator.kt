package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.manager.inferCatalogSourceProviderScopes
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ModelPricingSource
import com.promenar.infinity.data.model.ProviderListItem
import com.promenar.infinity.data.model.UnsupportedProviderListItem
import com.promenar.infinity.data.model.catalog.ModelCatalogRuntime
import com.promenar.infinity.data.model.estimateTokenCost
import com.promenar.infinity.data.model.resolveRemoteModelPricing
import com.promenar.infinity.data.rag.KgUsageStore
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.ModelTokenStats
import com.promenar.infinity.domain.repository.plus

const val UNATTRIBUTED_PROVIDER_ID = "__unattributed_provider__"

data class ProviderUsageInfo(
    val providerId: String,
    val providerName: String,
    val protocolType: ProtocolType?,
    val isDeletedProvider: Boolean,
    val isUnattributed: Boolean,
    val inputTokens: Long,
    val outputTokens: Long,
    val costUSD: Double,
    val modelCount: Int,
    val pricedModelCount: Int,
    val unpricedModelCount: Int,
    val cache: CacheUsageAggregate,
    val cacheDiscountMissing: Boolean,
) {
    val totalTokens: Long get() = inputTokens + outputTokens
}

class UsageMonitorAggregator(
    private val models: List<ModelInfo>,
    providers: List<ProviderListItem>,
    unsupportedProviders: List<UnsupportedProviderListItem>,
    private val customPricings: Map<String, ModelPricing>,
    private val resolver: com.promenar.infinity.data.model.catalog.ModelMetadataResolver = ModelCatalogRuntime.resolver,
) {
    private val modelById = models.associateBy { it.id }
    private val providerById = providers.associateBy { it.id }
    private val unsupportedById = unsupportedProviders.associateBy { it.id }

    fun aggregate(usage: List<ModelTokenStats>): UsageMonitorTotals {
        val modelRows = usage.map(::modelCost)
        val providerRows = modelRows.groupBy { requireNotNull(it.providerId) }.map { (id, rows) ->
            val first = rows.first()
            val pricedCount = rows.count { it.pricingAvailable }
            ProviderUsageInfo(
                providerId = id,
                providerName = requireNotNull(first.providerName),
                protocolType = providerById[id]?.protocolType,
                isDeletedProvider = first.isDeletedProvider,
                isUnattributed = id == UNATTRIBUTED_PROVIDER_ID,
                inputTokens = rows.sumOf { it.inputTokens },
                outputTokens = rows.sumOf { it.outputTokens },
                costUSD = rows.sumOf { it.costUSD },
                modelCount = rows.size,
                pricedModelCount = pricedCount,
                unpricedModelCount = rows.size - pricedCount,
                cache = rows.fold(CacheUsageAggregate()) { cache, row -> cache + row.cache },
                cacheDiscountMissing = rows.any { it.cacheDiscountMissing },
            )
        }.sortedWith(compareByDescending<ProviderUsageInfo> { it.totalTokens }.thenBy { it.providerId })
        return UsageMonitorTotals(modelRows, providerRows)
    }

    private fun modelCost(stats: ModelTokenStats): ModelCostInfo {
        val modelId = stats.modelId
        val scoped = "::" in modelId
        val configured = when {
            scoped -> modelById[modelId]
            modelId == KgUsageStore.OTHER_MODEL_ID -> null
            else -> models.singleOrNull { it.remoteModelId == modelId || it.id == modelId }
        }
        val providerId = if (scoped) modelId.substringBefore("::") else {
            configured?.providerId ?: configured?.id?.takeIf { "::" in it }?.substringBefore("::")
        }
        val remoteModelId = if (scoped) modelId.substringAfter("::") else configured?.remoteModelId ?: modelId
        val provider = providerById[providerId]
        val unsupported = unsupportedById[providerId]
        val scopes = configured?.sourceProviderId?.takeIf { it.isNotBlank() }?.let(::listOf)
            ?: inferCatalogSourceProviderScopes(provider?.baseUrl, provider?.protocolType)
        val metadata by lazy(LazyThreadSafetyMode.NONE) {
            resolver.resolve(
                remoteModelId = remoteModelId,
                sourceProviderId = scopes.firstOrNull(),
                sourceProviderFallbacks = scopes.drop(1),
                ownedBy = configured?.providerOwnedBy,
            )
        }
        val custom = customPricings[modelId] ?: configured?.id?.let(customPricings::get)
        val resolved = resolveRemoteModelPricing(remoteModelId, custom) { metadata.pricing }
        val estimate = resolved?.let { estimateTokenCost(it.pricing, stats.usage) }
        val name = configured?.name?.takeIf { it.isNotBlank() } ?: metadata.displayName
        return ModelCostInfo(
            name = name,
            modelId = modelId,
            inputTokens = stats.usage.inputTokens,
            outputTokens = stats.usage.outputTokens,
            costUSD = estimate?.total ?: 0.0,
            pricingAvailable = resolved != null,
            cache = stats.usage.cache,
            cacheDiscountMissing = estimate?.cacheDiscountMissing == true,
            remoteModelId = remoteModelId,
            providerId = providerId ?: UNATTRIBUTED_PROVIDER_ID,
            providerName = provider?.name ?: unsupported?.name ?: providerId ?: "未归属",
            isDeletedProvider = providerId != null && provider == null && unsupported == null,
            pricing = resolved?.pricing,
            pricingSource = resolved?.source,
            hasCustomPricing = resolved?.source == ModelPricingSource.USER_CUSTOM,
        )
    }
}

data class UsageMonitorTotals(
    val models: List<ModelCostInfo> = emptyList(),
    val providers: List<ProviderUsageInfo> = emptyList(),
) {
    fun modelsFor(providerId: String?): List<ModelCostInfo> =
        if (providerId == null) models else models.filter { it.providerId == providerId }
}
