package com.promenar.infinity.ui.renderer

import com.promenar.infinity.ui.common.InfinityNoticeSource
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeController
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.WebView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.promenar.infinity.R
import com.promenar.infinity.ui.theme.InfinityMotion
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Android 兼容重载：透传底层 `android.webkit.WebView` 给既有 Android 测试与调用方。 */
@Composable
fun RichContentWebView(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    minHeight: Int = 40,
    maxHeight: Int = 600,
    onWebViewCreated: (WebView) -> Unit,
) {
    RichContentWebView(
        html = html,
        modifier = modifier,
        fontSize = fontSize,
        minHeight = minHeight,
        maxHeight = maxHeight,
        onHandleCreated = { handle ->
            (handle.platformView as? WebView)?.let(onWebViewCreated)
        },
    )
}

private class AndroidRichContentWebViewHandle(
    val webView: WebView,
) : RichContentWebViewHandle {
    override val platformView: Any get() = webView

    override suspend fun capturePng(backgroundArgb: Int): ByteArray? {
        val bitmap = withContext(Dispatchers.Main.immediate) {
            if (webView.width <= 0 || webView.height <= 0) return@withContext null
            val bmp = Bitmap.createBitmap(webView.width, webView.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            if (backgroundArgb != 0) canvas.drawColor(backgroundArgb)
            webView.draw(canvas)
            bmp
        } ?: return null
        return withContext(Dispatchers.IO) {
            try {
                ByteArrayOutputStream().use { stream ->
                    if (bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) stream.toByteArray() else null
                }
            } finally {
                bitmap.recycle()
            }
        }
    }
}

@Composable
internal actual fun rememberPlatformRichContentExporter(): PlatformRichContentExporter {
    val context = LocalContext.current
    val notices = LocalInfinityNoticeController.current
    return remember(context, notices) { AndroidRichContentExporter(context, notices) }
}

private class AndroidRichContentExporter(
    private val context: Context,
    private val notices: InfinityNoticeController?,
) : PlatformRichContentExporter {
    override suspend fun exportPng(
        handle: RichContentWebViewHandle,
        filenamePrefix: String,
        backgroundArgb: Int,
        showFeedback: Boolean,
        saveToAppAlbum: Boolean,
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            if (context.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                if (showFeedback) {
                    withContext(Dispatchers.Main.immediate) {
                        notices?.show(InfinityNoticeSeverity.WARNING, context.getString(R.string.media_toast_storage_permission_required), source = InfinityNoticeSource.MEDIA)
                    }
                }
                return
            }
        }
        val pngBytes = handle.capturePng(backgroundArgb)
        if (pngBytes == null) {
            if (showFeedback) {
                withContext(Dispatchers.Main.immediate) {
                    notices?.show(InfinityNoticeSeverity.WARNING, context.getString(R.string.media_toast_diagram_not_ready), source = InfinityNoticeSource.MEDIA)
                }
            }
            return
        }
        val saved = withContext(Dispatchers.IO) {
            val filename = "${filenamePrefix}_${System.currentTimeMillis()}.png"
            val relativePath = if (saveToAppAlbum) {
                Environment.DIRECTORY_PICTURES + "/Infinity Deck"
            } else {
                Environment.DIRECTORY_PICTURES
            }
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: return@withContext false
            resolver.openOutputStream(uri)?.use { it.write(pngBytes) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            true
        }
        if (showFeedback) {
            withContext(Dispatchers.Main.immediate) {
                val resId = if (saved) R.string.media_toast_saved_to_photos else R.string.media_toast_save_failed
                notices?.show(
                    severity = if (saved) InfinityNoticeSeverity.SUCCESS else InfinityNoticeSeverity.ERROR,
                    message = context.getString(resId),
                    source = InfinityNoticeSource.MEDIA,
                )
            }
        }
    }

    override suspend fun exportCsv(csvContent: String, chooserTitle: String) {
        if (csvContent.isBlank()) return
        withContext(Dispatchers.Main.immediate) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_TEXT, csvContent)
            }
            context.startActivity(
                Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal actual fun PlatformRichContentWebView(
    finalHtml: String,
    fontSize: Int,
    minHeight: Int,
    maxHeight: Int,
    viewportWidthDp: Int,
    fixedHeight: Boolean,
    heightKey: RichContentHeightKey,
    workspaceMediaSource: HtmlWorkspaceMediaSource?,
    onHeightMeasured: (RichContentHeightKey, Int) -> Unit,
    onHandleCreated: ((RichContentWebViewHandle) -> Unit)?,
    onRenderFailed: ((String?) -> Unit)?,
    modifier: Modifier,
) {
    val context = LocalContext.current
    // 通过 rememberUpdatedState 保持参数与回调新鲜度，避免 WebViewClient 闭包捕获过期值。
    val currentMinHeight by rememberUpdatedState(minHeight)
    val currentMaxHeight by rememberUpdatedState(maxHeight)
    val currentHeightKey by rememberUpdatedState(heightKey)
    val currentOnHeightMeasured by rememberUpdatedState(onHeightMeasured)
    val currentOnHandleCreated by rememberUpdatedState(onHandleCreated)
    val currentOnRenderFailed by rememberUpdatedState(onRenderFailed)

    var pageVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(RICH_CONTENT_FADE_FALLBACK_MS)
        pageVisible = true
    }
    val contentAlpha by animateFloatAsState(
        targetValue = if (pageVisible) 1f else 0.01f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "rich_content_fade_in",
    )

    val client = remember(context) {
        object : RichContentWebViewClient(context) {
            @Volatile var disposed: Boolean = false

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                if (!disposed) pageVisible = true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (disposed) return
                pageVisible = true
                val measuredKey = currentHeightKey
                // 双重测量 + 延迟重测，覆盖 JS 动态渲染（Mermaid/ECharts 等）并监听文档级渲染错误状态
                fun measure() {
                    if (disposed || view == null || (url != null && view.url != url)) return
                    view.evaluateJavascript(
                        """(function() {
                            var ds = document.documentElement ? document.documentElement.dataset : null;
                            if (ds && ds.infinityRenderState === 'error') {
                                return 'ERR:' + (ds.infinityRenderError || '');
                            }
                            return 'OK:' + Math.max(document.body.scrollHeight, document.documentElement.scrollHeight);
                        })()""",
                    ) { rawResult ->
                        if (disposed) return@evaluateJavascript
                        val decoded = rawResult
                            ?.trim()
                            ?.removeSurrounding("\"")
                            ?.replace("\\\"", "\"")
                            ?.replace("\\\\", "\\")
                            ?: return@evaluateJavascript
                        if (decoded.startsWith("ERR:")) {
                            currentOnRenderFailed?.invoke(decoded.removePrefix("ERR:").ifBlank { null })
                            return@evaluateJavascript
                        }
                        val raw = decoded.removePrefix("OK:").trim().toDoubleOrNull()?.roundToInt()
                        if (raw != null && raw > 0) {
                            val clamped = raw.coerceIn(currentMinHeight, currentMaxHeight)
                            currentOnHeightMeasured(measuredKey, clamped)
                        }
                    }
                }
                measure()
                view?.postDelayed({ measure() }, 100)
                view?.postDelayed({ measure() }, 400)
                view?.postDelayed({ measure() }, 900)
                view?.postDelayed({ measure() }, 1500)
            }
        }
    }

    val webView = remember(client) {
        RichContentWebViewPool.acquire(context).apply {
            webViewClient = client
            client.workspaceMediaSource = workspaceMediaSource
        }.also { view ->
            currentOnHandleCreated?.invoke(AndroidRichContentWebViewHandle(view))
        }
    }

    var lastLoadedHtml by remember(webView) { mutableStateOf("") }

    DisposableEffect(webView, client) {
        onDispose {
            // 归还前标记失效并重置 WebViewClient，防止延迟测高闭包在池中长期持有或误写高度
            client.disposed = true
            RichContentWebViewPool.release(webView)
        }
    }

    AndroidView(
        factory = { webView },
        update = { wv ->
            client.workspaceMediaSource = workspaceMediaSource
            wv.settings.defaultFontSize = fontSize
            if (lastLoadedHtml != finalHtml) {
                lastLoadedHtml = finalHtml
                wv.loadRichContent(finalHtml)
            }
        },
        modifier = modifier.graphicsLayer { alpha = contentAlpha },
    )
}
