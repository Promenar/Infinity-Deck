package com.promenar.infinity.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.promenar.infinity.platform.LegacyApplication
import com.promenar.infinity.platform.legacyTokenUsageFactory
import com.promenar.infinity.data.manager.ProviderManager
import com.promenar.infinity.data.model.ModelPricing
import com.promenar.infinity.data.model.ModelPricingSource
import com.promenar.infinity.domain.repository.CacheUsageAggregate
import com.promenar.infinity.domain.repository.DailyTokenStats
import com.promenar.infinity.domain.repository.CategoryTokenStats
import com.promenar.infinity.domain.repository.ITokenStatsRepository
import com.promenar.infinity.domain.repository.ModelTokenStats
import com.promenar.infinity.domain.repository.SessionTokenUsage
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ModelCostInfo(
    val name: String,
    val modelId: String,
    val inputTokens: Long,
    val outputTokens: Long,
    val costUSD: Double,
    val pricingAvailable: Boolean,
    val cache: CacheUsageAggregate = CacheUsageAggregate(),
    /** 有缓存读写但缺缓存价，费用按普通输入价计。 */
    val cacheDiscountMissing: Boolean = false,
    val remoteModelId: String = modelId,
    val providerId: String? = null,
    val providerName: String? = null,
    val isDeletedProvider: Boolean = false,
    val pricing: ModelPricing? = null,
    val pricingSource: ModelPricingSource? = null,
    val hasCustomPricing: Boolean = false,
)

enum class TokenStatsErrorCode { LOAD_FAILED, CLEAR_FAILED }
enum class TokenStatsOperation { LOADING, READY, CLEARING }

data class TokenStatsState(
    val globalInput: Long = 0,
    val globalOutput: Long = 0,
    val globalCostUSD: Double = 0.0,
    val globalHasEstimated: Boolean = false,
    /** 主模型输入缓存汇总。 */
    val globalCache: CacheUsageAggregate = CacheUsageAggregate(),
    val globalCacheDiscountMissing: Boolean = false,
    val modelBreakdown: List<ModelCostInfo> = emptyList(),
    val mediaUsage: List<com.promenar.infinity.data.mediagen.queue.MediaUsageSummary> = emptyList(),
    val mediaUsageUnavailable: Boolean = false,
    val topSessions: List<SessionTokenUsage> = emptyList(),
    val dailyTrend: List<DailyTokenStats> = emptyList(),
    val categoryBreakdown: List<CategoryTokenStats> = emptyList(),
    val operation: TokenStatsOperation = TokenStatsOperation.READY,
    val error: TokenStatsErrorCode? = null,
    val showClearConfirm: Boolean = false,
    val providerBreakdown: List<ProviderUsageInfo> = emptyList(),
    val selectedProviderFilterId: String? = null,
)

