package com.promenar.infinity.desktop

import com.promenar.infinity.data.subagent.subagentRuntimePrompt
import com.promenar.infinity.data.exec.BuiltinCommandControl
import com.promenar.infinity.data.exec.BuiltinCommandRequest
import com.promenar.infinity.data.exec.BuiltinExecService
import com.promenar.infinity.data.jobs.BackgroundJobLocation
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.domain.jobs.BackgroundJobRunner
import com.promenar.infinity.domain.linux.LinuxRuntimeState
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.ui.chat.manager.SystemPromptSections
import com.promenar.infinity.ui.chat.manager.skills.PythonExecSkill
import com.promenar.infinity.ui.chat.manager.skills.ShellExecSkill
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

class DesktopCommandEnvAndPromptTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `登录和进程路径合并去重并把开发工具排在系统入口前`() {
        val home = directory("home")
        val local = home.resolve(".local/bin").path
        val clt = "/Library/Developer/CommandLineTools/usr/bin"
        val existing = setOf("/opt/homebrew/bin", local, clt)
        val path = DesktopShellPath.merge(
            "/custom/bin:/usr/bin/:/custom/bin:/bad\nentry", ":/process/bin:/usr/bin:/bin", home,
            isDirectory = { it.path in existing },
        )
        assertEquals(
            listOf("/custom/bin", "/process/bin", "/bin", "/opt/homebrew/bin", local, clt, "/usr/bin", "/usr/sbin", "/sbin"),
            path.split(':'),
        )
    }

    @Test
    fun `读取例外位于应用拒绝规则和核心敏感路径拒绝规则之间`() {
        val home = directory("home")
        val workspace = directory("workspace")
        val scratch = directory("scratch")
        val data = home.resolve("Library/Application Support/Infinity Deck").apply { mkdirs() }
        val skills = data.resolve("agent_skills").apply { mkdir() }

        for (policy in listOf(MacExecutionPolicy.READ_ONLY, MacExecutionPolicy.WORKSPACE_WRITE)) {
            val profile = MacSeatbeltProfileBuilder.build(
                policy, workspace, scratch, home,
                extraDeniedReadPaths = listOf(data, File(data, ".")),
                extraAllowedReadPaths = listOf(skills),
            )
            val lines = profile.lines()
            val xcrun = """(allow file-write* (regex #"^/private/var/folders/[^/]+/[^/]+/T/xcrun_db"))"""
            val dataDeny = """(deny file-read* (subpath "${data.canonicalPath}"))"""
            val skillsAllow = """(allow file-read* (subpath "${skills.canonicalPath}"))"""
            val allowedAt = lines.indexOf(skillsAllow)
            val xcrunAt = lines.indexOf(xcrun)
            assertTrue(xcrunAt > 0)
            assertEquals("""(allow file-write* (literal "/dev/null"))""", lines[xcrunAt - 1])
            assertEquals(1, lines.count { it == dataDeny })
            assertTrue(lines.indexOf(dataDeny) in (xcrunAt + 1) until allowedAt)
            assertTrue(lines.indexOf(dataDeny.replace("file-read*", "file-write*")) in 0 until allowedAt)
            assertFalse(skillsAllow.replace("file-read*", "file-write*") in lines)
            for (sensitive in listOf(home.resolve(".ssh"), data.resolve("db"), data.resolve("prefs"), data.resolve("secret-index.json"))) {
                val deny = """(deny file-read* (subpath "${sensitive.canonicalPath}"))"""
                assertTrue(lines.indexOf(deny) > allowedAt, deny)
                assertTrue(lines.indexOf(deny.replace("file-read*", "file-write*")) > allowedAt, deny)
            }
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `真实沙箱仅开放用户技能读取并允许系统 Git 查询版本`() = runBlocking<Unit> {
        val home = directory("home")
        val workspace = directory("workspace")
        val scratch = directory("scratch")
        val data = home.resolve("Library/Application Support/Infinity Deck").apply { mkdirs() }
        val skillFile = data.resolve("agent_skills").apply { mkdir() }.resolve("SKILL.md").apply { writeText("技能正文") }
        val dbFile = data.resolve("db").apply { mkdir() }.resolve("fixture").apply { writeText("数据库样本") }
        val alias = data.resolve("skills-alias")
        Files.createSymbolicLink(alias.toPath(), dbFile.parentFile.toPath())
        val executor = MacSeatbeltExecutor(home)

        for (policy in listOf(MacExecutionPolicy.READ_ONLY, MacExecutionPolicy.WORKSPACE_WRITE)) {
            suspend fun run(vararg command: String) = executor.execute(
                command.toList(), workspace, policy, scratch,
                extraEnv = mapOf("HOME" to home.canonicalPath, "PATH" to "/usr/bin:/bin"),
                extraDeniedReadPaths = listOf(data),
                inheritEnvironment = false,
                extraAllowedReadPaths = listOf(skillFile.parentFile, alias),
            )
            val skill = run("/bin/cat", skillFile.path)
            assertEquals(0, skill.exitCode, skill.stderr)
            assertEquals("技能正文", skill.stdout)
            for (file in listOf(dbFile, alias.resolve(dbFile.name))) {
                val denied = run("/bin/cat", file.path)
                assertTrue(denied.exitCode != null && denied.exitCode != 0, denied.stderr)
                assertEquals("", denied.stdout)
            }
            for (file in listOf(skillFile, dbFile, home.resolve("write-probe"))) {
                val denied = run("/bin/zsh", "-fc", "printf 改写 > \"\$1\"", "zsh", file.path)
                assertTrue(denied.exitCode != null && denied.exitCode != 0, denied.stderr)
            }
            assertFalse(home.resolve("write-probe").exists())
            assertEquals("技能正文", skillFile.readText())
            assertEquals("数据库样本", dbFile.readText())
            val git = run("/usr/bin/git", "--version")
            assertEquals(0, git.exitCode, git.stderr)
            assertTrue(git.stdout.startsWith("git version"))
            assertFalse(git.stderr.contains("xcrun_db"), git.stderr)
        }
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `前后台 Python 均可导入工作区模块`() = runBlocking<Unit> {
        val paths = DesktopAppPaths.fromBaseDir(directory("python-app")).apply { ensureCreated() }
        val sessionId = "python-session"
        val workspace = paths.workspacesDir.resolve(sessionId).apply { mkdir() }
        workspace.resolve("fixture_module.py").writeText("value = 42\n")
        val source = "import os, fixture_module; print(fixture_module.value); print(os.path.expanduser('~'))"
        val expected = listOf("42", File(System.getProperty("user.home")).canonicalPath)
        val runner = DesktopS2CommandExecutor(MacSeatbeltExecutor(), paths, pathResolver = { "/usr/bin:/bin" })
        val service: BuiltinExecService =
            DesktopBuiltinExecService(runner, root = { workspace }, mode = { SessionRunMode.BUILTIN }, vault = SessionSecretVault())
        val foreground = service.runPython("python-root", sessionId, source, null, 5)
        assertTrue(foreground.succeeded, foreground.stderr)
        assertEquals(expected, foreground.stdout.trimEnd().lines())

        val prepared = service.prepareBackgroundCommand(
            BackgroundJobRunner.PYTHON, source, null,
            BackgroundJobLocation(workspace, workspace, isolated = true, termuxShared = false, sessionId = sessionId),
            minutes = 1, sessionId = sessionId,
        )
        assertEquals(listOf("-B", "-c", source), prepared.request.argv.drop(1))
        val background = runner.execute(prepared.request, BuiltinCommandControl())
        assertEquals(0, background.exitCode, background.stderr)
        assertEquals(expected, background.stdout.trimEnd().lines())
        assertFalse(workspace.resolve("__pycache__").exists())
    }

    @Test
    @EnabledOnOs(OS.MAC)
    fun `命令注入真实家目录与技能路径并只开放当前私有工作区`() = runBlocking<Unit> {
        val home = directory("home")
        val paths = DesktopAppPaths.fromBaseDir(directory("app")).apply { ensureCreated() }
        val workspace = paths.workspacesDir.resolve("session").apply { mkdir() }
        val siblingFile = paths.workspacesDir.resolve("other").apply { mkdir() }.resolve("fixture").apply { writeText("独立会话") }
        val skills = paths.dataDir.resolve("agent_skills").apply { mkdir() }
        skills.resolve("SKILL.md").writeText("技能正文")
        val injectedPath = "/opt/homebrew/bin:${home.resolve(".local/bin").path}:/usr/bin:/bin"
        val runner = DesktopS2CommandExecutor(MacSeatbeltExecutor(home), paths, userHome = home, pathResolver = { injectedPath })
        val dollar = '$'
        val command = """
            printf '%s\n' "${dollar}HOME" ~ "${dollar}SHELL" "${dollar}INFINITY_WORKSPACE" "${dollar}INFINITY_SKILLS" "${dollar}PATH" "${dollar}TMPDIR" "${dollar}XDG_CACHE_HOME"
            printf '%s\n' "${dollar}LANG" "${dollar}GIT_CONFIG_GLOBAL" "${dollar}USER" "${dollar}{PYTHONNOUSERSITE-unset}"
            printf ok > workspace-probe || exit 1
            printf tmp > "${dollar}TMPDIR/probe" || exit 2
            printf cache > "${dollar}XDG_CACHE_HOME/probe" || exit 3
            /bin/cat "${dollar}INFINITY_SKILLS/SKILL.md" || exit 4
            if (printf denied > ~/write-probe); then exit 5; fi
            if /bin/cat "${dollar}1"; then exit 6; fi
        """.trimIndent()
        val result = runner.execute(
            BuiltinCommandRequest(
                listOf("/bin/zsh", "-fc", command, "zsh", siblingFile.path), workspace,
                mapOf("LANG" to "C", "GIT_CONFIG_GLOBAL" to "/dev/null"), timeoutSeconds = 5,
            ),
            BuiltinCommandControl(),
        )
        assertEquals(0, result.exitCode, result.stderr)
        val lines = result.stdout.lines()
        assertEquals(listOf(home.canonicalPath, home.canonicalPath, "/bin/zsh", workspace.canonicalPath, skills.canonicalPath, injectedPath), lines.take(6))
        val scratch = File(lines[6])
        assertEquals(paths.cachesDir.canonicalFile, scratch.parentFile.canonicalFile)
        assertEquals(scratch.resolve("cache").path, lines[7])
        assertEquals(listOf("C", "/dev/null"), lines.subList(8, 10))
        System.getProperty("user.name")?.takeIf(String::isNotBlank)?.let { assertEquals(it, lines[10]) }
        assertEquals(listOf("unset", "技能正文"), lines.drop(11))
        assertEquals("ok", workspace.resolve("workspace-probe").readText())
        assertFalse(home.resolve("write-probe").exists())
        assertFalse(scratch.exists())

        // 跨端同步恢复的私有工作区（no-backup/backup-restore-runtime-v1/...）也只开放自身子树，仍隔离同级目录与数据库。
        val restored = paths.dataDir.resolve("no-backup/backup-restore-runtime-v1/restore-1/root-a").apply { mkdirs() }
        val otherRestored = paths.dataDir.resolve("no-backup/backup-restore-runtime-v1/restore-1/root-b").apply { mkdirs() }
            .resolve("secret.txt").apply { writeText("其它恢复根") }
        val restoredResult = runner.execute(
            BuiltinCommandRequest(
                listOf(
                    "/bin/zsh", "-fc",
                    "printf restored-ok > ok.txt || exit 1; if /bin/cat \"\$1\"; then exit 2; fi",
                    "zsh", otherRestored.path,
                ),
                restored,
                emptyMap(),
                timeoutSeconds = 5,
            ),
            BuiltinCommandControl(),
        )
        assertEquals(0, restoredResult.exitCode, restoredResult.stderr)
        assertEquals("restored-ok", restored.resolve("ok.txt").readText())
    }

    @Test
    fun `桌面提示词和工具描述使用 macOS 路径且 Android 提示保留原锚点`() {
        val workspace = "/fixtures/desktop-workspace"
        val skills = "/fixtures/agent_skills"
        val tools = setOf("shell_exec", "python_exec", "git_exec", "read_file")
        fun sections(isDesktop: Boolean) = listOf(
            SystemPromptSections.chatRuntimeEnvironment("测试模型", isDesktop = isDesktop),
            SystemPromptSections.runtimeEnvironment(
                "测试模型", builtinWorkspacePath = workspace, builtinUserSkillsPath = skills, isDesktop = isDesktop,
            ),
            SystemPromptSections.shellRuntimeGuidance(LinuxRuntimeState.NotInstalled(0), isDesktop = isDesktop),
            SystemPromptSections.permissions(ExecutionMode.WORKSPACE, isDesktop = isDesktop),
            SystemPromptSections.toolGuidance(tools, generic = false, builtinWorkspacePath = workspace, isDesktop = isDesktop),
        ).joinToString("\n")
        val desktop = sections(true)
        for (anchor in listOf("macOS 桌面应用", "Seatbelt", "/bin/zsh", workspace, skills, "$workspace/.agents/skills", "infinity-deck", "宿主机 python3", "宿主机 git", "install_skill", "production_update", "EXEC_BLOCKED_CATASTROPHIC_COMMAND")) {
            assertTrue(anchor in desktop, anchor)
        }
        val androidOnly = listOf("/system/bin/sh", "Android UID", "Termux", "dulwich", "/mnt/skills", "Sideload arm64", "真实 Android 路径", "agents_write", "request_knowledge_access", "resolve_startup_issue")
        for (anchor in androidOnly) assertFalse(anchor in desktop, anchor)
        val android = sections(false)
        for (anchor in listOf("运行在 Android 应用内", "真实 Android 路径", "/system/bin/sh", "Android UID", "Termux 身份", "Sideload arm64", "agents_write")) {
            assertTrue(anchor in android, anchor)
        }
        assertFalse("Seatbelt" in android)
        val desktopFromSyncedMode = SystemPromptSections.runtimeEnvironment("测试模型", runMode = SessionRunMode.LINUX, isDesktop = true)
        assertTrue("macOS 桌面内置" in desktopFromSyncedMode)
        assertFalse("/mnt/skills" in desktopFromSyncedMode)
        val desktopFullAccess = SystemPromptSections.permissions(ExecutionMode.FULL_ACCESS, isDesktop = true)
        assertTrue("免批准档" in desktopFullAccess && "默认在 macOS 宿主直接执行" in desktopFullAccess)
        assertTrue("sandbox_mode=\"workspace_write\"" in desktopFullAccess)
        assertTrue("install_skill" in desktopFullAccess && "EXEC_BLOCKED_CATASTROPHIC_COMMAND" in desktopFullAccess)
        assertFalse("agents_write" in desktopFullAccess)
        val desktopFullAccessEnvironment = SystemPromptSections.runtimeEnvironment("测试模型", mode = ExecutionMode.FULL_ACCESS, isDesktop = true)
        assertTrue("权限档：免批准" in desktopFullAccessEnvironment)
        assertFalse("默认使用 Seatbelt" in desktopFullAccessEnvironment)

        DesktopAppGraph.createEphemeral(DesktopAppPaths.fromBaseDir(directory("prompt-graph"))).use { graph ->
            val service = graph.builtinExecService
            val shell = ShellExecSkill(service).description
            val python = PythonExecSkill(service).description
            val git = graph.skillRegistry.getAllSkills().single { it.name == "git_exec" }.description
            assertTrue("宿主机 git" in git && "Seatbelt" in git)
            for (description in listOf(shell, python)) {
                for (anchor in listOf("Seatbelt", "\$INFINITY_WORKSPACE", "\$INFINITY_SKILLS", "\$TMPDIR", "background:true", "job_*")) {
                    assertTrue(anchor in description, anchor)
                }
                for (anchor in androidOnly + "toybox") assertFalse(anchor in description, anchor)
            }
            assertTrue("/bin/zsh" in shell)
            assertTrue("/usr/bin/ssh" in shell)
            val ssh = graph.skillRegistry.getAllSkills().single { it.name == "ssh_exec" }.description
            assertTrue("应用内 SSH 主机" in ssh && "macOS 本机 SSH 别名" in ssh)
            assertTrue("宿主机 python3" in python && "sys.path" in python)
            val androidShell = ShellExecSkill(service, isDesktop = false).description
            val androidPython = PythonExecSkill(service, isDesktop = false).description
            assertTrue("/system/bin/sh" in androidShell && "toybox" in androidShell)
            assertTrue("dulwich" in androidPython && "termux_exec" in androidPython)
            assertFalse("Seatbelt" in androidShell + androidPython)
        }
    }

    @Test
    fun `桌面主代理与子代理都知道如何使用本机 SSH 和申请宿主权限`() {
        val riskPrompt = SystemPromptSections.permissions(ExecutionMode.WORKSPACE, isDesktop = true)
        val subagentRiskPrompt = subagentRuntimePrompt(null, ExecutionMode.WORKSPACE, SessionRunMode.BUILTIN)
        for (prompt in listOf(riskPrompt, subagentRiskPrompt)) {
            for (anchor in listOf("/usr/bin/ssh", "BatchMode=yes", "ssh_exec", "sandbox_mode=\"unrestricted\"", "escalation_reason", "直接提交", "核对", "审批被拒")) {
                assertTrue(anchor in prompt, anchor)
            }
        }
        val subagentFullAccess = subagentRuntimePrompt(null, ExecutionMode.FULL_ACCESS, SessionRunMode.BUILTIN)
        assertTrue("默认在 macOS 宿主直接执行" in subagentFullAccess)
        val android = SystemPromptSections.permissions(ExecutionMode.WORKSPACE, isDesktop = false)
        assertFalse("/usr/bin/ssh" in android || "escalation_reason" in android)
    }

    private fun directory(name: String): File = Files.createDirectory(temporary.resolve(name)).toRealPath().toFile()
}
