package com.promenar.infinity.domain.runtime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class PlatformRuntimeMemoryDesktopTest {
    @Test fun `内核压力等级不映射未知值`() {
        assertEquals(MemoryPressure.NORMAL, dispatchPressure(1))
        assertEquals(MemoryPressure.WARNING, dispatchPressure(2))
        assertEquals(MemoryPressure.CRITICAL, dispatchPressure(4))
        for (level in listOf(0, 3, 8, -1)) assertNull(dispatchPressure(level))
    }

    @Test fun `在支持的 Mac 上读取本进程原生驻留内存`() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac") &&
            System.getProperty("os.arch") in setOf("arm64", "aarch64"))
        val memory = readRuntimeMemory()
        assertTrue(memory.heapUsedBytes in 0..memory.heapCommittedBytes)
        assertTrue((memory.rssBytes ?: 0L) > 0L)
    }
}
