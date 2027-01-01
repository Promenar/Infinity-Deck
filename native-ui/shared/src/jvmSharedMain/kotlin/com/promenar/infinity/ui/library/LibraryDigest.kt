package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.theme.InfinityPureWhite
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import kotlin.math.ceil
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.domain.library.LibraryDocumentSummary
import com.promenar.infinity.resources.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityIceBlueSeed
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** 末端多排一张首页。回绕只滑一页，停稳后对齐；页码变动只在速览内消费。 */
@Composable
internal fun LibraryDigest(
    documents: List<LibraryDocumentSummary>,
    wide: Boolean,
    phone: Boolean,
    now: Long,
    preview: @Composable (String) -> String?,
    open: (String) -> Unit,
) {
    val docs = documents.take(3)
    if (docs.isEmpty()) return
    val count = docs.size
    val pager = rememberPagerState { if (count == 1) 1 else count + 1 }
    val scope = rememberCoroutineScope()
    val motion = rememberAnimationsEnabled()
    val shape = RoundedCornerShape(18.dp)
    val colors = MaterialTheme.colorScheme
    val compact = LocalDensity.current.fontScale > 1.12f && !wide
    val first = docs.first()
    val inspectionMode = LocalInspectionMode.current
    val graphicsContext = if (!inspectionMode) LocalGraphicsContext.current else null
    // 整个速览卡片组共用同一份 2-entry 硬件层缓存（收起/展开两态各一），退出组合时主动释放防显存泄漏。
    val sharedPaperCache = remember(graphicsContext) { graphicsContext?.let(::LibraryPaperLayerCache) }
    if (sharedPaperCache != null) {
        DisposableEffect(sharedPaperCache) {
            onDispose { sharedPaperCache.releaseAll() }
        }
    }
    // 手势交给惯性滚动时，settledPage 会先变成目标页。等实际偏移归零再做同画面对齐。
    LaunchedEffect(pager, count, first.documentId) {
        snapshotFlow {
            pager.currentPage == count && !pager.isScrollInProgress &&
                kotlin.math.abs(pager.currentPageOffsetFraction) < .001f
        }.collect { aligned -> if (aligned) pager.scrollToPage(0) }
    }
    // 仅对当前活跃页订阅预览摘要，已加载摘要缓存供滑出与回绕复用，避免首帧并发订阅多条文档流。
    val activeIndex by remember(pager, count) { derivedStateOf { pager.currentPage % count } }
    val activeDoc = docs[activeIndex]
    val activePreview = key(activeDoc.documentId) { preview(activeDoc.documentId) }
    val cachedPreviews = remember { mutableStateMapOf<String, String>() }
    SideEffect {
        val snippet = activePreview?.takeIf(String::isNotBlank)
        if (snippet != null && cachedPreviews[activeDoc.documentId] != snippet) {
            cachedPreviews[activeDoc.documentId] = snippet
        }
        if (cachedPreviews.size > count) {
            val validIds = docs.mapTo(HashSet(count)) { it.documentId }
            cachedPreviews.keys.retainAll(validIds)
        }
    }
    Box(Modifier.fillMaxWidth().clip(shape)) {
        HorizontalPager(pager, Modifier.fillMaxWidth().testTag("library-digest")) { page ->
            val doc = docs[page % count]
            val info = stringResource(Res.string.library_dashboard_page, page % count + 1, count)
            val content = if (doc.documentId == activeDoc.documentId) {
                activePreview ?: cachedPreviews[doc.documentId]
            } else {
                cachedPreviews[doc.documentId]
            }
            val age = formatLibraryRelativeMinuteTime(doc.addedAt, now)
            val type = doc.name.substringAfterLast('.', "").uppercase().takeIf { it.length in 1..8 }
            val meta = listOfNotNull(type, doc.folderPath.takeUnless { compact || phone }, age)
            Box(
                Modifier.fillMaxWidth().clip(shape)
                    .background(Brush.horizontalGradient(listOf(
                        lerp(colors.surfaceContainerLowest, colors.primary, .058f),
                        lerp(colors.surfaceContainerLowest, InfinityIceBlueSeed, .14f),
                    )))
                    .semantics { stateDescription = info }
                    .clickable(role = Role.Button) { open(doc.documentId) },
            ) {
                LibraryPaper(
                    modifier = Modifier.matchParentSize().padding(start = if (wide) 198.dp else 122.dp),
                    sharedCache = sharedPaperCache,
                )
                Column(
                    Modifier.fillMaxWidth(if (wide) .66f else .70f)
                        .padding(horizontal = if (wide) 22.dp else 17.dp, vertical = if (wide) 16.dp else 13.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.BookmarkBorder, null, Modifier.size(16.dp), tint = colors.primary)
                        LibraryLine(stringResource(Res.string.library_dashboard_preview), sp = 13, color = colors.primary, weight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(if (wide) 10.dp else 8.dp))
                    LibraryLine(
                        doc.name.substringBeforeLast(".").ifBlank { doc.name }, Modifier.fillMaxWidth(),
                        if (wide) 22 else if (compact) 17 else 19, FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(7.dp))
                    Text(
                        content?.takeIf(String::isNotBlank) ?: listOf(doc.folderPath, formatLibraryFileSize(doc.sizeBytes)).joinToString("  ·  "),
                        minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    LibraryLine(meta.joinToString("   ·   "), Modifier.fillMaxWidth(), 12, color = colors.onSurfaceVariant)
                }
            }
        }
        if (count > 1) {
            Row(
                Modifier.align(Alignment.BottomEnd).padding(end = 11.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    Modifier.clip(CircleShape).background(colors.surfaceContainerLowest.copy(.88f))
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeat(count) { index ->
                        val active = activeIndex == index
                        val width by animateDpAsState(if (active) 16.dp else 5.dp, tween(if (motion) 165 else 0))
                        Box(Modifier.size(width, 5.dp).clip(CircleShape).background(colors.onSurface.copy(if (active) 1f else .47f)))
                    }
                }
                InfinityIconButton(
                    Icons.Rounded.ChevronRight, stringResource(Res.string.library_dashboard_next),
                    onClick = {
                        if (!pager.isScrollInProgress) scope.launch {
                            val target = (pager.currentPage + 1).coerceAtMost(count)
                            if (motion) pager.animateScrollToPage(target) else pager.scrollToPage(target)
                        }
                    },
                    modifier = Modifier.background(colors.surfaceContainerLowest.copy(.86f), CircleShape),
                    variant = InfinityIconButtonVariant.Surface, size = InfinityIconButtonSize.Compact,
                )
            }
        }
    }
}

private data class LibraryPaperCacheKey(
    val wPx: Int,
    val hPx: Int,
    val inkArgb: Int,
    val baseArgb: Int,
    val density: Float,
    val layoutDirection: LayoutDirection,
)

/**
 * 2-entry 硬件层 LRU 缓存：直接经 [GraphicsContext.createGraphicsLayer] 持有稳态收起/展开两态离屏图层，
 * 在淘汰与组合退出时主动调用 [GraphicsContext.releaseGraphicsLayer] 避免 GPU FBO 显存泄漏。
 */
private class LibraryPaperLayerCache(
    private val graphicsContext: GraphicsContext,
) {
    private val entries = LinkedHashMap<LibraryPaperCacheKey, GraphicsLayer>(4, 0.75f, true)

    fun getOrRecord(
        key: LibraryPaperCacheKey,
        totalWPx: Int,
        hPx: Int,
        leftBleedPx: Int,
        density: Density,
        layoutDirection: LayoutDirection,
        drawContent: DrawScope.() -> Unit,
    ): GraphicsLayer {
        val existing = entries[key]
        if (existing != null && !existing.isReleased) {
            return existing
        }
        if (existing != null) {
            entries.remove(key)
        }
        while (entries.size >= MAX_ENTRIES) {
            val eldestKey = entries.keys.firstOrNull() ?: break
            entries.remove(eldestKey)?.let(::releaseSafe)
        }
        val layer = graphicsContext.createGraphicsLayer()
        try {
            layer.compositingStrategy = LayerCompositingStrategy.Offscreen
            layer.topLeft = IntOffset(-leftBleedPx, 0)
            layer.record(
                density = density,
                layoutDirection = layoutDirection,
                size = IntSize(totalWPx, hPx),
            ) {
                translate(left = leftBleedPx.toFloat(), top = 0f) {
                    drawContent()
                }
            }
        } catch (error: Throwable) {
            releaseSafe(layer)
            throw error
        }
        entries[key] = layer
        return layer
    }

    fun releaseAll() {
        val snapshot = entries.values.toList()
        entries.clear()
        snapshot.forEach(::releaseSafe)
    }

    private fun releaseSafe(layer: GraphicsLayer) {
        if (!layer.isReleased) {
            runCatching { graphicsContext.releaseGraphicsLayer(layer) }
        }
    }

    companion object {
        private const val MAX_ENTRIES = 2
    }
}

/** 预分配 54 条矢量路径（15 层填充 + 39 条细弧）与画刷/描边槽；过渡期每帧仅 reset 重写坐标后直接硬件矢量绘制。 */
private class LibraryPaperScratch {
    private val layerPaths: Array<Path> = Array(15) { Path() }
    private val layerBrushes: Array<Brush?> = arrayOfNulls(15)
    private val linePaths: Array<Path> = Array(39) { Path() }

    private var builtW = Float.NaN
    private var builtH = Float.NaN
    private var builtInkArgb = 0
    private var builtBaseArgb = 0
    private var strokeDensity = Float.NaN
    private var edgeStroke = Stroke(1f)
    private var threadStroke = Stroke(1f)

    fun updateIfNeeded(w: Float, h: Float, ink: Color, base: Color, density: Density) {
        val d = density.density
        if (strokeDensity != d) {
            edgeStroke = Stroke(with(density) { .64.dp.toPx() })
            threadStroke = Stroke(with(density) { .43.dp.toPx() })
            strokeDensity = d
        }
        val inkArgb = ink.toArgb()
        val baseArgb = base.toArgb()
        val geomChanged = builtW != w || builtH != h
        val colorChanged = builtInkArgb != inkArgb || builtBaseArgb != baseArgb
        if (!geomChanged && !colorChanged) return

        if (geomChanged) {
            for (i in 0..14) {
                val t = i / 14f
                layerPaths[i].apply {
                    reset()
                    moveTo(-.04f * w, h * (1.04f + .32f * t))
                    cubicTo(
                        w * (.42f + .1f * t), h * (1.04f - .55f * t),
                        w * (.82f - .13f * t), h * (-.18f + 1.48f * t),
                        w * 1.13f, h * (-.32f + .71f * t),
                    )
                    lineTo(w * 1.13f, h * 1.44f)
                    close()
                }
            }
            for (i in 0..38) {
                val t = i / 38f
                linePaths[i].apply {
                    reset()
                    moveTo(w * .11f, h * (1.03f + t * .20f))
                    cubicTo(
                        w * .61f, h * (1.04f - .7f * t),
                        w * .75f, h * (.44f + t),
                        1.05f * w, -.19f * h + .59f * h * t,
                    )
                }
            }
        }
        val start = Offset(w * .24f, h)
        val end = Offset(w, h * .22f)
        for (i in 0..14) {
            val color = lerp(base, ink, .18f + .046f * i)
            layerBrushes[i] = Brush.linearGradient(
                listOf(lerp(color, base, .83f), color, lerp(color, base, .39f), color),
                start,
                end,
            )
        }
        builtW = w
        builtH = h
        builtInkArgb = inkArgb
        builtBaseArgb = baseArgb
    }

    fun drawVector(scope: DrawScope) {
        for (i in 0..14) {
            val path = layerPaths[i]
            val brush = layerBrushes[i] ?: continue
            scope.drawPath(path, brush)
            scope.drawPath(path, EDGE_STROKE_COLOR, style = edgeStroke)
        }
        for (i in 0..38) {
            scope.drawPath(linePaths[i], THREAD_STROKE_COLOR, style = threadStroke)
        }
    }

    companion object {
        private val EDGE_STROKE_COLOR = InfinityPureWhite.copy(.56f)
        private val THREAD_STROKE_COLOR = InfinityPureWhite.copy(.51f)
    }
}

/**
 * 沿用澄境原稿的十五层纸面与三十九条弧线（严禁水平拉伸）：
 * - 分栏过渡期跳过每帧多 MB 离屏 FBO 分配销毁，复用 54 条预分配路径直接硬件矢量绘制并显式对齐裁切边界；
 * - 稳态通过 [LibraryPaperLayerCache] 命中 2-entry 硬件离屏层，零矢量重绘且主题/明暗切换自动隔离。
 */
@Composable
private fun LibraryPaper(
    modifier: Modifier,
    sharedCache: LibraryPaperLayerCache? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (MaterialTheme.infinityDomainColors.isDark) InfinityIceBlueSeed else colors.primary
    val base = colors.surfaceContainerLowest
    val inspectionMode = LocalInspectionMode.current
    val isTransitioning = LocalPaneTransitioning.current
    val ownCache = if (sharedCache == null && !inspectionMode) {
        val graphicsContext = LocalGraphicsContext.current
        remember(graphicsContext) { LibraryPaperLayerCache(graphicsContext) }.also { cache ->
            DisposableEffect(cache) {
                onDispose { cache.releaseAll() }
            }
        }
    } else {
        null
    }
    val layerCache = sharedCache ?: ownCache
    val scratch = remember { LibraryPaperScratch() }
    val transitioningState = rememberUpdatedState(isTransitioning)
    val inkState = rememberUpdatedState(ink)
    val baseState = rememberUpdatedState(base)

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
            val currentInk = inkState.value
            val currentBase = baseState.value
            val wPx = ceil(w).toInt().coerceAtLeast(1)
            val hPx = ceil(h).toInt().coerceAtLeast(1)
            val leftBleedPx = ceil(w * 0.05f + 2.dp.toPx()).toInt().coerceAtLeast(0)
            val totalWPx = (wPx + leftBleedPx).coerceAtMost(4096)
            val clipRight = (totalWPx - leftBleedPx).toFloat()

            if (!inspectionMode && !transitioningState.value && layerCache != null && wPx <= 4096 && hPx <= 4096) {
                val cacheKey = LibraryPaperCacheKey(
                    wPx = wPx,
                    hPx = hPx,
                    inkArgb = currentInk.toArgb(),
                    baseArgb = currentBase.toArgb(),
                    density = density,
                    layoutDirection = layoutDirection,
                )
                val staticLayer = layerCache.getOrRecord(
                    key = cacheKey,
                    totalWPx = totalWPx,
                    hPx = hPx,
                    leftBleedPx = leftBleedPx,
                    density = this,
                    layoutDirection = layoutDirection,
                ) {
                    scratch.updateIfNeeded(w, h, currentInk, currentBase, this)
                    scratch.drawVector(this)
                }
                drawLayer(staticLayer)
            } else {
                scratch.updateIfNeeded(w, h, currentInk, currentBase, this)
                clipRect(
                    left = -leftBleedPx.toFloat(),
                    top = 0f,
                    right = clipRight,
                    bottom = hPx.toFloat(),
                ) {
                    scratch.drawVector(this)
                }
            }
        }
}
