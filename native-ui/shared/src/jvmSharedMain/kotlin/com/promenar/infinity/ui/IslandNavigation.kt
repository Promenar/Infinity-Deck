package com.promenar.infinity.ui

import com.promenar.infinity.ui.runtime.LocalRuntimeEntry
import com.promenar.infinity.ui.runtime.RuntimeEntry
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.promenar.infinity.platform.*
import com.promenar.infinity.ui.common.*
import com.promenar.infinity.ui.common.motion.*
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import kotlin.math.*
import org.jetbrains.compose.resources.stringResource

// 胶囊轮廓上的光路向内弯折。采样只在控件范围内进行，文字和图标始终在透镜之外绘制。
private const val OPTICS =
    """
uniform shader composable;
uniform float2 extent;
uniform float2 optics;
half4 main(float2 p) {
    float2 h=extent*0.5;
    float r=min(h.x,h.y);
    float2 v=p-h;
    float2 n=v-clamp(v,r-h,h-r);
    float d=length(n);
    float2 normal=n/max(d,0.001);
    float t=clamp(d/r,0.0,1.0);
    float w=smoothstep(0.56,1.0,t);
    float2 q=p-normal*(r*optics.x*w*(0.32+0.68*w));
    float z=r*optics.y;
    float2 a=float2(0.91,0.40)*z;
    float2 b=float2(-0.40,0.91)*z;
    half4 c=composable.eval(q)*0.20;
    c+=(composable.eval(q+a)+composable.eval(q-a)+composable.eval(q+b)+composable.eval(q-b))*0.12;
    c+=(composable.eval(q+(a+b)*0.55)+composable.eval(q-(a+b)*0.55)+composable.eval(q+(a-b)*0.55)+composable.eval(q-(a-b)*0.55))*0.08;
    return c;
}
"""

@Composable
private fun Through(src: BackdropSource?, mod: Modifier) {
    if (src == null || LocalInspectionMode.current) return
    var extent by remember { mutableStateOf(IntSize.Zero) }
    val selfOrigin = remember { mutableStateOf(Offset.Zero) }
    val relativeOrigin = remember(src) {
        derivedStateOf(FrostedRelativeOffsetPolicy) { src.origin - selfOrigin.value }
    }
    val opticsLayer = rememberGraphicsLayer()
    val cache = remember(src, opticsLayer) { FrostedBlurRecordCache() }
    val kernel = remember { createPlatformRuntimeShader(OPTICS) }
    val effect =
        remember(extent, kernel) {
            if (extent.width < 2 || extent.height < 2) null
            else
                kernel?.apply {
                    setFloatUniform("extent", extent.width.toFloat(), extent.height.toFloat())
                    setFloatUniform("optics", .13f, .19f)
                }
        }
    val optics =
        remember(effect, extent) {
            if (effect != null) Modifier.platformRuntimeShaderEffect(effect)
            else Modifier.platformBlurEffect(5.dp)
        }
    Spacer(
        mod.onSizeChanged { extent = it }
            .onGloballyPositioned { selfOrigin.value = it.positionInRoot() }
            .then(optics)
            .drawWithContent {
                val srcVer = src.version
                val rel = relativeOrigin.value
                val recW = size.width.roundToInt()
                val recH = size.height.roundToInt()
                val effectKey = if (effect != null) 1f else 5f
                if (
                    srcVer > 0 &&
                    recW > 0 &&
                    recH > 0 &&
                    cache.needsRecord(
                        sourceVersion = srcVer,
                        width = recW,
                        height = recH,
                        dx = rel.x,
                        dy = rel.y,
                        margin = 0,
                        effectRadiusPx = effectKey,
                    )
                ) {
                    opticsLayer.record(size = IntSize(recW, recH)) {
                        translate(rel.x, rel.y) { drawLayer(src.layer) }
                    }
                    cache.markRecorded(
                        sourceVersion = srcVer,
                        width = recW,
                        height = recH,
                        dx = rel.x,
                        dy = rel.y,
                        margin = 0,
                        effectRadiusPx = effectKey,
                    )
                }
                if (cache.recorded && srcVer > 0) drawLayer(opticsLayer)
                drawContent()
            }
    )
}

