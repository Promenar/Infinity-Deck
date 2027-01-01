package com.promenar.infinity.startup.diagnostics

import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.domain.tool.CommandToolResult
import com.promenar.infinity.domain.tool.GitExecArguments
import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.CommandAttachment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.nio.file.Files
import java.util.UUID
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.*

/** 输入只来自安装包与内部枚举。命令输出、路径、身份与 Git 对象名均不经调试桥返回。 */
internal class ExecutionSamples(
    private val root: File,
    private val mode: SessionRunMode,
    private val service: BuiltinExecService,
    private val sample: () -> ByteArray,
) {
    private val session = "benchmark-" + UUID.randomUUID()
    private val metrics = mutableMapOf<String, JsonElement>()
    private fun metric(key: String, value: Number) { metrics[key] = JsonPrimitive(value) }
    private fun flag(key: String, ok: Boolean) = metric(key, if (ok) 1 else 0)
    private fun ms(start: Long) = (System.nanoTime() - start) / 1_000_000.0

    suspend fun run(suite: String): JsonObject {
        val start = System.nanoTime()
        flag("gitOk", gitProject(if (suite == "git") 20 else 1))
        if (suite == "standard") {
            repeat(3) { n ->
                val t = System.nanoTime()
                val reply = shell("printf bench67")
                metric("probeMs$n", ms(t))
                flag("probeOk$n", reply.succeeded && reply.stdout.trim() == "bench67")
            }
            Files.write(root.resolve("bench.py").toPath(), sample(), java.nio.file.StandardOpenOption.CREATE_NEW)
            val t = System.nanoTime()
            val isolated = if (mode == SessionRunMode.LINUX) {
                "export HOME=/home/session TMPDIR=/home/session XDG_CACHE_HOME=/home/session/.cache " +
                    "npm_config_cache=/home/session/.npm npm_config_userconfig=/dev/null npm_config_update_notifier=false " +
                    "PYTHONNOUSERSITE=1; "
            } else ""
            val reply = shell(isolated + "python3 -B bench.py")
            metric("scriptMs", ms(t))
            metric("scriptExit", reply.exitCode ?: -1)
            reply.backendFields["peakMemoryMb"]?.jsonPrimitive?.longOrNull?.let { metric("scriptPeakMb", it) }
            val runtime = reply.backendFields["runtime"]?.jsonPrimitive?.content
            val expected = if (mode == SessionRunMode.LINUX) "linux" else "system"
            flag("runtimeOk", runtime == expected)
            val checked = if (reply.succeeded && !reply.truncated) checkedSamples(reply.stdout) else null
            if (checked != null) metrics.putAll(checked)
            flag("sampleOk", runtime == expected && checked != null && "requiredFailure" !in checked && (0..2).all {
                metrics["probeOk$it"] == JsonPrimitive(1)
            })
        }
        metric("elapsedMs", ms(start))
        if (suite == "standard" && mode == SessionRunMode.BUILTIN) {
            val terminalStart = System.nanoTime()
            val ok = terminalProbe()
            metric("ptyMs", ms(terminalStart))
            flag("ptyOk", ok)
            if (!ok) flag("sampleOk", false)
        }
        return JsonObject(metrics.toMap())
    }

    /** 固定往返样本，调用者不能提供命令、工作目录或输入文本。 */
    private suspend fun terminalProbe(): Boolean = coroutineScope {
        val control = BuiltinCommandControl()
        val attachment = CommandAttachment(
            control, root.resolve("pty.group"), root.resolve("pty.log"), interactive = true,
        )
        val process = async(Dispatchers.IO) {
            service.runShell(
                session, session, "test -t 0 && test -t 1 && read -r x && echo got:\$x",
                null, 10, expectedMode = mode, attachment = attachment,
            )
        }
        withTimeoutOrNull(5_000) {
            control.started.await()
            try {
                control.writeInput("answer\r", false)
            } catch (_: java.io.IOException) {
                return@withTimeoutOrNull
            }
        }
        val result = process.await()
        result.succeeded && "got:answer" in result.stdout &&
            result.backendFields["runtime"]?.jsonPrimitive?.content == "system" &&
            result.backendFields["stderr_merged"]?.jsonPrimitive?.booleanOrNull == true
    }

    private suspend fun shell(command: String) = service.runShell(
        session, session, command, null, 120, expectedMode = mode,
    )

    private suspend fun gitProject(count: Int): Boolean {
        var step = 0
        var failures = 0
        suspend fun git(vararg args: String, cwd: String? = null, expectOccupied: Boolean = false): CommandToolResult {
            currentCoroutineContext().ensureActive()
            step++
            val request = GitExecArguments.parse(buildJsonObject {
                putJsonArray("args") { args.forEach { add(it) } }
                if (cwd != null) put("cwd", cwd)
                put("timeout_seconds", 20)
            })
            val result = service.runGit(session, session, request, mode)
            if ((!result.succeeded && !(expectOccupied && result.exitCode == 128)) || result.backendFields["runtime"]?.jsonPrimitive?.content != "native-git") {
                failures++
                metric("gitFailedStep", step)
                metric("gitExit", result.exitCode ?: -1)
            }
            return result
        }
        val start = System.nanoTime()
        val init = git("init", "-b", "main", "src")
        metric("initMs", ms(start))
        val src = root.resolve("src")
        val head = "ref: refs/heads/main"
        if (!init.succeeded || src.resolve(".git/HEAD").readText().trim() != head) return false
        flag("branchOk", true)
        val file = src.resolve("a.txt")
        for (version in 1..2) {
            file.writeText("sample-$version\n")
            if (!git("add", "a.txt", cwd = "src").succeeded) return false
            if (!git("-c", "user.name=DeckBench", "-c", "user.email=bench@example.invalid",
                    "commit", "-m", "revision-$version", cwd = "src").succeeded) return false
        }
        val expected = git("log", "--format=%H", cwd = "src").stdout.trim()
        if (expected.lines().size != 2 || failures != 0) return false
        var passed = 0
        repeat(count) { n ->
            val name = "copy $n"
            val target = root.resolve(name)
            val t = System.nanoTime()
            val clone = git("clone", "src", name)
            metric("cloneMs$n", ms(t))
            metric("cloneExit$n", clone.exitCode ?: -1)
            if (!clone.succeeded) return false
            val history = git("log", "--format=%H", cwd = name)
            val index = git("ls-files", cwd = name)
            val status = git("status", "--porcelain", cwd = name)
            if (failures != 0 || history.stdout.trim() != expected || index.stdout.trim() != "a.txt" ||
                status.stdout.isNotBlank() || !target.resolve(".git/index").isFile ||
                !target.resolve(".git/logs/HEAD").isFile || target.resolve(".git/HEAD").readText().trim() != head ||
                !file.readBytes().contentEquals(target.resolve("a.txt").readBytes())) return false
            metric("verifiedClones", ++passed)
        }
        // 目标拒绝覆盖时也要保留用户文件，不能把失败当成可安全重试的信号。
        val protected = root.resolve("occupied").apply { mkdir() }.resolve("marker").apply { writeText("keep") }
        val rejected = git("clone", "src", "occupied", expectOccupied = true)
        val intact = rejected.exitCode == 128 && protected.readText() == "keep" && !protected.parentFile!!.resolve(".git").exists()
        flag("occupiedProtected", intact)
        metric("gitMs", ms(start))
        return intact && passed == count && failures == 0
    }
}

