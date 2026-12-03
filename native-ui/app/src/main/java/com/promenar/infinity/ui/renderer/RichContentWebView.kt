package com.promenar.infinity.ui.renderer

import android.annotation.SuppressLint
import android.webkit.WebView
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.promenar.infinity.ui.theme.InfinityMotion
import com.promenar.infinity.ui.theme.InfinityShapes
import com.promenar.infinity.ui.theme.infinityDomainColors
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** 首次挂载避让会话切入动画窗口的短延迟，期间以记忆高度稳态占位避免列表跳动。 */
private const val RICH_CONTENT_MOUNT_DELAY_MS = 220L
private const val RICH_CONTENT_FADE_FALLBACK_MS = 500L

@Immutable
internal data class RichContentPalette(
    val background: String,
    val foreground: String,
    val surface: String,
    val outline: String,
    val primary: String,
    val error: String,
    val codeBackground: String,
    val codeForeground: String,
    val isDark: Boolean,
)

internal data class RichContentHeightKey(
    val htmlHash: String,
    val widthBucketDp: Int,
    val fontSize: Int,
    val isDark: Boolean,
)

/**
 * 进程级富内容块实测高度记忆缓存（上限 128 条 LRU）：
 * 按 `(htmlHash, widthBucketDp, fontSize, isDark)` 记忆最终稳定高度，
 * 二次进入会话或回收复用时直接以真实高度占位，消除从 40dp 连续跳高造成的 LazyColumn 抖动。
 */
internal object RichContentHeightCache {
    internal const val MAX_ENTRIES = 128
    private const val WIDTH_BUCKET_STEP_DP = 16
    private val lock = Any()
    private val entries = object : LinkedHashMap<RichContentHeightKey, Int>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<RichContentHeightKey, Int>?): Boolean =
            size > MAX_ENTRIES
    }

    /** 将容器宽度量化为 16dp 桶，避免轻微边距变化反复失效同时准确区分不同列宽下的折行高度。 */
    internal fun widthBucket(widthDp: Int): Int {
        if (widthDp <= 0) return 0
        return ((widthDp + WIDTH_BUCKET_STEP_DP / 2) / WIDTH_BUCKET_STEP_DP) * WIDTH_BUCKET_STEP_DP
    }

    internal fun key(
        html: String,
        widthDp: Int,
        fontSize: Int,
        isDark: Boolean,
    ): RichContentHeightKey = RichContentHeightKey(
        htmlHash = richContentSha256Hex(html),
        widthBucketDp = widthBucket(widthDp),
        fontSize = fontSize,
        isDark = isDark,
    )

    fun get(key: RichContentHeightKey): Int? = synchronized(lock) { entries[key] }

    fun get(html: String, widthDp: Int, fontSize: Int, isDark: Boolean): Int? =
        get(key(html, widthDp, fontSize, isDark))

    fun put(key: RichContentHeightKey, heightDp: Int) {
        if (heightDp <= 0) return
        synchronized(lock) { entries[key] = heightDp }
    }

    fun put(html: String, widthDp: Int, fontSize: Int, isDark: Boolean, heightDp: Int) {
        put(key(html, widthDp, fontSize, isDark), heightDp)
    }

    @VisibleForTesting
    internal fun size(): Int = synchronized(lock) { entries.size }

    @VisibleForTesting
    internal fun clear() {
        synchronized(lock) { entries.clear() }
    }
}

/** 主题注入结果缓存（与安全清洗缓存配合，命中时首帧直出且跳过主线程正则与 Jsoup）。 */
private object RichContentThemedCache {
    private const val MAX_ENTRIES = 32

    private data class Key(
        val htmlHash: String,
        val fontSize: Int,
        val palette: RichContentPalette,
    )

    private val lock = Any()
    private val entries = object : LinkedHashMap<Key, String>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, String>?): Boolean =
            size > MAX_ENTRIES
    }

    fun peek(html: String, fontSize: Int, palette: RichContentPalette): String? {
        val empty = synchronized(lock) { entries.isEmpty() }
        if (empty) return null
        val key = Key(richContentSha256Hex(html), fontSize, palette)
        val themed = synchronized(lock) { entries[key] } ?: return null
        return themed.takeIf { peekSecuredRichContentDocument(it) != null }
    }

    fun put(html: String, fontSize: Int, palette: RichContentPalette, themedHtml: String) {
        val key = Key(richContentSha256Hex(html), fontSize, palette)
        synchronized(lock) { entries[key] = themedHtml }
    }
}

