package com.promenar.infinity.ui.story

import com.promenar.infinity.ui.theme.InfinityPureBlack
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShortText
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.promenar.infinity.data.story.catalog.StoryPortraitAsset
import com.promenar.infinity.data.story.catalog.StorySceneScrimLevel
import androidx.compose.ui.layout.layout
import coil3.size.Size as CoilSize
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.theater_hud_cycle
import com.promenar.infinity.resources.theater_hud_open
import com.promenar.infinity.resources.theater_hud_scene
import com.promenar.infinity.resources.theater_hud_zoom
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlin.math.*
import org.jetbrains.compose.resources.stringResource

// 独立仪表仍位于阅读列，立绘转入上方时改为共用同一片场景。
internal data class TheaterHeaderLayout(val height: Int, val meter: Int) {
    fun reserved(fraction: Float, sceneHeight: Float = height.toFloat(), meterHeight: Float = meter.toFloat()): Float =
        meterHeight + (sceneHeight - meterHeight) * fraction
}

internal fun theaterHeaderLayout(visible: Boolean, readings: Boolean, fontScale: Float): TheaterHeaderLayout {
    val extra = (64 * (fontScale - 1f).coerceIn(0f, 1f)).roundToInt()
    val meter = if (readings) 64 else 0
    val height = if (visible) (if (readings) 112 else 92) + extra else meter
    return TheaterHeaderLayout(height, meter)
}

