package com.promenar.infinity.ui.canvas

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import com.promenar.infinity.data.canvas.CanvasScreenLinks
import com.promenar.infinity.desktop.nativebridge.WkBridgeNative
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.renderer.DesktopWkEmbeddedClient
import com.promenar.infinity.ui.renderer.LocalDesktopWindowTitle
import com.promenar.infinity.ui.renderer.RichContentPalette
import com.promenar.infinity.ui.renderer.decodeSkiaImageBitmap
import com.promenar.infinity.ui.renderer.resolveDesktopHostWindowTitle
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

internal actual fun platformDefaultCanvasScriptsAllowed(): Boolean =
    runCatching { WkBridgeNative.load() }.isSuccess

private data class DesktopCanvasBounds(
    val x: Double = 0.0,
    val y: Double = 0.0,
    val w: Double = 0.0,
    val h: Double = 0.0,
)

private object DesktopCanvasStaticCache {
    private const val MAX_ENTRIES = 32
    private data class Key(val sha256: String, val isDark: Boolean, val widthPt: Int, val heightPt: Int)

    private val lock = Any()
    private val entries = object : LinkedHashMap<Key, ImageBitmap>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    fun get(sha256: String, isDark: Boolean, widthPt: Int, heightPt: Int): ImageBitmap? =
        synchronized(lock) { entries[Key(sha256, isDark, widthPt, heightPt)] }

    fun put(sha256: String, isDark: Boolean, widthPt: Int, heightPt: Int, bitmap: ImageBitmap) {
        synchronized(lock) { entries[Key(sha256, isDark, widthPt, heightPt)] = bitmap }
    }
}

/**
 * macOS 原生 WKWebView 画布宿主：
 * - 统一通过 `loadExportHtml` 强制 `navigationMode = 2`（仅允许 `about:blank`，彻底零外网访问）+ `CANVAS_CSP`；
 * - 交互画布（全屏/原型演示）挂载真实内嵌 [DesktopWkEmbeddedClient]，并通过 `MessageChannel` + [CanvasBridgeGate] 接通 `window.infinity.insertText` 及 `infinity-screen:` 切屏；
 * - 非交互预览（原型画板缩略屏、卡片回退）与无头环境走 [WkOffscreenClient] 高清 Retina 快照渲染。
 */
