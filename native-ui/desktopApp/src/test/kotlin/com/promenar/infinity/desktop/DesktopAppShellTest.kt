package com.promenar.infinity.desktop

import com.google.common.truth.Truth.assertThat
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopAppShellTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `无头生产验收入口导出六张完整 Retina 2x 界面帧`() {
        val output = temp.resolve("production-frames").toFile()
        renderDesktopPrototypes(output)
        assertThat(output.list().orEmpty().asList()).containsExactly(
            "chat-dark.png", "chat-light.png", "theater-dark.png", "recording-dark.png",
            "sync-dark.png", "settings-dark.png",
        )
        for (file in checkNotNull(output.listFiles())) {
            val signature = file.inputStream().use { it.readNBytes(8).map { byte -> byte.toInt() and 255 } }
            assertThat(signature).containsExactly(137, 80, 78, 71, 13, 10, 26, 10).inOrder()
            val image = checkNotNull(ImageIO.read(file))
            assertThat(image.width).isEqualTo(2880)
            assertThat(image.height).isEqualTo(1800)
            val colors = (0 until image.height step 12).flatMap { y ->
                (0 until image.width step 12).map { x -> image.getRGB(x, y) }
            }.toSet()
            assertThat(colors.size).isGreaterThan(30)
        }
    }

    @Test
    fun `关闭桌面图后可重新打开临时数据库并保留配置与数据`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(temp.toFile())
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            assertThat(graph.paths).isEqualTo(paths)
            graph.settingsStore.setDarkMode(false)
            val sessionId = graph.chatService.createSession("持久化验证", "助手")
            assertThat(sessionId).isNotEmpty()
            assertThat(Files.isRegularFile(paths.databaseFile.toPath())).isTrue()
        }
        DesktopAppGraph.createEphemeral(paths).use { reopened ->
            assertThat(reopened.settingsStore.state.value.darkMode).isFalse()
            assertThat(reopened.listCredentialsSummary()).isEmpty()
        }
    }
}
