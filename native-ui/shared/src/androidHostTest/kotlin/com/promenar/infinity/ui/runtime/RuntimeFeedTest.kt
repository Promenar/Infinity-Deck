package com.promenar.infinity.ui.runtime

import org.junit.Assert.*
import org.junit.Test
import com.promenar.infinity.domain.generation.*

class RuntimeFeedTest {
    @Test fun gapsResetsAndEmptySeconds() {
        val s = MetricWindow()
        assertNull(s.push(80, 100).last())
        assertEquals(25f, s.push(130, 2100).last()!!, .01f)
        assertNull(s.push(0, 3100).last())
        assertEquals(0f, s.push(0, 4100).last()!!, .01f)
        assertNull(s.push(100, 12000).last())
        repeat(64) { s.push(it.toLong(), 13000L + it * 1000) }
        assertEquals(30, s.points.size)
        assertTrue(s.points.all { it == 1f })
    }

    @Test fun perRequestCountersAndUnknownDenominator() {
        assertNull(fraction(1,0))
        assertNull(fraction(-1,500))
        assertEquals(1f, fraction(105, 100)!!, .01f)
        assertEquals(.5f, fraction(8,16)!!, .01f)
        val t = GenerationTaskSnapshot("t","s","a",GenerationPhase.WAITING_INPUT,0,0)
        assertEquals(RuntimePhase.APPROVAL, t.phaseForCenter())
        assertEquals(RuntimePhase.FAILED,t.copy(phase=GenerationPhase.PERSISTENCE_FAILED).phaseForCenter())
        assertEquals(RuntimePhase.DONE,t.copy(phase=GenerationPhase.COMPLETED).phaseForCenter())
        assertEquals(RuntimePhase.WAITING,t.copy(phase=GenerationPhase.QUEUED).phaseForCenter())
    }
}
