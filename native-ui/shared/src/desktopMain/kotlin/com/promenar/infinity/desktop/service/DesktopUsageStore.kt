package com.promenar.infinity.desktop.service

import com.promenar.infinity.data.model.findModelPricing
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.utils.AtomicFileOps
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class DesktopUsageRecord(
    val timestamp: Long, val providerId: String, val providerName: String,
    val modelId: String, val modelDisplayName: String, val inputTokens: Long,
    val outputTokens: Long, val cacheReadTokens: Long = 0,
    val estimatedCostUsd: Double? = null, val pricingSource: String = "暂无定价",
)
data class DesktopProviderUsageSummary(val providerId: String, val providerName: String, val modelCount: Int,
    val totalTokens: Long, val cacheHitRate: Double, val estimatedCostUsd: Double?)
data class DesktopModelUsageSummary(val providerId: String, val modelId: String, val modelDisplayName: String,
    val inputTokens: Long, val outputTokens: Long, val cacheReadTokens: Long, val cacheHitRate: Double,
    val estimatedCostUsd: Double?, val pricingSource: String)
data class DesktopUsageSnapshot(val records: List<DesktopUsageRecord> = emptyList(),
    val providerSummaries: List<DesktopProviderUsageSummary> = emptyList(),
    val modelSummaries: List<DesktopModelUsageSummary> = emptyList(), val providerIdFilter: String? = null)

class DesktopUsageStore internal constructor(paths: DesktopAppPaths, private val providers: DesktopProviderStore) : AutoCloseable {
    private val file = paths.dataDir.resolve("usage-records.json")
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var records = if (file.isFile) desktopJson.decodeFromString<List<DesktopUsageRecord>>(file.readText()).takeLast(2_000) else emptyList()
    private var filter: String? = null
    private val mutable = MutableStateFlow(aggregate())
    val snapshot: StateFlow<DesktopUsageSnapshot> = mutable.asStateFlow()

    init { scope.launch { providers.state.collect { mutex.withLock { mutable.value = aggregate() } } } }

    internal suspend fun record(provider: DesktopProviderDraft, model: DesktopModelEntry, input: Int, output: Int, cache: Int?) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val pricing = price(model)
            val inCount = input.coerceAtLeast(0).toLong()
            val outCount = output.coerceAtLeast(0).toLong()
            val cached = (cache ?: 0).toLong().coerceIn(0, inCount)
            val cost = pricing.first?.let { ((inCount - cached) * it.inputPerMillion + cached * (it.cacheReadPerMillion ?: it.inputPerMillion) + outCount * it.outputPerMillion) / 1_000_000 }
            val next = (records + DesktopUsageRecord(System.currentTimeMillis(), provider.id, provider.name, model.id,
                model.displayName, inCount, outCount, cached, cost, pricing.second)).takeLast(2_000)
            AtomicFileOps.writeTextAtomically(file, desktopJson.encodeToString(next))
            records = next
            mutable.value = aggregate()
        }
    }

    suspend fun filterByProvider(providerId: String?) = mutex.withLock { filter = providerId; mutable.value = aggregate() }
    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        mutex.withLock { AtomicFileOps.writeTextAtomically(file, "[]"); records = emptyList(); mutable.value = aggregate() }
    }

    private fun aggregate(): DesktopUsageSnapshot {
        val selected = records.filter { filter == null || it.providerId == filter }
        fun totalCost(rows: List<DesktopUsageRecord>): Double? = if (rows.all { it.estimatedCostUsd != null }) rows.sumOf { it.estimatedCostUsd ?: 0.0 } else null
        fun ratio(rows: List<DesktopUsageRecord>): Double = rows.sumOf { it.inputTokens }.let { if (it == 0L) 0.0 else rows.sumOf { row -> row.cacheReadTokens }.toDouble() / it }
        return DesktopUsageSnapshot(selected, selected.groupBy { it.providerId }.map { (id, rows) ->
            DesktopProviderUsageSummary(id, rows.last().providerName, rows.map { it.modelId }.distinct().size,
                rows.sumOf { it.inputTokens + it.outputTokens }, ratio(rows), totalCost(rows))
        }, selected.groupBy { it.providerId to it.modelId }.map { (key, rows) ->
            DesktopModelUsageSummary(key.first, key.second, rows.last().modelDisplayName, rows.sumOf { it.inputTokens },
                rows.sumOf { it.outputTokens }, rows.sumOf { it.cacheReadTokens }, ratio(rows), totalCost(rows), rows.last().pricingSource)
        }, filter)
    }

    private fun price(model: DesktopModelEntry): Pair<DesktopModelPricing?, String> {
        model.customPricing?.let { return it to "自定义" }
        return findModelPricing(model.remoteId)?.let { DesktopModelPricing(it.inputPerMillion, it.outputPerMillion, it.cacheReadPerMillion) to "内置参考" }
            ?: (null to "暂无定价")
    }
    override fun close() { scope.cancel() }
}
