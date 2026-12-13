package com.promenar.infinity.ui.renderer

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.promenar.infinity.desktop.nativebridge.WkOffscreenClient
import com.promenar.infinity.ui.theme.InfinityMonospace
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class DesktopInlineLatexImage(
    val bitmap: ImageBitmap,
    val widthDp: Int,
    val heightDp: Int,
)

private object DesktopInlineLatexCache {
    private const val MAX_ENTRIES = 128
    private val lock = Any()
    private val entries = object : LinkedHashMap<String, DesktopInlineLatexImage>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, DesktopInlineLatexImage>?): Boolean =
            size > MAX_ENTRIES
    }

    fun get(key: String): DesktopInlineLatexImage? = synchronized(lock) { entries[key] }

    fun put(key: String, value: DesktopInlineLatexImage) {
        synchronized(lock) { entries[key] = value }
    }
}

@Composable
internal actual fun PlatformInlineLatexSpan(
    latex: String,
    html: String,
    fontSize: Int,
    palette: RichContentPalette,
    modifier: Modifier,
) {
    val cacheKey = remember(html) { richContentSha256Hex(html) }
    val cached = remember(cacheKey) { DesktopInlineLatexCache.get(cacheKey) }
    var rendered by remember(cacheKey) { mutableStateOf(cached) }
    var failed by remember(cacheKey) { mutableStateOf(false) }

    LaunchedEffect(cacheKey) {
        if (cached != null) return@LaunchedEffect
        failed = false
        val image = renderInlineLatexWithWebKit(html)
        if (image != null) {
            DesktopInlineLatexCache.put(cacheKey, image)
            rendered = image
        } else {
            failed = true
        }
    }

    val current = rendered
    when {
        current != null -> Image(
            bitmap = current.bitmap,
            contentDescription = "Math: $latex",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .width(current.widthDp.dp)
                .height(current.heightDp.dp),
        )
        failed -> Text(
            text = latex,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InfinityMonospace,
                fontSize = fontSize.sp,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = modifier.semantics { contentDescription = "Math: $latex" },
        )
        else -> Box(
            modifier = modifier
                .width(72.dp)
                .height(22.dp)
                .semantics { contentDescription = "Math: $latex" },
        )
    }
}

private suspend fun renderInlineLatexWithWebKit(html: String): DesktopInlineLatexImage? = withContext(Dispatchers.IO) {
    try {
        val secured = secureRichContentDocument(html)
        val readyHtml = DesktopRichContentAssetInliner.prepareForWebKit(secured)
        WkOffscreenClient.create(720, 64).use { client ->
            client.loadExportHtml(readyHtml)
            client.awaitEvent("loaded")
            delay(80L)
            val dimsRaw = client.eval(
                """
                (function() {
                    var el = document.getElementById('math') || document.body;
                    var r = el.getBoundingClientRect();
                    var w = Math.ceil(Math.max(r.right + 4, document.body.scrollWidth));
                    var h = Math.ceil(Math.max(r.bottom + 2, document.body.scrollHeight));
                    return w + ',' + h;
                })()
                """.trimIndent(),
            ).trim().trim('"')
            val parts = dimsRaw.split(',')
            val cssW = parts.getOrNull(0)?.trim()?.toDoubleOrNull()?.let { ceil(it).toInt() }?.coerceIn(16, 720) ?: 100
            val cssH = parts.getOrNull(1)?.trim()?.toDoubleOrNull()?.let { ceil(it).toInt() }?.coerceIn(16, 48) ?: 24
            val snapshot = client.snapshot(0.0, 0.0, cssW.toDouble(), cssH.toDouble())
            val bitmap = decodeSkiaImageBitmap(snapshot.png) ?: return@withContext null
            DesktopInlineLatexImage(bitmap = bitmap, widthDp = cssW, heightDp = cssH)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}
