package com.promenar.infinity.ui.canvas

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.desktop.DesktopAppPaths
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.composeSkiaPngWithBackground
import com.promenar.infinity.ui.renderer.decodeSkiaImageBitmap
import com.promenar.infinity.ui.renderer.encodeSkiaImageBitmapToWebp
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import java.io.File
import javax.swing.SwingUtilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** 创建桌面端画布缩略图总控：磁盘 WebP 缓存落在桌面应用缓存目录，离屏抓图走真实 macOS WKWebView。 */
fun createDesktopCanvasThumbnailController(
    cacheDir: File = DesktopAppPaths.default().cachesDir,
): CanvasThumbnailController = CanvasThumbnailController(
    cacheRoot = File(cacheDir, "canvas_thumbnails"),
    platformRenderer = DesktopCanvasThumbnailRenderer(),
)

internal actual fun decodeCanvasThumbnailFile(file: File): ImageBitmap? = runCatching {
    if (!file.isFile) return@runCatching null
    decodeSkiaImageBitmap(file.readBytes())
}.getOrNull()

internal actual fun encodeCanvasThumbnailWebp(bitmap: ImageBitmap, quality: Int): ByteArray? =
    encodeSkiaImageBitmapToWebp(bitmap, quality)

internal actual fun isPlatformMainThread(): Boolean = SwingUtilities.isEventDispatchThread()

/**
 * macOS 离屏画布缩略图渲染器：
 * 按 400×280pt（Retina 2x 输出 800×560px）在独立无网络 `loadExportHtml` 离屏 WKWebView 中渲染并抓帧，
 * 完成后即刻关闭离屏实例，确保后台零驻留脚本与 GPU 空转。
 */
internal class DesktopCanvasThumbnailRenderer : PlatformCanvasThumbnailRenderer {
    @Volatile
    private var disposed: Boolean = false

    override suspend fun capture(
        prepared: PreparedCanvasDocument,
        palette: RichContentPalette,
    ): ImageBitmap? {
        if (disposed) return null
        val backgroundArgb = parseCssHexArgb(
            palette.background,
            if (palette.isDark) InfinityDarkColorScheme.background.toArgb() else 0xFFFFFFFF.toInt(),
        )
        val html = prepared.materializeHtml("")
        val widthPt = THUMBNAIL_LOGICAL_WIDTH_DP.toInt()
        val heightPt = THUMBNAIL_LOGICAL_HEIGHT_DP.toInt()
        return withContext(Dispatchers.IO) {
            try {
                WkOffscreenClient.create(widthPt, heightPt).use { client ->
                    if (disposed) return@withContext null
                    client.loadExportHtml(html)
                    withTimeoutOrNull(THUMBNAIL_CAPTURE_TIMEOUT_MS) {
                        client.awaitEvent("loaded")
                        delay(THUMBNAIL_SCRIPT_SETTLE_DELAY_MS)
                    }
                    if (disposed) return@withContext null
                    val snapshot = client.snapshot(0.0, 0.0, widthPt.toDouble(), heightPt.toDouble())
                    val composed = composeSkiaPngWithBackground(snapshot.png, backgroundArgb)
                    decodeSkiaImageBitmap(composed)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                null
            }
        }
    }

    override fun dispose() {
        disposed = true
    }
}

@Composable
internal actual fun PlatformCanvasThumbnailOffscreenHost(
    controller: CanvasThumbnailController,
    modifier: Modifier,
) {
    // macOS 离屏 WKWebView 自持无边框离屏 NSWindow，无需在 Compose 树中挂载隐藏原生视图。
}
