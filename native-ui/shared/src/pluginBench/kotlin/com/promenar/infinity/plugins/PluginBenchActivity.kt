package com.promenar.infinity.plugins

import android.app.Activity
import android.os.Bundle
import com.promenar.infinity.InfinityApplication
import com.promenar.infinity.data.exec.*
import com.promenar.infinity.data.jobs.BackgroundJobLocation
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.plugins.PluginStore
import com.promenar.infinity.data.workspace.SessionWorkspace
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.linux.*
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.startup.diagnostics.NoSessionWorkspace
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/** 仅供 DUMP 调用。限隔离身份、签名目录和固定样本，不接受脚本、路径或地址。 */
class PluginBenchActivity : Activity() {
    private companion object { val running = AtomicBoolean() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val linux = packageName == "com.promenar.infinity.debug.linuxlab"
        val action = intent.action
        if ((!linux && packageName != "com.promenar.infinity.debug.barelab") ||
            action !in EcosystemLab.cases && action !in setOf("lab.CATALOG", "lab.FLOWS", "lab.SPEED", "lab.HOSTED", "lab.EXTENSIONS", "lab.ICONS", "lab.RUN", "lab.TOOLS", if (linux) "lab.PREPARE" else "lab.ENABLE") &&
                !(linux && action in setOf("lab.BUILD", "lab.LIBS")) ||
            !running.compareAndSet(false, true)) return finish()
        val app = application as InfinityApplication
        thread {
            val result = JSONObject()
            try {
                if (action == "lab.CATALOG") {
                    runBlocking { inspectCatalog(app, result) }
                } else if (action == "lab.SPEED") {
                    runBlocking { PluginSpeedLab.run(app, result) }
                } else if (action == "lab.ICONS") {
                    EcosystemLab.icons(this, result)
                } else if (action != null && action in EcosystemLab.cases) {
                    val group = if (action in setOf("lab.FIXED", "lab.REUSE")) "fixed" else "agent"
                    val dir = filesDir.resolve("eco-$group")
                    if (action == "lab.FIXED" || action == "lab.AGENT") {
                        if (dir.exists()) Files.move(dir.toPath(),
                            filesDir.resolve("eco-$group-" + java.util.UUID.randomUUID()).toPath())
                        check(dir.mkdir())
                    } else {
                        check(dir.resolve("work").isDirectory)
                    }
                    runBlocking { measure(app, linux, dir, result, false, action) }
                } else if (linux && action == "lab.PREPARE") {
                    val runtime = app.linux.runtime
                    if (runtime.state.value !is LinuxRuntimeState.Ready) {
                        runtime.startInstall(LinuxInstallOptions(optionalPackages =
                            setOf(LinuxOptionalPackage.PYTHON3, LinuxOptionalPackage.NODEJS)))
                        for (i in 1..300) {
                            if (runtime.state.value is LinuxRuntimeState.Ready) break
                            Thread.sleep(1000)
                        }
                    }
                    result.put("linux", runtime.state.value.javaClass.simpleName)
                } else if (linux && action == "lab.LIBS") {
                    val packages = app.linux.packages
                    runBlocking {
                        check(packages.refreshIndex().success)
                        for (name in listOf("py3-pillow", "py3-lxml", "py3-orjson", "py3-numpy",
                                "py3-pandas", "py3-scipy", "py3-matplotlib")) {
                            result.put(name, packages.install(listOf(name), LinuxPackageOrigin.User).success)
                        }
                    }
                } else if (linux && action == "lab.BUILD") {
                    val packages = app.linux.packages
                    val success = runBlocking {
                        packages.refreshIndex().success &&
                            packages.install(listOf("build-base"), LinuxPackageOrigin.User).success
                    }
                    result.put("buildBase", success)
                } else if (action == "lab.HOSTED") {
                    val store = checkNotNull(PluginStore.get(app))
                    runBlocking {
                        store.refresh()
                        for (row in store.records()) {
                            if (row.version != null || !row.compatible) continue
                            val file = store.download(row.entry) { _, _ -> }
                            try {
                                store.verifyHandoff(file, row.entry)
                                result.put(row.entry.id, file.length())
                            } finally {
                                file.delete()
                            }
                        }
                    }
                } else if (action == "lab.ENABLE") {
                    val store = checkNotNull(PluginStore.get(app))
                    store.records().forEach { row ->
                        if (row.version != null && !row.update && row.trusted && row.compatible) {
                            result.put(row.entry.id, runCatching { store.setEnabled(row.entry, true) }
                                .exceptionOrNull()?.javaClass?.simpleName ?: "enabled")
                        }
                    }
                    result.put("active", PluginStore.enabled(app).size)
                } else {
                    val dir = Files.createTempDirectory(cacheDir.toPath(), "plugin-bench-").toFile()
                    try {
                        runBlocking { measure(app, linux, dir, result, action == "lab.TOOLS", extensions = action == "lab.EXTENSIONS", flows = action == "lab.FLOWS") }
                    } finally {
                        Files.walk(dir.toPath()).use { paths ->
                            paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
                        }
                    }
                }
            } catch (e: Exception) {
                result.put("error", e.javaClass.simpleName)
                result.put("line", e.stackTrace.firstOrNull()?.lineNumber)
            } finally {
                try {
                    val tmp = filesDir.resolve("bench.tmp")
                    tmp.writeText(result.toString())
                    check(tmp.renameTo(filesDir.resolve("bench.json")))
                } finally {
                    running.set(false)
                    runOnUiThread { finish() }
                }
            }
        }
    }

