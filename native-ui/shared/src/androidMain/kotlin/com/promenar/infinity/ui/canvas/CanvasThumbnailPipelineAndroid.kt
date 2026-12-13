package com.promenar.infinity.ui.canvas

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.viewinterop.AndroidView
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.theme.InfinityDarkColorScheme
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Android 兼容构造入口：由 `MainActivity` 以应用 Context 初始化缩略图总控。 */
fun CanvasThumbnailController(context: Context): CanvasThumbnailController {
    val appContext = context.applicationContext
    return CanvasThumbnailController(
        cacheRoot = File(appContext.cacheDir, "canvas_thumbnails"),
        platformRenderer = AndroidCanvasThumbnailRenderer(appContext),
    )
}

internal actual fun decodeCanvasThumbnailFile(file: File): ImageBitmap? =
    runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()

@Suppress("DEPRECATION")
internal actual fun encodeCanvasThumbnailWebp(bitmap: ImageBitmap, quality: Int): ByteArray? = runCatching {
    val androidBitmap = bitmap.asAndroidBitmap()
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.WEBP
    }
    ByteArrayOutputStream().use { out ->
        if (androidBitmap.compress(format, quality, out)) out.toByteArray() else null
    }
}.getOrNull()

internal actual fun isPlatformMainThread(): Boolean = Looper.myLooper() == Looper.getMainLooper()

/** 离屏抓图托管容器：拦截一切触摸并退出无障碍树，只负责向唯一复用 WebView 提供真实窗口附着环境。 */
internal class OffscreenThumbnailContainer(context: Context) : FrameLayout(context) {
    override fun onInterceptTouchEvent(ev: MotionEvent?): Boolean = false
    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean = false
}

