package com.promenar.infinity.ui.renderer

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.promenar.infinity.desktop.nativebridge.WkBridgeListener
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.platform.DesktopPlatformAssets
import java.awt.Dialog as AwtDialog
import java.awt.Frame as AwtFrame
import java.awt.GraphicsEnvironment
import java.awt.Window as AwtWindow
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

/** 桌面主窗口标题（供原生内嵌 WKWebView 查找宿主 NSWindow；未提供时自动探测当前可见 AWT 窗口）。 */
val LocalDesktopWindowTitle = staticCompositionLocalOf<String?> { null }

/** 解析可用于挂载原生内嵌 WKWebView 的当前可见 AWT 窗口标题；无头模式或无匹配窗口返回 null。 */
internal fun resolveDesktopHostWindowTitle(preferred: String?): String? {
    if (GraphicsEnvironment.isHeadless()) return null
    val windows = runCatching { AwtWindow.getWindows().filter { it.isShowing && it.isVisible } }.getOrDefault(emptyList())
    fun AwtWindow.windowTitle(): String? = when (this) {
        is AwtFrame -> title
        is AwtDialog -> title
        else -> null
    }?.trim()?.takeIf(String::isNotEmpty)

    val focused = windows.firstOrNull { it.isFocused }?.windowTitle()
    if (focused != null) return focused
    val preferredMatch = preferred?.trim()?.takeIf(String::isNotEmpty)
    if (preferredMatch != null && windows.any { it.windowTitle() == preferredMatch }) {
        return preferredMatch
    }
    return windows.firstNotNullOfOrNull { it.windowTitle() }
}

/** 面向 macOS `WkBridgeNative.create(...)` 的生命周期安全内嵌 WebKit 客户端。 */
internal class DesktopWkEmbeddedClient private constructor(
    windowTitle: String,
    above: Boolean,
    private val onScriptMessage: ((String) -> Unit)?,
    private val onLifecycleEvent: ((kind: String, payload: String) -> Unit)?,
) : AutoCloseable {
    private val lifecycle = Any()
    private val ready = CompletableDeferred<Unit>()
    private val events = Channel<Pair<String, String>>(64)
    private val eventReader = Mutex()
    private val evals = ConcurrentHashMap<Int, CompletableDeferred<String>>()
    private val shots = ConcurrentHashMap<Int, CompletableDeferred<WkOffscreenClient.Snapshot>>()
    private val ids = AtomicInteger()
    private var closed = false
    private var terminalError: IOException? = null

    private val listener = object : WkBridgeListener {
        override fun onEvent(handle: Long, kind: String, payload: String) {
            when (kind.substringBefore(':')) {
                "created" -> ready.complete(Unit)
                "eval" -> evals.remove(kind.requestId())?.complete(payload)
                "evalError" -> evals.remove(kind.requestId())?.completeExceptionally(IOException(payload))
                "snapshotError" -> shots.remove(kind.requestId())?.completeExceptionally(IOException(payload))
                "message" -> onScriptMessage?.invoke(payload)
                "terminated" -> {
                    onLifecycleEvent?.invoke("terminated", payload)
                    failPending(IOException("WebKit 内容进程已终止"))
                }
                "error" -> {
                    if (!ready.isCompleted) {
                        ready.completeExceptionally(IOException(payload))
                    } else {
                        onLifecycleEvent?.invoke(kind, payload)
                        events.trySend(kind to payload)
                    }
                }
                else -> {
                    onLifecycleEvent?.invoke(kind, payload)
                    events.trySend(kind to payload)
                }
            }
        }

        override fun onSnapshot(handle: Long, reqId: Int, png: ByteArray, width: Int, height: Int, elapsedMs: Double) {
            shots.remove(reqId)?.complete(WkOffscreenClient.Snapshot(png, width, height, elapsedMs))
        }
    }

    private val handle = WkBridgeNative.create(windowTitle, listener, above).also {
        check(it != 0L) { "无法创建内嵌 WebKit 视图" }
    }

    fun setBounds(x: Double, y: Double, width: Double, height: Double) {
        synchronized(lifecycle) {
            if (closed || terminalError != null) return
            WkBridgeNative.setBounds(handle, x, y, width, height)
        }
    }

    fun hide() = setBounds(0.0, 0.0, 0.0, 0.0)

    fun loadHtml(html: String) = useHandle { WkBridgeNative.loadHtml(it, html) }

    fun loadWebUrl(url: String) = useHandle { WkBridgeNative.loadWebUrl(it, url) }

    fun loadExportHtml(html: String) = useHandle { WkBridgeNative.loadExportHtml(it, html) }

    suspend fun eval(js: String): String = request(evals) { id -> WkBridgeNative.eval(handle, id, js) }

    suspend fun snapshot(x: Double, y: Double, width: Double, height: Double): WkOffscreenClient.Snapshot =
        request(shots) { id -> WkBridgeNative.snapshot(handle, id, x, y, width, height) }

    suspend fun awaitEvent(kind: String, timeoutMs: Long = REQUEST_TIMEOUT): String = withTimeout(timeoutMs) {
        eventReader.withLock {
            var event = events.receive()
            while (event.first != kind) {
                if (event.first == "error") throw IOException(event.second)
                event = events.receive()
            }
            event.second
        }
    }

    private fun <T> useHandle(action: (Long) -> T): T = synchronized(lifecycle) {
        check(!closed) { "WebKit 视图已关闭" }
        terminalError?.let { throw it }
        action(handle)
    }

    private suspend fun <T> request(
        pending: ConcurrentHashMap<Int, CompletableDeferred<T>>,
        call: (Int) -> Unit,
    ): T {
        val id = ids.incrementAndGet()
        val result = CompletableDeferred<T>()
        try {
            useHandle {
                pending[id] = result
                call(id)
            }
            return withTimeout(REQUEST_TIMEOUT) { result.await() }
        } finally {
            pending.remove(id, result)
        }
    }

    private fun failPending(error: IOException) {
        synchronized(lifecycle) {
            terminalError = error
            ready.completeExceptionally(error)
            events.close(error)
            evals.values.forEach { it.completeExceptionally(error) }
            shots.values.forEach { it.completeExceptionally(error) }
            evals.clear()
            shots.clear()
        }
    }

    override fun close() {
        synchronized(lifecycle) {
            if (closed) return
            closed = true
            failPending(IOException("WebKit 视图已关闭"))
            WkBridgeNative.destroy(handle)
        }
    }

    companion object {
        private const val REQUEST_TIMEOUT = 12_000L

        suspend fun tryCreate(
            windowTitle: String,
            above: Boolean = true,
            onScriptMessage: ((String) -> Unit)? = null,
            onLifecycleEvent: ((kind: String, payload: String) -> Unit)? = null,
        ): DesktopWkEmbeddedClient? {
            if (runCatching { WkBridgeNative.load() }.isFailure) return null
            val client = runCatching {
                DesktopWkEmbeddedClient(windowTitle, above, onScriptMessage, onLifecycleEvent)
            }.getOrNull() ?: return null
            return try {
                withTimeout(3_000L) { client.ready.await() }
                client
            } catch (cancelled: CancellationException) {
                client.close()
                throw cancelled
            } catch (_: Throwable) {
                client.close()
                null
            }
        }

        private fun String.requestId(): Int = substringAfter(':').toInt()
    }
}

