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
    fun `无头入口导出六张完整 Retina 样张`() {
        val output = temp.resolve("prototypes").toFile()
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
            assertThat(colors.size).isGreaterThan(24)
        }
    }

    @Test
    fun `关闭桌面图后可重新打开临时数据库`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(temp.toFile())
        repeat(2) {
            DesktopAppGraph.create(paths).use { graph ->
                assertThat(graph.paths).isEqualTo(paths)
                assertThat(graph.storyCatalogRepository.getCharacter("probe")).isNull()
                assertThat(Files.isRegularFile(paths.databaseFile.toPath())).isTrue()
            }
        }
    }
}
