package com.promenar.infinity.startup.diagnostics

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import kotlinx.serialization.json.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ExecutionBenchTest {
    private val token = "a".repeat(32)
    private val id = "b".repeat(32)
    private val start = listOf("start", token, id, "builtin", "git")
    private fun String.state() = Json.parseToJsonElement(this).jsonObject.getValue("state").jsonPrimitive.content

    @Test fun restrictedAndIdempotent() = runTest {
        var enabled = false
        var calls = 0
        val bridge = ExecutionBench(this, { enabled }, { testScheduler.currentTime }) { _, _ ->
            calls++
            buildJsonObject { put("gitOk", 1) }
        }
        val arm = listOf("arm", token)
        assertThat(bridge.handle(arm).state()).isEqualTo("error")
        enabled = true
        assertThat(bridge.handle(start).state()).isEqualTo("error")
        assertThat(bridge.handle(arm).state()).isEqualTo("armed")
        for (bad in listOf(start + "path", start.dropLast(1) + "../git", start.map { if (it == id) "x" else it },
            start.map { if (it == "builtin") "remote" else it }, listOf("exec", token, "command"))) {
            assertThat(bridge.handle(bad).state()).isEqualTo("error")
        }
        repeat(2) { assertThat(bridge.handle(start).state()).isEqualTo("running") }
        assertThat(bridge.handle(start.map { if (it == id) token else it }).state()).isEqualTo("error")
        runCurrent()
        assertThat(bridge.handle(start).state()).isEqualTo("done")
        assertThat(bridge.handle(start.dropLast(1) + "standard").state()).isEqualTo("error")
        assertThat(bridge.handle(listOf("status", id, id)).state()).isEqualTo("error")
        assertThat(bridge.handle(listOf("close", token)).state()).isEqualTo("closed")
        assertThat(bridge.handle(start).state()).isEqualTo("error")
        assertThat(calls).isEqualTo(1)
    }

    @Test fun expiryAndCancellation() = runTest {
        var clock = 0L
        var cancelled = 0
        val bridge = ExecutionBench(this, { true }, { clock }) { _, _ ->
            try { awaitCancellation() } finally { cancelled++ }
        }
        val arm = listOf("arm", token)
        bridge.handle(arm)
        bridge.handle(start)
        runCurrent()
        bridge.handle(listOf("cancel",token,id))
        runCurrent()
        assertThat(bridge.handle(listOf("status",token,id)).state()).isEqualTo("cancelled")
        assertThat(cancelled).isEqualTo(1)
        clock = 3_600_000
        assertThat(bridge.handle(start).state()).isEqualTo("error")
    }

    @Test fun rapidToggleCannotRestoreLease() = runTest {
        val bridge = ExecutionBench(this, { true }, { 0L }) { _, _ -> awaitCancellation() }
        bridge.handle(listOf("arm", token))
        bridge.handle(start)
        runCurrent()
        bridge.revoke()
        runCurrent()
        assertThat(bridge.handle(start).state()).isEqualTo("error")
        assertThat(bridge.handle(listOf("arm", "d".repeat(32))).state()).isEqualTo("armed")
    }

    @Test fun neverReturnsExceptionText() = runTest {
        val bridge = ExecutionBench(this, { true }, { 0L }) { _, _ -> error("private-output") }
        bridge.handle(listOf("arm",token))
        bridge.handle(start)
        runCurrent()
        val reply = bridge.handle(listOf("status", token, id))
        assertThat(reply.state()).isEqualTo("failed")
        assertThat(reply).doesNotContain("private-output")
        assertThat(reply).doesNotContain(token)
    }
}