@Composable
internal actual fun PlatformCanvasWebView(
    prepared: PreparedCanvasDocument?,
    palette: RichContentPalette,
    scriptsAllowed: Boolean,
    interactive: Boolean,
    onInsertText: (String) -> Unit,
    onScreenLink: ((String) -> Unit)?,
    showLoadingIndicator: Boolean,
    modifier: Modifier,
) {
    if (!interactive) {
        DesktopStaticCanvasWebView(
            prepared = prepared,
            palette = palette,
            showLoadingIndicator = showLoadingIndicator,
            modifier = modifier,
        )
        return
    }

    val density = LocalDensity.current
    val preferredTitle = LocalDesktopWindowTitle.current
    val currentInsert by rememberUpdatedState(onInsertText)
    val currentScreenLink by rememberUpdatedState(onScreenLink)
    val scope = rememberCoroutineScope()

    var embeddedClient by remember(palette.isDark) { mutableStateOf<DesktopWkEmbeddedClient?>(null) }
    var activeGate by remember(palette.isDark) { mutableStateOf<CanvasBridgeGate?>(null) }
    val loadedSeq = remember(palette.isDark) { MutableStateFlow(0) }
    val terminatedSeq = remember(palette.isDark) { MutableStateFlow(0) }
    var recoveryAttempt by remember(palette.isDark) { mutableIntStateOf(0) }
    var bounds by remember(palette.isDark) { mutableStateOf(DesktopCanvasBounds()) }
    var visualReady by remember(palette.isDark) { mutableStateOf(false) }
    var fallbackBitmap by remember(palette.isDark) { mutableStateOf<ImageBitmap?>(null) }
    var embeddedFailed by remember(palette.isDark) { mutableStateOf(false) }

    LaunchedEffect(terminatedSeq) {
        terminatedSeq.collect { seq ->
            if (seq > 0) {
                activeGate?.revoke()
                activeGate = null
                embeddedClient?.close()
                embeddedClient = null
                visualReady = false
                if (recoveryAttempt < 2) {
                    embeddedFailed = false
                    recoveryAttempt += 1
                } else {
                    embeddedFailed = true
                    recoveryAttempt += 1
                }
            }
        }
    }

    DisposableEffect(palette.isDark) {
        onDispose {
            activeGate?.revoke()
            activeGate = null
            embeddedClient?.close()
            embeddedClient = null
        }
    }

    LaunchedEffect(prepared, palette.isDark, preferredTitle, scriptsAllowed, recoveryAttempt) {
        val doc = prepared ?: return@LaunchedEffect
        visualReady = false
        fallbackBitmap = null
        activeGate?.revoke()
        activeGate = null

        val token = UUID.randomUUID().toString()
        val html = doc.materializeHtml(token)
        val gate = CanvasBridgeGate("about:blank", token, enabled = doc.bridgeEnabled && scriptsAllowed)
        activeGate = gate

        var client = embeddedClient
        if (client == null && !embeddedFailed) {
            val windowTitle = resolveDesktopHostWindowTitle(preferredTitle)
            if (windowTitle != null) {
                client = DesktopWkEmbeddedClient.tryCreate(
                    windowTitle = windowTitle,
                    above = true,
                    onScriptMessage = { raw ->
                        handleDesktopCanvasScriptMessage(
                            raw = raw,
                            gateProvider = { activeGate },
                            onInsertText = { text -> scope.launch(Dispatchers.Main.immediate) { currentInsert(text) } },
                            onScreenLink = { screenId -> scope.launch(Dispatchers.Main.immediate) { currentScreenLink?.invoke(screenId) } },
                        )
                    },
                    onLifecycleEvent = { kind, _ ->
                        when (kind) {
                            "loaded" -> loadedSeq.update { it + 1 }
                            "terminated" -> terminatedSeq.update { it + 1 }
                        }
                    },
                )
                if (client != null) {
                    embeddedClient = client
                } else {
                    embeddedFailed = true
                }
            } else {
                embeddedFailed = true
            }
        }

        if (client != null) {
            // 文档未就绪前隐藏原生视图，防止 above=true 的空白层遮盖下方的 showVeil / CanvasLoading。
            client.hide()
            val beforeLoaded = loadedSeq.value
            try {
                client.loadExportHtml(html)
                withTimeoutOrNull(8_000L) { loadedSeq.first { it > beforeLoaded } }
                if (doc.bridgeEnabled && scriptsAllowed) {
                    runCatching { client.eval(buildDesktopBridgeHandshakeJs(token)) }
                }
                if (currentScreenLink != null) {
                    runCatching { client.eval(SCREEN_LINK_INTERCEPT_JS) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // 保持可视化回退路径。
            } finally {
                visualReady = true
            }
        } else {
            val renderW = bounds.w.roundToInt().coerceIn(400, 1440)
            val renderH = bounds.h.roundToInt().coerceIn(320, 1200)
            fallbackBitmap = renderCanvasOffscreenBitmap(html, renderW, renderH)
            visualReady = true
        }
    }

    LaunchedEffect(embeddedClient, bounds, visualReady) {
        val client = embeddedClient ?: return@LaunchedEffect
        if (visualReady && bounds.w > 1.0 && bounds.h > 1.0) {
            client.setBounds(bounds.x, bounds.y, bounds.w, bounds.h)
        } else {
            client.hide()
        }
    }

    LaunchedEffect(prepared, visualReady) {
        if (prepared != null && !visualReady) {
            delay(CANVAS_VISUAL_READY_TIMEOUT_MS)
            visualReady = true
        }
    }

    val veilAlphaState = animateFloatAsState(
        targetValue = if (visualReady) 0f else 1f,
        animationSpec = tween(durationMillis = if (rememberAnimationsEnabled()) CANVAS_VEIL_FADE_DURATION_MS else 0),
        label = "desktop_canvas_webview_veil",
    )
    val showVeil by remember(palette.isDark) {
        derivedStateOf { veilAlphaState.value > 0.001f }
    }

    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                val scale = density.density.toDouble().coerceAtLeast(1.0)
                val next = DesktopCanvasBounds(
                    x = rect.left / scale,
                    y = rect.top / scale,
                    w = rect.width / scale,
                    h = rect.height / scale,
                )
                if (next != bounds) {
                    bounds = next
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val snapshot = fallbackBitmap
        if (embeddedClient == null && snapshot != null) {
            Image(
                bitmap = snapshot,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showVeil) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = veilAlphaState.value }
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                if (showLoadingIndicator) {
                    CanvasLoading()
                }
            }
        }
    }
}

