package com.promenar.infinity.ui.renderer

import com.promenar.infinity.ui.common.InfinityNoticeSource
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.platform.LocalPlatformUiActions
import com.promenar.infinity.platform.PlatformUiActions
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.canvas_load_error
import com.promenar.infinity.resources.doc_viewer_saved_as
import com.promenar.infinity.resources.media_toast_diagram_not_ready
import com.promenar.infinity.resources.media_toast_save_failed
import com.promenar.infinity.ui.common.InfinityCircularProgressIndicator
import com.promenar.infinity.ui.common.InfinityNoticeController
import com.promenar.infinity.ui.common.InfinityNoticeSeverity
import com.promenar.infinity.ui.common.LocalInfinityNoticeController
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityTypography
import java.io.File
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private class DesktopRichContentWebViewHandle : RichContentWebViewHandle {
    private val latestPng = AtomicReference<ByteArray?>(null)

    fun updateSnapshot(png: ByteArray) {
        latestPng.set(png)
    }

    override suspend fun capturePng(backgroundArgb: Int): ByteArray? {
        val png = latestPng.get() ?: return null
        return withContext(Dispatchers.IO) { composeSkiaPngWithBackground(png, backgroundArgb) }
    }
}

@Composable
internal actual fun rememberPlatformRichContentExporter(): PlatformRichContentExporter {
    val uiActions = LocalPlatformUiActions.current
    val noticeController = LocalInfinityNoticeController.current
    return remember(uiActions, noticeController) {
        DesktopRichContentExporter(uiActions, noticeController)
    }
}

