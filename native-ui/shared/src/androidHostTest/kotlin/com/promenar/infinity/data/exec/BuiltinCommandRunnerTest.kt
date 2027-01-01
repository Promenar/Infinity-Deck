package com.promenar.infinity.data.exec

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** 宿主机用 perl setpgrp 代替 Android 的 toybox setsid 建立进程组，用 /bin/kill 代替 Os.kill。 */
class BuiltinCommandRunnerTest {
    private lateinit var work: File
    private lateinit var runner: BuiltinCommandRunner

    @Before
    fun setUp() {
        assumeTrue("需要 /usr/bin/perl 建立进程组", File(PERL).canExecute())
        work = Files.createTempDirectory("builtin-runner").toFile()
        runner = runner()
    }

    @After
    fun tearDown() {
        if (::work.isInitialized) work.deleteRecursively()
    }

    private fun runner(outputLimit: Int = BuiltinCommandRunner.OUTPUT_LIMIT, monitor: RuntimeDataMonitor? = null) = BuiltinCommandRunner(
        groupLauncher = listOf(PERL, "-e", "setpgrp(0, 0); exec @ARGV or exit 127"),
        shell = "/bin/sh",
        signaller = HostSignaller,
        scratchDirectory = { File(work, "scratch") },
        outputLimit = outputLimit,
        killGraceMillis = 500,
        runtimeDataMonitor = monitor,
    )

    private fun request(command: String, timeout: Int = 20, stdin: String? = null, env: Map<String, String> = mapOf("PATH" to "/usr/bin:/bin")) =
        BuiltinCommandRequest(listOf("/bin/sh", "-c", command), work, env, stdin, timeout)

    @Test
    fun unavailablePtyFailsOnceWithoutRerunningCommand() = runBlocking {
        var calls = 0
        val broken = BuiltinCommandRunner(
            groupLauncher = emptyList(), shell = "/bin/sh", signaller = HostSignaller,
            scratchDirectory = { work }, terminalFactory = { _, _, _ -> calls++; throw UnsatisfiedLinkError() },
        )
        val failure = runCatching { broken.run(request("exit 0").copy(terminal = true)) }.exceptionOrNull()
        assertThat(failure).isInstanceOf(java.io.IOException::class.java)
        assertThat(calls).isEqualTo(1)
    }

    @Test
    fun `进程退出立即唤醒且不使用限时轮询或将输出关闭当作退出`() = runBlocking<Unit> {
        val finished = java.util.concurrent.atomic.AtomicBoolean()
        val timedWaits = java.util.concurrent.atomic.AtomicInteger()
        val process = object : Process() {
            override fun getOutputStream() = java.io.ByteArrayOutputStream()
            override fun getInputStream() = java.io.ByteArrayInputStream(byteArrayOf())
            override fun getErrorStream() = java.io.ByteArrayInputStream(byteArrayOf())
            override fun destroy() { finished.set(true) }
            override fun isAlive() = !finished.get()
            override fun exitValue(): Int = if (finished.get()) 17 else throw IllegalThreadStateException()
            override fun waitFor(): Int { finished.set(true); return 17 }
            override fun waitFor(timeout: Long, unit: java.util.concurrent.TimeUnit): Boolean {
                timedWaits.incrementAndGet()
                finished.set(true)
                return true
            }
        }
        val result = BuiltinCommandRunner(
            groupLauncher = emptyList(), shell = "/bin/sh", signaller = HostSignaller,
            scratchDirectory = { work }, terminalFactory = { _, _, _ -> process },
        ).run(request("exit 17").copy(terminal = true))
        assertThat(result.exitCode).isEqualTo(17)
        assertThat(timedWaits.get()).isEqualTo(0)
    }

    @Test
    fun `后台命令退出无须等待下一次看护检查`() = runBlocking<Unit> {
        val job = File(work, "exit-job").apply { mkdirs() }
        val control = BuiltinCommandControl()
        val slowMonitor = BuiltinCommandRunner(
            groupLauncher = listOf(PERL, "-e", "setpgrp(0, 0); exec @ARGV or exit 127"),
            shell = "/bin/sh", signaller = HostSignaller, scratchDirectory = { work },
            pollMillis = 15_000, killGraceMillis = 100,
        )
        val pending = async {
            slowMonitor.runBackground(request("while [ ! -f release ]; do sleep 0.05; done; exit 19"),
                control, File(job, "log"), File(job, "pgid"))
        }
        withTimeout(5_000) {
            control.started.await()
            delay(100)
            File(work, "release").createNewFile()
            assertThat(pending.await().exitCode).isEqualTo(19)
        }
    }