@Composable
private fun DesktopStaticCanvasWebView(
    prepared: PreparedCanvasDocument?,
    palette: RichContentPalette,
    showLoadingIndicator: Boolean,
    modifier: Modifier,
) {
    BoxWithConstraints(
        modifier = modifier.background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        val widthPt = if (constraints.hasBoundedWidth) maxWidth.value.roundToInt().coerceIn(240, 1200) else 400
        val heightPt = if (constraints.hasBoundedHeight) maxHeight.value.roundToInt().coerceIn(180, 1200) else 640
        val cached = remember(prepared?.contentSha256, palette.isDark, widthPt, heightPt) {
            prepared?.let { DesktopCanvasStaticCache.get(it.contentSha256, palette.isDark, widthPt, heightPt) }
        }
        var bitmap by remember(prepared?.contentSha256, palette.isDark) {
            mutableStateOf(cached)
        }

        LaunchedEffect(prepared, palette.isDark, widthPt, heightPt) {
            val doc = prepared ?: return@LaunchedEffect
            if (cached != null) {
                bitmap = cached
                return@LaunchedEffect
            }
            // 调宽窗口期间保留同一版本的快照，停止拖动后再按新宽度渲染一次。
            if (bitmap != null) delay(120L)
            val html = doc.materializeHtml("")
            val rendered = renderCanvasOffscreenBitmap(html, widthPt, heightPt)
            if (rendered != null) {
                DesktopCanvasStaticCache.put(doc.contentSha256, palette.isDark, widthPt, heightPt, rendered)
                bitmap = rendered
            }
        }

        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (showLoadingIndicator) {
            CanvasLoading()
        }
    }
}

private suspend fun renderCanvasOffscreenBitmap(
    html: String,
    widthPt: Int,
    heightPt: Int,
): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        WkOffscreenClient.create(widthPt, heightPt).use { client ->
            client.loadExportHtml(html)
            client.awaitEvent("loaded")
            delay(180L)
            val snap = client.snapshot(0.0, 0.0, widthPt.toDouble(), heightPt.toDouble())
            decodeSkiaImageBitmap(snap.png)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}

private fun handleDesktopCanvasScriptMessage(
    raw: String,
    gateProvider: () -> CanvasBridgeGate?,
    onInsertText: (String) -> Unit,
    onScreenLink: (String) -> Unit,
) {
    val obj = runCatching { Json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
    val method = (obj["method"] as? JsonPrimitive)?.contentOrNull ?: return
    val params = (obj["params"] as? JsonPrimitive)?.contentOrNull ?: return
    when (method) {
        "canvasInsert" -> gateProvider()?.accept(params, "about:blank")?.let(onInsertText)
        "canvasScreenLink" -> CanvasScreenLinks.screenId(params)?.let(onScreenLink)
    }
}

private fun buildDesktopBridgeHandshakeJs(token: String): String = """
    (function(){
      try {
        var ch = new MessageChannel();
        ch.port1.onmessage = function(ev) {
          if (window.kmpJsBridge && window.kmpJsBridge.callNative) {
            window.kmpJsBridge.callNative('canvasInsert', String(ev.data || ''));
          }
        };
        window.postMessage(${JsonPrimitive(token)}, '*', [ch.port2]);
      } catch(_) {}
    })();
""".trimIndent()

private val SCREEN_LINK_INTERCEPT_JS = """
    (function(){
      if (window.__nxScreenLinkHooked) return;
      window.__nxScreenLinkHooked = true;
      document.addEventListener('click', function(ev) {
        var el = ev.target;
        while (el && el.tagName !== 'A') el = el.parentElement;
        if (!el) return;
        var href = el.getAttribute('href') || '';
        if (href.toLowerCase().indexOf('infinity-screen:') === 0) {
          ev.preventDefault();
          ev.stopPropagation();
          if (window.kmpJsBridge && window.kmpJsBridge.callNative) {
            window.kmpJsBridge.callNative('canvasScreenLink', href);
          }
        }
      }, true);
    })();
""".trimIndent()
