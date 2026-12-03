package com.promenar.infinity.ui.canvas

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.renderer.RichContentPalette
import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class CanvasThumbnailPipelineTest {

    private lateinit var tempRoot: File

    private val darkPalette = RichContentPalette(
        background = "#131315",
        foreground = "#E4E1E6",
        surface = "#1F1F23",
        outline = "#918F9A",
        primary = "#C3C0FF",
        error = "#FFB4AB",
        codeBackground = "#1B1B1F",
        codeForeground = "#A8D5A2",
        isDark = true,
    )

    private val lightPalette = darkPalette.copy(
        background = "#FBF8FB",
        foreground = "#1B1B1F",
        primary = "#4F4CB6",
        isDark = false,
    )

    @Before
    fun setUp() {
        tempRoot = Files.createTempDirectory("canvas-thumb-test").toFile()
        clearCanvasDocumentCacheForTesting()
        CanvasWebViewSupport.resetForTesting()
    }

    @After
    fun tearDown() {
        clearCanvasDocumentCacheForTesting()
        CanvasWebViewSupport.resetForTesting()
        tempRoot.deleteRecursively()
    }

    @Test
    fun `缓存路径按会话哈希分目录且文件名遵循规范并净化非法路径字符`() {
        val sha = "0123456789ABCDEF9999888877776666555544443333222211110000aaaaBBBB"
        val darkKey = CanvasThumbnailKey(
            sessionId = "session-alpha",
            canvasId = "sales-dashboard",
            version = 3,
            isDark = true,
            contentSha256 = sha,
        )
        val lightKey = darkKey.copy(isDark = false, version = 1)

        val darkFile = canvasThumbnailCacheFile(tempRoot, darkKey)
        val lightFile = canvasThumbnailCacheFile(tempRoot, lightKey)

        assertThat(darkFile.parentFile?.name).isEqualTo(canvasSha256Hex("session-alpha"))
        assertThat(darkFile.name).isEqualTo("sales-dashboard_v3_dark_0123456789abcdef.webp")
        assertThat(lightFile.name).isEqualTo("sales-dashboard_v1_light_0123456789abcdef.webp")

        // 含路径穿越字符的画布 ID 不能逃逸出当前会话目录。
        val maliciousKey = darkKey.copy(canvasId = "../../escape/name")
        val sanitizedFile = canvasThumbnailCacheFile(tempRoot, maliciousKey)
        assertThat(sanitizedFile.canonicalFile.parentFile)
            .isEqualTo(File(tempRoot, canvasSha256Hex("session-alpha")).canonicalFile)
        assertThat(sanitizedFile.name).doesNotContain("/")
        assertThat(sanitizedFile.name).endsWith("_v3_dark_0123456789abcdef.webp")
    }

    @Test
    fun `磁盘存储支持原子写入与按配额 LRU 淘汰及按会话清理`() {
        val store = CanvasThumbnailDiskStore(root = tempRoot, maxTotalBytes = 100L)
        val k1 = CanvasThumbnailKey("s1", "c1", 1, true, "1111111111111111aaaaaaaaaaaaaaaa")
        val k2 = CanvasThumbnailKey("s1", "c2", 1, true, "2222222222222222bbbbbbbbbbbbbbbb")
        val k3 = CanvasThumbnailKey("s2", "c3", 1, false, "3333333333333333cccccccccccccccc")

        val f1 = store.writeBytes(k1, ByteArray(45) { 1 })
        f1.setLastModified(1_000L)
        val f2 = store.writeBytes(k2, ByteArray(45) { 2 })
        f2.setLastModified(2_000L)
        assertThat(store.totalBytes()).isEqualTo(90L)

        // 写入第 3 条后总容量 135B > 100B，应先淘汰最旧的 k1，保留 k2 与 k3。
        val f3 = store.writeBytes(k3, ByteArray(45) { 3 })
        f3.setLastModified(3_000L)

        assertThat(store.readBytes(k1)).isNull()
        assertThat(store.readBytes(k2)).hasLength(45)
        assertThat(store.readBytes(k3)).hasLength(45)
        assertThat(store.totalBytes()).isAtMost(100L)

        // 按槽位查找最新文件应准确匹配版本与深浅色。
        assertThat(store.findLatestFile("s1", "c2", 1, true)?.name).isEqualTo(f2.name)
        assertThat(store.findLatestFile("s1", "c2", 1, false)).isNull()

        // 按会话清理仅移除 s1，保留 s2。
        store.evictSession("s1")
        assertThat(store.readBytes(k2)).isNull()
        assertThat(store.readBytes(k3)).hasLength(45)
        assertThat(canvasThumbnailSessionDir(tempRoot, "s1").exists()).isFalse()
    }

    @Test
    fun `磁盘槽位匹配在同版本多快照时返回最新修改的文件`() {
        val store = CanvasThumbnailDiskStore(root = tempRoot, maxTotalBytes = 1024L * 1024L)
        val olderKey = CanvasThumbnailKey("s1", "chart", 2, true, "aaaaaaaaaaaaaaaa1111111111111111")
        val newerKey = CanvasThumbnailKey("s1", "chart", 2, true, "bbbbbbbbbbbbbbbb2222222222222222")

        val olderFile = store.writeBytes(olderKey, ByteArray(16) { 1 })
        olderFile.setLastModified(10_000L)
        val newerFile = store.writeBytes(newerKey, ByteArray(16) { 2 })
        newerFile.setLastModified(20_000L)

        val latest = store.findLatestFile("s1", "chart", 2, true)
        assertThat(latest?.name).isEqualTo(newerFile.name)
    }

    @Test
    fun `内存缓存支持精确命中与槽位命中及按字节预算 LRU 淘汰`() {
        // 每张 10x10 ARGB_8888 位图占 400 字节，上限 850 字节最多保留 2 张。
        val cache = CanvasThumbnailMemoryCache(maxBytes = 850)
        val k1 = CanvasThumbnailKey("s1", "c1", 1, true, "aaaa")
        val k2 = CanvasThumbnailKey("s1", "c2", 1, true, "bbbb")
        val k3 = CanvasThumbnailKey("s2", "c3", 2, false, "cccc")
        val b1 = fakeImageBitmap(10, 10)
        val b2 = fakeImageBitmap(10, 10)
        val b3 = fakeImageBitmap(10, 10)

        cache.put(k1, b1)
        cache.put(k2, b2)
        assertThat(cache.sizeBytes()).isEqualTo(800)
        assertThat(cache.peekLatest("s1", "c1", 1, true)).isSameInstanceAs(b1)

        // 访问 k1 刷新活跃度后再写入 k3，应淘汰更久未访问的 k2。
        assertThat(cache.get(k1)).isSameInstanceAs(b1)
        cache.put(k3, b3)

        assertThat(cache.get(k1)).isSameInstanceAs(b1)
        assertThat(cache.get(k2)).isNull()
        assertThat(cache.peekLatest("s1", "c2", 1, true)).isNull()
        assertThat(cache.peekLatest("s2", "c3", 2, false)).isSameInstanceAs(b3)

        // 按会话清理仅移除目标会话。
        cache.evictSession("s1")
        assertThat(cache.get(k1)).isNull()
        assertThat(cache.get(k3)).isSameInstanceAs(b3)
        assertThat(cache.sizeBytes()).isEqualTo(400)
    }

    @Test
    fun `画布文档预处理缓存在只读模式零重复解析且在桥接模式为不同会话隔离独立令牌`() = runTest {
        val html = "<html><body><h1>营收看板</h1><script>window.ok = 1;</script></body></html>"

        // 只读预览：首次离主线程解析后，二次直接命中同步 peek 且不再调用 Jsoup.parse。
        assertThat(peekPreparedCanvasDocument(html, darkPalette, bridgeEnabled = false)).isNull()
        val firstReadOnly = prepareCanvasDocument(html, darkPalette, bridgeEnabled = false)
        assertThat(canvasSanitizeParseCountForTesting()).isEqualTo(1)

        val peeked = peekPreparedCanvasDocument(html, darkPalette, bridgeEnabled = false)
        assertThat(peeked).isNotNull()
        assertThat(peeked!!.sanitizedTemplate).isEqualTo(firstReadOnly.sanitizedTemplate)

        val secondReadOnly = prepareCanvasDocument(html, darkPalette, bridgeEnabled = false)
        assertThat(canvasSanitizeParseCountForTesting()).isEqualTo(1)
        assertThat(secondReadOnly.sanitizedTemplate).isEqualTo(firstReadOnly.sanitizedTemplate)

        // 桥接可交互画布：清洗模板复用不重复 Jsoup.parse，但每个独立会话必须获得唯一随机 token 与 URL。
        val preparedBridgeA = prepareCanvasDocument(html, lightPalette, bridgeEnabled = true)
        assertThat(canvasSanitizeParseCountForTesting()).isEqualTo(2)
        val preparedBridgeB = prepareCanvasDocument(html, lightPalette, bridgeEnabled = true)
        assertThat(canvasSanitizeParseCountForTesting()).isEqualTo(2)

        val sessionA = CanvasDocumentSession()
        val sessionB = CanvasDocumentSession()
        val urlA = sessionA.registerPrepared(preparedBridgeA)
        val urlB = sessionB.registerPrepared(preparedBridgeB)

        assertThat(urlA).isNotEqualTo(urlB)
        assertThat(sessionA.currentToken).isNotNull()
        assertThat(sessionB.currentToken).isNotNull()
        assertThat(sessionA.currentToken).isNotEqualTo(sessionB.currentToken)

        val htmlA = sessionA.contentFor(urlA, isMainFrame = true)!!
        val htmlB = sessionB.contentFor(urlB, isMainFrame = true)!!
        assertThat(htmlA).contains(sessionA.currentToken!!)
        assertThat(htmlA).doesNotContain(sessionB.currentToken!!)
        assertThat(htmlB).contains(sessionB.currentToken!!)
        assertThat(htmlB).doesNotContain(sessionA.currentToken!!)
    }

    @Test
    fun `画布预处理 LRU 缓存不超过 24 条上限`() = runTest {
        for (index in 1..30) {
            prepareCanvasDocument(
                source = "<p>doc-$index</p>",
                palette = darkPalette,
                bridgeEnabled = false,
            )
        }
        assertThat(canvasSanitizeCacheSizeForTesting()).isEqualTo(24)
    }

    @Test
    fun `CanvasWebViewSupport 进程级缓存判定结果并在异常环境下安全降级`() {
        val calls = AtomicInteger(0)
        CanvasWebViewSupport.setPackageInfoProviderForTesting {
            calls.incrementAndGet()
            "com.google.android.webview" to "152.0.7000.1"
        }
        assertThat(CanvasWebViewSupport.scriptsAllowed()).isTrue()
        assertThat(CanvasWebViewSupport.scriptsAllowed()).isTrue()
        assertThat(calls.get()).isEqualTo(1)

        // 低于 152 的版本应拒绝脚本。
        CanvasWebViewSupport.setPackageInfoProviderForTesting {
            calls.incrementAndGet()
            "com.google.android.webview" to "151.0.0.0"
        }
        assertThat(CanvasWebViewSupport.scriptsAllowed()).isFalse()
        assertThat(calls.get()).isEqualTo(2)

        // 底层 WebView 查询抛出异常时必须安全降级为 false 而不崩溃。
        CanvasWebViewSupport.setPackageInfoProviderForTesting {
            throw RuntimeException("WebView unavailable in unit test")
        }
        assertThat(CanvasWebViewSupport.scriptsAllowed()).isFalse()
    }

    @Test
    fun `缩略图逻辑视口按 400 比 280 换算且输出位图宽度不超过 960px`() {
        val density2 = computeThumbnailViewportSize(2.0f)
        assertThat(density2.viewportWidthPx).isEqualTo(800)
        assertThat(density2.viewportHeightPx).isEqualTo(560)
        assertThat(density2.bitmapWidthPx).isEqualTo(800)
        assertThat(density2.bitmapHeightPx).isEqualTo(560)

        val density3 = computeThumbnailViewportSize(3.0f)
        assertThat(density3.viewportWidthPx).isEqualTo(1200)
        assertThat(density3.viewportHeightPx).isEqualTo(840)
        assertThat(density3.bitmapWidthPx).isEqualTo(960)
        assertThat(density3.bitmapHeightPx).isEqualTo(672)
    }

    private fun fakeImageBitmap(width: Int, height: Int): ImageBitmap = object : ImageBitmap {
        override val width: Int = width
        override val height: Int = height
        override val config: ImageBitmapConfig = ImageBitmapConfig.Argb8888
        override val colorSpace: ColorSpace = ColorSpaces.Srgb
        override val hasAlpha: Boolean = true
        override fun readPixels(
            buffer: IntArray,
            startX: Int,
            startY: Int,
            width: Int,
            height: Int,
            bufferOffset: Int,
            stride: Int,
        ) = Unit
        override fun prepareToDraw() = Unit
    }
}