    @Test
    fun `普通命令没有资源采样且意外信号保留既有错误码`() = runBlocking<Unit> {
        val output = runner().run(request("kill -KILL $$"))
        assertThat(output.killedExternally).isTrue()
        assertThat(output.peakMemoryBytes).isNull()
        assertThat(output.processFailure()?.first).isEqualTo("EXEC_PROCESS_KILLED")
        assertThat(output.processFailure()?.second).contains("来源未确认")
        assertThat(output.processFailure()?.second).doesNotContain("内存不足")
        assertThat(output.resourceFields()).containsEntry("killedExternally", kotlinx.serialization.json.JsonPrimitive(true))
        assertThat(output.copy(peakMemoryBytes = 128L * 1024 * 1024).processFailure()?.second).contains("128 MiB")
        val returned = runner().run(request("exit 137"))
        assertThat(returned.exitCode).isEqualTo(137)
        assertThat(returned.processFailure()).isEqualTo(output.processFailure())
    }

    @Test
    fun `内存连续越限结束进程且峰值与外部信号区分`() = runBlocking<Unit> {
        val watch = com.promenar.infinity.data.linux.LinuxMemoryWatch(100) { 125 }
        val output = runner().run(request("sleep 10").copy(memoryWatch = { watch }))
        assertThat(output.exitCode).isNull()
        assertThat(output.memoryPressureCancelled).isTrue()
        assertThat(output.peakMemoryBytes).isEqualTo(125)
        assertThat(output.killedExternally).isFalse()
        assertThat(output.processFailure()?.first).isEqualTo("EXEC_MEMORY_LIMIT_CANCELLED")
        assertThat(output.processFailure()?.second).contains("持续超出单任务内存预算")
    }

    @Test
    fun `fork ENOSYS 早于输出尾部截断仍可被识别`() = runBlocking<Unit> {
        val watch = com.promenar.infinity.data.linux.LinuxMemoryWatch(100) { null }
        val output = runner(outputLimit = 8).run(
            request("echo \"sh: can't fork: Function not implemented\" >&2; echo truncated-truncated >&2; exit 42")
                .copy(memoryWatch = { watch }),
        )
        assertThat(output.stderr).isEqualTo("uncated\n")
        assertThat(output.forkEnosysDetected).isTrue()
        assertThat(output.exitCode).isEqualTo(42)
        assertThat(output.processFailure()?.first).isEqualTo("EXEC_FORK_ENOSYS")
        assertThat(output.copy(exitCode = 0).processFailure()).isNull()
    }

    @Test
    fun `后台进程等待时单路IO仍能执行其他工作`() = runBlocking<Unit> {
        val io = kotlinx.coroutines.Dispatchers.IO.limitedParallelism(1)
        val confined = BuiltinCommandRunner(
            groupLauncher = listOf(PERL, "-e", "setpgrp(0, 0); exec @ARGV or exit 127"),
            shell = "/bin/sh", signaller = HostSignaller, scratchDirectory = { File(work, "scratch") },
            killGraceMillis = 500, processDispatcher = io,
        )
        val job = File(work, "blocked-job").apply { mkdirs() }
        val control = BuiltinCommandControl()
        val pending = async {
            confined.runBackground(request("while [ ! -f release ]; do sleep 0.05; done; echo done"),
                control, File(job, "log"), File(job, "pgid"))
        }
        try {
            withTimeout(2_000) {
                control.started.await()
                kotlinx.coroutines.withContext(io) { File(work, "release").createNewFile() }
            }
            assertThat(pending.await().exitCode).isEqualTo(0)
        } finally {
            File(work, "release").createNewFile()
        }
    }

    @Test
    fun `后台检测结果无法写入时保留命令真实退出码`() = runBlocking<Unit> {
        val job = File(work, "job").apply { mkdirs() }
        File(job, "runtime-changes.json").mkdir()
        val output = runner(monitor = RuntimeDataMonitor(work)).runBackground(
            request("echo done; exit 3"), BuiltinCommandControl(), File(job, "log"), File(job, "pgid"),
        )
        assertThat(output.exitCode).isEqualTo(3)
        assertThat(com.promenar.infinity.data.jobs.readJobLogTail(File(job, "log")).text).isEqualTo("done\n")
        assertThat(RuntimeDataMonitor.backgroundResult(job)["runtime_scan_notes"]).isNotNull()
    }

    @Test
    fun `终端模式答复光标位置查询，等待答复的交互程序得以继续`() = runBlocking<Unit> {
        // 以普通管道进程模拟伪终端：程序先查询光标位置，再读取 6 字节答复后才输出结果。
        val terminalRunner = BuiltinCommandRunner(
            groupLauncher = listOf(PERL, "-e", "setpgrp(0, 0); exec @ARGV or exit 127"),
            shell = "/bin/sh",
            signaller = HostSignaller,
            scratchDirectory = { File(work, "scratch") },
            killGraceMillis = 500,
            terminalFactory = { argv, directory, environment ->
                ProcessBuilder(argv).directory(directory).redirectErrorStream(true)
                    .also { it.environment().clear(); it.environment().putAll(environment) }.start()
            },
        )
        val output = terminalRunner.run(
            request("printf '? 继续 \\033[6n'; reply=\$(head -c 6 | tr '\\033' E); echo; echo \"got:\$reply\"", timeout = 10)
                .copy(terminal = true),
        )
        assertThat(output.timedOut).isFalse()
        assertThat(output.stdout).contains("got:E[1;6R")
    }

