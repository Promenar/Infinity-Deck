package com.promenar.infinity.desktop

import com.promenar.infinity.data.exec.DesktopCommandAccess
import com.promenar.infinity.data.secret.SessionSecretVault
import com.promenar.infinity.domain.model.ExecutionMode
import com.promenar.infinity.domain.model.SessionRunMode
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.ServerSocketChannel
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledOnOs
import org.junit.jupiter.api.condition.OS
import org.junit.jupiter.api.io.TempDir

@EnabledOnOs(OS.MAC)
class DesktopHostSshEnvironmentTest {
    @TempDir lateinit var temporary: Path

    @Test
    fun `仅传递有效的代理套接字并在继承值失效时查询登录会话`() {
        val notSocket = Files.createFile(temporary.resolve("regular"))
        withTestSocket { socket ->
            val expected = mapOf("SSH_AUTH_SOCK" to socket)
            assertEquals(expected, resolveDesktopSshEnvironment(socket) { error("已有可用代理") })
            for (stale in listOf(null, "", "relative", "bad\u0000path", temporary.toString(), notSocket.toString())) {
                assertEquals(expected, resolveDesktopSshEnvironment(stale) { socket })
                assertTrue(resolveDesktopSshEnvironment(stale) { null }.isEmpty())
            }
        }
        assertTrue(resolveDesktopSshEnvironment(null) { notSocket.toString() }.isEmpty())
    }

    @Test
    fun `本机别名及代理仅供免批准或已获单次批准的命令使用`() = runBlocking<Unit> {
        val home = Files.createDirectory(temporary.resolve("home")).toFile()
        home.resolve(".ssh").mkdir()
        home.resolve(".ssh/config").writeText("Host deck-sample\n  HostName 127.0.0.1\n  Port 20222\n")
        val paths = DesktopAppPaths.fromBaseDir(temporary.resolve("data").toFile()).apply { ensureCreated() }
        val workspace = paths.workspacesDir.resolve("session").apply { mkdir() }
        var mode = ExecutionMode.WORKSPACE
        var lookups = 0
        withTestSocket { socket ->
            val runner = DesktopS2CommandExecutor(
                MacSeatbeltExecutor(home), paths, userHome = home, pathResolver = { "/usr/bin:/bin" },
                commandAccessMode = { mode },
                verifyApprovedWorkspace = { _, cwd, target -> cwd == workspace.canonicalFile && target == "fixture" },
                hostSshEnvironment = { lookups++; resolveDesktopSshEnvironment(socket) { null } },
            )
            val service = DesktopBuiltinExecService(runner, { workspace }, { SessionRunMode.BUILTIN }, SessionSecretVault())
            // -G 只解析临时配置，不与远端建立连接，也不使用本机凭据。
            val probe = """test -S "${'$'}SSH_AUTH_SOCK" && /usr/bin/ssh -G -F "${'$'}HOME/.ssh/config" deck-sample | /usr/bin/grep -q '^port 20222$'"""
            suspend fun execute(sandbox: String? = null, approved: Boolean = false, input: String? = null) =
                withContext(DesktopCommandAccess("session", "shell_exec", mode, approved, "fixture")) {
                    service.runShell("workspace", "session", probe, input, 8, sandboxMode = sandbox)
                }
            assertFalse(execute().succeeded)
            assertFalse(execute("unrestricted").succeeded)
            assertEquals(0, lookups)
            assertTrue(execute("unrestricted", approved = true).succeeded)
            assertFalse(execute().succeeded)
            assertEquals(1, lookups)
            mode = ExecutionMode.FULL_ACCESS
            assertTrue(execute().succeeded)
            assertTrue(execute(input = "test").succeeded)
            assertFalse(execute("workspace_write").succeeded)
            assertEquals(3, lookups)
        }
    }

    private inline fun withTestSocket(block: (String) -> Unit) {
        ServerSocketChannel.open(StandardProtocolFamily.UNIX).use { server ->
            server.bind(null)
            val path = (server.localAddress as UnixDomainSocketAddress).path
            try {
                block(path.toString())
            } finally {
                Files.deleteIfExists(path)
            }
        }
    }
}
