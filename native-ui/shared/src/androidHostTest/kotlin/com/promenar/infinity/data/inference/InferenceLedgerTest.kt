package com.promenar.infinity.data.inference

import com.promenar.infinity.data.remote.protocol.ProtocolUsage
import com.promenar.infinity.data.remote.protocol.ProtocolUsageParsers
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId

class InferenceLedgerTest {
    private var now = 52_320_000L
    private val ledger = InferenceLedger(capacity = 3, wall = { now }, monotonic = { now })

    @Test fun followNewestLiveThenMostRecentlyFinishedAndPreserveManualLock() {
        val a = ledger.start("m", local = true)
        val b = ledger.start("m", local = false)
        val c = ledger.start("m", local = false)
        assertEquals(c.id, ledger.snapshot().selected(null)?.id)
        c.route("mihomo")
        c.finish(InferenceStatus.TIMEOUT)
        assertEquals(b.id, ledger.snapshot().selected(null)?.id)
        assertEquals(c.id, ledger.snapshot().selected(c.id)?.id)
        b.finish()
        a.finish(InferenceStatus.CANCELLED)
        a.finish()
        assertEquals(a.id, ledger.snapshot().selected(null)?.id)
        assertEquals(InferenceStatus.CANCELLED, ledger.snapshot().history.first().status)
        assertTrue(ledger.latestCloud()!!.timeout)
        assertEquals("mihomo", ledger.latestCloud()?.route)
        ledger.start("next", false).finish()
        assertEquals(3, ledger.snapshot().history.size)
        assertTrue(ledger.snapshot().truncated)
        assertNotEquals(c.id, ledger.snapshot().selected(c.id)?.id)
    }

    @Test fun fullSeriesWeightedIndependentlyFromGraphAndWithoutPerChunkEvents() {
        val a = ledger.start("a", false)
        a.first(150)
        val initial = ledger.changes.value
        repeat(41) {
            a.characters(2)
            now += 1000
        }
        assertEquals(initial, ledger.changes.value)
        a.finish()
        val b = ledger.start("b", false)
        b.characters(44)
        now += 1000
        b.finish()
        val rows = ledger.snapshot().history
        assertEquals(List(30) { 2f }, rows.last().trace)
        assertEquals(150L, rows.last().firstMs)
        assertEquals(3.0, InferenceTotals(rows).cloudRate!!, 0.0001)
        assertNull(InferenceTotals(rows).deviceRate)
    }

    @Test fun localUsesActualCountsAndFinalOnlyUsageCannotBeTurnedIntoATrace() {
        val a = ledger.start("local", true)
        a.tokens(123, 0)
        a.tokens(123, 5)
        now += 1000
        assertEquals(5f, ledger.snapshot().active.single().trace.last())
        a.tokens(123, 7)
        now += 1000
        a.finish()
        val b = ledger.start("other", true)
        now += 4000
        b.tokens(15, 100, measured = false)
        b.finish()
        val rows = ledger.snapshot().history
        assertTrue(rows.first().trace.all { it == null })
        assertEquals(138L, InferenceTotals(rows).input)
        assertEquals(107L, InferenceTotals(rows).output)
        assertEquals(3.5, InferenceTotals(rows).deviceRate!!, .0001)
    }

    @Test fun totalsUseReportedFieldsZeroAndInvalidCountersStayDistinct() {
        fun usage(value: String) = ProtocolUsageParsers.openAiChat(Json.parseToJsonElement(value).jsonObject)
        val rows = listOf(
            usage("""{"prompt_tokens":100,"completion_tokens":0,"cached_tokens":100}"""),
            ProtocolUsage(900, 12, cacheReadInput = 0, cacheWriteInput = 300),
            ProtocolUsage(200, 3, cacheReadInput = 201),
            usage("""{"prompt_tokens":300}"""),
            ProtocolUsage(),
        ).mapIndexed { i, u ->
            InferenceCall(i.toLong(), "model", false, now, input = u.input.takeIf { u.inputReported },
                output = u.output.takeIf { u.outputReported }, cacheRead = u.cacheReadInput, cacheWrite = u.cacheWriteInput)
        }
        val full = InferenceTotals(rows)
        assertEquals(3, full.known)
        assertEquals(2L, full.cache.reportedRequests)
        assertEquals(.1, full.cache.hitRate!!, .0001)
        assertEquals(300L, full.write)
        assertEquals(0, rows.first().output)
        assertNull(rows[3].output)
        assertNull(InferenceTotals(rows.takeLast(1)).input)
        assertNull(InferenceTotals(rows.takeLast(1)).write)
        val combined = InferenceTotals(rows.take(2), InferenceTotals(rows.drop(2)))
        assertEquals(full.cache, combined.cache)
        assertEquals(full.output, combined.output)
    }

    @Test fun timeWindowsUseInclusiveRequestStartAndLocalMidnight() {
        val zone = ZoneId.of("UTC")
        val rows = listOf(-1, 0, 900, 901, 3600, 3601, 52320, 52321).map {
            InferenceCall(it.toLong(), "m", false, now - it * 1000L)
        }
        assertEquals(listOf(2, 4, 6), (1..3).map { period ->
            val range = inferenceWindow(period, now, zone)
            rows.count { it.startedAt in range }
        })
        assertEquals(0, rows.count { it.startedAt in inferenceWindow(0, now, zone) })
    }
}
