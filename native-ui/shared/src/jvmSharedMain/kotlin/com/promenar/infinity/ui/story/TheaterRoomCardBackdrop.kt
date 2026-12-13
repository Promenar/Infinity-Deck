package com.promenar.infinity.ui.story

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import com.promenar.infinity.data.story.orchestration.StoryRoomBackdropItem
import com.promenar.infinity.ui.theme.InfinityObsidianDialogChip
import com.promenar.infinity.ui.theme.InfinityObsidianSolidContainer
import com.promenar.infinity.ui.theme.InfinityPureBlack
import com.promenar.infinity.ui.theme.InfinityPureWhite
import java.io.File
import kotlin.math.roundToInt

internal const val THEATER_HUB_AVATAR_MAX_SLOTS = 6
internal const val THEATER_HUB_COLLAGE_SLANT_RATIO = 0.24f

@Immutable
internal data class TheaterAvatarColumnLayout(
    val isSingle: Boolean,
    val visibleCount: Int,
    val overflowCount: Int,
    val rowCount: Int,
)

internal fun computeAvatarColumnLayout(
    totalCount: Int,
    maxSlots: Int = THEATER_HUB_AVATAR_MAX_SLOTS,
): TheaterAvatarColumnLayout {
    val safeTotal = totalCount.coerceAtLeast(0)
    val safeMax = maxSlots.coerceAtLeast(2)
    if (safeTotal <= 1) {
        return TheaterAvatarColumnLayout(
            isSingle = true,
            visibleCount = safeTotal,
            overflowCount = 0,
            rowCount = if (safeTotal == 0) 0 else 1,
        )
    }
    val hasOverflow = safeTotal > safeMax
    val visible = if (hasOverflow) safeMax - 1 else safeTotal
    val overflow = safeTotal - visible
    val slotCount = visible + if (hasOverflow) 1 else 0
    return TheaterAvatarColumnLayout(
        isSingle = false,
        visibleCount = visible,
        overflowCount = overflow,
        rowCount = (slotCount + 1) / 2,
    )
}

@Immutable
internal data class SlantedCollageSlice(
    val index: Int,
    val topLeft: Float,
    val topRight: Float,
    val bottomRight: Float,
    val bottomLeft: Float,
    val boxLeft: Float,
    val boxWidth: Float,
)

/**
 * 计算电影式斜角平行四边形拼图的精确局部几何：
 * 每个切片持有独立水平包围盒（boxLeft..boxLeft+boxWidth），确保每张立绘在各自平行四边形槽内居中偏上裁切而不切脸。
 */
internal fun computeSlantedCollageSlices(
    widthPx: Float,
    heightPx: Float,
    count: Int,
    slantRatio: Float = THEATER_HUB_COLLAGE_SLANT_RATIO,
): List<SlantedCollageSlice> {
    if (widthPx <= 0f || heightPx <= 0f || count <= 0) return emptyList()
    val halfSlant = heightPx * slantRatio * 0.5f
    return List(count) { index ->
        val startX = widthPx * index / count.toFloat()
        val endX = widthPx * (index + 1) / count.toFloat()
        val topLeft = (startX + halfSlant).coerceIn(0f, widthPx)
        val bottomLeft = (startX - halfSlant).coerceIn(0f, widthPx)
        val topRight = if (index == count - 1) widthPx else (endX + halfSlant + 1f).coerceIn(0f, widthPx)
        val bottomRight = if (index == count - 1) widthPx else (endX - halfSlant + 1f).coerceIn(0f, widthPx)
        val boxLeft = minOf(topLeft, bottomLeft)
        val boxRight = maxOf(topRight, bottomRight)
        SlantedCollageSlice(
            index = index,
            topLeft = topLeft,
            topRight = topRight,
            bottomRight = bottomRight,
            bottomLeft = bottomLeft,
            boxLeft = boxLeft,
            boxWidth = (boxRight - boxLeft).coerceAtLeast(1f),
        )
    }
}

