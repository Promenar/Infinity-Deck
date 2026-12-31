package com.promenar.infinity.ui.library

import com.promenar.infinity.ui.theme.InfinityPureWhite
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import kotlin.math.ceil
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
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
    // 手势交给惯性滚动时，settledPage 会先变成目标页。等实际偏移归零再做同画面对齐。
    LaunchedEffect(pager, count, first.documentId) {
        snapshotFlow {
            pager.currentPage == count && !pager.isScrollInProgress &&
                kotlin.math.abs(pager.currentPageOffsetFraction) < .001f
        }.collect { aligned -> if (aligned) pager.scrollToPage(0) }
    }
    // 首尾是同一份文档，复用首段订阅，避免回绕重新查询时闪回文件属性。
    val firstText = key(first) { preview(first.documentId) }
    Box(Modifier.fillMaxWidth().clip(shape)) {
        HorizontalPager(pager, Modifier.fillMaxWidth().testTag("library-digest")) { page ->
            val doc = docs[page % count]
            val info = stringResource(Res.string.library_dashboard_page, page % count + 1, count)
            val content = if (doc.documentId == first.documentId) firstText else key(doc) { preview(doc.documentId) }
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
                LibraryPaper(Modifier.matchParentSize().padding(start = if (wide) 198.dp else 122.dp))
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
                        val active = pager.currentPage % count == index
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

/** 沿用澄境原稿的十五层纸面与三十九条弧线；生产态以硬件 GraphicsLayer 离屏录制一次，后续帧单次贴图零矢量重绘。 */
@Composable
private fun LibraryPaper(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val ink = if (MaterialTheme.infinityDomainColors.isDark) InfinityIceBlueSeed else colors.primary
    val base = colors.surfaceContainerLowest
    val inspectionMode = LocalInspectionMode.current
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            return@drawWithCache onDrawBehind {}
        }
        val layers = (0..14).map { i ->
            val t = i / 14f
            val path = Path().apply {
                moveTo(-.04f * w, h * (1.04f + .32f * t))
                cubicTo(
                    w * (.42f + .1f * t), h * (1.04f - .55f * t), w * (.82f - .13f * t),
                    h * (-.18f + 1.48f * t), w * 1.13f, h * (-.32f + .71f * t),
                )
                lineTo(w * 1.13f, h * 1.44f)
                close()
            }
            val color = lerp(base, ink, .18f + .046f * i)
            path to Brush.linearGradient(
                listOf(lerp(color, base, .83f), color, lerp(color, base, .39f), color),
                Offset(w * .24f, h), Offset(w, h * .22f),
            )
        }
        val lines = List(39) { i ->
            val t = i / 38f
            Path().apply {
                moveTo(w * .11f, h * (1.03f + t * .20f))
                cubicTo(w * .61f, h * (1.04f - .7f * t), w * .75f, h * (.44f + t), 1.05f * w, -.19f * h + .59f * h * t)
            }
        }
        val edge = Stroke(.64.dp.toPx())
        val thread = Stroke(.43.dp.toPx())
        val drawVector: DrawScope.() -> Unit = {
            layers.forEach { (path, brush) ->
                drawPath(path, brush)
                drawPath(path, InfinityPureWhite.copy(.56f), style = edge)
            }
            lines.forEach { drawPath(it, InfinityPureWhite.copy(.51f), style = thread) }
        }
        val wPx = ceil(w).toInt().coerceAtLeast(1)
        val hPx = ceil(h).toInt().coerceAtLeast(1)
        if (!inspectionMode && wPx <= 4096 && hPx <= 4096) {
            val leftBleedPx = ceil(w * 0.05f + 2.dp.toPx()).toInt().coerceAtLeast(0)
            val totalWPx = (wPx + leftBleedPx).coerceAtMost(4096)
            val staticLayer = obtainGraphicsLayer().apply {
                compositingStrategy = LayerCompositingStrategy.Offscreen
                topLeft = IntOffset(-leftBleedPx, 0)
                record(density = this@drawWithCache, layoutDirection = layoutDirection, size = IntSize(totalWPx, hPx)) {
                    translate(left = leftBleedPx.toFloat(), top = 0f) {
                        drawVector()
                    }
                }
            }
            onDrawBehind { drawLayer(staticLayer) }
        } else {
            onDrawBehind { drawVector() }
        }
    })
}
