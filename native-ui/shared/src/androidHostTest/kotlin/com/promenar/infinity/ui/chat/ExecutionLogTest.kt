package com.promenar.infinity.ui.chat

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.ToolCall
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ExecutionLogTest {
    private fun project(
        content: String,
        args: String = """{"command":"run"}""",
        tool: String = "shell_exec",
        mode: ExecutionProjectionMode = ExecutionProjectionMode.FULL,
    ): ExecutionRecord {
        val call = ToolCall("c", tool, args)
        val owner = Message("a", MessageRole.ASSISTANT, "", toolCalls = listOf(call), createdAt = 1)
        val result = Message("r", MessageRole.TOOL, content, parentMessageId = "a", name = tool, toolCallId = "c", createdAt = 2)
        return projectExecutions(listOf(owner, result), emptyList(), emptyList(), false, mode = mode).single()
    }

    @Test fun `分流保留全局行号空行和缩进 同行多次命中只定位一次`() = runBlocking {
        val row = project("""{"exit_code":1,"stdout":"one\r\n\r\n foo Foo\n","stderr":"info\nAssertionError: FOO\n"}""")
        val log = ExecutionLog(row)
        assertThat(log.lines).containsExactly("one", "", " foo Foo", "info", "AssertionError: FOO").inOrder()
        assertThat(log.range(LogStream.OUT)).isEqualTo(0..2)
        assertThat(log.range(LogStream.ERR)).isEqualTo(3..4)
        assertThat(log.error).isEqualTo(4)
        assertThat(log.find(LogStream.ALL, "foo").toList()).containsExactly(2, 4).inOrder()
        assertThat(log.find(LogStream.ERR, "Foo").toList()).containsExactly(4)
        assertThat(log.find(LogStream.OUT, ".*")).isEmpty()
    }

    @Test fun `失败无诊断与正常输出不虚构错误 仅错误流也不填充标准输出`() {
        val log = ExecutionLog(project("""{"exit_code":1,"stderr":"warning: X","stderr_truncated":true}"""))
        assertThat(log.error).isNull()
        assertThat(log.range(LogStream.OUT).isEmpty()).isTrue()
        assertThat(log.range(LogStream.ERR)).isEqualTo(0..0)
        assertThat(log.truncated).isTrue()
        assertThat(ExecutionLog(project("""{"exit_code":0,"stderr":"error: example"}""")).error).isNull()
        assertThat(ExecutionLog(project("""{"exit_code":1,"stdout":"fatal: failure"}""")).error).isEqualTo(0)
    }

    @Test fun `日志仅沿用脱敏投影 摘要和隐私输出没有第二入口`() {
        val json = """{"exit_code":0,"stdout":"TOKEN=sensitiveFixture","stderr":"ok"}"""
        val clean = project(json)
        assertThat(ExecutionLog(clean).lines.joinToString()).doesNotContain("sensitiveFixture")
        assertThat(project(json, mode = ExecutionProjectionMode.SUMMARY).logInfo).isNull()
        val hidden = project(json, """{"command":"run","capture_secret":{}}""")
        assertThat(hidden.output).isNull()
        assertThat(hidden.logInfo).isNull()
        assertThat(project("""{"stdout":"${"x".repeat(65536)}"}""").logInfo).isNull()
    }

    @Test fun `源码候选要求明确相对路径和正行号 不跨主机或越界推测`() {
        fun target(text: String) = executionSourceLocation(text)
        assertThat(target("src/ui/Pane.tsx:3:13: error")).isEqualTo(ExecutionSourceLocation("src/ui/Pane.tsx", 3))
        assertThat(target("at frame(./src/阅读.kt:42)")).isEqualTo(ExecutionSourceLocation("src/阅读.kt", 42))
        for (line in listOf("../a.kt:1", "src/../a.kt:1", "/src/a.kt:1", "https://repo/a.kt:1", "a.kt:0",
            "a.kt:9999999999", "a.kt:3ab", "14:30:00", "C:\\src\\a.kt:1")) {
            assertThat(target(line)).isNull()
        }
        val content = """{"stdout":"src/ui/Pane.tsx:3:13: error"}"""
        assertThat(ExecutionLog(project(content, tool = "ssh_exec")).source(0)).isNull()
        assertThat(ExecutionLog(project(content, args = """{"command":"run","cwd":"app"}""")).source(0))
            .isEqualTo(ExecutionSourceLocation("app/src/ui/Pane.tsx", 3))
    }

    @Test fun priorWorkspaceCannotResolveAgainstNewRoot() {
        val call = ToolCall("c", "shell_exec", """{"command":"run"}""")
        val owner = Message("a", MessageRole.ASSISTANT, "", toolCalls = listOf(call), createdAt = 1)
        val result = Message("r", MessageRole.TOOL, """{"stdout":"src/test.kt:9"}""",
            parentMessageId = "a", name = "shell_exec", toolCallId = "c", createdAt = 2)
        val switch = com.promenar.infinity.data.workspace.WorkspaceSwitchNotice.create("切换",3)
        val record = projectExecutions(listOf(owner,result,switch), emptyList(),emptyList(),false).single()
        assertThat(record.output).isEqualTo("src/test.kt:9")
        assertThat(ExecutionLog(record).source(0)).isNull()
    }

    @Test fun hiddenLogPathsAreNotRead() {
        assertThat(executionSourceLocation(".env:1")).isNull()
        assertThat(executionSourceLocation("a/.git/config:2")).isNull()
    }
}