private class DesktopRichContentExporter(
    private val uiActions: PlatformUiActions,
    private val noticeController: InfinityNoticeController?,
) : PlatformRichContentExporter {
    override suspend fun exportPng(
        handle: RichContentWebViewHandle,
        filenamePrefix: String,
        backgroundArgb: Int,
        showFeedback: Boolean,
        saveToAppAlbum: Boolean,
    ) {
        val pngBytes = handle.capturePng(backgroundArgb)
        if (pngBytes == null) {
            noticeController?.show(
                InfinityNoticeSeverity.WARNING,
                getString(Res.string.media_toast_diagram_not_ready),
                source = InfinityNoticeSource.MEDIA,
            )
            return
        }
        val targetPath = withContext(Dispatchers.IO) {
            uiActions.saveFile("${filenamePrefix}_${System.currentTimeMillis()}.png", "image/png")
        } ?: return
        val saved = try {
            withContext(Dispatchers.IO) {
                val target = File(targetPath)
                target.parentFile?.mkdirs()
                target.writeBytes(pngBytes)
                true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (saved) {
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.doc_viewer_saved_as), source = InfinityNoticeSource.MEDIA)
        } else {
            noticeController?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.media_toast_save_failed), source = InfinityNoticeSource.MEDIA)
        }
    }

    override suspend fun exportCsv(csvContent: String, chooserTitle: String) {
        if (csvContent.isBlank()) return
        val targetPath = withContext(Dispatchers.IO) {
            uiActions.saveFile("echarts_${System.currentTimeMillis()}.csv", "text/csv")
        } ?: return
        val saved = try {
            withContext(Dispatchers.IO) {
                val target = File(targetPath)
                target.parentFile?.mkdirs()
                target.writeText(csvContent, Charsets.UTF_8)
                true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (saved) {
            noticeController?.show(InfinityNoticeSeverity.SUCCESS, getString(Res.string.doc_viewer_saved_as), source = InfinityNoticeSource.MEDIA)
        } else {
            noticeController?.show(InfinityNoticeSeverity.ERROR, getString(Res.string.media_toast_save_failed), source = InfinityNoticeSource.MEDIA)
        }
    }
}

private data class DesktopRichRenderResult(
    val bitmap: ImageBitmap,
    val png: ByteArray,
    val measuredHeightDp: Int,
)

private sealed interface DesktopRichRenderOutcome {
    data class Success(val result: DesktopRichRenderResult) : DesktopRichRenderOutcome
    data class RenderError(val message: String?) : DesktopRichRenderOutcome
}

/**
 * 桌面端富内容渲染 LRU 缓存（上限 32 条）：列表滚动复用或切回会话时首帧直出高清快照，不重复拉起离屏 WebKit。
 */
private object DesktopRichRenderCache {
    private const val MAX_ENTRIES = 32
    private data class Key(val htmlHash: String, val widthDp: Int, val minHeight: Int, val maxHeight: Int)

    private val lock = Any()
    private val entries = object : LinkedHashMap<Key, DesktopRichRenderResult>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, DesktopRichRenderResult>?): Boolean =
            size > MAX_ENTRIES
    }

    fun get(html: String, widthDp: Int, minHeight: Int, maxHeight: Int): DesktopRichRenderResult? =
        synchronized(lock) { entries[Key(richContentSha256Hex(html), widthDp, minHeight, maxHeight)] }

    fun put(html: String, widthDp: Int, minHeight: Int, maxHeight: Int, result: DesktopRichRenderResult) {
        synchronized(lock) { entries[Key(richContentSha256Hex(html), widthDp, minHeight, maxHeight)] = result }
    }
}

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
    val currentHeightKey by rememberUpdatedState(heightKey)
    val currentOnHeightMeasured by rememberUpdatedState(onHeightMeasured)
    val currentOnHandleCreated by rememberUpdatedState(onHandleCreated)
    val currentOnRenderFailed by rememberUpdatedState(onRenderFailed)

    val handle = remember { DesktopRichContentWebViewHandle() }
    LaunchedEffect(handle) { currentOnHandleCreated?.invoke(handle) }

    val widthBucket = remember(viewportWidthDp) { RichContentHeightCache.widthBucket(viewportWidthDp).coerceIn(280, 1440) }
    val clampedMaxHeight = maxHeight.coerceIn(minHeight.coerceAtLeast(40), 2400)
    val initialCached = remember(finalHtml, widthBucket, minHeight, clampedMaxHeight, workspaceMediaSource) {
        if (workspaceMediaSource == null) DesktopRichRenderCache.get(finalHtml, widthBucket, minHeight, clampedMaxHeight) else null
    }
    var rendered by remember(finalHtml, widthBucket, minHeight, clampedMaxHeight, workspaceMediaSource) {
        mutableStateOf(initialCached)
    }
    var renderFailed by remember(finalHtml, widthBucket, minHeight, clampedMaxHeight, workspaceMediaSource) {
        mutableStateOf(false)
    }

    LaunchedEffect(finalHtml, widthBucket, minHeight, clampedMaxHeight, workspaceMediaSource, fixedHeight) {
        if (initialCached != null) {
            handle.updateSnapshot(initialCached.png)
            currentOnHeightMeasured(currentHeightKey, initialCached.measuredHeightDp)
            return@LaunchedEffect
        }
        renderFailed = false
        val outcome = renderRichContentWithWebKit(
            html = finalHtml,
            widthDp = widthBucket,
            minHeight = minHeight,
            maxHeight = clampedMaxHeight,
            fixedHeight = fixedHeight,
            workspaceMediaSource = workspaceMediaSource,
        )
        when (outcome) {
            is DesktopRichRenderOutcome.Success -> {
                val result = outcome.result
                handle.updateSnapshot(result.png)
                if (workspaceMediaSource == null) {
                    DesktopRichRenderCache.put(finalHtml, widthBucket, minHeight, clampedMaxHeight, result)
                }
                rendered = result
                currentOnHeightMeasured(currentHeightKey, result.measuredHeightDp)
            }
            is DesktopRichRenderOutcome.RenderError -> {
                renderFailed = true
                currentOnRenderFailed?.invoke(outcome.message)
            }
            null -> {
                renderFailed = true
            }
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (rendered != null) 1f else 0.01f,
        animationSpec = tween(InfinityMotion.DurationShort),
        label = "desktop_rich_content_fade_in",
    )

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val snapshot = rendered
        when {
            snapshot != null -> Image(
                bitmap = snapshot.bitmap,
                contentDescription = null,
                contentScale = if (fixedHeight) ContentScale.Fit else ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { this.alpha = alpha },
            )
            renderFailed -> Text(
                text = stringResource(Res.string.canvas_load_error),
                style = InfinityTypography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp),
            )
            else -> InfinityCircularProgressIndicator()
        }
    }
}