    @Test
    fun `退出码、两路输出与标准输入原样返回`() = runBlocking<Unit> {
        val output = runner.run(request("read line; echo \"out:\$line\"; echo err >&2; exit 3", stdin = "你好\n"))
        assertThat(output.exitCode).isEqualTo(3)
        assertThat(output.timedOut).isFalse()
        assertThat(output.stdout).isEqualTo("out:你好\n")
        assertThat(output.stderr).isEqualTo("err\n")
        assertThat(output.stdoutTruncated).isFalse()
        assertThat(output.killedExternally).isFalse()
    }

    @Test
    fun `运行中逐块回调两路输出，结果与不回调时一致`() = runBlocking<Unit> {
        val chunks = java.util.Collections.synchronizedList(mutableListOf<Pair<com.promenar.infinity.domain.tool.ToolOutputStream, String>>())
        val firstSeen = kotlinx.coroutines.CompletableDeferred<Unit>()
        val command = "echo first; echo warn >&2; while [ ! -f go ]; do sleep 0.05; done; echo second"
        val run = async(kotlinx.coroutines.Dispatchers.IO) {
            runner.run(request(command), onOutput = { stream, text -> chunks.add(stream to text); if ("first" in text) firstSeen.complete(Unit) })
        }
        // 第一行在进程结束前就已回调。
        withTimeout(10_000) { firstSeen.await() }
        assertThat(run.isCompleted).isFalse()
        File(work, "go").createNewFile()
        val output = run.await()

        val stdout = chunks.filter { it.first == com.promenar.infinity.domain.tool.ToolOutputStream.STDOUT }.joinToString("") { it.second }
        val stderr = chunks.filter { it.first == com.promenar.infinity.domain.tool.ToolOutputStream.STDERR }.joinToString("") { it.second }
        assertThat(stdout).isEqualTo("first\nsecond\n")
        assertThat(stderr).isEqualTo("warn\n")
        assertThat(output.stdout).isEqualTo(stdout)
        assertThat(output.stderr).isEqualTo(stderr)
        File(work, "go").delete()
        val plain = runner.run(request(command.replace("while [ ! -f go ]; do sleep 0.05; done; ", "")))
        assertThat(plain.stdout).isEqualTo(output.stdout)
    }

    @Test
    fun `启动前已请求停止则不启动命令`() = runBlocking<Unit> {
        val marker = File(work, "started")
        val control = BuiltinCommandControl().apply { requestStop() }
        val output = runner.run(request("touch '${marker.path}'"), control)
        assertThat(output.stoppedByUser).isTrue()
        assertThat(output.exitCode).isNull()
        assertThat(marker.exists()).isFalse()
    }

    @Test
    fun `环境变量只来自请求且工作目录为指定目录`() = runBlocking<Unit> {
        val output = runner.run(request("env | sort; pwd", env = mapOf("PATH" to "/usr/bin:/bin", "INFINITY_X" to "1")))
        val lines = output.stdout.lines().filter(String::isNotBlank)
        assertThat(lines.filter { it.startsWith("INFINITY_X=") }).containsExactly("INFINITY_X=1")
        assertThat(lines.none { it.startsWith("HOME=") }).isTrue()
        assertThat(File(lines.last()).canonicalPath).isEqualTo(work.canonicalPath)
    }

    @Test
    fun `超限输出保留尾部并给出 UTF-16 原始长度`() = runBlocking<Unit> {
        val output = runner(outputLimit = 100).run(request("i=0; while [ \$i -lt 50 ]; do printf '0123456789'; i=\$((i+1)); done; printf END"))
        assertThat(output.stdoutOriginalLength).isEqualTo(503)
        assertThat(output.stdoutTruncated).isTrue()
        assertThat(output.stdout).hasLength(100)
        assertThat(output.stdout).endsWith("789END")
    }

    @Test
    fun `截断边界不留下半个代理对`() = runBlocking<Unit> {
        // 每个 😀 占两个 UTF-16 单元；奇数上限会切在代理对中间。
        val output = runner(outputLimit = 5).run(request("printf '😀😀😀😀😀'"))
        assertThat(output.stdoutOriginalLength).isEqualTo(10)
        assertThat(output.stdout).isEqualTo("😀😀")
    }