private fun Color.toCssColor(): String = String.format(
    Locale.US,
    "#%06X",
    toArgb() and 0xFFFFFF,
)

@Composable
internal fun rememberRichContentPalette(): RichContentPalette {
    val scheme = MaterialTheme.colorScheme
    val domainColors = MaterialTheme.infinityDomainColors
    return remember(
        scheme.background,
        scheme.onBackground,
        scheme.surfaceContainer,
        scheme.outline,
        scheme.primary,
        scheme.error,
        scheme.surfaceContainerLow,
        domainColors.codeString,
    ) {
        RichContentPalette(
            background = scheme.background.toCssColor(),
            foreground = scheme.onBackground.toCssColor(),
            surface = scheme.surfaceContainer.toCssColor(),
            outline = scheme.outline.toCssColor(),
            primary = scheme.primary.toCssColor(),
            error = scheme.error.toCssColor(),
            codeBackground = scheme.surfaceContainerLow.toCssColor(),
            codeForeground = domainColors.codeString.toCssColor(),
            isDark = scheme.background.luminance() < 0.5f,
        )
    }
}

private fun themeStyle(palette: RichContentPalette, fontSize: Int): String = """
    <style id="infinity-theme">
        :root {
            color-scheme: ${if (palette.isDark) "dark" else "light"};
            --infinity-background: ${palette.background};
            --infinity-foreground: ${palette.foreground};
            --infinity-surface: ${palette.surface};
            --infinity-outline: ${palette.outline};
            --infinity-primary: ${palette.primary};
            --infinity-error: ${palette.error};
            --infinity-code-background: ${palette.codeBackground};
            --infinity-code-foreground: ${palette.codeForeground};
        }
        html, body {
            background-color: var(--infinity-background);
            color: var(--infinity-foreground);
        }
        a { color: var(--infinity-primary); }
        pre, code, kbd, samp {
            background-color: var(--infinity-code-background);
            color: var(--infinity-code-foreground);
        }
        pre, blockquote, table, th, td { border-color: var(--infinity-outline); }
        .error, [data-infinity-error] { color: var(--infinity-error); }
        body { font-size: ${fontSize}px; }
    </style>
""".trimIndent()

private fun applyThemeToHtml(
    html: String,
    fontSize: Int,
    palette: RichContentPalette,
): String {
    val trimmed = html.trim()
    val style = themeStyle(palette, fontSize)
    return if (
        trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
        trimmed.contains("<html", ignoreCase = true) ||
        trimmed.contains("<body", ignoreCase = true)
    ) {
        val closingHead = Regex("</head>", RegexOption.IGNORE_CASE)
        if (closingHead.containsMatchIn(html)) {
            html.replaceFirst(closingHead, "$style\n</head>")
        } else {
            "$style\n$html"
        }
    } else {
        val escaped = html.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        """
        <!DOCTYPE html>
        <html>
        <head>
            <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
            $style
            <style>
                html, body {
                    margin: 0;
                    padding: 8px;
                    font-family: monospace;
                    word-wrap: break-word;
                    white-space: pre-wrap;
                    height: auto !important;
                    overflow: hidden;
                    box-sizing: border-box;
                }
            </style>
        </head>
        <body>$escaped</body>
        </html>
        """.trimIndent()
    }
}