/**
 * 桌面端富内容本地资产内联器：
 * - 将 `mermaid/mermaid.min.js`、`echarts/echarts.min.js`、`katex/katex.min.js`、`katex/katex.min.css`（含 `.woff2` 字体）
 *   从打包资产内联为 inline `<script>` / `<style>`，严格符合 `RICH_CONTENT_CSP` 且 100% 离线可用；
 * - 若提供了绑定会话主工作区的 [HtmlWorkspaceMediaSource]，按原安全路径校验读取工作区媒体并转 data URI。
 */
internal object DesktopRichContentAssetInliner {
    private const val MAX_INLINE_WORKSPACE_MEDIA_BYTES = 4 * 1024 * 1024
    private val assets by lazy { DesktopPlatformAssets() }
    private val scriptCache = ConcurrentHashMap<String, String>()
    private val katexCssInlined: String by lazy { buildInlinedKatexCss() }

    private val scriptTagRegex = Regex(
        """<script\b[^>]*\bsrc=["'](?:https://appassets\.androidplatform\.net/assets/)?(mermaid/mermaid\.min\.js|echarts/echarts\.min\.js|katex/katex\.min\.js)["'][^>]*>\s*</script>""",
        RegexOption.IGNORE_CASE,
    )
    private val katexCssRegex = Regex(
        """<link\b[^>]*\bhref=["'](?:https://appassets\.androidplatform\.net/assets/)?katex/katex\.min\.css["'][^>]*>""",
        RegexOption.IGNORE_CASE,
    )
    private val katexFontUrlRegex = Regex(
        """url\((['"]?)fonts/([^)'"]+?)\1\)""",
        RegexOption.IGNORE_CASE,
    )
    private val workspaceMediaUrlRegex = Regex(
        """https://workspace-media\.infinity\.invalid/workspace/[^\s"'<>)]+""",
        RegexOption.IGNORE_CASE,
    )