internal class AndroidCanvasThumbnailRenderer(
    private val appContext: Context,
) : PlatformCanvasThumbnailRenderer {
    private val visualStateRequestId = AtomicLong(1L)

    @Volatile
    private var disposed: Boolean = false

    private val _hostRequested = mutableStateOf(false)
    val hostRequestedState get() = _hostRequested

    @Volatile
    private var hostContainer: OffscreenThumbnailContainer? = null

    @Volatile
    private var hostViewportSize: ThumbnailViewportSize = computeThumbnailViewportSize(
        appContext.resources.displayMetrics.density,
    )

    private val hostLock = Any()
    private var hostAttachedDeferred: CompletableDeferred<OffscreenThumbnailContainer>? = null

    // 仅在主线程访问：复用的唯一离屏画布 WebView 及其沙箱客户端。
    private var offscreenWebView: CanvasNativeWebView? = null
    private var offscreenClient: CanvasWebViewClient? = null
    private var offscreenWebViewIsDark: Boolean? = null

    fun createHostContainer(
        context: Context,
        viewportSize: ThumbnailViewportSize,
    ): OffscreenThumbnailContainer {
        hostViewportSize = viewportSize
        val container = OffscreenThumbnailContainer(context).apply {
            layoutParams = ViewGroup.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
        synchronized(hostLock) {
            hostContainer = container
            hostAttachedDeferred?.complete(container)
        }
        return container
    }

    fun updateHostContainerSize(
        container: OffscreenThumbnailContainer,
        viewportSize: ThumbnailViewportSize,
    ) {
        hostViewportSize = viewportSize
        val params = container.layoutParams
        if (params == null || params.width != viewportSize.viewportWidthPx || params.height != viewportSize.viewportHeightPx) {
            container.layoutParams = ViewGroup.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
        }
        offscreenWebView?.let { webView ->
            val wvParams = webView.layoutParams
            if (wvParams == null || wvParams.width != viewportSize.viewportWidthPx || wvParams.height != viewportSize.viewportHeightPx) {
                webView.layoutParams = FrameLayout.LayoutParams(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
            }
        }
    }

    fun detachHostContainer(container: OffscreenThumbnailContainer) {
        destroyOffscreenWebViewOnMain()
        synchronized(hostLock) {
            if (hostContainer === container) {
                hostContainer = null
                hostAttachedDeferred = null
            }
        }
    }

    override suspend fun capture(
        prepared: PreparedCanvasDocument,
        palette: RichContentPalette,
    ): ImageBitmap? {
        val container = awaitHostContainer() ?: return null
        val backgroundArgb = parseCssHexArgb(
            palette.background,
            if (palette.isDark) InfinityDarkColorScheme.background.toArgb() else AndroidColor.WHITE,
        )
        val pageFinished = CompletableDeferred<Unit>()
        var expectedUrl: String? = null
        var activeWebView: CanvasNativeWebView? = null
        var activeClient: CanvasWebViewClient? = null

        try {
            val viewport = withContext(Dispatchers.Main.immediate) {
                if (disposed) return@withContext null
                val size = hostViewportSize
                val (webView, client) = obtainOrCreateOffscreenWebViewOnMain(container, palette.isDark, size)
                activeWebView = webView
                activeClient = client
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    webView.settings.isAlgorithmicDarkeningAllowed = prepared.theme.algorithmicDarkening
                }
                webView.setBackgroundColor(backgroundArgb)
                webView.scrollTo(0, 0)
                client.onPageFinishedListener = { _, finishedUrl ->
                    if (finishedUrl != null && finishedUrl == expectedUrl && !pageFinished.isCompleted) {
                        pageFinished.complete(Unit)
                    }
                }
                expectedUrl = client.loadPrepared(webView, prepared)
                size
            } ?: return null

            val webView = activeWebView ?: return null

            // 等待页面加载完成 + Chromium 视觉状态提交 + 180ms 首帧脚本稳定窗口（3000ms 总超时保护）。
            withTimeoutOrNull(THUMBNAIL_CAPTURE_TIMEOUT_MS) {
                pageFinished.await()
                val visualReady = CompletableDeferred<Unit>()
                withContext(Dispatchers.Main.immediate) {
                    if (!disposed) {
                        val requestId = visualStateRequestId.getAndIncrement()
                        webView.postVisualStateCallback(
                            requestId,
                            object : WebView.VisualStateCallback() {
                                override fun onComplete(completedId: Long) {
                                    if (!visualReady.isCompleted) visualReady.complete(Unit)
                                }
                            },
                        )
                    }
                }
                withTimeoutOrNull(THUMBNAIL_VISUAL_STATE_TIMEOUT_MS) { visualReady.await() }
                delay(THUMBNAIL_SCRIPT_SETTLE_DELAY_MS)
            }

            // 无论是否超时，只要目标文档已开始呈现，都在主线程抓取当前帧。
            return withContext(Dispatchers.Main.immediate) {
                if (disposed) return@withContext null
                val currentUrl = webView.url
                if (currentUrl == null || currentUrl == "about:blank") return@withContext null
                drawWebViewToBitmap(webView, viewport, backgroundArgb)?.asImageBitmap()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            return null
        } finally {
            // 抓图结束或异常退出后立即重置为空白页，彻底终止页面 JS 与 requestAnimationFrame。
            withContext(NonCancellable + Dispatchers.Main.immediate) {
                activeClient?.resetForBlank()
                activeWebView?.let { webView ->
                    runCatching {
                        webView.stopLoading()
                        webView.loadUrl("about:blank")
                    }
                }
            }
        }
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        val releaseBlock = {
            destroyOffscreenWebViewOnMain()
            synchronized(hostLock) {
                hostContainer = null
                hostAttachedDeferred?.cancel()
                hostAttachedDeferred = null
            }
            _hostRequested.value = false
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            releaseBlock()
        } else {
            Handler(Looper.getMainLooper()).post(releaseBlock)
        }
    }

    private suspend fun awaitHostContainer(): OffscreenThumbnailContainer? {
        hostContainer?.let { return it }
        val deferred = synchronized(hostLock) {
            hostContainer?.let { return it }
            val existing = hostAttachedDeferred
            if (existing != null && !existing.isCancelled) {
                existing
            } else {
                CompletableDeferred<OffscreenThumbnailContainer>().also { hostAttachedDeferred = it }
            }
        }
        withContext(Dispatchers.Main.immediate) {
            if (!disposed) _hostRequested.value = true
        }
        return withTimeoutOrNull(THUMBNAIL_HOST_ATTACH_TIMEOUT_MS) {
            deferred.await()
        }
    }

    private fun obtainOrCreateOffscreenWebViewOnMain(
        container: OffscreenThumbnailContainer,
        isDark: Boolean,
        viewport: ThumbnailViewportSize,
    ): Pair<CanvasNativeWebView, CanvasWebViewClient> {
        val existing = offscreenWebView
        val existingClient = offscreenClient
        if (existing != null && existingClient != null && offscreenWebViewIsDark == isDark) {
            if (existing.parent !== container) {
                (existing.parent as? ViewGroup)?.removeView(existing)
                container.addView(
                    existing,
                    FrameLayout.LayoutParams(viewport.viewportWidthPx, viewport.viewportHeightPx),
                )
            }
            ensureLaidOut(existing, viewport)
            return existing to existingClient
        }

        destroyOffscreenWebViewOnMain()
        val scriptsAllowed = CanvasWebViewSupport.scriptsAllowed()
        val webTheme = if (isDark) {
            androidx.appcompat.R.style.Theme_AppCompat_NoActionBar
        } else {
            androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar
        }
        val client = CanvasWebViewClient(onInsertText = {}, onScreenLink = {})
        val webView = CanvasNativeWebView(ContextThemeWrapper(container.context, webTheme)).apply {
            configure(client, scriptsAllowed)
            interactive = false
            isFocusable = false
            isFocusableInTouchMode = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
        }
        container.removeAllViews()
        container.addView(
            webView,
            FrameLayout.LayoutParams(viewport.viewportWidthPx, viewport.viewportHeightPx),
        )
        ensureLaidOut(webView, viewport)
        offscreenWebView = webView
        offscreenClient = client
        offscreenWebViewIsDark = isDark
        return webView to client
    }

    private fun ensureLaidOut(webView: CanvasNativeWebView, viewport: ThumbnailViewportSize) {
        if (webView.width != viewport.viewportWidthPx || webView.height != viewport.viewportHeightPx) {
            webView.measure(
                View.MeasureSpec.makeMeasureSpec(viewport.viewportWidthPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(viewport.viewportHeightPx, View.MeasureSpec.EXACTLY),
            )
            webView.layout(0, 0, viewport.viewportWidthPx, viewport.viewportHeightPx)
        }
    }

    private fun drawWebViewToBitmap(
        webView: CanvasNativeWebView,
        viewport: ThumbnailViewportSize,
        backgroundArgb: Int,
    ): Bitmap? {
        ensureLaidOut(webView, viewport)
        if (webView.width <= 0 || webView.height <= 0) return null
        val bitmap = Bitmap.createBitmap(
            viewport.bitmapWidthPx,
            viewport.bitmapHeightPx,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundArgb)
        val scaleX = viewport.bitmapWidthPx.toFloat() / webView.width.toFloat()
        val scaleY = viewport.bitmapHeightPx.toFloat() / webView.height.toFloat()
        canvas.scale(scaleX, scaleY)
        webView.draw(canvas)
        return bitmap
    }

    private fun destroyOffscreenWebViewOnMain() {
        offscreenClient?.dispose()
        offscreenClient = null
        offscreenWebView?.let { webView ->
            runCatching {
                (webView.parent as? ViewGroup)?.removeView(webView)
                webView.stopLoading()
                webView.removeAllViews()
                webView.destroy()
            }
        }
        offscreenWebView = null
        offscreenWebViewIsDark = null
    }
}

@Composable
internal actual fun PlatformCanvasThumbnailOffscreenHost(
    controller: CanvasThumbnailController,
    modifier: Modifier,
) {
    val renderer = controller.platformRenderer as? AndroidCanvasThumbnailRenderer ?: return
    val hostRequested by renderer.hostRequestedState
    if (!hostRequested) return
    val density = LocalDensity.current
    val viewportSize = remember(density.density) { computeThumbnailViewportSize(density.density) }
    val widthDp = with(density) { viewportSize.viewportWidthPx.toDp() }
    val heightDp = with(density) { viewportSize.viewportHeightPx.toDp() }
    Layout(
        content = {
            AndroidView(
                factory = { ctx -> renderer.createHostContainer(ctx, viewportSize) },
                update = { container -> renderer.updateHostContainerSize(container, viewportSize) },
                onRelease = { container -> renderer.detachHostContainer(container) },
                modifier = Modifier.requiredSize(width = widthDp, height = heightDp),
            )
        },
        modifier = modifier
            .graphicsLayer {
                translationX = -20_000f
                alpha = 0.01f
            }
            .clearAndSetSemantics {},
    ) { measurables, _ ->
        val childConstraints = Constraints.fixed(viewportSize.viewportWidthPx, viewportSize.viewportHeightPx)
        val placeables = measurables.map { it.measure(childConstraints) }
        layout(0, 0) {
            placeables.forEach { it.place(0, 0) }
        }
    }
}