private val gold = listOf("7140", "1921", "1", "338350", "[10,55]", "5000.5", "\"flac,48000,1.000000\"", "true", "\"5050\"", "42", "3")
private val names = listOf("files","code","git","json","xlsx","sqlite","flac","npm","cc","zip","rg")

/** 固定脚本每次三批。缺少可选依赖只记录能力，不把报错耗时当成功耗时。 */
internal fun checkedSamples(output: String): JsonObject? = runCatching {
    val lines = output.lineSequence().filter { it.startsWith("D67") }.map { Json.parseToJsonElement(it.drop(3)) }.toList()
    require(lines.size == 4)
    val meta = lines.first().jsonObject
    buildJsonObject {
        val binaries = meta["bin"]?.jsonObject
        fun present(name: String) = binaries?.get(name) == JsonPrimitive(true)
        for (bin in listOf("cc", "gcc", "clang", "node", "npm", "git", "rg", "ffmpeg", "ffprobe")) {
            put("has_$bin", if (present(bin)) 1 else 0)
        }
        for (key in listOf("bridge", "hostGit", "hostRg", "hostFfmpeg", "tty")) {
            put(key, if (meta[key] == JsonPrimitive(true)) 1 else 0)
        }
        for (module in listOf("requests", "numpy", "PIL", "pandas", "docx", "openpyxl", "fitz", "pip")) {
            put("import_$module", if (meta.getValue("imports").jsonObject[module] == JsonPrimitive(true)) 1 else 0)
        }
        lines.drop(1).forEachIndexed { n, batch ->
            require(batch.jsonArray.size == names.size)
            batch.jsonArray.forEachIndexed { i, pair ->
                val (value, time) = pair.jsonArray
                val ok = value.toString() == gold[i]
                val elapsed = time.jsonPrimitive.double
                require(elapsed.isFinite() && elapsed >= 0)
                put("${names[i]}Ok$n", if (ok) 1 else 0)
                if (ok) put("${names[i]}Ms$n", elapsed)
                else if (i !in 7..8 || i == 7 && present("npm") || i == 8 && present("cc")) {
                    put("requiredFailure", 1)
                }
            }
        }
    }
}.getOrNull()