    suspend fun prepareForWebKit(
        html: String,
        workspaceMediaSource: HtmlWorkspaceMediaSource? = null,
    ): String = withContext(Dispatchers.IO) {
        var result = html
        if (katexCssRegex.containsMatchIn(result)) {
            result = katexCssRegex.replace(result) { "<style>$katexCssInlined</style>" }
        }
        if (scriptTagRegex.containsMatchIn(result)) {
            result = scriptTagRegex.replace(result) { match ->
                val assetPath = match.groupValues[1]
                val scriptText = loadScript(assetPath)
                if (scriptText != null) "<script>$scriptText</script>" else match.value
            }
        }
        if (workspaceMediaSource != null && HtmlWorkspaceMediaSource.HOST in result) {
            val urls = workspaceMediaUrlRegex.findAll(result).map { it.value }.distinct().toList()
            var inlinedMediaDataUri = false
            for (url in urls) {
                val dataUri = resolveWorkspaceMediaDataUri(workspaceMediaSource, url) ?: continue
                if (dataUri.startsWith("data:audio/", ignoreCase = true) || dataUri.startsWith("data:video/", ignoreCase = true)) {
                    inlinedMediaDataUri = true
                }
                result = result.replace(url, dataUri)
            }
            if (inlinedMediaDataUri) {
                result = result.replace(
                    "media-src https://${HtmlWorkspaceMediaSource.HOST};",
                    "media-src https://${HtmlWorkspaceMediaSource.HOST} data:;",
                )
            }
        }
        result
    }

    private fun loadScript(assetPath: String): String? = scriptCache.computeIfAbsent(assetPath) { path ->
        runCatching {
            assets.readText(path).replace("</script", "<\\/script", ignoreCase = true)
        }.getOrDefault("")
    }.takeIf(String::isNotEmpty)

    private fun buildInlinedKatexCss(): String {
        val rawCss = runCatching { assets.readText("katex/katex.min.css") }.getOrDefault("")
        if (rawCss.isEmpty()) return ""
        return katexFontUrlRegex.replace(rawCss) { match ->
            val fileName = match.groupValues[2]
            if (!fileName.endsWith(".woff2", ignoreCase = true)) {
                return@replace match.value
            }
            val bytes = runCatching { assets.readBytes("katex/fonts/$fileName") }.getOrNull()
                ?: return@replace match.value
            val encoded = Base64.getEncoder().encodeToString(bytes)
            "url(data:font/woff2;base64,$encoded)"
        }
    }

    private suspend fun resolveWorkspaceMediaDataUri(
        source: HtmlWorkspaceMediaSource,
        url: String,
    ): String? {
        return try {
            source.respond(url, "GET", null).use { response ->
                if (response.status != 200) return null
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = response.body.read(buffer)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_INLINE_WORKSPACE_MEDIA_BYTES) return null
                    out.write(buffer, 0, read)
                }
                val encoded = Base64.getEncoder().encodeToString(out.toByteArray())
                "data:${response.mime};base64,$encoded"
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
    }
}

internal fun decodeSkiaImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    SkiaImage.makeFromEncoded(bytes).use { it.toComposeImageBitmap() }
}.getOrNull()

internal fun encodeSkiaImageBitmapToWebp(bitmap: ImageBitmap, quality: Int): ByteArray? = runCatching {
    SkiaImage.makeFromBitmap(bitmap.asSkiaBitmap()).use { skiaImage ->
        skiaImage.encodeToData(EncodedImageFormat.WEBP, quality)?.use { it.bytes }
    }
}.getOrNull()

internal fun composeSkiaPngWithBackground(pngBytes: ByteArray, backgroundArgb: Int): ByteArray {
    if (backgroundArgb == 0) return pngBytes
    return runCatching {
        SkiaImage.makeFromEncoded(pngBytes).use { source ->
            Surface.makeRasterN32Premul(source.width, source.height).use { surface ->
                surface.canvas.clear(backgroundArgb)
                surface.canvas.drawImage(source, 0f, 0f)
                surface.makeImageSnapshot().use { composed ->
                    composed.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes } ?: pngBytes
                }
            }
        }
    }.getOrDefault(pngBytes)
}

internal fun scaleSkiaPngMaxDimension(pngBytes: ByteArray, maxDimension: Int = 2048): ByteArray = runCatching {
    SkiaImage.makeFromEncoded(pngBytes).use { source ->
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension || source.width <= 0 || source.height <= 0) return@runCatching pngBytes
        val scale = maxDimension.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceIn(1, maxDimension)
        val targetH = (source.height * scale).roundToInt().coerceIn(1, maxDimension)
        Surface.makeRasterN32Premul(targetW, targetH).use { surface ->
            SkiaPaint().apply { isAntiAlias = true }.use { paint ->
                surface.canvas.drawImageRect(
                    source,
                    SkiaRect.makeWH(source.width.toFloat(), source.height.toFloat()),
                    SkiaRect.makeWH(targetW.toFloat(), targetH.toFloat()),
                    SamplingMode.MITCHELL,
                    paint,
                    true,
                )
            }
            surface.makeImageSnapshot().use { scaled ->
                scaled.encodeToData(EncodedImageFormat.PNG, 100)?.use { it.bytes } ?: pngBytes
            }
        }
    }
}.getOrDefault(pngBytes)
