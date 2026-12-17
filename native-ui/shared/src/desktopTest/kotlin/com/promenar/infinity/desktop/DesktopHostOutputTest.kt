package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.DesktopCommandAccess
import com.promenar.infinity.data.exec.desktopCommandTerminalText
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.tool.ToolOutputStream
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopHostOutputTest {
    @TempDir lateinit var temporary: Path

    // 所有标记均为普通测试文本，不包含有效凭据。
    private val sample = "before\n-----BEGIN OPENSSH PRIVATE KEY-----\nfixture-body\n-----END OPENSSH PRIVATE KEY-----\n" +
        "API_TOKEN=fixture-value\nok 1234567890123456789012345678901234567890\n"

    private fun sanitized(value: String) {
        assertFalse(value.contains("fixture-"))
        assertFalse(value.contains("PRIVATE KEY"))
    }

    @Test
    fun `跨块输出隔离标准流与错误流并保留普通标识符`() {
        val filter = desktopHostOutput(null, terminal = false)
        val stdout = ToolOutputStream.STDOUT
        val stderr = ToolOutputStream.STDERR
        val text = buildString {
            append(filter.accept(stdout, "-----BEGIN OPEN\u001B[31mSSH PRIVATE KEY-----\nfixture-colored\n-----END OPENSSH PRIVATE KEY-----\n"))
            append(filter.accept(stdout, "x".repeat(65_526) + "-----BEGIN RSA PRIVATE KEY-----\nfixture-split\n-----END RSA PRIVATE KEY-----\n"))
            append(filter.accept(stdout, "x".repeat(65_397) + " password=fixture-cross" + "x".repeat(200) + "\n"))
            append(filter.accept(stdout, "-----BEGIN RSA PRIVATE KEY-----\n" + "x".repeat(65_526) + "-----END RSA PRIVATE KEY-----\n"))
            sample.forEach { append(filter.accept(stdout, it.toString())) }
            append(filter.accept(stdout, "-----BEGIN RSA PRIVATE KEY-----\nfixture-hidden"))
            append(filter.finish(stdout))
        }
        sanitized(text)
        assertTrue("before" in text && "1234567890123456789012345678901234567890" in text)
        assertTrue("normal" in filter.accept(stderr, "normal\n"))
    }

    @Test
    fun `终端控制序列拼接标记和未完成行均在快照前过滤`() {
        val terminal = desktopCommandTerminalText(32_000, desktopHostOutput(null, terminal = true))
        val longLine = "-----BEGIN OPENSSH PRIVATE KEY-----" + "x".repeat(8_192)
        sanitized(terminal.accept(longLine + "fixture-body", null))
        sanitized(terminal.snapshot().stdout)
        sanitized(terminal.accept("\n-----END OPENSSH PRIVATE KEY-----\n", null))
        for (chunk in listOf("-----BEGIN OPEN\u001B[31mSSH PRIVATE KEY-----\n", "fixture-body", "\n-----END OPENSSH PRIVATE KEY-----\n", "password=fixture-value")) {
            sanitized(terminal.accept(chunk, null))
            sanitized(terminal.snapshot().stdout)
        }
        sanitized(terminal.finish())
        sanitized(terminal.snapshot().stdout)
    }

    @Test
    fun `没有换行时仍可等待就绪提示`() {
        val events = StringBuilder()
        val filter = desktopHostOutput(null, terminal = false) { _, preview -> events.append(preview) }
        filter.accept(ToolOutputStream.STDOUT, "ready>")
        assertTrue("ready>" in events)
        events.clear()
        filter.accept(ToolOutputStream.STDOUT, "x")
        filter.accept(ToolOutputStream.STDOUT, "\n")
        filter.finish(ToolOutputStream.STDOUT)
        assertTrue(events.toString() == "x\n")
        filter.accept(ToolOutputStream.STDERR, "password=fixture-value")
        sanitized(events.toString())
        val delta = HostOutputChanges()
        delta.next("", "ready> old")
        assertFalse("ready>" in delta.next("", "ready> [omitted]"))
        assertTrue("next" in delta.next("ready> [omitted]\nnext\n", ""))
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `管道和终端进入后台日志与实时输出前遮蔽凭据`() = runBlocking<Unit> {
        val root = temporary.toFile()
        val paths = DesktopAppPaths.fromBaseDir(root.resolve("data")).apply { ensureCreated() }
        val runner = DesktopS2CommandExecutor(MacSeatbeltExecutor(root), paths, userHome = root,
            pathResolver = { "/usr/bin:/bin" }, commandAccessMode = { ExecutionMode.FULL_ACCESS },
            hostSshEnvironment = { emptyMap() })
        root.resolve("sample").writeText(sample)
        withContext(DesktopCommandAccess("session", "shell_exec", ExecutionMode.FULL_ACCESS, false)) {
            for (tty in listOf(true, false)) {
                val log = root.resolve("job-$tty.log")
                val control = BuiltinCommandControl()
                val live = StringBuffer()
                control.outputEvents = { _, text -> live.append(text) }
                val command = if (tty) "cat sample" else
                    "cat sample; printf '%s\\n' '-----BEGIN PRIVATE KEY-----' 'fixture-hidden'; printf 'diagnostic' >&2"
                val output = runner.runBackground(
                    BuiltinCommandRequest(listOf("/bin/zsh", "-f", "-c", command), root, emptyMap(),
                        timeoutSeconds = 5, terminal = tty, desktopSandboxMode = "auto", desktopCommandSessionId = "session"),
                    control, log, root.resolve("job.pid"), {}, { _, text -> live.append(text) }, { live.append(it) },
                )
                if (!tty) assertTrue(output.stderr == "diagnostic")
                for (text in listOf(output.stdout, Files.readString(log.toPath()), live.toString())) {
                    assertTrue("before" in text && "ok" in text)
                    sanitized(text)
                }
            }
        }
    }
}