    private suspend fun measure(app: InfinityApplication, linux: Boolean, dir: File, result: JSONObject, tools: Boolean, eco: String? = null, extensions: Boolean = false, flows: Boolean = false) {
        val n = File(applicationInfo.nativeLibraryDir)
        val proot = ZipFile(applicationInfo.sourceDir).use { zip ->
            zip.entries().asSequence().any { it.name.contains("proot") || it.name.contains("alpine-minirootfs") }
        } || n.resolve("libnxproot.so").exists()
        result.put("proot", proot)
        check(proot == linux)
        if (!linux) result.put("active", PluginStore.enabled(app).size)
        val mode = if (linux) SessionRunMode.LINUX else SessionRunMode.BUILTIN
        val runner = app.backgroundCommandRunner
        val git = checkNotNull(app.hostGit)
        val bridge = checkNotNull(app.hostToolBridge)
        val root = dir.resolve("work").apply { check((eco != null && isDirectory) || mkdir()) }.canonicalFile
        val home = dir.resolve("home").apply { check((eco != null && isDirectory) || mkdir()) }
        val id = dir.name
        val workspace = SessionWorkspace.Directory(
            WorkspaceEntity(id, WorkspaceEntity.KIND_PROJECT, "基准", root.name, 0L), root)
        val service = BuiltinExecService(workspace = NoSessionWorkspace, runner = runner,
            environment = BuiltinExecEnvironment.create(app, pipEnabled = !linux),
            sessionWorkspace = { workspace }, sessionMode = { mode }, sessionHome = { home },
            linuxRuntime = if (linux) app.linux.runtime else null, hostBridge = bridge, hostGit = git)
        if (eco != null) return EcosystemLab.run(this, service, mode, id, root, eco, result)
        if (flows) {
            // 仅在两个隔离调试身份读取通过 run-as 预置并经主机核对的样本。
            val input = filesDir.resolve("flow-input")
            check(input.isDirectory && !Files.isSymbolicLink(input.toPath()))
            input.walkTopDown().forEach { file ->
                check(!Files.isSymbolicLink(file.toPath()))
                if (file.isFile) file.copyTo(root.resolve(file.relativeTo(input)))
            }
        }
        val sample = if (flows) "workflows.py" else if (extensions) "extensions.py" else if (tools) "toolbench.py" else "suite.py"
        for (name in listOf("diagnostics/bench.py", sample)) {
            assets.open(name).use { source ->
                root.resolve(name.substringAfterLast('/')).outputStream().use { source.copyTo(it) }
            }
        }
        val start = System.nanoTime()
        val args = if (linux && extensions) " --linux" else ""
        val run = service.runShell(id, id, "python3 -B $sample$args", null, if (extensions || flows) 240 else 120, expectedMode = mode)
        result.put("durationMs", (System.nanoTime() - start) / 1000000)
        result.put("exit", run.exitCode)
        val report = root.resolve("report.json")
        if (report.isFile) result.put("tasks", JSONObject(report.readText()))
        if (tools || extensions || flows) return
        result.put("skill", runCatching {
            val skill = app.skillCatalog.scan(null).skills.first { it.name == "infinity-deck" }
            app.skillCatalog.readDocument(skill) != null &&
                app.skillCatalog.readFile(skill, "references/command-execution.md").isNotBlank()
        }.getOrDefault(false))
        val job = service.prepareBackgroundCommand(
            if (linux) BackgroundJobRunner.LINUX else BackgroundJobRunner.SHELL,
            "sleep 5; printf done67 > done.txt", null, BackgroundJobLocation(root, root, false, false, id), 1, id)
        try {
            var started = false
            val output = runner.runBackground(job.request, BuiltinCommandControl(),
                dir.resolve("job.log"), dir.resolve("job.pid"), { started = true }, null, null)
            check(started && !output.timedOut && output.exitCode == 0)
            job.afterRun()
            result.put("background", root.resolve("done.txt").let { it.isFile && it.readText() == "done67" })
        } finally {
            job.close()
        }
    }
}