/** 任何意外回退到真实会话工作区的请求都必须失败。 */
internal object NoSessionWorkspace : com.promenar.infinity.data.repository.WorkspaceCommandHost {
    override suspend fun <T> runCommandInWorkspace(
        workspaceRootUuid: String, sessionId: String?, block: suspend (File) -> T,
    ): com.promenar.infinity.data.repository.WorkspaceCommandOutcome<T> = error("基准不能打开会话目录")
}

internal suspend fun runExecutionSamples(
    context: android.content.Context,
    mode: SessionRunMode,
    suite: String,
    create: (com.promenar.infinity.data.workspace.SessionWorkspace.Directory, File,
        com.promenar.infinity.data.exec.BuiltinExecEnvironment) -> BuiltinExecService,
): JsonObject {
    val directory = Files.createTempDirectory(context.cacheDir.toPath(), "execution-bench-").toFile()
    try {
        val root = directory.resolve("work").apply { check(mkdir()) }.canonicalFile
        val home = directory.resolve("session").apply { check(mkdir()) }.canonicalFile
        val workspace = com.promenar.infinity.data.workspace.SessionWorkspace.Directory(
            com.promenar.infinity.data.local.db.entity.WorkspaceEntity(
                directory.name, com.promenar.infinity.data.local.db.entity.WorkspaceEntity.KIND_PROJECT,
                "执行基准", root.name, 0L,
            ), root,
        )
        val env = com.promenar.infinity.data.exec.BuiltinExecEnvironment(
            python = com.promenar.infinity.data.exec.PackagedPython.from(context),
            homeDirectory = directory.resolve("home"), tempDirectory = directory.resolve("tmp"),
            caBundle = { null }, skillsDirectory = directory.resolve("skills"), tailnetEnvironment = { emptyMap() },
        )
        return ExecutionSamples(root, mode, create(workspace, home, env)) {
            context.assets.open("diagnostics/bench.py").use { it.readBytes() }
        }.run(suite)
    } finally {
        // 按文件系统节点删除，不跟随工具目录内指向原生库的符号链接。
        Files.walk(directory.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
    }
}