private fun Modifier.sheetEdge(
    ink: Color,
    accent: Color,
    dark: Boolean,
    vertical: Boolean,
    focus: Float,
    press: Float,
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val r = min(w, h) / 2
    val d = 1.dp.toPx()
    val white = com.promenar.infinity.ui.theme.InfinityPureWhite
    val spec = white.copy(if (dark) .34f else .95f)
    val rim =
        if (vertical) Brush.horizontalGradient(listOf(spec, accent.copy(.08f), accent.copy(.19f)))
        else Brush.verticalGradient(listOf(spec, accent.copy(.07f), accent.copy(.17f)))
    val caustic = if (vertical) Offset(0f, focus * h) else Offset(focus * w, 0f)
    val fall =
        Brush.radialGradient(
            listOf(
                accent.copy(.065f + .055f * press),
                accent.copy(0f),
            ),
            caustic,
            r * 2.3f,
        )
    val crest =
        Brush.radialGradient(
            listOf(white.copy(if (dark) .57f else 1f), white.copy(0f)),
            caustic,
            r * 1.65f,
        )
    val surface =
        if (vertical)
            Brush.horizontalGradient(listOf(lerp(ink, white, if (dark) .035f else .20f), ink))
        else Brush.verticalGradient(listOf(lerp(ink, white, if (dark) .032f else .25f), ink))
    onDrawWithContent {
        drawContent()
        drawRect(surface)
        drawRect(fall)
        val half = d * .4f
        val corner = CornerRadius((r - half).coerceAtLeast(0f))
        if (r > half) {
            drawRoundRect(
                rim,
                Offset(half, half),
                Size(w - 2 * half, h - 2 * half),
                corner,
                style = Stroke(2 * half),
            )
            drawRoundRect(
                crest,
                Offset(half, half),
                Size(w - 2 * half, h - 2 * half),
                corner,
                style = Stroke(d * .85f),
            )
        }
    }
}

@Composable
internal fun IslandPhone(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    source: BackdropSource?,
) {
    val c = MaterialTheme.colorScheme
    // 玻璃之外的列表仍能完整滚入阅读区，屏幕下沿不留下文字残片。
    val fill =
        Brush.verticalGradient(
            0f to Color.Transparent,
            .14f to c.background.copy(.21f),
            .235f to c.background.copy(.59f),
            .33f to c.background.copy(.94f),
            1f to c.background,
        )
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(105.dp).background(fill),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // 五个工作区仍共用原来的滑选范围。独立按钮与浮屿共用一层底部渐隐。
        val detached = LocalRuntimeEntry.current != null
        val narrow = maxWidth < 370.dp
        val side = if (narrow) 50.dp else 56.dp
        val edge = if (narrow) 9.dp else 16.dp
        val extra = if (detached) { if (narrow) 50.dp else 62.dp } else 0.dp
        IslandTabs(
            selectedTab,
            onTabSelected,
            source,
            vertical = false,
            small = false,
            mod =
                Modifier.padding(start = if (detached && narrow) edge else 18.dp, end = 18.dp + extra)
                    .padding(bottom = 13.dp)
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("main_bottom_navigation"),
        )
        if (detached) {
            RuntimeEntry(
                Modifier.align(Alignment.BottomEnd)
                    .padding(end = edge, bottom = 13.dp + (56.dp - side) / 2)
                    .size(side)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(lerp(c.surfaceContainerLowest, c.primary, .045f))
                    .border(.75.dp, c.primary.copy(.18f), CircleShape),
            )
        }
    }
}

