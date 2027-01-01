package com.promenar.infinity.startup.diagnostics

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Test

class ExecutionSamplesTest {
    @Test fun onlyFixedMetricsCanLeaveDevice() {
        val meta = """D67{"imports":{"numpy":true},"unknown":"do-not-copy"}"""
        val row = """D67[[7140,5],[1921,6],[1,7],[338350,1],[[10,55],2],[5000.5,4],["flac,48000,1.000000",60],["FileNotFoundError",2],["FileNotFoundError",2],[42,0.5],[3,7]]"""
        val output = listOf(meta, row, row, row).joinToString("\r\n")
        val fields = checkNotNull(checkedSamples(output))
        assertThat(fields["filesMs0"]?.jsonPrimitive?.double).isEqualTo(5.0)
        assertThat(fields["import_numpy"]?.jsonPrimitive?.int).isEqualTo(1)
        assertThat(fields.keys).containsNoneOf("requiredFailure", "npmMs1", "ccMs2")
        assertThat(fields.toString()).doesNotContain("do-not-copy")
        assertThat(checkedSamples(output.replace("[1,7]", "[\"ChildProcessError139\",7]"))?.keys).contains("requiredFailure")
        val installed = output.replace("D67{", """D67{"bin":{"npm":true,"node":true},"bridge":true,"hostGit":true,"hostRg":true,"hostFfmpeg":true,"tty":true,""")
        assertThat(checkedSamples(installed)?.keys).contains("requiredFailure")
        assertThat(checkedSamples(output.dropLast(3))).isNull()
        assertThat(checkedSamples(output.replace("7140,5", "7140,-1"))).isNull()
    }

    @Test fun developerAndBridgeSwitchesApplyToDebugAndRelease() = runTest {
        for (debug in listOf(true, false)) {
            var calls = 0
            var dev = false
            var adb = false
            val dump = DiagnosticDump(debug, { dev }, { adb }, { null }, benchmark = { calls++; "handled" })
            val args = arrayOf("--bench", "arm", "a".repeat(32))
            assertThat(dump.lines(args).single()).contains("developer_mode_disabled")
            dev = true
            assertThat(dump.lines(args).single()).contains("adb_bridge_disabled")
            adb = true
            assertThat(dump.lines(args).single()).isEqualTo("handled")
            assertThat(calls).isEqualTo(1)
        }
    }
}
