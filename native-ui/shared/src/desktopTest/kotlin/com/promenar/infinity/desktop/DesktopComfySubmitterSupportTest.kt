package com.promenar.infinity.desktop

import com.promenar.infinity.data.mediagen.comfy.ComfyFailure
import com.promenar.infinity.data.mediagen.comfy.ComfySubmitterRunner
import com.promenar.infinity.data.mediagen.comfy.ComfySubmitterRuntime
import com.promenar.infinity.data.mediagen.comfy.FileComfySubmitterFileStore
import com.promenar.infinity.data.skills.FileSkillCatalog
import com.promenar.infinity.domain.mediagen.ComfySubmitterScript
import com.promenar.infinity.domain.mediagen.SubmitterInvocationProtocol
import com.promenar.infinity.domain.mediagen.SubmitterSourceKind
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopComfySubmitterSupportTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `Python 优先使用 Homebrew 然后使用自定义路径与系统工具`() {
        val home = temporary.resolve("home").toFile()
        val brew = "/opt/homebrew/bin/python3"
        val local = "/usr/local/bin/python3"
        val login = "/test/login/bin/python3"
        val process = "/test/process/bin/python3"
        val clt = "/Library/Developer/CommandLineTools/usr/bin/python3"
        val system = "/usr/bin/python3"
        val candidates = listOf(brew, local, login, process, clt, system)
        for ((index, expected) in candidates.withIndex()) {
            val launch = requireNotNull(resolveDesktopSubmitterPythonLaunch(
                loginPath = "/test/login/bin",
                processPath = "/usr/bin:/test/process/bin",
                home = home,
                fileExists = { it.path in candidates },
                isExecutable = { it.path in candidates.drop(index) },
                isDirectory = { true },
            ))
            assertEquals(listOf(expected, "-B"), launch.commandPrefix)
            assertEquals(setOf("macos", "darwin", "posix"), launch.platforms)
            assertEquals(setOf("PATH", "PYTHONUTF8", "LANG"), launch.environment.keys)
            assertEquals("1", launch.environment["PYTHONUTF8"])
            assertEquals("en_US.UTF-8", launch.environment["LANG"])
            assertNull(launch.bundledToolsDir)
            val path = launch.environment.getValue("PATH").split(File.pathSeparator)
            assertTrue(home.resolve(".local/bin").path in path)
            assertTrue(path.indexOf(File(clt).parent) in 0 until path.indexOf(File(system).parent))
        }
    }

    @Test
    fun `Python 文件缺失或不可执行时返回空`() {
        assertNull(resolveDesktopSubmitterPythonLaunch(
            processPath = "",
            home = temporary.toFile(),
            fileExists = { false },
            isExecutable = { true },
            isDirectory = { false },
        ))
        assertNull(resolveDesktopSubmitterPythonLaunch(
            processPath = "",
            home = temporary.toFile(),
            fileExists = { true },
            isExecutable = { false },
            isDirectory = { false },
        ))
    }

    @Test
    fun `Runner 用合并的 PATH 检测可执行工具并启用 Python`() = runBlocking<Unit> {
        val home = temporary.toFile()
        val localBin = home.resolve(".local/bin").apply { mkdirs() }
        val processBin = home.resolve("process-bin").apply { mkdir() }
        assertTrue(localBin.resolve("ffmpeg").apply { writeText("#!/bin/sh\n") }.setExecutable(true))
        assertTrue(processBin.resolve("ffprobe").apply { writeText("#!/bin/sh\n") }.setExecutable(true))
        processBin.resolve("comfy_non_executable_test_tool").writeText("")
        val launch = requireNotNull(resolveDesktopSubmitterPythonLaunch(
            processPath = processBin.path,
            home = home,
            fileExists = { it.path == "/opt/homebrew/bin/python3" },
            isExecutable = { true },
        ))
        val runner = ComfySubmitterRunner(
            FileComfySubmitterFileStore(home.resolve("submitters")), home.resolve("scratch"), { launch },
        )
        assertTrue(runner.isPythonAvailable)
        assertEquals(
            mapOf("ffmpeg" to true, "ffprobe" to true, "comfy_non_executable_test_tool" to false),
            runner.checkTools(
                ComfySubmitterRuntime.BUILTIN_PYTHON, listOf("ffmpeg", "ffprobe", "comfy_non_executable_test_tool"),
            ),
        )
    }

    @Test
    fun `宿主机 Python 通过语法编译和 payload 干跑`() = runBlocking<Unit> {
        val launch = resolveDesktopSubmitterPythonLaunch()
        assumeTrue(launch != null)
        val availableLaunch = requireNotNull(launch)
        val version = ProcessBuilder(availableLaunch.commandPrefix + "--version").apply {
            environment().clear()
            environment().putAll(availableLaunch.environment)
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start()
        try {
            assumeTrue(version.waitFor(5, TimeUnit.SECONDS) && version.exitValue() == 0)
        } finally {
            if (version.isAlive) version.destroyForcibly()
        }

        val files = FileComfySubmitterFileStore(temporary.resolve("submitters").toFile())
        val sha = files.saveFiles(
            hostId = "host", scriptId = "probe", fileName = "probe.py",
            sourceText = """
                import json, os, sys
                from pathlib import Path
                assert sys.argv[1] == "--payload"
                assert json.loads(Path(sys.argv[2]).read_text(encoding="utf-8"))["dry_run"]
                assert os.environ["PYTHONUTF8"] == "1"
                print("desktop dry run ok")
            """.trimIndent(),
        )
        val runner = ComfySubmitterRunner(files, temporary.resolve("scratch").toFile(), { availableLaunch })
        val result = runner.dryRunScript(ComfySubmitterScript(
            scriptId = "probe",
            hostId = "host",
            fileName = "probe.py",
            sourceKind = SubmitterSourceKind.AGENT_AUTHORED,
            protocol = SubmitterInvocationProtocol.PAYLOAD_JSON,
            sha256 = sha,
        ))
        assertTrue(result.success, result.summary)
        assertTrue("desktop dry run ok" in result.stdoutTail)
    }

    @Test
    fun `按工作区别名和绝对路径暂存并过滤缓存及过深文件`() = runBlocking<Unit> {
        val fixture = fixture()
        val source = fixture.workspace.resolve("inputs")
        write(source, "one.txt", "一")
        write(source, "nested/two.txt", "二")
        write(source, "a/b/c/four.txt", "四")
        write(source, "a/b/c/d/too-deep.txt", "过深")
        write(source, ".git/config", "忽略")
        write(source, "__pycache__/nested/cache.txt", "忽略")
        write(source, "nested/helper.pyc", "忽略")
        listOf("/workspace/inputs/", source.absolutePath, "/inputs", "inputs").forEachIndexed { index, path ->
            val dest = temporary.resolve("stage-$index").toFile()
            assertTrue(fixture.support.stageWorkspaceDirectory("session", path, dest))
            assertEquals(
                setOf("one.txt", "nested/two.txt", "a/b/c/four.txt"),
                dest.walkTopDown().filter(File::isFile).map { it.relativeTo(dest).invariantSeparatorsPath }.toSet(),
            )
            assertEquals("二", dest.resolve("nested/two.txt").readText())
        }
        val rootDest = temporary.resolve("stage-root").toFile()
        assertTrue(fixture.support.stageWorkspaceDirectory("session", "/workspace", rootDest))
        assertEquals("一", rootDest.resolve("inputs/one.txt").readText())
    }

    @Test
    fun `拒绝越界来源且递归暂存不复制符号链接`() = runBlocking<Unit> {
        val fixture = fixture()
        val outside = temporary.resolve("outside").toFile().apply { mkdir() }
        val secret = write(outside, "private.txt", "外部文件")
        val inputs = fixture.workspace.resolve("inputs").apply { mkdir() }
        Files.createSymbolicLink(inputs.resolve("escaped-dir").toPath(), outside.toPath())
        Files.createSymbolicLink(inputs.resolve("escaped-file").toPath(), secret.toPath())
        val dest = temporary.resolve("staged").toFile()
        assertFalse(fixture.support.stageWorkspaceDirectory("session", "/workspace/inputs/../inputs", dest))
        assertFalse(fixture.support.stageWorkspaceDirectory("session", "/workspace/inputs/escaped-dir", dest))
        assertFalse(fixture.support.stageWorkspaceDirectory("session", outside.absolutePath, dest))
        assertFalse(fixture.support.stageWorkspaceDirectory("other", "inputs", dest))
        assertFalse(fixture.support.stageWorkspaceDirectory("session", "https://invalid.example/inputs", dest))
        assertTrue(fixture.support.stageWorkspaceDirectory("session", "/workspace/inputs", dest))
        assertTrue(dest.list().orEmpty().isEmpty())
        assertNull(fixture.support.readWorkspaceFile("session", "/workspace/inputs/escaped-file"))
    }

    @Test
    fun `暂存超出文件数或总字节上限时返回失败`() = runBlocking<Unit> {
        val fixture = fixture()
        repeat(257) { write(fixture.workspace, "count/$it.txt", "") }
        val oversized = write(fixture.workspace, "bytes/large.bin", "")
        RandomAccessFile(oversized, "rw").use { it.setLength(512L * 1024 * 1024 + 1) }
        val dest = temporary.resolve("staged").toFile()
        assertFalse(fixture.support.stageWorkspaceDirectory("session", "count", dest))
        assertFalse(fixture.support.stageWorkspaceDirectory("session", "bytes", dest))
        assertTrue(dest.list().orEmpty().isEmpty())
    }

    @Test
    fun `按路径读取工作区脚本并拒绝 URI 穿越及超限文件`() = runBlocking<Unit> {
        val fixture = fixture()
        val file = write(fixture.workspace, "scripts/entry.py", "# 提交器\n")
        for (path in listOf("scripts/entry.py", "/scripts/entry.py", "/workspace/scripts/entry.py", file.absolutePath)) {
            assertArrayEquals(file.readBytes(), fixture.support.readWorkspaceFile("session", path))
        }
        val large = write(fixture.workspace, "large.py", "")
        RandomAccessFile(large, "rw").use { it.setLength(4L * 1024 * 1024 + 1) }
        assertTrue("4 MiB" in assertFailure<IllegalArgumentException> {
            fixture.support.readWorkspaceFile("session", "large.py")
        }.message.orEmpty())
        assertTrue("不接受外部 URI" in assertFailure<IllegalArgumentException> {
            fixture.support.readWorkspaceFile("session", "https://invalid.example/entry.py")
        }.message.orEmpty())
        assertFailure<IllegalArgumentException> {
            fixture.support.readWorkspaceFile("session", "scripts/../scripts/entry.py")
        }
    }

    @Test
    fun `已启用技能可暂存读取及打包 未启用技能被拒绝`() = runBlocking<Unit> {
        val fixture = fixture()
        val skill = fixture.installSkill(enabled = false)
        val skillRoot = fixture.catalog.userRoot.resolve(skill.name)
        val skillPath = "/skills/${skill.name}"
        val dest = temporary.resolve("skills-staged").toFile()
        assertFalse(fixture.support.stageWorkspaceDirectory("session", skillPath, dest))
        assertFailure<IllegalArgumentException> {
            fixture.support.readWorkspaceFile("session", "$skillPath/scripts/entry.py")
        }
        assertFailure<ComfyFailure> {
            fixture.support.importSkillSubmitter("session", skill.name, "scripts/entry.py", emptyList())
        }
        fixture.catalog.setEnabled(skill, true)
        write(skillRoot, "scripts/.git/config", "忽略")
        write(skillRoot, "scripts/__pycache__/cache.pyc", "忽略")
        write(skillRoot, "scripts/helper.pyc", "忽略")
        for ((index, path) in listOf(skillPath, "/mnt$skillPath", skillRoot.canonicalPath).withIndex()) {
            val target = temporary.resolve("skill-stage-$index").toFile()
            assertTrue(fixture.support.stageWorkspaceDirectory("session", "$path/scripts", target))
            assertEquals("print('ok')", target.resolve("entry.py").readText())
            assertEquals(setOf("entry.py", "helper.py"), target.list().orEmpty().toSet())
            assertArrayEquals(
                "print('ok')".encodeToByteArray(), fixture.support.readWorkspaceFile("session", "$path/scripts/entry.py"),
            )
        }
        val bundle = fixture.support.importSkillSubmitter("session", skill.name, "scripts/entry.py", emptyList())
        assertEquals("scripts/entry.py", bundle.entryFileName)
        assertEquals("print('ok')", bundle.sourceText)
        assertEquals(setOf("scripts/helper.py", "assets/data.bin"), bundle.supportFiles.keys)
        assertArrayEquals(byteArrayOf(0, -1), bundle.supportFiles["assets/data.bin"])
        val explicit = fixture.support.importSkillSubmitter("session", skill.name, "scripts/entry.py", listOf("references"))
        assertEquals(setOf("references/reference.txt"), explicit.supportFiles.keys)
    }

    @Test
    fun `技能导入拒绝路径穿越 符号链接和超限主脚本`() = runBlocking<Unit> {
        val fixture = fixture()
        val skill = fixture.installSkill(enabled = true)
        val entry = "scripts/entry.py"
        assertFailure<IllegalArgumentException> {
            fixture.support.importSkillSubmitter("session", skill.name, "scripts/../../outside.py", emptyList())
        }
        assertFailure<IllegalArgumentException> {
            fixture.support.importSkillSubmitter("session", skill.name, entry, listOf("../outside.py"))
        }
        val skillRoot = fixture.catalog.userRoot.resolve(skill.name)
        RandomAccessFile(skillRoot.resolve(entry), "rw").use { it.setLength(512L * 1024 + 1) }
        assertTrue("512 KiB" in assertFailure<IllegalArgumentException> {
            fixture.support.importSkillSubmitter("session", skill.name, entry, emptyList())
        }.message.orEmpty())
        val outside = write(temporary.toFile(), "outside.py", "外部文件")
        Files.createSymbolicLink(skillRoot.resolve("scripts/escape.py").toPath(), outside.toPath())
        assertFailure<ComfyFailure> {
            fixture.support.importSkillSubmitter("session", skill.name, "scripts/escape.py", emptyList())
        }
    }

    private fun fixture(): Fixture {
        val workspace = temporary.resolve("workspace").toFile().apply { mkdir() }
        val catalog = FileSkillCatalog(
            temporary.resolve("skills").toFile(),
            DesktopKeyValueStoreFactory(temporary.resolve("preferences").toFile()).open("test"),
            temporary.resolve("skill-state").toFile(),
        )
        val support = DesktopComfySubmitterSupport(catalog) { sessionId ->
            workspace.takeIf { sessionId == "session" }
        }
        return Fixture(workspace, catalog, support)
    }

    private data class Fixture(
        val workspace: File,
        val catalog: FileSkillCatalog,
        val support: DesktopComfySubmitterSupport,
    ) {
        suspend fun installSkill(enabled: Boolean) = catalog.installApproved(
            mapOf(
                "SKILL.md" to "---\nname: comfy-test\ndescription: 测试技能目录。\n---\n正文\n".encodeToByteArray(),
                "scripts/entry.py" to "print('ok')".encodeToByteArray(),
                "scripts/helper.py" to "# 配套模块".encodeToByteArray(),
                "assets/data.bin" to byteArrayOf(0, -1),
                "references/reference.txt" to "说明".encodeToByteArray(),
            ),
            enableAfterInstall = enabled,
        )
    }

    private fun write(root: File, path: String, text: String): File = root.resolve(path).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private inline fun <reified E : Throwable> assertFailure(block: () -> Unit): E =
        assertInstanceOf(E::class.java, runCatching(block).exceptionOrNull())
}
