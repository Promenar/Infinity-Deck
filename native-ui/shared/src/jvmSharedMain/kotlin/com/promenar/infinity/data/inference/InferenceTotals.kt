package com.promenar.infinity.data.inference

import com.promenar.infinity.domain.repository.CacheUsageAggregate
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToLong

internal fun inferenceWindow(period: Int, now: Long, zone: ZoneId = ZoneId.systemDefault()): LongRange {
    val start = when (period) {
        1 -> now - 900_000L
        2 -> now - 3_600_000L
        3 -> Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        else -> return LongRange.EMPTY
    }
    return start..now
}

/** 历史汇总只在窗口变动时重算。每秒仅合并在途调用，各端按有效采样秒加权。 */
internal class InferenceTotals(rows: List<InferenceCall>, previous: InferenceTotals? = null) {
    val calls: Int = (previous?.calls ?: 0) + rows.size
    val failed: Int = (previous?.failed ?: 0) + rows.count { it.failed }
    val cloud: Int = (previous?.cloud ?: 0) + rows.count { !it.local }
    val device get() = calls - cloud
    val known: Int = (previous?.known ?: 0) + rows.count { it.input != null && it.output != null }
    val input: Long? = addKnown(previous?.input, rows.mapNotNull { it.input })
    val output: Long? = addKnown(previous?.output, rows.mapNotNull { it.output })
    val write: Long? = addKnown(previous?.write, rows.mapNotNull { it.validWrite })
    private val firstSum: Long = (previous?.firstSum ?: 0L) + rows.sumOf { it.firstMs ?: 0L }
    private val firstCount: Int = (previous?.firstCount ?: 0) + rows.count { it.firstMs != null }
    val first = firstCount.takeIf { it > 0 }?.let { (firstSum.toDouble() / it).roundToLong() }
    private val remote: Samples = samples(previous?.remote, rows, local = false)
    private val local: Samples = samples(previous?.local, rows, local = true)
    val cloudRate get() = remote.average
    val deviceRate get() = local.average
    val cache: CacheUsageAggregate

    init {
        val saved = previous?.cache ?: CacheUsageAggregate()
        val reported = rows.filter { it.validRead != null }
        cache = CacheUsageAggregate(
            requests = saved.requests + rows.count { !it.local && it.input != null },
            reportedRequests = saved.reportedRequests + reported.size,
            reportedInputTokens = saved.reportedInputTokens + reported.sumOf { it.input!!.toLong() },
            cacheReadTokens = saved.cacheReadTokens + reported.sumOf { it.validRead!!.toLong() },
            cacheWriteTokens = write ?: 0L,
            anomalousRequests = saved.anomalousRequests + rows.count {
                !it.local && it.input != null && it.cacheRead != null && it.cacheRead > it.input
            },
        )
    }

    private fun addKnown(saved: Long?, fields: List<Int>): Long? =
        if (saved == null && fields.isEmpty()) null else (saved ?: 0L) + fields.sumOf { it.toLong() }

    private class Samples(val sum: Long, val count: Long) {
        val average get() = count.takeIf { it > 0 }?.let { sum.toDouble() / it }
    }

    private fun samples(previous: Samples?, rows: List<InferenceCall>, local: Boolean): Samples {
        var sum = previous?.sum ?: 0L
        var count = previous?.count ?: 0L
        for (row in rows) if (row.local == local) {
            sum += row.sampleSum
            count += row.sampleCount
        }
        return Samples(sum, count)
    }
}