class TokenUsageViewModel(
    private val tokenStatsRepository: ITokenStatsRepository,
    private val mediaUsageRepository: com.promenar.infinity.data.mediagen.queue.MediaUsageRepository? = null,
    private val providerManager: ProviderManager? = null,
    private val usageAggregator: (() -> UsageMonitorAggregator)? = null,
) : ViewModel() {
    @Suppress("UNUSED_PARAMETER")
    constructor(
        application: LegacyApplication,
        tokenStatsRepository: ITokenStatsRepository,
        mediaUsageRepository: com.promenar.infinity.data.mediagen.queue.MediaUsageRepository? = null,
        providerManager: ProviderManager? = null,
    ) : this(tokenStatsRepository, mediaUsageRepository, providerManager)


    private val _state = MutableStateFlow(TokenStatsState())
    val state: StateFlow<TokenStatsState> = _state.asStateFlow()

    private var mediaUsageObserver: Job? = null
    private var lastUsageByModel: List<ModelTokenStats> = emptyList()
    private var usageTotals = UsageMonitorTotals()

    init { loadStats() }

    private fun observeMediaUsage() {
        val repository = mediaUsageRepository ?: return
        if (mediaUsageObserver?.isActive == true) return
        mediaUsageObserver = viewModelScope.launch {
            try {
                repository.observeSummary().collect { rows ->
                    _state.value = _state.value.copy(mediaUsage = rows, mediaUsageUnavailable = false)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                InfinityLogger.log("$TAG.mediaUsage type=${error.javaClass.simpleName}")
                _state.value = _state.value.copy(mediaUsageUnavailable = true)
            }
        }
    }

    fun retryMediaUsage() { observeMediaUsage() }

    fun loadStats() {
        observeMediaUsage()
        if (_state.value.operation != TokenStatsOperation.READY) return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                operation = TokenStatsOperation.LOADING,
                error = null,
            )
            try {
                val totalUsage = tokenStatsRepository.getTotalUsage()
                val byModel = tokenStatsRepository.getUsageByModel()
                val topSessions = tokenStatsRepository.getTopSessions(10)
                val dailyTrend = tokenStatsRepository.getDailyTrend(7)
                val categories = tokenStatsRepository.getUsageByCategory()

                _state.value = updatePricing(_state.value.copy(
                    globalInput = totalUsage.inputTokens,
                    globalOutput = totalUsage.outputTokens,
                    globalHasEstimated = totalUsage.estimated,
                    globalCache = totalUsage.cache,
                    topSessions = topSessions,
                    dailyTrend = dailyTrend,
                    categoryBreakdown = categories,
                    operation = TokenStatsOperation.READY,
                ), byModel)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                InfinityLogger.logError("$TAG.loadStats", e)
                _state.value = _state.value.copy(
                    operation = TokenStatsOperation.READY,
                    error = TokenStatsErrorCode.LOAD_FAILED,
                )
            }
        }
    }

    private fun updatePricing(current: TokenStatsState, byModel: List<ModelTokenStats>): TokenStatsState {
        val manager = providerManager
        val aggregator = usageAggregator?.invoke() ?: UsageMonitorAggregator(
            models = manager?.providerModels?.value.orEmpty(),
            providers = manager?.providers?.value.orEmpty(),
            unsupportedProviders = manager?.unsupportedProviders?.value.orEmpty(),
            customPricings = manager?.allCustomModelPricings().orEmpty(),
        )
        val totals = aggregator.aggregate(byModel)
        lastUsageByModel = byModel
        usageTotals = totals
        val filter = current.selectedProviderFilterId?.takeIf { id -> totals.providers.any { it.providerId == id } }
        return current.copy(
            globalCostUSD = totals.providers.sumOf { it.costUSD },
            globalCacheDiscountMissing = totals.providers.any { it.cacheDiscountMissing },
            modelBreakdown = totals.modelsFor(filter),
            providerBreakdown = totals.providers,
            selectedProviderFilterId = filter,
        )
    }

    fun selectProviderFilter(providerId: String?) {
        val current = _state.value
        val filter = providerId?.takeIf { id ->
            id != current.selectedProviderFilterId && usageTotals.providers.any { it.providerId == id }
        }
        _state.value = current.copy(selectedProviderFilterId = filter, modelBreakdown = usageTotals.modelsFor(filter))
    }

    fun saveCustomModelPricing(modelId: String, pricing: ModelPricing?) {
        val manager = providerManager ?: return
        manager.setCustomModelPricing(modelId, pricing)
        _state.value = updatePricing(_state.value, lastUsageByModel)
    }

    fun showClearConfirm() {
        _state.value = _state.value.copy(showClearConfirm = true)
    }

    fun dismissClearConfirm() {
        _state.value = _state.value.copy(showClearConfirm = false)
    }

    fun clearStats() {
        if (_state.value.operation != TokenStatsOperation.READY) return
        viewModelScope.launch {
            _state.value = _state.value.copy(
                operation = TokenStatsOperation.CLEARING,
                error = null,
                showClearConfirm = false,
            )
            try {
                tokenStatsRepository.resetStats()
                lastUsageByModel = emptyList()
                usageTotals = UsageMonitorTotals()
                _state.value = TokenStatsState(operation = TokenStatsOperation.READY, mediaUsage = _state.value.mediaUsage, mediaUsageUnavailable = _state.value.mediaUsageUnavailable)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                InfinityLogger.logError("$TAG.clearStats", e)
                _state.value = _state.value.copy(
                    operation = TokenStatsOperation.READY,
                    error = TokenStatsErrorCode.CLEAR_FAILED,
                )
            }
        }
    }

    companion object {
        private const val TAG = "TokenUsageVM"

        fun factory(application: LegacyApplication): ViewModelProvider.Factory =
            legacyTokenUsageFactory(application)
    }
}