@Composable
fun IslandNavigationRail(
    selectedTab: AppTab?,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onSettingsHoverChanged: ((Boolean) -> Unit)? = null,
) {
    IslandTabs(
        selectedTab,
        onTabSelected,
        null,
        vertical = true,
        small = compact,
        mod = modifier.width(if (compact) 40.dp else 62.dp).height(if (compact) 240.dp else 328.dp),
        onSettingsHoverChanged = onSettingsHoverChanged,
    )
}

@Composable
private fun IslandTabs(
    selectedTab: AppTab?,
    onTabSelected: (AppTab) -> Unit,
    src: BackdropSource?,
    vertical: Boolean,
    small: Boolean,
    mod: Modifier,
    onSettingsHoverChanged: ((Boolean) -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val live =
        rememberAnimationsEnabled() && !LocalMotionPaused.current && !LocalInspectionMode.current
    val haptics = LocalInfinityHaptics.current
    val select by
        rememberUpdatedState<(Int) -> Unit> { index ->
            val tab = AppTab.entries[index]
            haptics.select(alreadySelected = tab == selectedTab)
            onTabSelected(tab)
        }
    var trace by remember { mutableStateOf<Float?>(null) }
    var stamp by remember { mutableIntStateOf(0) }
    val down = trace != null
    val target = trace ?: selectedTab?.ordinal?.toFloat() ?: -1f
    val hot = target.roundToInt()
    val pressure = contactDepth(down, stamp, live).value
    val lead by
        animateFloatAsState(
            target,
            if (!live) snap() else spring(.92f, if (down) 1050f else 520f),
            label = "导航位置",
        )
    val lag by
        animateFloatAsState(target, if (!live) snap() else spring(.96f, 335f), label = "折射方向")
    val dark = c.background.luminance() < .45f
    val pure = c.background.luminance() == 0f
    val blue = c.primary

    val fill =
        if (dark) lerp(c.background, blue, if (pure) .072f else .061f)
        else lerp(c.background, c.surfaceContainerLowest, .75f)
    val plate = fill.copy(if (vertical || src == null) 1f else .87f)
    BoxWithConstraints(mod) {
        val side = if (small) 0.dp else if (vertical) 4.dp else 7.dp
        val full = if (vertical) maxHeight else maxWidth
        val span = (full - side * 2).coerceAtLeast(0.dp)
        val breadth = if (vertical) maxWidth else maxHeight
        val weights = FloatArray(5)
        for (i in 0..4) key(i) {
            val value by
                animateFloatAsState(
                    if (i == hot) 1f else 0f,
                    tween(if (live) 258 else 0, easing = FastOutSlowInEasing),
                    label = "入口权重",
                )
            weights[i] = value
        }
        val bonus = if (small) 0f else if (vertical) 24f else 42f
        val geo = IslandSlots(span.value, bonus, weights)
        val geometry by rememberUpdatedState(geo)
        fun pos(i: Int) = side + geo.start(i).dp
        val spot = side + geo.at(lead).dp
        val axis = spot.value / full.value.coerceAtLeast(1f)
        val moving = abs(lead - lag).coerceAtMost(.85f)
        val style =
            if (!small)
                Modifier.shadow(
                        if (vertical) 1.5.dp else 4.dp,
                        CircleShape,
                        clip = false,
                        ambientColor = c.onSurface.copy(.12f),
                        spotColor = c.onSurface.copy(.16f),
                    )
                    .clip(CircleShape)
                    .sheetEdge(plate, blue, dark, vertical, axis, pressure)
            else Modifier
        if (!small)
            Box(Modifier.fillMaxSize().then(style)) {
                Through(src, Modifier.fillMaxSize())
            }
        if (target >= 0f) {
            Canvas(Modifier.fillMaxSize().clipToBounds()) {
                val a = spot.toPx()
                val d = 1.dp.toPx()
                val x = if (vertical) size.width / 2 else a
                val y = if (vertical) a else size.height / 2
                if (small) {
                    val half = (8f + moving * 6f + pressure * 3f) * d
                    val p = if (vertical) Offset(2.5f * d, a) else Offset(a, 2.8f * d)
                    val delta = if (vertical) Offset(0f, half) else Offset(half, 0f)
                    drawCircle(
                        Brush.radialGradient(
                            listOf(blue.copy(.10f + .09f * pressure), blue.copy(0f)),
                            p,
                            half * 2.2f,
                        ),
                        half * 2.2f,
                        p,
                    )
                    drawLine(blue.copy(.88f), p - delta, p + delta, 1.85f * d, StrokeCap.Round)
                } else {
                    val middle = Offset(x, y)
                    val radius = (if (vertical) 29f else 28f) * d
                    drawCircle(
                        Brush.radialGradient(
                            listOf(blue.copy(.085f + .08f * pressure), blue.copy(0f)),
                            middle,
                            radius,
                        ),
                        radius,
                        middle,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxSize().selectableGroup().pointerInput(vertical, span, side) {
                awaitEachGesture {
                    val init = awaitFirstDown(requireUnconsumed = false)
                    val snapshot = geometry
                    fun coordinate(p: Offset) = (if (vertical) p.y else p.x) / density - side.value
                    var canceled = false
                    var dragging = false
                    var point = init.position
                    val first = snapshot.hit(coordinate(point))
                    init.consume()
                    try {
                        stamp++
                        trace = first.toFloat()
                        while (true) {
                            val ev = awaitPointerEvent()
                            val a = ev.changes.firstOrNull { it.id == init.id }
                            if (a == null || a.isConsumed || ev.changes.size > 1) {
                                canceled = true
                                break
                            }
                            point = a.position
                            val slack = 18.dp.toPx()
                            if (
                                point.x < -slack ||
                                    point.x > size.width + slack ||
                                    point.y < -slack ||
                                    point.y > size.height + slack
                            ) {
                                canceled = true
                                break
                            }
                            if ((point - init.position).getDistance() > viewConfiguration.touchSlop)
                                dragging = true
                            if (dragging) trace = snapshot.index(coordinate(point))
                            a.consume()
                            if (!a.pressed) break
                        }
                        if (!canceled)
                            select(if (dragging) snapshot.hit(coordinate(point)) else first)
                    } finally {
                        trace = null
                    }
                }
            }
        ) {
            for (i in 0..4) key(i) {
                val w = weights[i]
                val value = geo.width(i).dp
                val slot =
                    if (vertical) Modifier.offset(y = pos(i)).size(breadth, value)
                    else Modifier.offset(x = pos(i)).size(value, breadth)
                val tab = AppTab.entries[i]
                NavGlyph(
                    slot,
                    value,
                    tab,
                    w,
                    tab == selectedTab,
                    small,
                    vertical,
                    pressure,
                    live,
                    if (tab == AppTab.SETTINGS) onSettingsHoverChanged else null,
                ) {
                    select(i)
                }
            }
        }
    }
}

@Composable
private fun NavGlyph(
    slot: Modifier,
    span: Dp,
    tab: AppTab,
    w: Float,
    chosen: Boolean,
    small: Boolean,
    vertical: Boolean,
    pressure: Float,
    live: Boolean,
    onHover: ((Boolean) -> Unit)?,
    choose: () -> Unit,
) {
    val title = stringResource(tab.titleRes)
    val i = tab.ordinal
    val c = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hover by interaction.collectIsHoveredAsState()
    val keyboard by interaction.collectIsFocusedAsState()
    val over by
        animateFloatAsState(
            if (hover || keyboard) 1f else 0f,
            tween(if (live) 128 else 0),
            label = "悬停",
        )
    LaunchedEffect(hover) { onHover?.invoke(hover) }
    val highlighted = w > .5f
    val scale = 1f + .046f * over + w * (.036f + .08f * pressure)
    val tint =
        lerp(lerp(c.onSurfaceVariant, c.onSurface, .65f * over), c.primary, w.coerceIn(0f, 1f))
    val icon =
        when {
            i == 0 && !highlighted -> Icons.Rounded.ChatBubbleOutline
            i == 2 && highlighted -> Icons.Rounded.FolderOpen
            i == 3 && !highlighted -> Icons.Rounded.MicNone
            else -> tab.icon
        }
    val reveal = ((w - .46f) / .54f).coerceIn(0f, 1f)
    val glyph = if (small) 19.dp else 23.dp
    // 长标签按当前入口的实际宽度让位，字体放大后也应显示完整名称。
    val labelWidth =
        if (vertical) 55.dp
        else (span - 36.dp).coerceIn(18.dp, if (title.length > 3) 58.dp else 30.dp)
    val iconOffset =
        when {
            small -> Offset.Zero
            !vertical -> Offset(-(.5f * labelWidth.value + 3f) * w, 0f)
            else -> Offset(0f, -10f * max(w, over))
        }
    Box(
        slot
            .testTag("main_navigation_tab_${tab.name.lowercase()}")
            .pointerHoverIcon(PointerIcon.Hand)
            .hoverable(interaction)
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                selected = chosen
                contentDescription = title
                onClick {
                    choose()
                    true
                }
            }
            .onKeyEvent {
                if (
                    (it.key == Key.Enter || it.key == Key.Spacebar) && it.type == KeyEventType.KeyUp
                ) {
                    choose()
                    true
                } else false
            }
            .focusable(interactionSource = interaction)
            .drawWithContent {
                if (over > 0f)
                    drawCircle(
                        c.primary.copy(.075f * over),
                        min(size.minDimension * .45f, 21.dp.toPx()),
                        center,
                    )
                drawContent()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            null,
            Modifier.then(
                    if (onHover != null) Modifier.testTag("desktop_rail_settings_button")
                    else Modifier
                )
                .size(glyph)
                .graphicsLayer {
                    translationX = iconOffset.x.dp.toPx()
                    translationY = iconOffset.y.dp.toPx() - w * pressure * 1.25.dp.toPx()
                    scaleX = scale
                    scaleY = scale
                },
            tint = tint,
        )
        if (!small && (reveal > 0f || (vertical && over > 0f))) {
            val line = !vertical
            Text(
                title,
                autoSize =
                    androidx.compose.foundation.text.TextAutoSize.StepBased(
                        with(LocalDensity.current) { minOf(6.dp.toSp().value, 7f).sp },
                        if (line) 13.sp else 11.sp,
                        .5.sp,
                    ),
                lineHeight = if (line) 17.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = true,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                color = tint,
                modifier =
                    Modifier.widthIn(max = labelWidth)
                        .clearAndSetSemantics {}
                        .graphicsLayer {
                            this.alpha = if (vertical) max(reveal, over) else reveal
                            translationX = if (line) (15f - 5f * (1f - reveal)).dp.toPx() else 0f
                            translationY = if (line) 0f else (11f - 3 * (1f - reveal)).dp.toPx()
                        },
            )
        }
    }
}

// 快速轻点也要跨过可见的压入阶段。重新按下时，从当前深度接续。
@Composable
private fun contactDepth(active: Boolean, stamp: Int, live: Boolean): State<Float> {
    val depth = remember { Animatable(0f) }
    val start = remember { stamp }
    LaunchedEffect(active, stamp, live) {
        if (!live) depth.snapTo(if (active) 1f else 0f)
        else if (active) depth.animateTo(1f, tween(85, easing = LinearOutSlowInEasing))
        else if (stamp != start || depth.value > 0f) {
            if (depth.value < .78f) depth.animateTo(.8f, tween(63, easing = LinearOutSlowInEasing))
            depth.animateTo(0f, tween(237, easing = FastOutSlowInEasing))
        }
    }
    return depth.asState()
}
