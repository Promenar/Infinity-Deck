package com.promenar.infinity.desktop

import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.svg.SvgDecoder
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.ui.media.WorkspaceMediaFetcher
import com.promenar.infinity.ui.media.WorkspaceMediaKeyer
import com.promenar.infinity.ui.media.WorkspaceMediaModel
import com.promenar.infinity.ui.media.WorkspaceMediaUnavailableException
import com.promenar.infinity.ui.media.WorkspaceMediaUriMapper
import com.promenar.infinity.ui.media.normalizeDesktopWorkspaceMediaPath
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopImageLoaderTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `桌面端路径归一化兼容相对 media 与点斜杠前缀并拒绝路径穿越`() {
        assertThat(normalizeDesktopWorkspaceMediaPath("/media/a.png")).isEqualTo("/media/a.png")
        assertThat(normalizeDesktopWorkspaceMediaPath("media/a.png")).isEqualTo("/media/a.png")
        assertThat(normalizeDesktopWorkspaceMediaPath("./media/2026/a.png")).isEqualTo("/media/2026/a.png")
        assertThat(normalizeDesktopWorkspaceMediaPath("../secret.png")).isEqualTo("../secret.png")
        assertThat(normalizeDesktopWorkspaceMediaPath("file:///etc/passwd")).isEqualTo("file:///etc/passwd")
    }

    @Test
    fun `DesktopImageLoader 注册完整工作区媒体与 SVG 组件且保留默认本地与网络能力`() {
        SingletonImageLoader.reset()
        try {
            DesktopImageLoader.install()
            val loader = SingletonImageLoader.get(PlatformContext.INSTANCE)
            val components = loader.components
            assertThat(components.mappers.any { it.first is WorkspaceMediaUriMapper }).isTrue()
            assertThat(components.keyers.any { it.first is WorkspaceMediaKeyer }).isTrue()
            assertThat(components.fetcherFactories.any { it.first is WorkspaceMediaFetcher.Factory }).isTrue()
            assertThat(components.decoderFactories.any { it is SvgDecoder.Factory }).isTrue()
            // 确保未覆盖丢失 Coil 内置本地文件与网络取数器及位图解码器。
            assertThat(components.fetcherFactories.size).isGreaterThan(1)
            assertThat(components.decoderFactories.size).isGreaterThan(1)
        } finally {
            SingletonImageLoader.reset()
            DesktopImageLoader.install()
        }
    }

    @Test
    fun `全局 SingletonImageLoader 可通过工作区模型、URI、相对路径与私有工作区完整解码内联图片`() = runBlocking {
        val paths = DesktopAppPaths.fromBaseDir(temp.resolve("app").toFile())
        val sharedRoot = Files.createDirectories(temp.resolve("shared-workspace")).toRealPath().toFile()
        val pngFile = sharedRoot.resolve("media/2026-12-26/chart.png")
        writePng(pngFile, width = 12, height = 8)
        val svgFile = sharedRoot.resolve("media/diagram.svg")
        svgFile.parentFile?.mkdirs()
        svgFile.writeText(
            """<svg xmlns="http://www.w3.org/2000/svg" width="24" height="24" viewBox="0 0 24 24"><rect width="24" height="24" fill="#336699"/></svg>""",
        )
        val standaloneFile = temp.resolve("standalone.png").toFile()
        writePng(standaloneFile, width = 6, height = 4)

        val sharedSessionId = "session-shared-media"
        val privateSessionId = "session-private-media"
        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val workspace = WorkspaceEntity("ws-media", WorkspaceEntity.KIND_SHARED, "演示工作区", sharedRoot.path, 1L)
            graph.database.workspaceDao().insert(workspace)
            graph.database.sessionDao().insert(
                SessionEntity(sharedSessionId, "agent", workspaceId = workspace.id, createdAt = 1L, updatedAt = 1L),
            )
            graph.database.sessionDao().insert(
                SessionEntity(privateSessionId, "agent", workspaceId = null, createdAt = 1L, updatedAt = 1L),
            )
            val privateRoot = graph.ensurePrivateRoot(privateSessionId)
            val privatePng = File(privateRoot.physicalRootPath, "media/private-shot.png")
            writePng(privatePng, width = 10, height = 10)

            val loader = SingletonImageLoader.get(PlatformContext.INSTANCE)
            val ctx = PlatformContext.INSTANCE

            // 1. 标准 `/media/...` 虚拟路径工作区模型
            val absResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(WorkspaceMediaModel(sharedSessionId, "/media/2026-12-26/chart.png", "v1"))
                    .build(),
            )
            assertThat(absResult).isInstanceOf(SuccessResult::class.java)
            assertThat((absResult as SuccessResult).image.width).isEqualTo(12)
            assertThat(absResult.image.height).isEqualTo(8)

            // 2. 相对路径 `media/...` 与 `./media/...`
            for (relPath in listOf("media/2026-12-26/chart.png", "./media/2026-12-26/chart.png")) {
                val relResult = loader.execute(
                    ImageRequest.Builder(ctx)
                        .data(WorkspaceMediaModel(sharedSessionId, relPath))
                        .build(),
                )
                assertThat(relResult).isInstanceOf(SuccessResult::class.java)
                assertThat((relResult as SuccessResult).image.width).isEqualTo(12)
            }

            // 3. `infinity-workspace://` 字符串 URI 经 WorkspaceMediaUriMapper 解析
            val uriModel = WorkspaceMediaModel(sharedSessionId, "/media/2026-12-26/chart.png", "v2")
            val uriResult = loader.execute(ImageRequest.Builder(ctx).data(uriModel.toUri()).build())
            assertThat(uriResult).isInstanceOf(SuccessResult::class.java)
            assertThat((uriResult as SuccessResult).image.width).isEqualTo(12)

            // 4. 工作区内真实绝对路径折叠解析，且返回的 MediaRef.path 不泄露宿主机绝对路径
            val foldedResolution = graph.s2WorkspaceFiles.resolve(sharedSessionId, pngFile.canonicalPath)
            assertThat(foldedResolution).isInstanceOf(com.promenar.infinity.domain.media.MediaResolution.Available::class.java)
            assertThat((foldedResolution as com.promenar.infinity.domain.media.MediaResolution.Available).ref.path)
                .isEqualTo("/media/2026-12-26/chart.png")
            val realPathResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(WorkspaceMediaModel(sharedSessionId, pngFile.canonicalPath))
                    .build(),
            )
            assertThat(realPathResult).isInstanceOf(SuccessResult::class.java)
            assertThat((realPathResult as SuccessResult).image.width).isEqualTo(12)

            // 5. 工作区 SVG 经 SvgDecoder 解码
            val svgResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(WorkspaceMediaModel(sharedSessionId, "/media/diagram.svg"))
                    .build(),
            )
            assertThat(svgResult).isInstanceOf(SuccessResult::class.java)
            assertThat((svgResult as SuccessResult).image.width).isGreaterThan(0)

            // 6. 会话私有工作区内的 `/media/...` 图片
            val privateResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(WorkspaceMediaModel(privateSessionId, "/media/private-shot.png"))
                    .build(),
            )
            assertThat(privateResult).isInstanceOf(SuccessResult::class.java)
            assertThat((privateResult as SuccessResult).image.width).isEqualTo(10)

            // 7. 越界路径穿越必须被严格拦截
            val escapeResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(WorkspaceMediaModel(sharedSessionId, "../standalone.png"))
                    .build(),
            )
            assertThat(escapeResult).isInstanceOf(ErrorResult::class.java)
            assertThat((escapeResult as ErrorResult).throwable).isInstanceOf(WorkspaceMediaUnavailableException::class.java)

            // 8. 普通本地文件（非工作区模型）仍走 Coil 内置文件解码管线
            val localFileResult = loader.execute(
                ImageRequest.Builder(ctx)
                    .data(standaloneFile)
                    .build(),
            )
            assertThat(localFileResult).isInstanceOf(SuccessResult::class.java)
            assertThat((localFileResult as SuccessResult).image.width).isEqualTo(6)
        }

        // 关闭图后自动解绑解析器，避免已关闭数据库实例滞留全局单例。
        val afterClose = SingletonImageLoader.get(PlatformContext.INSTANCE).execute(
            ImageRequest.Builder(PlatformContext.INSTANCE)
                .data(WorkspaceMediaModel(sharedSessionId, "/media/2026-12-26/chart.png"))
                .build(),
        )
        assertThat(afterClose).isInstanceOf(ErrorResult::class.java)
        assertThat((afterClose as ErrorResult).throwable).isInstanceOf(WorkspaceMediaUnavailableException::class.java)
    }

    private fun writePng(file: File, width: Int, height: Int) {
        file.parentFile?.mkdirs()
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        image.setRGB(0, 0, 0xFF336699.toInt())
        check(ImageIO.write(image, "png", file)) { "写入测试 PNG 失败：$file" }
    }
}