private suspend fun renderRichContentWithWebKit(
    html: String,
    widthDp: Int,
    minHeight: Int,
    maxHeight: Int,
    fixedHeight: Boolean,
    workspaceMediaSource: HtmlWorkspaceMediaSource?,
): DesktopRichRenderOutcome? = withContext(Dispatchers.IO) {
    try {
        val secured = secureRichContentDocument(html)
        val readyHtml = DesktopRichContentAssetInliner.prepareForWebKit(secured, workspaceMediaSource)
        val renderW = widthDp.coerceIn(280, 1440)
        val probeHeight = if (fixedHeight) maxHeight.coerceIn(320, 1200) else maxHeight.coerceIn(minHeight.coerceAtLeast(160), 1200)
        WkOffscreenClient.create(renderW, probeHeight).use { client ->
            client.loadExportHtml(readyHtml)
            client.awaitEvent("loaded")
            // 等待 Mermaid / ECharts / KaTeX / PlantUML 异步渲染完成首轮布局。
            delay(220L)
            if (readyHtml.contains("data-infinity-async-render")) {
                val asyncError = awaitInfinityRenderState(client)
                if (asyncError != null) {
                    return@withContext DesktopRichRenderOutcome.RenderError(asyncError.ifBlank { null })
                }
            }
            if (readyHtml.contains("https://kroki.io/plantuml/svg/")) {
                awaitAsyncDiagramReady(client)
            }
            val measuredHeight = measureRichDocumentHeight(client, minHeight, maxHeight)
            val captureHeight = if (fixedHeight) probeHeight else measuredHeight.coerceIn(minHeight.coerceAtLeast(40), probeHeight)
            val snapshot = client.snapshot(0.0, 0.0, renderW.toDouble(), captureHeight.toDouble())
            val bitmap = decodeSkiaImageBitmap(snapshot.png) ?: return@withContext null
            DesktopRichRenderOutcome.Success(
                DesktopRichRenderResult(
                    bitmap = bitmap,
                    png = snapshot.png,
                    measuredHeightDp = measuredHeight,
                ),
            )
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}

private suspend fun awaitInfinityRenderState(client: WkOffscreenClient): String? {
    val js = """
        (function() {
            var ds = document.documentElement ? document.documentElement.dataset : null;
            if (!ds || !ds.infinityRenderState) return 'pending';
            if (ds.infinityRenderState === 'error') return 'error:' + (ds.infinityRenderError || '');
            return ds.infinityRenderState;
        })()
    """.trimIndent()
    repeat(15) {
        val state = runCatching { client.eval(js) }.getOrNull()?.trim()?.trim('"') ?: "pending"
        if (state == "ok") return null
        if (state.startsWith("error:")) return state.removePrefix("error:")
        delay(120L)
    }
    return null
}

private suspend fun measureRichDocumentHeight(
    client: WkOffscreenClient,
    minHeight: Int,
    maxHeight: Int,
): Int {
    val js = """
        (function() {
            var body = document.body;
            if (!body) return '0';
            var cs = getComputedStyle(body);
            var padBottom = parseFloat(cs.paddingBottom) || 0;
            var maxBottom = 0;
            var children = body.children;
            if (children && children.length > 0) {
                for (var i = 0; i < children.length; i++) {
                    var r = children[i].getBoundingClientRect();
                    if (r.height > 0 && r.bottom > maxBottom) maxBottom = r.bottom;
                }
            }
            var measured = maxBottom > 0 ? Math.ceil(maxBottom + padBottom) : body.scrollHeight;
            return String(Math.max(measured, body.scrollHeight));
        })()
    """.trimIndent()
    var best = minHeight
    repeat(3) { attempt ->
        val raw = runCatching { client.eval(js) }.getOrNull()?.trim()?.trim('"')?.toDoubleOrNull()?.roundToInt()
        if (raw != null && raw > 0) {
            best = raw.coerceIn(minHeight, maxHeight)
        }
        if (attempt < 2) delay(160L)
    }
    return best
}

private suspend fun awaitAsyncDiagramReady(client: WkOffscreenClient) {
    val js = """
        (function() {
            var img = document.getElementById('diagram');
            var fallback = document.getElementById('fallback');
            if (!img) return 'ready';
            if (img.src && img.complete && img.naturalWidth > 0) return 'ready';
            if (fallback && getComputedStyle(fallback).display !== 'none') return 'ready';
            return 'pending';
        })()
    """.trimIndent()
    repeat(12) {
        val state = runCatching { client.eval(js) }.getOrNull()?.trim()?.trim('"')
        if (state == "ready") return
        delay(180L)
    }
}
