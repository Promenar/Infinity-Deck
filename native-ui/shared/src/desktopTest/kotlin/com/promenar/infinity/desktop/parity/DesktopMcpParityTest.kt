package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.remote.mcp.DesktopStdioMcpSession
import java.io.File
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopMcpParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `已握手的 stdio MCP 在服务端停止回包时按请求超时返回`() = runBlocking<Unit> {
        val script = directory.resolve("silent-mcp.sh").apply {
            writeText(
                """
                IFS= read -r init || exit 0
                printf '%s\n' '{"jsonrpc":"2.0","id":1,"result":{}}'
                IFS= read -r notice || exit 0
                IFS= read -r probe || exit 0
                printf '{"jsonrpc":"2.0","id":2,"result":{"pid":%s}}\n' "$$"
                IFS= read -r ignored || exit 0
                IFS= read -r teardown || exit 0
                """.trimIndent(),
            )
        }
        val session = DesktopStdioMcpSession("/bin/sh \"${script.canonicalPath}\"", requestTimeoutMs = 2_000)
        val params = JsonObject(emptyMap())
        var child: ProcessHandle? = null
        try {
            val probe = session.request("fixture/probe", params)
            child = ProcessHandle.of(probe.jsonObject.getValue("pid").jsonPrimitive.long).orElseThrow()
            val request = async { runCatching { session.request("fixture/silent", params) } }
            val finished = withTimeoutOrNull(6_000) {
                request.join()
                true
            }
            // 在目标仍沉默时先断言，确保回收子进程不能替代应用自己的请求超时。
            assertNotNull(finished, "stdio 请求超时后仍在等待管道输入")
            assertTrue(request.await().isFailure, "无响应请求应以失败返回")
        } finally {
            child?.destroyForcibly()
            session.close()
        }
    }
}
