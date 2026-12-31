package com.promenar.infinity.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformRuntimeMemoryTest {
    @Test fun `驻留内存只读当前进程 VmRSS 的 KiB 数值`() {
        assertEquals(32_768L, parseVmRssBytes("VmRSS:\t  32 kB"))
        assertEquals(9_216_000_000L, parseVmRssBytes("VmRSS: 9000000 kB"))
        for (line in listOf("VmSize:   1 kB", "RssAnon: 1 kB", "VmRSS: 2 MB", "VmRSS: -1 kB",
            "VmRSS: 9223372036854775807 kB", "VmRSS:  kB", "VmRSS: 1")) {
            assertNull(parseVmRssBytes(line))
        }
    }

    @Test fun `没有上下文时只呈现可读数据且不猜测系统压力`() {
        val memory = readRuntimeMemory()
        assertTrue(memory.heapCommittedBytes > 0)
        assertTrue(memory.heapUsedBytes in 0..memory.heapCommittedBytes)
        assertNull(memory.pressure)
    }

    @Test fun `只有真正的前台压力等级会触发警示`() {
        assertEquals(MemoryPressure.WARNING, trimPressure(10))
        assertEquals(MemoryPressure.CRITICAL, trimPressure(15))
        for (level in listOf(0, 20, 40, 60, 80, 123)) assertNull(trimPressure(level))
    }
}