private suspend fun prepareThemedRichContent(
    html: String,
    fontSize: Int,
    palette: RichContentPalette,
): String = withContext(Dispatchers.Default) {
    val themed = applyThemeToHtml(html, fontSize, palette)
    prepareRichContentDocument(themed)
    RichContentThemedCache.put(html, fontSize, palette, themed)
    themed
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RichContentWebView(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 14,
    minHeight: Int = 40,
    maxHeight: Int = 600,
    onWebViewCreated: ((WebView) -> Unit)? = null,
) {
    val palette = rememberRichContentPalette()
    val inspectionMode = LocalInspectionMode.current

    // 首次挂载避开会话切入转场窗口；切主题或内容刷新时不重复延迟。
    var mountWebView by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(RICH_CONTENT_MOUNT_DELAY_MS)
        mountWebView = true
    }

    val prepareKey = Triple(html, fontSize, palette)
    val cachedPrepared = remember(html, fontSize, palette) {
        RichContentThemedCache.peek(html, fontSize, palette)
    }
    val asyncPrepared by produceState<Pair<Triple<String, Int, RichContentPalette>, String>?>(
        initialValue = null,
        html,
        fontSize,
        palette,
    ) {
        if (cachedPrepared == null) {
            val prepared = prepareThemedRichContent(html, fontSize, palette)
            value = prepareKey to prepared
        }
    }
    val finalHtml = cachedPrepared ?: asyncPrepared?.takeIf { it.first == prepareKey }?.second

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthDp = if (constraints.hasBoundedWidth) maxWidth.value.roundToInt() else 0
        val heightKey = remember(html, widthDp, fontSize, palette.isDark) {
            RichContentHeightCache.key(html, widthDp, fontSize, palette.isDark)
        }
        var webViewHeight by remember(heightKey, minHeight, maxHeight) {
            val cachedHeight = RichContentHeightCache.get(heightKey)
            mutableIntStateOf((cachedHeight ?: minHeight).coerceIn(minHeight, maxHeight))
        }
        val sizeModifier = if (constraints.hasFixedHeight) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth().height(webViewHeight.dp)
        }
        Box(
            modifier = sizeModifier
                .clip(InfinityShapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            if (!inspectionMode && mountWebView && finalHtml != null) {
                MountedRichContentWebView(
                    finalHtml = finalHtml,
                    fontSize = fontSize,
                    minHeight = minHeight,
                    maxHeight = maxHeight,
                    heightKey = heightKey,
                    onHeightMeasured = { measuredKey, measured ->
                        RichContentHeightCache.put(measuredKey, measured)
                        if (measuredKey == heightKey) {
                            webViewHeight = measured
                        }
                    },
                    onWebViewCreated = onWebViewCreated,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun MountedRichContentWebView(
    finalHtml: String,
    fontSize: Int,
    minHeight: Int,
    maxHeight: Int,
    heightKey: RichContentHeightKey,
    onHeightMeasured: (RichContentHeightKey, Int) -> Unit,
    onWebViewCreated: ((WebView) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // 通过 rememberUpdatedState 保持参数与回调新鲜度，避免 WebViewClient 闭包捕获过期值。
    val currentMinHeight by rememberUpdatedState(minHeight)
    val currentMaxHeight by rememberUpdatedState(maxHeight)
    val currentHeightKey by rememberUpdatedState(heightKey)
    val currentOnHeightMeasured by rememberUpdatedState(onHeightMeasured)
    val currentOnWebViewCreated by rememberUpdatedState(onWebViewCreated)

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
                // 双重测量 + 延迟重测，覆盖 JS 动态渲染（Mermaid/ECharts 等）
                fun measure() {
                    if (disposed || view == null || (url != null && view.url != url)) return
                    view.evaluateJavascript(
                        "(function() { return Math.max(document.body.scrollHeight, document.documentElement.scrollHeight); })()"
                    ) { heightStr ->
                        if (disposed) return@evaluateJavascript
                        val raw = heightStr?.trim()?.toDoubleOrNull()?.roundToInt()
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
            }
        }
    }

    val webView = remember(client) {
        RichContentWebViewPool.acquire(context).apply {
            webViewClient = client
        }.also { currentOnWebViewCreated?.invoke(it) }
    }

    // 避免每次 Recompose 都重新 load，减少无用 WebView 重载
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
            wv.settings.defaultFontSize = fontSize
            if (lastLoadedHtml != finalHtml) {
                lastLoadedHtml = finalHtml
                wv.loadRichContent(finalHtml)
            }
        },
        modifier = modifier.graphicsLayer { alpha = contentAlpha },
    )
}