@Composable
private fun InstrumentRow(
    all: List<TheaterHudMetric>,
    compact: Boolean = false,
    modifier: Modifier,
    open: () -> Unit,
) {
    if (all.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val animated = rememberAnimationsEnabled()
    val isLarge = LocalDensity.current.fontScale > 1.16f
    Row(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(Res.string.theater_hud_open),
                onClick = open,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        all.forEachIndexed { i, value ->
            if (i > 0)
                VerticalDivider(Modifier.height(25.dp), color = colors.outlineVariant.copy(.54f))
            val tint =
                when (i) {
                    0 -> colors.primary
                    1 -> colors.tertiary
                    else -> colors.secondary
                }
            key(value.id) {
                val amt by
                    animateFloatAsState(
                        value.ratio ?: 0f,
                        animationSpec = tween(if (animated) 420 else 0),
                        label = value.label,
                    )
                val dial = @Composable {
                    if (value.ratio != null) {
                        Canvas(Modifier.size(if (compact) 18.dp else if (isLarge) 19.dp else 27.dp)) {
                            val center = size.center
                            val r = size.minDimension * .475f
                            val start = 127f
                            val sweep = 286f
                            for (t in 0..30) {
                                val a = (start + t * sweep / 30) * PI / 180
                                val v = Offset(cos(a).toFloat(), sin(a).toFloat())
                                val long = t % 5 == 0
                                val strength = (amt * 31 - t).coerceIn(0f, 1f)
                                drawLine(
                                    tint.copy(.16f + .82f * strength),
                                    center + v * r * (if (long) .65f else .75f),
                                    center + v * r,
                                    if (long) 1.44.dp.toPx() else .98.dp.toPx(),
                                    StrokeCap.Round,
                                )
                            }
                            val theta = (start + amt * sweep) * PI / 180
                            val tip =
                                center +
                                    Offset(cos(theta).toFloat(), sin(theta).toFloat()) * r * .53f
                            drawLine(tint, center, tip, 1.2.dp.toPx(), StrokeCap.Round)
                            drawCircle(tint, r * .124f, center)
                            drawArc(
                                tint.copy(.26f),
                                start,
                                sweep,
                                false,
                                topLeft = center - Offset(r, r) * .60f,
                                size = Size(r * 1.2f, r * 1.2f),
                                style = Stroke(.6.dp.toPx()),
                            )
                        }
                    } else
                        Icon(
                            if (value.type == "number") Icons.Rounded.Numbers
                            else Icons.AutoMirrored.Rounded.ShortText,
                            null,
                            modifier = Modifier.size(if (compact) 15.dp else 19.dp),
                            tint = tint,
                        )
                }
                val label = @Composable {
                    Text(
                        value.displayName(all),
                        color = colors.onSurfaceVariant,
                        fontSize = if (isLarge) 10.sp else 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val figure = @Composable {
                    Text(
                        value.text,
                        color = colors.onSurface,
                        fontSize = if (isLarge) 13.sp else if (compact) 15.sp else 17.sp,
                        lineHeight = if (compact) 19.sp else 21.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (compact) {
                    Column(
                        Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            dial()
                            figure()
                        }
                        label()
                    }
                } else {
                    Row(
                        Modifier.weight(1f).fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        dial()
                        Spacer(Modifier.width(if (isLarge) 4.dp else 7.dp))
                        Column(Modifier.widthIn(max = if (isLarge) 62.dp else 74.dp)) {
                            label()
                            figure()
                        }
                    }
                }
            }
        }
        if (!compact) Icon(
            Icons.Rounded.ChevronRight,
            null,
            modifier = Modifier.size(16.dp),
            tint = colors.onSurfaceVariant,
        )
    }
}

// 以原图绘制矩形为边界，在肩部和下摆的截断处连续羽化。绘制结果可由图层缓存复用。
internal fun Modifier.stagePortraitEdge(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val sides =
            Brush.horizontalGradient(
                0f to Color.Transparent,
                .055f to InfinityPureBlack.copy(.30f),
                .165f to InfinityPureBlack,
                .835f to InfinityPureBlack,
                .945f to InfinityPureBlack.copy(.30f),
                1f to Color.Transparent,
            )
        val base =
            Brush.verticalGradient(
                0f to InfinityPureBlack,
                .73f to InfinityPureBlack,
                .93f to InfinityPureBlack.copy(.44f),
                1f to Color.Transparent,
            )
        onDrawWithContent {
            drawContent()
            drawRect(sides, blendMode = BlendMode.DstIn)
            drawRect(base, blendMode = BlendMode.DstIn)
        }
    }

internal data class FocusPortrait(
    val art: StoryPortraitAsset,
    val name: String,
    val canCycle: Boolean,
    val motion: Boolean,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CastImage(
    actor: FocusPortrait,
    modifier: Modifier,
    compact: Boolean,
    cycle: () -> Unit,
    zoom: () -> Unit,
) {
    val t = if (rememberAnimationsEnabled()) 280 else 0
    val action =
        stringResource(
            if (actor.canCycle) Res.string.theater_hud_cycle else Res.string.theater_hud_zoom
        )
    BoxWithConstraints(
        modifier
            .clipToBounds()
            .combinedClickable(
                interactionSource =
                    remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClickLabel = action,
                onClick = cycle,
                onLongClickLabel = stringResource(Res.string.theater_hud_zoom),
                onLongClick = zoom,
            )
    ) {
        val density = LocalDensity.current
        val width =
            if (compact) minOf(maxWidth, maxHeight * .96f) else minOf(maxWidth, maxHeight * .67f)
        Crossfade(
            actor.copy(motion = true),
            Modifier.fillMaxSize(),
            animationSpec = tween(t),
            label = "发言人",
        ) { next ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                val ratio =
                    if (next.art.width > 0 && next.art.height > 0)
                        (next.art.width.toFloat() / next.art.height).coerceIn(.25f, 4f)
                    else .67f
                val frameHeight = width / ratio
                val wPx = with(density) { width.roundToPx() }.coerceAtLeast(1)
                val hPx = with(density) { frameHeight.roundToPx() }.coerceAtLeast(1)
                val targetSize = remember(wPx, hPx) {
                    CoilSize(wPx.coerceAtMost(2048), hPx.coerceAtMost(2048))
                }
                // 使用有界固定尺寸约束替代 unbounded = true，保持顶端对齐构图一致并让 Coil 按实际像素下采样。
                val frame =
                    Modifier
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                            layout(wPx, minOf(hPx, constraints.maxHeight)) {
                                placeable.place(0, 0)
                            }
                        }
                        .stagePortraitEdge()
                TheaterPortraitMediaSurface(
                    asset = next.art,
                    contentDescription = next.name,
                    playMotion = actor.motion && next.art == actor.art,
                    contentScaleFit = true,
                    modifier = frame,
                    targetSize = targetSize,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FusionStage(
    actor: FocusPortrait?,
    scenePath: String?,
    sceneName: String?,
    scrimLevel: StorySceneScrimLevel,
    wallpaper: Boolean,
    wide: Boolean,
    fold: Float,
    bar: Dp,
    compactHeight: Dp,
    band: Dp,
    readSpan: Dp,
    readStart: Dp,
    top: Dp,
    core: List<TheaterHudMetric>,
    visibility: Float,
    cycle: () -> Unit,
    zoom: () -> Unit,
    open: () -> Unit,
    studio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val paper = c.background
    val light = paper.luminance() > .5f
    val ink = c.onSurface
    val sceneActive = scenePath != null
    val visible = visibility
    val action =
        stringResource(
            if (actor?.canCycle == true) Res.string.theater_hud_cycle
            else Res.string.theater_hud_zoom
        )
    val actionIcon =
        if (actor?.canCycle == true) Icons.Rounded.SwapHoriz else Icons.Rounded.Fullscreen
    val shown = if (wide) fold else 1f
    val motion = rememberAnimationsEnabled()
    val ms = if (motion) 280 else 0
    BoxWithConstraints(modifier.clipToBounds()) {
        val span = maxWidth
        val read = readSpan
        if (actor != null && wide && shown < 1f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1f - shown) * visible }) {
                val margin = if (span > 1010.dp) 20.dp else 2.dp
                CastImage(
                    actor,
                    Modifier.align(Alignment.TopEnd)
                        .padding(top = top + 2.dp, end = margin)
                        .fillMaxHeight()
                        .width((span * .43f + 44.dp).coerceAtLeast(200.dp)),
                    false,
                    cycle,
                    zoom,
                )
                Box(
                    Modifier.fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0f to paper.copy(if (light) .93f else .86f),
                                .34f to paper.copy(.85f),
                                .505f to paper.copy(.94f),
                                .55f to paper.copy(.82f),
                                .645f to paper.copy(.10f),
                                .69f to Color.Transparent,
                            )
                        )
                )
                Box(
                    Modifier.align(Alignment.BottomEnd)
                        .fillMaxWidth(.45f)
                        .height(190.dp)
                        .background(
                            Brush.verticalGradient(listOf(Color.Transparent, paper.copy(.76f)))
                        )
                )
                Row(
                    Modifier.align(Alignment.BottomEnd)
                        .padding(end = 28.dp, bottom = 33.dp)
                        .clip(CircleShape)
                        .background(paper.copy(.88f))
                        .border(.7.dp, c.outlineVariant.copy(.6f), CircleShape)
                        .clickable(onClickLabel = action, onClick = cycle)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(actionIcon, null, tint = c.primary, modifier = Modifier.size(18.dp))
                    Crossfade(actor.name, animationSpec = tween(ms), label = "席位") {
                        Text(
                            it,
                            modifier = Modifier.widthIn(max = span * .28f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = ink,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
        if (sceneActive || wallpaper) {
            // 顶栏和读数共享连续的阅读底色，场景从正文内部才逐渐显露。
            val opacity = if (wide) 1f - (1f - shown) * visible else 1f
            val baseAlpha = when {
                !sceneActive -> 0f
                scrimLevel == StorySceneScrimLevel.IMMERSIVE -> .72f
                scrimLevel == StorySceneScrimLevel.READABLE -> .91f
                else -> .81f
            }
            val start = with(LocalDensity.current) { (top + band + 12.dp).toPx() }
            val depth = with(LocalDensity.current) { 172.dp.toPx() }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(paper.copy(opacity), paper.copy(baseAlpha * opacity)),
                        startY = start,
                        endY = start + depth,
                    )
                )
            )
        }
        val compact = if (actor != null) shown * visible else 0f
        if (actor != null && compact > 0f) {
            val artWidth = minOf(span * .35f, 125.dp)
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(top = top)
                    .fillMaxWidth()
                    .height(compactHeight)
                    .graphicsLayer { alpha = compact }
                    .clipToBounds()
            ) {
                // 只在立绘的实际高度内合成场景。下沿先于正文淡出，不给仪表另铺底色。
                if (scenePath != null) {
                    Box(
                        Modifier.fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithCache {
                                val veil = Brush.horizontalGradient(
                                    0f to paper.copy(.97f), .42f to paper.copy(.93f),
                                    .65f to paper.copy(.8f), 1f to paper.copy(.24f),
                                )
                                val edge = Brush.verticalGradient(
                                    0f to Color.Transparent, .22f to InfinityPureBlack,
                                    .62f to InfinityPureBlack, 1f to Color.Transparent,
                                )
                                onDrawWithContent {
                                    drawContent()
                                    drawRect(veil)
                                    drawRect(edge, blendMode = BlendMode.DstIn)
                                }
                            }
                    ) {
                        StaticPortraitImage(scenePath, null, false, Alignment.CenterEnd, motion, Modifier.fillMaxSize())
                    }
                }
                CastImage(
                    actor,
                    Modifier.align(Alignment.TopEnd).fillMaxHeight().width(artWidth)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithCache {
                            val edge = Brush.verticalGradient(
                                0f to InfinityPureBlack, .76f to InfinityPureBlack, 1f to Color.Transparent
                            )
                            onDrawWithContent {
                                drawContent()
                                drawRect(edge, blendMode = BlendMode.DstIn)
                            }
                        },
                    true, cycle, zoom,
                )
                Column(
                    Modifier.align(Alignment.CenterStart).width(span - artWidth + 4.dp)
                        .padding(start = 9.dp, end = 3.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            Modifier.widthIn(max = (span - artWidth) * if (sceneName == null) .9f else .58f)
                                .clip(CircleShape).background(c.primary.copy(.09f))
                                .clickable(role = Role.Button, onClickLabel = action, onClick = cycle)
                                .heightIn(min = 38.dp).padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Crossfade(actor.name, Modifier.weight(1f, fill = false), animationSpec = tween(ms), label = "人物") {
                                Text(
                                    it, color = ink, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(actionIcon, null, tint = c.primary, modifier = Modifier.size(16.dp))
                        }
                        if (sceneName != null) {
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                                    .clickable(role = Role.Button, onClickLabel = stringResource(Res.string.theater_hud_scene), onClick = studio)
                                    .heightIn(min = 38.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                Text(sceneName, color = c.onSurfaceVariant, fontSize = 12.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (core.isNotEmpty()) {
                        InstrumentRow(
                            core, compact = true, modifier = Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp).padding(vertical = 4.dp), open = open,
                        )
                    }
                }
            }
        }
        if (bar > 0.dp && compact < 1f) {
            val topPadding = top
            val space = read.coerceAtMost(690.dp)
            Box(
                Modifier.align(Alignment.TopStart)
                    .padding(top = topPadding, start = readStart + (read - space) * .5f)
                    .width(space)
                    .height(bar)
                    .graphicsLayer { alpha = 1f - compact }
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    InstrumentRow(core, modifier = Modifier.fillMaxWidth().weight(1f), open = open)
                    HorizontalDivider(color = c.outlineVariant.copy(.45f), thickness = .65.dp)
                }
            }
        }
    }
}

internal fun Modifier.clearFeather(asset: StoryPortraitAsset): Modifier =
    if (!asset.hasAlpha || asset.width <= 0 || asset.height <= 0) this
    else
        graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
            .drawWithCache {
                val width = minOf(size.width, size.height * asset.width / asset.height)
                val height = width * asset.height / asset.width
                val start = (size.width - width) * .5f
                val top = (size.height - height) * .5f
                val sides =
                    Brush.horizontalGradient(
                        0f to Color.Transparent,
                        .11f to InfinityPureBlack,
                        .89f to InfinityPureBlack,
                        1f to Color.Transparent,
                        startX = start,
                        endX = start + width,
                    )
                val bottom =
                    Brush.verticalGradient(
                        0f to InfinityPureBlack,
                        .79f to InfinityPureBlack,
                        1f to Color.Transparent,
                        startY = top,
                        endY = top + height,
                    )
                onDrawWithContent {
                    drawContent()
                    drawRect(sides, blendMode = BlendMode.DstIn)
                    drawRect(bottom, blendMode = BlendMode.DstIn)
                }
            }

@Composable
internal fun ClearScene(
    scene: String?,
    actor: StoryPortraitAsset?,
    name: String?,
    dismiss: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = dismiss,
            )
    ) {
        if (scene != null)
            StaticPortraitImage(scene, null, false, Alignment.Center, false, Modifier.fillMaxSize())
        if (actor != null) {
            TheaterPortraitMediaSurface(
                actor,
                name,
                true,
                contentScaleFit = true,
                modifier = Modifier.fillMaxSize().clearFeather(actor),
            )
        }
        content()
    }
}

@Composable
internal fun Modifier.stageThread(
    author: String?,
    index: Int,
    last: Int,
    before: Dp,
): Modifier {
    val c = MaterialTheme.colorScheme
    val player = author == "PLAYER"
    val accent =
        when {
            player -> c.primary
            author == "GM" -> c.secondary
            else -> c.tertiary
        }
    return drawWithContent {
            val x = 7.dp.toPx()
            val y = (before + 14.dp).toPx()
            val start = if (index == 0) y else 0f
            val bottom = if (index == last) y else size.height
            if (bottom > start)
                drawLine(
                    c.outlineVariant.copy(.86f),
                    Offset(x, start),
                    Offset(x, bottom),
                    1.dp.toPx(),
                )
            drawCircle(c.background, 6.dp.toPx(), Offset(x, y))
            if (author != null) {
                val r = if (index == last) 5.dp.toPx() else 3.8.dp.toPx()
                drawCircle(accent.copy(.20f), r + 2.dp.toPx(), Offset(x, y))
                drawCircle(accent, r, Offset(x, y), style = Stroke(1.35.dp.toPx()))
                if (player || index == last) drawCircle(accent, r * .52f, Offset(x, y))
            }
            drawContent()
        }
        .padding(start = 23.dp)
}

/** 只跨一次消息提交沿用高度，避免复用历史台词或私聊的正文。 */
internal class TheaterTurnSize {
    var runId: String? = null
    var height: Int = 0
    var pendingId: String? = null
}

@Composable
internal fun Modifier.stageTurnArrival(enabled: Boolean, messageId: String?, source: TheaterTurnSize): Modifier {
    if (!enabled || messageId == null) return this
    val from = remember(messageId) { if (source.pendingId == messageId) source.height else 0 }
    if (from <= 0) return this
    val amount = remember(messageId) { Animatable(0f) }
    LaunchedEffect(messageId) {
        if (source.pendingId == messageId) source.pendingId = null
        amount.animateTo(1f, tween(232, easing = FastOutSlowInEasing))
    }
    return clipToBounds().layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        val start = minOf(from, child.height)
        val height = start + ((child.height - start) * amount.value).roundToInt()
        layout(child.width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            child.placeRelative(0, 0)
        }
    }
}

/** 从发言席入场，到首段正文接续，按实际行高逐步展开。 */
@Composable
internal fun Modifier.stageLiveEntry(enabled: Boolean): Modifier {
    if (!enabled) return this
    val amount = remember { Animatable(0f) }
    LaunchedEffect(Unit) { amount.animateTo(1f, tween(214, easing = FastOutSlowInEasing)) }
    return clipToBounds().layout { measurable, constraints ->
        val child = measurable.measure(constraints)
        val height = (child.height * amount.value).roundToInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(child.width, height) { child.placeRelative(0, 0) }
    }.animateContentSize(tween(184, easing = FastOutSlowInEasing))
}
