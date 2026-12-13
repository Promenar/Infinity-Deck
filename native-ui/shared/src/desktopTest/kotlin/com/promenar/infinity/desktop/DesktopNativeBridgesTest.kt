package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.desktop.nativebridge.MacChromeBridge
import com.promenar.infinity.desktop.nativebridge.MacPtySession
import com.promenar.infinity.desktop.nativebridge.MacSeatbeltTier
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import java.awt.EventQueue
import java.awt.Toolkit
import java.io.ByteArrayOutputStream
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopNativeBridgesTest {
    @TempDir
    lateinit var temp: Path

    @BeforeEach
    fun requireAppleSilicon() {
        assumeTrue(System.getProperty("os.name").startsWith("Mac") &&
            System.getProperty("os.arch") in setOf("aarch64", "arm64"))
    }

    @Test
    fun `窗口桥读取系统实际运行信息`() {
        for (name in listOf("macchrome", "wkbridge", "macpty")) {
            assertThat(javaClass.getResource("/native/macos-arm64/lib$name.dylib")).isNotNull()
        }
        MacChromeBridge.load()
        assertThat(MacChromeBridge.runtimeInfo()).contains("macos=")
        MacChromeBridge.systemDark()
    }

    @Test
    fun `WebKit 双向桥保留 Unicode 并导出 2x PNG`() = runBlocking {
        // 通过 AWT 启动 macOS AppKit 事件循环，JUnit 工作线程负责等待回执。
        Toolkit.getDefaultToolkit()
        EventQueue.invokeAndWait {}
        withTimeout(20_000) {
            WkOffscreenClient.create(160, 100).use { view ->
                view.loadHtml(
                    """<html><title>原型</title><body style="background:#2468ab;color:white">预览<script>
                       window.addEventListener('load', () => kmpJsBridge.callNative('ping','中文𠀀',
                         reply => document.title = reply));
                       </script></body></html>""",
                )
                val event = view.awaitEvent("message")
                assertThat(event).contains("中文𠀀")
                assertThat(view.eval("kmpJsBridge._reply(1, '已接收'); document.title")).isEqualTo("已接收")
                val shot = view.snapshot(0.0, 0.0, 160.0, 100.0)
                assertThat(shot.width).isEqualTo(320)
                assertThat(shot.height).isEqualTo(200)
                assertThat(shot.png.take(8).map { it.toInt() and 255 })
                    .containsExactly(137, 80, 78, 71, 13, 10, 26, 10).inOrder()
            }
        }
    }

    @Test
    fun `PTY 保留颜色控制序列与原始退出状态`() {
        MacPtySession.spawn(listOf("/bin/zsh", "-f", "-c", "printf '\\033[32mhello-pty\\033[0m\\n'"), workspaceDir = temp.toFile())
            .use { session ->
                assertThat(readUntilExit(session)).contains("\u001b[32mhello-pty\u001b[0m")
                assertThat(session.pollExit()).isEqualTo(0)
            }
    }

    @Test
    fun `PTY 可以写入并同步调整从端窗口尺寸`() {
        MacPtySession.spawn(
            listOf("/bin/zsh", "-f", "-c", "IFS= read -r value; stty size; printf 'ack:%s\n' \"\$value\"; exit 7"),
            workspaceDir = temp.toFile(),
        ).use { session ->
            assertThat(session.resize(101, 29)).isTrue()
            val input = "retina\r".encodeToByteArray()
            assertThat(session.write(input)).isEqualTo(input.size)
            val output = readUntilExit(session)
            assertThat(output).contains("29 101")
            assertThat(output).contains("ack:retina")
            assertThat(session.pollExit()).isEqualTo(7)
        }
    }

    @Test
    fun `只读 PTY 对 ssh 配置目录显式拒绝`() {
        // 使用无秘密夹具，验证策略对 ~/.ssh 结构的拒读效果。
        val home = temp.resolve("home").toFile().apply { mkdirs() }
        val ssh = home.resolve(".ssh").apply { mkdir() }
        val fixture = ssh.resolve("m3-fixture").apply { writeText("sentinel-pty") }
        MacPtySession.spawn(
            listOf("/bin/cat", fixture.absolutePath),
            workspaceDir = temp.toFile(),
            tier = MacSeatbeltTier.READ_ONLY,
            environment = mapOf("LC_ALL" to "C"),
            userHome = home,
        ).use { session ->
            val output = readUntilExit(session)
            assertThat(output).contains("Operation not permitted")
            assertThat(output).doesNotContain("sentinel-pty")
            assertThat(session.pollExit()).isEqualTo(1)
        }
    }

    private fun readUntilExit(session: MacPtySession): String {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        var eof = false
        while (System.nanoTime() < deadline) {
            if (!eof) {
                val read = session.read(buffer, 100)
                if (read > 0) output.write(buffer, 0, read)
                eof = read < 0
            }
            if (eof && session.pollExit() != Int.MIN_VALUE) return output.toString(Charsets.UTF_8)
            if (eof) Thread.sleep(10)
        }
        error("PTY 未在时限内退出")
    }
}