    @Test
    fun `超时结束整个进程组包括后台子进程`() = runBlocking<Unit> {
        val pidFile = File(work, "bg.pid")
        val started = System.nanoTime()
        val output = runner.run(request("sleep 60 & echo \$! > ${pidFile.path}; sleep 60", timeout = 1))
        assertThat(output.timedOut).isTrue()
        assertThat(output.exitCode).isNull()
        assertThat((System.nanoTime() - started) / 1_000_000).isLessThan(10_000)
        assertThat(alive(pidFile.readText().trim().toInt())).isFalse()
    }

    @Test
    fun `正常结束后同组后台进程被结束`() = runBlocking<Unit> {
        val pidFile = File(work, "bg.pid")
        val output = runner.run(request("sleep 60 > /dev/null 2>&1 & echo \$! > ${pidFile.path}; echo done"))
        assertThat(output.exitCode).isEqualTo(0)
        assertThat(output.stdout).isEqualTo("done\n")
        assertThat(alive(pidFile.readText().trim().toInt())).isFalse()
    }

    @Test
    fun `取消时结束进程组并传播取消`() = runBlocking<Unit> {
        val pidFile = File(work, "main.pid")
        val job = async { runner.run(request("echo \$\$ > ${pidFile.path}; sleep 60")) }
        withTimeout(5_000) { while (!pidFile.isFile || pidFile.readText().isBlank()) delay(20) }
        job.cancel()
        val cancelled = runCatching { job.await() }.exceptionOrNull()
        assertThat(cancelled).isInstanceOf(kotlinx.coroutines.CancellationException::class.java)
        val pid = pidFile.readText().trim().toInt()
        withTimeout(5_000) { while (alive(pid)) delay(20) }
    }

    @Test
    fun `用户停止时结束整个进程组并标记为停止而非超时`() = runBlocking<Unit> {
        val pidFile = File(work, "bg.pid")
        val control = BuiltinCommandControl()
        val job = async { runner.run(request("sleep 60 & echo \$! > ${pidFile.path}; sleep 60"), control) }
        withTimeout(5_000) { while (!pidFile.isFile || pidFile.readText().isBlank()) delay(20) }
        control.requestStop()
        val output = withTimeout(10_000) { job.await() }
        assertThat(output.stoppedByUser).isTrue()
        assertThat(output.timedOut).isFalse()
        assertThat(output.exitCode).isNull()
        assertThat(alive(pidFile.readText().trim().toInt())).isFalse()
    }

    @Test
    fun `正常运行的等待间隔不记为暂停`() = runBlocking<Unit> {
        val output = runner.run(request("sleep 1"))
        assertThat(output.exitCode).isEqualTo(0)
        assertThat(output.pausedMillis).isEqualTo(0)
    }

    @Test
    fun `终端模式传入空串 stdin 不会提前发送 EOF 且仍可交互写入`() = runBlocking<Unit> {
        val terminalRunner = BuiltinCommandRunner(
            groupLauncher = listOf(PERL, "-e", "setpgrp(0, 0); exec @ARGV or exit 127"),
            shell = "/bin/sh",
            signaller = HostSignaller,
            scratchDirectory = { File(work, "scratch") },
            killGraceMillis = 500,
            terminalFactory = { argv, directory, environment ->
                ProcessBuilder(argv).directory(directory).redirectErrorStream(true)
                    .also { it.environment().clear(); it.environment().putAll(environment) }.start()
            },
        )
        val control = BuiltinCommandControl()
        val job = async(kotlinx.coroutines.Dispatchers.IO) {
            terminalRunner.run(
                request("echo ready; read line; echo \"got:\$line\"", timeout = 10, stdin = "").copy(terminal = true),
                control,
            )
        }
        withTimeout(5_000) { control.started.await() }
        withTimeout(5_000) { while (control.input == null) delay(10) }
        delay(150)
        assertThat(job.isCompleted).isFalse()
        control.writeInput("ok\n", eof = false)
        val output = withTimeout(5_000) { job.await() }
        assertThat(output.timedOut).isFalse()
        assertThat(output.exitCode).isEqualTo(0)
        assertThat(output.stdout).contains("got:ok")
    }

    @Test
    fun `临时目录在结束后清理`() = runBlocking<Unit> {
        runner.run(request("true"))
        assertThat(File(work, "scratch").listFiles().orEmpty().toList()).isEmpty()
    }

    private fun alive(pid: Int): Boolean =
        ProcessBuilder("/bin/kill", "-0", pid.toString()).redirectErrorStream(true).start().waitFor() == 0

    private object HostSignaller : ProcessGroupSignaller {
        override fun signal(processGroupId: Int, signal: Int) {
            ProcessBuilder("/bin/kill", "-$signal", "-$processGroupId").redirectErrorStream(true).start().waitFor()
        }
    }

    private companion object {
        const val PERL = "/usr/bin/perl"
    }
}