/**
 * 剧场大厅房间卡左侧固定宽度（48dp）头像列：
 * - 1 人：单颗 40dp 头像居中；
 * - 2+ 人：2 列×最多 3 行（22dp 头像，4dp 间距），超过 6 人时末槽显示等宽数字 +N；
 * - 无论人数多少，槽位宽度永远严格 48dp，锁定右侧标题左缘零偏移。
 */
@Composable
internal fun TheaterFixedWidthAvatarColumn(
    items: List<TheaterAvatarSpec>,
    ringColor: Color,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val layout = remember(items.size) { computeAvatarColumnLayout(items.size) }

    Box(
        modifier = modifier.width(48.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (layout.isSingle) {
            val single = items.firstOrNull()
            if (single != null) {
                TheaterActorAvatar(
                    name = single.name,
                    avatarPath = single.avatarPath,
                    avatarColor = single.avatarColor,
                    seed = single.seed,
                    isGm = single.isGm,
                    size = 40.dp,
                    cutoutRingColor = ringColor,
                )
            }
        } else {
            val visibleActors = items.take(layout.visibleCount)
            val slots: List<TheaterAvatarSpec?> = visibleActors +
                if (layout.overflowCount > 0) listOf(null) else emptyList()
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.Start,
                modifier = Modifier.fillMaxWidth(),
            ) {
                slots.chunked(2).forEach { rowSlots ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowSlots.forEach { actor ->
                            if (actor != null) {
                                TheaterActorAvatar(
                                    name = actor.name,
                                    avatarPath = actor.avatarPath,
                                    avatarColor = actor.avatarColor,
                                    seed = actor.seed,
                                    isGm = actor.isGm,
                                    size = 22.dp,
                                    cutoutRingColor = ringColor,
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isDark) InfinityObsidianDialogChip else scheme.surfaceContainerHigh,
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isDark) InfinityPureWhite.copy(alpha = 0.20f) else scheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "+${layout.overflowCount}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 剧场大厅房间列表项电影级卡片映影底图：
 * - 0 图：纯净卡片基底 + 极柔主题微光；
 * - 1 图：右侧 70% 单幅电影映影 + 偏上人脸取景 + 左缘柔雾羽化；
 * - 2–4 图：右侧 72% 斜角平行四边形电影拼图 + 暗/亮发丝斜缝 + 左缘顺斜角羽化 + 全卡阅读护航遮罩。
 */
@Composable
internal fun TheaterRoomCinemaBackdrop(
    media: List<StoryRoomBackdropItem>,
    accentFallback: Color,
    isDark: Boolean,
    cardBase: Color,
    modifier: Modifier = Modifier,
) {
    val shown = remember(media) { media.take(4) }
    val upperFaceAlignment = remember { BiasAlignment(horizontalBias = 0f, verticalBias = -0.58f) }
    val platformContext = LocalPlatformContext.current
    val density = LocalDensity.current

    Box(modifier = modifier.background(cardBase)) {
        if (shown.isEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentFallback.copy(alpha = if (isDark) 0.14f else 0.08f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.35f),
                        radius = size.maxDimension * 0.60f,
                    ),
                )
            }
            return@Box
        }

        if (shown.size == 1) {
            val item = shown.first()
            val itemAccent = theaterActorAccent(item.label.ifBlank { item.path }, item.accentColor, isGm = false)
            val request = remember(item.path, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(File(item.path))
                    .size(Size(512, 360))
                    .crossfade(false)
                    .build()
            }
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.70f)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                lerp(cardBase, itemAccent, if (isDark) 0.34f else 0.18f),
                                cardBase,
                            ),
                        ),
                    ),
            ) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = if (item.isPortrait) upperFaceAlignment else Alignment.Center,
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to cardBase,
                            0.28f to cardBase.copy(alpha = if (isDark) 0.78f else 0.84f),
                            0.62f to cardBase.copy(alpha = if (isDark) 0.24f else 0.36f),
                            1.00f to Color.Transparent,
                        ),
                    )
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.72f),
            ) {
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                val slices = remember(widthPx, heightPx, shown.size) {
                    computeSlantedCollageSlices(widthPx, heightPx, shown.size, THEATER_HUB_COLLAGE_SLANT_RATIO)
                }

                slices.forEachIndexed { idx, slice ->
                    val item = shown[idx]
                    val itemAccent = theaterActorAccent(item.label.ifBlank { item.path }, item.accentColor, isGm = false)
                    val request = remember(item.path, platformContext) {
                        ImageRequest.Builder(platformContext)
                            .data(File(item.path))
                            .size(Size(360, 360))
                            .crossfade(false)
                            .build()
                    }
                    val localShape = remember(slice) {
                        GenericShape { size, _ ->
                            val w = size.width
                            val h = size.height
                            val tl = (slice.topLeft - slice.boxLeft).coerceIn(0f, w)
                            val tr = (slice.topRight - slice.boxLeft).coerceIn(0f, w)
                            val br = (slice.bottomRight - slice.boxLeft).coerceIn(0f, w)
                            val bl = (slice.bottomLeft - slice.boxLeft).coerceIn(0f, w)
                            moveTo(tl, 0f)
                            lineTo(tr, 0f)
                            lineTo(br, h)
                            lineTo(bl, h)
                            close()
                        }
                    }
                    val sliceWidthDp = with(density) { slice.boxWidth.toDp() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(slice.boxLeft.roundToInt(), 0) }
                            .width(sliceWidthDp)
                            .fillMaxHeight()
                            .clip(localShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        lerp(cardBase, itemAccent, if (isDark) 0.38f else 0.20f),
                                        cardBase,
                                    ),
                                ),
                            ),
                    ) {
                        AsyncImage(
                            model = request,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alignment = if (item.isPortrait) upperFaceAlignment else Alignment.Center,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // 斜角平行四边形分割发丝线 + 左缘柔雾羽化
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val halfSlant = h * THEATER_HUB_COLLAGE_SLANT_RATIO * 0.5f
                    val seamCore = if (isDark) InfinityObsidianSolidContainer.copy(alpha = 0.88f) else cardBase.copy(alpha = 0.94f)
                    val seamHighlight = if (isDark) InfinityPureWhite.copy(alpha = 0.18f) else InfinityPureBlack.copy(alpha = 0.08f)
                    for (i in 1 until shown.size) {
                        val boundaryX = w * i / shown.size.toFloat()
                        val top = Offset(boundaryX + halfSlant, 0f)
                        val bottom = Offset(boundaryX - halfSlant, h)
                        drawLine(
                            color = seamCore,
                            start = top,
                            end = bottom,
                            strokeWidth = 2.0.dp.toPx(),
                        )
                        drawLine(
                            color = seamHighlight,
                            start = Offset(top.x + 1.0.dp.toPx(), 0f),
                            end = Offset(bottom.x + 1.0.dp.toPx(), h),
                            strokeWidth = 0.6.dp.toPx(),
                        )
                    }
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to cardBase,
                            0.18f to cardBase.copy(alpha = if (isDark) 0.78f else 0.84f),
                            0.42f to cardBase.copy(alpha = if (isDark) 0.24f else 0.34f),
                            0.64f to Color.Transparent,
                        ),
                    )
                }
            }
        }

        // 全卡左深右透阅读护航渐变 + 上下压边，保障深浅双主题下文字、徽章与时间戳对比度稳定
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.horizontalGradient(
                    0.00f to cardBase.copy(alpha = 0.98f),
                    0.38f to cardBase.copy(alpha = if (isDark) 0.90f else 0.92f),
                    0.60f to cardBase.copy(alpha = if (isDark) 0.62f else 0.70f),
                    0.82f to cardBase.copy(alpha = if (isDark) 0.28f else 0.38f),
                    1.00f to cardBase.copy(alpha = if (isDark) 0.18f else 0.28f),
                ),
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0.00f to cardBase.copy(alpha = if (isDark) 0.20f else 0.24f),
                    0.45f to Color.Transparent,
                    1.00f to cardBase.copy(alpha = if (isDark) 0.52f else 0.60f),
                ),
            )
        }
    }
}
