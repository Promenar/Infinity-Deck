package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.exec.DesktopCommandAccess
import com.promenar.infinity.data.exec.commandTerminalText
import com.promenar.infinity.data.exec.withDesktopCommandModeWrite
import com.promenar.infinity.data.jobs.BackgroundJobLocation
import com.promenar.infinity.data.secret.SecretCapture
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.desktop.service.DEFAULT_DESKTOP_CACHE_GROUP_IDS
import com.promenar.infinity.desktop.service.DesktopSettingsStore
import com.promenar.infinity.desktop.nativebridge.MacPtyBridge
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.tool.CommandTruncation
import com.promenar.infinity.domain.tool.CommandSafetyVerdict
import com.promenar.infinity.domain.tool.ToolExecutionPolicy
import com.promenar.infinity.domain.tool.ToolLiveOutputSink
import com.promenar.infinity.domain.tool.ToolOutputStream
import com.promenar.infinity.domain.tool.ToolRisk
import com.promenar.infinity.platform.defaultPlatformCapabilities
import com.promenar.infinity.ui.chat.ApprovalPreview
import com.promenar.infinity.ui.chat.manager.SystemPromptSections
import com.promenar.infinity.ui.chat.manager.skills.ShellExecSkill
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopPtyAndSandboxParityTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `头尾截断准确计数且跨块保留完整中文`() {
        val ascii = HeadTailBoundedBuffer(64)
        val value = "A".repeat(80) + "Z".repeat(80)
        ascii.append(value.toByteArray())
        val kept = ascii.snapshot()
        assertEquals(CommandTruncation.MIDDLE_REMOVED, kept.truncation)
        val omitted = Regex("已省略 (\\d+) 字节").find(kept.text)!!.groupValues[1].toInt()
        val head = kept.text.substringBefore('\n')
        val tail = kept.text.substringAfterLast('\n')
        assertEquals(value.take(head.length), head)
        assertEquals(value.takeLast(tail.length), tail)
        assertEquals(value.length - head.length - tail.length, omitted)
        assertEquals(64, kept.text.toByteArray().size)
        assertTrue(tail.length > head.length)

        val chinese = HeadTailBoundedBuffer(65)
        val bytes = ("甲🙂乙".repeat(80) + "收尾").toByteArray()
        bytes.forEach { chinese.append(byteArrayOf(it)) }
        val snapshot = chinese.snapshot()
        assertTrue(snapshot.text.startsWith("甲🙂乙"))
        assertTrue(snapshot.text.endsWith("收尾"))
        assertFalse('\uFFFD' in snapshot.text)
        assertTrue(snapshot.text.toByteArray().size <= 65)
        assertEquals(bytes.size.toLong(), chinese.totalBytes)

        val small = HeadTailBoundedBuffer(3)
        small.append("abcdef".toByteArray())
        assertEquals("abc", small.snapshot().text)
        assertEquals(CommandTruncation.TAIL_REMOVED, small.snapshot().truncation)
    }

    @Test
    fun `终端分块过滤控制序列并覆盖当前行`() {
        val text = commandTerminalText(64)
        text.accept("旧进度\r\u001b[", null)
        text.accept("32m新\u001b[K\u001b[0m\r\n\u001b]0;标题", null)
        text.accept("\u0007输入：\u001b[6n", null)
        assertEquals("新\n输入：", text.snapshot().stdout)
        assertEquals("输入：", text.finish())
        assertTrue(text.takeReplies().endsWith("R"))
        assertEquals("", text.takeReplies())
    }

    @Test
    fun `旧设置获得十一项缓存和保活默认值且可持久回读`() = runBlocking<Unit> {
        val paths = paths()
        paths.dataDir.resolve("desktop-settings.json").writeText("""{"workspaceRootPath":${JsonPrimitive(paths.workspacesDir.path)},"future":true}""")
        val store = DesktopSettingsStore(paths)
        val initial = store.state.value
        assertTrue(initial.keepRunningInBackground)
        assertTrue(initial.desktopNotificationsEnabled)
        assertFalse(initial.launchAtLogin)
        val home = directory("home")
        val expected = listOf(".cache", ".npm", ".pnpm-store", ".gradle", ".m2", ".cargo", "go/pkg", ".bun",
            "Library/Caches/Homebrew", "Library/Caches/pip", "Library/Caches/uv").map(home::resolve)
        assertEquals(11, DEFAULT_DESKTOP_CACHE_GROUP_IDS.size)
        assertEquals(DEFAULT_DESKTOP_CACHE_GROUP_IDS, initial.enabledCacheGroups)
        assertEquals(expected, initial.resolveWritableCachePaths(home))
        store.setKeepRunningInBackground(false)
        store.setDesktopNotificationsEnabled(false)
        store.setLaunchAtLogin(true)
        store.setCacheGroupEnabled("npm", false)
        val custom = home.resolve("自定义路径")
        for (invalid in listOf("", "relative", "/控制\n字符", "/控制\u0000字符")) {
            assertTrue(runCatching { store.addCustomWritablePath(invalid) }.exceptionOrNull() is IllegalArgumentException)
        }
        store.addCustomWritablePath(custom.path)
        store.addCustomWritablePath(home.resolve("./自定义路径").path)
        val reopened = DesktopSettingsStore(paths)
        assertFalse(reopened.state.value.keepRunningInBackground)
        assertFalse(reopened.state.value.desktopNotificationsEnabled)
        assertTrue(reopened.state.value.launchAtLogin)
        assertEquals(expected - home.resolve(".npm"), reopened.state.value.resolveWritableCachePaths(home))
        assertEquals(listOf(custom), reopened.state.value.resolveCustomAuthorizedPaths())
        reopened.removeCustomWritablePath(custom.path)
        assertTrue(DesktopSettingsStore(paths).state.value.resolveCustomAuthorizedPaths().isEmpty())
    }

    @Test
    fun `缓存在敏感目录拒绝之前而显式授权在拒绝之后`() {
        val home = directory("home")
        val workspace = directory("workspace")
        val temp = directory("scratch")
        val sensitive = home.resolve(".ssh").apply { mkdir() }
        val cache = home.resolve(".gradle").apply { mkdir() }
        fun profile(policy: MacExecutionPolicy, custom: List<File> = emptyList()) = MacSeatbeltProfileBuilder.build(
            policy, workspace, temp, home, extraWritablePaths = listOf(cache, sensitive), customAuthorizedPaths = custom,
        )
        fun rule(action: String, path: File) = """($action (subpath "${path.canonicalPath}"))"""
        val write = profile(MacExecutionPolicy.WORKSPACE_WRITE)
        assertTrue(rule("allow file-write*", cache) in write)
        assertTrue(write.indexOf(rule("allow file-write*", sensitive)) < write.indexOf(rule("deny file-write*", sensitive)))
        val customWrite = profile(MacExecutionPolicy.WORKSPACE_WRITE, listOf(sensitive))
        assertTrue(customWrite.lastIndexOf(rule("allow file-write*", sensitive)) > customWrite.indexOf(rule("deny file-write*", sensitive)))
        assertTrue(customWrite.lastIndexOf(rule("allow file-read*", sensitive)) > customWrite.indexOf(rule("deny file-read*", sensitive)))
        val readOnly = profile(MacExecutionPolicy.READ_ONLY, listOf(sensitive))
        assertFalse(rule("allow file-write*", workspace) in readOnly)
        assertFalse(rule("allow file-write*", cache) in readOnly)
        assertFalse(rule("allow file-write*", sensitive) in readOnly)
        assertTrue(readOnly.lastIndexOf(rule("allow file-read*", sensitive)) > readOnly.indexOf(rule("deny file-read*", sensitive)))
        assertEquals("(version 1)\n(allow default)\n", profile(MacExecutionPolicy.UNRESTRICTED_HOST))
    }

    @Test
    fun `宿主提权逐次审批且两档仍硬拒毁灭性命令`() {
        val args = """{"command":"pwd","sandbox_mode":"unrestricted","escalation_reason":"访问宿主目录"}"""
        assertTrue(ToolExecutionPolicy.requiresApproval(ExecutionMode.WORKSPACE, "shell_exec", ToolRisk.PROCESS, args, isDesktop = true))
        assertNull(ToolExecutionPolicy.grantCategory(ExecutionMode.WORKSPACE, "shell_exec", ToolRisk.PROCESS, args, isDesktop = true))
        assertFalse(ToolExecutionPolicy.requiresApproval(ExecutionMode.FULL_ACCESS, "shell_exec", ToolRisk.PROCESS, args, isDesktop = true))
        assertFalse(ToolExecutionPolicy.requiresApproval(ExecutionMode.WORKSPACE, "shell_exec", ToolRisk.PROCESS, args, isDesktop = false))
        assertTrue(ToolExecutionPolicy.catastrophicBlock("shell_exec", """{"command":"rm -rf /","sandbox_mode":"unrestricted"}""") != null)
        val preview = ApprovalPreview.format("shell_exec", Json.parseToJsonElement(args).jsonObject, defaultPlatformCapabilities())
        assertTrue(preview?.hostEscalation == true)
        assertEquals("访问宿主目录", preview?.escalationReason)
        assertEquals("pwd", preview?.detail)
        assertFalse(preview?.commandRunsInWorkspace == true)
    }

    @Test
    fun `双平台命令工具各自发布对应的参数和说明`() {
        val fixture = fixture()
        val desktop = ShellExecSkill(fixture.service, isDesktop = true)
        val android = ShellExecSkill(fixture.service, isDesktop = false)
        fun properties(skill: ShellExecSkill) = Json.parseToJsonElement(skill.parametersSchema).jsonObject.getValue("properties").jsonObject
        assertEquals(setOf("sandbox_mode", "escalation_reason"), properties(desktop).keys - properties(android).keys)
        assertEquals("Linux 前台自动让出阈值，0 关闭自动让出，用户和插队仍可让出；默认 min(15,timeout_seconds)，不得超过 timeout_seconds",
            properties(android).getValue("yield_after_seconds").jsonObject.getValue("description").jsonPrimitive.content)
        assertEquals("可选标准输入；Linux 交互命令请省略", properties(android).getValue("stdin").jsonObject.getValue("description").jsonPrimitive.content)
        val desktopText = desktop.description + SystemPromptSections.permissions(ExecutionMode.WORKSPACE, isDesktop = true) +
            SystemPromptSections.toolGuidance(setOf("shell_exec", "job_input", "job_wait"), generic = false, isDesktop = true)
        for (anchor in listOf("PTY", "job_input", "让出", "READ_ONLY", "WORKSPACE_WRITE", "sandbox_mode", "capture_secret", "逐次确认")) {
            assertTrue(anchor in desktopText, anchor)
        }
        for (desktopOnly in listOf("PTY", "READ_ONLY", "WORKSPACE_WRITE", "sandbox_mode", "逐次确认")) {
            assertFalse(desktopOnly in SystemPromptSections.permissions(ExecutionMode.WORKSPACE, isDesktop = false), desktopOnly)
        }
        assertFalse("PTY" in android.description)
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `真实终端在自动让出后继续接收文本和控制字节`() = runBlocking<Unit> {
        val fixture = fixture()
        val control = BuiltinCommandControl().apply { yieldAfterSeconds = 1; yieldedTimeoutSeconds = 10 }
        val result = async {
            fixture.runner.execute(tty(fixture, """printf '就绪：'; IFS= read -r answer; printf '收到=%s\n' "${'$'}answer"; IFS= read -r ignored || printf '收到 EOF\n'""", 1), control)
        }
        withTimeout(5_000) { control.yielded.await() }
        assertEquals(10, control.timeoutSecondsOverride)
        assertTrue(control.outputSnapshot?.stdout.orEmpty().contains("就绪："))
        control.writeInput("你好\r", false)
        control.writeInput(byteArrayOf(0x04), false)
        val output = withTimeout(5_000) { result.await() }
        assertEquals(0, output.exitCode, output.stderr)
        assertTrue("收到=你好" in output.stdout, output.stdout)
        assertTrue("收到 EOF" in output.stdout, output.stdout)
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `后台持久化真实进程组并终止忽略信号的子进程`() = runBlocking<Unit> {
        val fixture = fixture()
        val control = BuiltinCommandControl()
        val pidFile = temporary.resolve("pgid").toFile()
        val childFile = fixture.workspace.resolve("child")
        val log = temporary.resolve("job.log").toFile()
        // 子进程先安装 TERM/HUP 忽略再原子落盘 PID，确保 interruptBackground 触发时父子均已忽略 SIGTERM 并由 250ms 后 SIGKILL 清理。
        val request = tty(
            fixture,
            """trap '' TERM HUP; /bin/zsh -fc 'trap "" TERM HUP; printf "%s\n" "${'$'}${'$'}" > child.tmp; /bin/mv child.tmp child; while true; do /bin/sleep 1; done' & p=${'$'}!; wait "${'$'}p"""",
        )
        val result = async { fixture.runner.runBackground(request, control, log, pidFile) }
        withTimeout(5_000) {
            control.started.await()
            while (childFile.takeIf(File::isFile)?.readText()?.trim()?.toLongOrNull() == null) delay(20)
        }
        val pgid = pidFile.readText().trim().toLong()
        val child = childFile.readText().trim().toLong()
        assertTrue(pgid > 0 && pgid != child)
        assertTrue(ProcessHandle.of(child).isPresent)
        assertTrue(fixture.runner.interruptBackground(pidFile))
        assertNotEquals(0, withTimeout(5_000) { result.await() }.exitCode)
        assertFalse(pidFile.exists())
        withTimeout(3_000) {
            while (ProcessHandle.of(child).map { it.isAlive }.orElse(false)) delay(20)
        }
        assertTrue(MacPtyBridge.terminateProcessGroup(pgid.toInt()))
        assertFalse(MacPtyBridge.terminateProcessGroup(0))
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `标准输出与文件捕获只把保密占位回执交给调用方`() = runBlocking<Unit> {
        val fixture = fixture()
        val sample = "虚构样本-42"
        val live = mutableListOf<String>()
        val sink = object : ToolLiveOutputSink by ToolLiveOutputSink.None {
            override fun emit(stream: ToolOutputStream, text: String) { live += text }
            override fun replace(stream: ToolOutputStream, text: String) { live += text }
        }
        try {
            for ((from, relative) in listOf("stdout" to false, "file" to true, "file" to false)) {
                val file = fixture.workspace.resolve("sample")
                val command = if (from == "stdout") "printf '%s\\n' '$sample'; printf '%s' '$sample' >&2"
                    else "printf '%s' '$sample' > sample; printf '%s' '$sample' >&2"
                val captured = fixture.service.runShell("workspace", "session", command, null, 5, sink,
                    capture = SecretCapture("SAMPLE", "虚构样本", from,
                        if (relative) file.name else file.path.takeIf { from == "file" }))
                assertTrue(captured.succeeded, captured.guidance)
                assertTrue("已捕获为 SAMPLE" in captured.stdout)
                assertFalse(sample in captured.toJson().toString())
                val revealed = fixture.vault.revealBytes("session", "SAMPLE")!!
                try { assertArrayEquals(sample.toByteArray(), revealed) } finally { revealed.fill(0) }
                fixture.vault.destroy("session", "SAMPLE")
            }
            assertTrue(live.isEmpty())
        } finally { fixture.vault.clearSession("session") }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `按命令风险和显式模式选择实际沙箱`() = runBlocking<Unit> {
        val home = directory("home")
        val cache = home.resolve(".gradle").apply { mkdir() }
        val fixture = fixture(home, listOf(cache))
        val workspaceFile = fixture.workspace.resolve("result")
        val cacheFile = cache.resolve("result")
        val outside = home.resolve("result")
        suspend fun shell(command: String, mode: String? = null) =
            fixture.service.runShell("workspace", "session", command, null, 5, sandboxMode = mode)

        assertTrue(shell("pwd").succeeded)
        // 同一命令用受控夹具写入，分别检查自动只读与显式可写的内核行为。
        val probe = fixture.workspace.resolve("cat").apply {
            writeText("#!/bin/sh\nprintf '探针' > result\n")
            assertTrue(setExecutable(true))
        }
        val denied = shell("'${probe.path}'")
        assertTrue(denied.exitCode != null && denied.exitCode != 0)
        assertFalse(workspaceFile.exists())
        assertTrue(shell("'${probe.path}'", "workspace_write").succeeded)
        assertEquals("探针", workspaceFile.readText())
        assertTrue(shell("printf ok > result").succeeded)
        assertEquals("ok", workspaceFile.readText())
        assertTrue(shell("printf cache > '${cacheFile.path}'", "workspace_write").succeeded)
        assertEquals("cache", cacheFile.readText())
        val deniedBySandbox = shell("printf outside > '${outside.path}'")
        assertFalse(deniedBySandbox.succeeded)
        assertTrue(deniedBySandbox.guidance.orEmpty().contains("sandbox_mode"))
        assertEquals("EXEC_HOST_APPROVAL_REQUIRED", shell("printf outside > '${outside.path}'", "unrestricted").errorCode)
        val grant = DesktopCommandAccess("session", "shell_exec", ExecutionMode.WORKSPACE, true, "fixture")
        assertTrue(withContext(grant) { shell("printf outside > '${outside.path}'", "unrestricted") }.succeeded)
        assertEquals("outside", outside.readText())
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `免批准命令前后台使用宿主权限且档位切换后拒绝旧调用`() = runBlocking<Unit> {
        val home = directory("home")
        var mode: ExecutionMode? = ExecutionMode.FULL_ACCESS
        val fixture = fixture(home, commandAccessMode = { mode })
        val outside = home.resolve("result")
        val grant = DesktopCommandAccess("session", "shell_exec", ExecutionMode.FULL_ACCESS, false)
        val command = "printf host > '${outside.path}'"
        val backgroundLocation = BackgroundJobLocation(
            fixture.workspace, fixture.workspace, isolated = false, termuxShared = false, sessionId = "session",
        )
        withContext(grant) {
            assertTrue(fixture.service.runShell("workspace", "session", command, null, 5).succeeded)
            assertEquals("host", outside.readText())
            Files.delete(outside.toPath())
            assertFalse(fixture.service.runShell("workspace", "session", command, null, 5, sandboxMode = "workspace_write").succeeded)
            val invalid = runCatching { fixture.service.runShell("workspace", "session", command, null, 5, sandboxMode = "invalid") }
            assertTrue(invalid.exceptionOrNull() is IllegalArgumentException)
            assertFalse(outside.exists())
            val prepared = fixture.service.prepareBackgroundCommand(
                BackgroundJobRunner.SHELL, command, null, backgroundLocation, 1, "session",
            )
            val result = fixture.runner.runBackground(prepared.request, BuiltinCommandControl(), temporary.resolve("job.log").toFile(),
                temporary.resolve("pgid").toFile(), {}, null, null)
            assertEquals(0, result.exitCode)
            assertEquals("host", outside.readText())
            Files.delete(outside.toPath())
            mode = ExecutionMode.WORKSPACE
            assertEquals("EXEC_ACCESS_MODE_CHANGED", fixture.service.runShell("workspace", "session", command, null, 5).errorCode)
            mode = null
            assertEquals("EXEC_ACCESS_MODE_CHANGED", fixture.service.runShell("workspace", "session", command, null, 5).errorCode)
            assertFalse(outside.exists())
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `启动准备期间切换档位会拦截旧调用`() = runBlocking<Unit> {
        val home = directory("home")
        val outside = home.resolve("late")
        var mode = ExecutionMode.FULL_ACCESS
        val fixture = fixture(home, commandAccessMode = { mode }, pathResolver = {
            withDesktopCommandModeWrite("session") { mode = ExecutionMode.WORKSPACE }
            "/usr/bin:/bin"
        })
        withContext(DesktopCommandAccess("session", "shell_exec", ExecutionMode.FULL_ACCESS, false)) {
            val run = fixture.service.runShell("workspace", "session", "printf late > '${outside.path}'", "", 5)
            assertEquals("EXEC_ACCESS_MODE_CHANGED", run.errorCode)
            assertFalse(outside.exists())
        }
    }

    @Test
    fun `档位写入等待命令启动租约且旧调用在档位写入后失效`() = runBlocking<Unit> {
        var mode = ExecutionMode.FULL_ACCESS
        val fixture = fixture(commandAccessMode = { mode })
        withContext(DesktopCommandAccess("session", "shell_exec", ExecutionMode.FULL_ACCESS, false)) {
            val launch = fixture.runner.authorizeCommand("session", "shell_exec", CommandSafetyVerdict.SAFE_READ_ONLY, null)
            val switch = launch.acquireStartLease().use {
                async(start = CoroutineStart.UNDISPATCHED) {
                    withDesktopCommandModeWrite("session") { mode = ExecutionMode.WORKSPACE }
                }.also { assertFalse(it.isCompleted) }
            }
            withTimeout(5_000) { switch.await() }
            assertEquals(ExecutionMode.WORKSPACE, mode)
            val stale = runCatching { launch.acquireStartLease().close() }.exceptionOrNull()
            assertEquals("EXEC_ACCESS_MODE_CHANGED", (stale as? com.promenar.infinity.data.jobs.JobAccessException)?.code)
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `管道超时回收继承输出的子进程并保留已写入文本`() = runBlocking<Unit> {
        val fixture = fixture()
        val result = withTimeout(5_000) {
            fixture.runner.execute(
                tty(fixture, """trap '' TERM; /bin/sleep 60 & printf '输出\n'; wait""", 1).copy(terminal = false),
                BuiltinCommandControl(),
            )
        }
        assertTrue(result.timedOut)
        assertEquals("输出\n", result.stdout)
        assertEquals(3L, result.stdoutOriginalLength)
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `管道和终端都报告中段截断与完整输出长度`() = runBlocking<Unit> {
        val fixture = fixture()
        val script = "printf '开头'; for (( i=0; i<100; i++ )); do printf '中文'; done; printf '结尾'"
        for (terminal in listOf(true, false)) {
            val output = fixture.runner.execute(tty(fixture, script).copy(terminal = terminal, outputLimitOverride = 65),
                BuiltinCommandControl())
            assertEquals(0, output.exitCode)
            assertTrue(output.stdoutTruncated)
            assertEquals(204L, output.stdoutOriginalLength)
            assertEquals(CommandTruncation.MIDDLE_REMOVED, output.truncation)
            assertTrue(output.stdout.startsWith("开头"))
            assertTrue(output.stdout.endsWith("结尾"))
            assertTrue(output.stdout.toByteArray().size <= 65)
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `终端接收中断控制字节并保留退出前的输出`() = runBlocking<Unit> {
        val fixture = fixture()
        val control = BuiltinCommandControl()
        val result = async {
            fixture.runner.execute(tty(fixture, """trap 'printf "收到中断\n"; exit 42' INT; printf '就绪\n'; while IFS= read -r line; do :; done"""), control)
        }
        withTimeout(5_000) {
            control.started.await()
            while ("就绪" !in control.outputSnapshot?.stdout.orEmpty()) delay(15)
        }
        control.writeInput(byteArrayOf(0x03), false)
        val output = withTimeout(5_000) { result.await() }
        assertEquals(42, output.exitCode, output.stderr)
        assertTrue("收到中断" in output.stdout, output.stdout)
    }

    private data class Fixture(val workspace: File, val runner: DesktopS2CommandExecutor, val service: BuiltinExecService, val vault: SessionSecretVault)

    private fun fixture(
        home: File = directory("home"), cachePaths: List<File> = emptyList(),
        commandAccessMode: suspend (String) -> ExecutionMode? = { ExecutionMode.WORKSPACE },
        pathResolver: suspend (File) -> String = { "/usr/bin:/bin" },
    ): Fixture {
        val paths = paths()
        val workspace = paths.workspacesDir.resolve("session").apply { mkdir() }
        val runner = DesktopS2CommandExecutor(MacSeatbeltExecutor(home), paths, userHome = home,
            pathResolver = pathResolver, writableCachePathsProvider = { cachePaths }, commandAccessMode = commandAccessMode,
            verifyApprovedWorkspace = { _, cwd, target -> cwd == workspace.canonicalFile && target == "fixture" },
            hostSshEnvironment = { emptyMap() })
        val vault = SessionSecretVault()
        return Fixture(workspace, runner, DesktopBuiltinExecService(runner, { workspace }, { SessionRunMode.BUILTIN }, vault), vault)
    }

    private fun tty(fixture: Fixture, script: String, seconds: Int = 10) =
        BuiltinCommandRequest(listOf("/bin/zsh", "-f", "-c", script), fixture.workspace, emptyMap(), timeoutSeconds = seconds, terminal = true)

    private fun paths() = DesktopAppPaths.fromBaseDir(directory("app")).apply { ensureCreated() }
    private fun directory(name: String) = Files.createDirectory(temporary.resolve(name)).toRealPath().toFile()
}
