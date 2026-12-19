package com.promenar.infinity.utils

import java.io.ByteArrayOutputStream
import java.io.PrintStream
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InfinityLoggerBackendTest {
    @AfterEach
    fun tearDown() = InfinityLogger.resetForTesting()

    @Test
    fun `已安装后端接收全部调用`() {
        val events = mutableListOf<String>()
        val backend = object : InfinityLogBackend {
            override fun diagnostic(event: String, fields: Map<String, Any?>) { events += "d:$event:${fields.size}" }
            override fun log(message: String) { events += "l:$message" }
            override fun logError(tag: String, throwable: Throwable) { events += "e:$tag:${throwable.javaClass.simpleName}" }
        }
        InfinityLogger.install(backend)

        InfinityLogger.diagnostic("probe.ready")
        InfinityLogger.diagnostic("probe.fields", mapOf("count" to 1))
        InfinityLogger.log("hello")
        InfinityLogger.logError("tag", IllegalStateException("boom"))

        assertSame(backend, InfinityLogger.currentBackend)
        assertEquals(listOf("d:probe.ready:0", "d:probe.fields:1", "l:hello", "e:tag:IllegalStateException"), events)
    }

    @Test
    fun `默认后端只输出标签与异常类型且不泄露消息`() {
        assertSame(PlatformDefaultLogBackend, InfinityLogger.currentBackend)
        val captured = ByteArrayOutputStream()
        val original = System.err
        System.setErr(PrintStream(captured, true, Charsets.UTF_8))
        try {
            InfinityLogger.log("Bearer fixture-bearer")
            InfinityLogger.diagnostic("probe", mapOf("apiKey" to "fixture-api-key"))
            InfinityLogger.logError("startup\nstep", IllegalArgumentException("sk-fixture-secret"))
        } finally {
            System.setErr(original)
        }
        val output = captured.toString(Charsets.UTF_8)
        assertTrue(output.contains("startupstep: IllegalArgumentException"))
        assertFalse(output.contains("sk-fixture-secret"))
        assertFalse(output.contains("fixture-bearer"))
        assertFalse(output.contains("fixture-api-key"))
    }
}
