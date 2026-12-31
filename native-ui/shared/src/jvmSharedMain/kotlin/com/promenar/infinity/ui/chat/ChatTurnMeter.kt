package com.promenar.infinity.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.promenar.infinity.platform.LocalPlatformCapabilities
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.chat_turn_meter_description
import com.promenar.infinity.resources.chat_turn_meter_directory
import com.promenar.infinity.resources.chat_turn_meter_mouse
import com.promenar.infinity.resources.chat_turn_meter_position
import com.promenar.infinity.resources.chat_turn_meter_precise
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.theme.InfinityMonospace
import com.promenar.infinity.ui.theme.infinityDomainColors
import com.promenar.infinity.ui.theme.rememberLastNonNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt
import org.jetbrains.compose.resources.stringResource

/** 只压缩刻度线。指针、待处理圆点和微调始终使用真实轮次。 */
internal fun chatTurnBins(lengths: List<Int>, slots: Int): FloatArray {
    if (lengths.isEmpty() || slots <= 0) return FloatArray(0)
    val size = min(slots, lengths.size)
    val bins = FloatArray(size)
    val counts = IntArray(size)
    val denominator = max(1, lengths.lastIndex)
    lengths.forEachIndexed { index, length ->
        val bin = (index.toDouble() * bins.lastIndex / denominator).roundToInt()
        bins[bin] += length.coerceAtLeast(0).toFloat()
        counts[bin]++
    }
    for (i in bins.indices) bins[i] = sqrt(bins[i] / max(1, counts[i]))
    val reference = max(1f, bins.maxOrNull() ?: 0f)
    for (i in bins.indices) bins[i] /= reference
    return bins
}

internal fun chatTurnAt(y: Float, height: Float, padding: Float, count: Int): Int {
    if (count < 2 || height <= 2f * padding) return 0
    val fraction = ((y - padding) / (height - 2f * padding)).coerceIn(0f, 1f)
    return (fraction * (count - 1)).roundToInt()
}

internal fun chatTurnFineIndex(start: Int, deltaDp: Float, count: Int): Int {
    val steps = deltaDp / 15f
    val extra = max(0f, abs(steps) - 5f)
    return (start + steps + sign(steps) * extra * extra * .14f).roundToInt().coerceIn(0, max(0, count - 1))
}

private val MeterInset = 19.dp

internal class TurnMeterFocus {
    // 预览与阅读指针分开，悬浮不改变键盘、无障碍及正文的当前位置。
    var mouseIndex by mutableIntStateOf(-1)
    var index by mutableIntStateOf(-1)
    val active get() = index >= 0
    var pressed by mutableStateOf(false)
    var precise by mutableStateOf(false)
}

/** 桌面侧轨只读悬浮坐标。未按下时不消费指针，滚轮仍可滚动正文。 */
private suspend fun AwaitPointerEventScope.awaitMeterPress(
    focus: TurnMeterFocus,
    count: Int,
): PointerInputChange {
    val inset = MeterInset.toPx()
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.singleOrNull()
        if (change != null && change.changedToDown()) {
            focus.mouseIndex = -1
            return change
        }
        if (event.type == PointerEventType.Exit || change == null || change.pressed) {
            focus.mouseIndex = -1
        } else if (change.type == PointerType.Mouse &&
            (event.type == PointerEventType.Enter || event.type == PointerEventType.Move)
        ) {
            focus.mouseIndex = chatTurnAt(change.position.y, size.height.toFloat(), inset, count)
        }
    }
}

/** 鼠标无长按计时。Shift 以切换前的预览为锚点，保持每 15dp 一轮的固定步长。 */
private suspend fun AwaitPointerEventScope.dragMeterMouse(
    down: PointerInputChange,
    focus: TurnMeterFocus,
    count: Int,
    onJump: (Int) -> Unit,
) {
    val inset = MeterInset.toPx()
    val escape = 132.dp.toPx()
    val step = 15.dp.toPx()
    var lastY = down.position.y
    var anchorY = lastY
    var anchorIndex = chatTurnAt(lastY, size.height.toFloat(), inset, count)
    focus.mouseIndex = anchorIndex
    focus.precise = currentEvent.keyboardModifiers.isShiftPressed
    while (true) {
        val event = awaitPointerEvent()
        val p = event.changes.singleOrNull() ?: return
        if (p.id != down.id || p.isConsumed || abs(p.position.x - down.position.x) > escape) return
        if (p.pressed && !event.buttons.isPrimaryPressed) return
        // 松手事件可能已不带 Shift。光标未动时提交刚刚看到的轮次。
        if (p.pressed || p.position.y != lastY) {
            val fine = event.keyboardModifiers.isShiftPressed
            if (fine && !focus.precise) {
                anchorY = lastY
                anchorIndex = focus.mouseIndex
            }
            focus.precise = fine
            lastY = p.position.y
            focus.mouseIndex = if (fine) {
                (anchorIndex + ((lastY - anchorY) / step).roundToInt()).coerceIn(0, count - 1)
            } else {
                chatTurnAt(lastY, size.height.toFloat(), inset, count)
            }
        }
        p.consume()
        if (!p.pressed) {
            onJump(focus.mouseIndex)
            return
        }
    }
}

/** 轻点打开目录，鼠标单击直达。拖动期间只预览，抬起后才提交一次定位。 */
internal fun Modifier.scrubTurns(
    focus: TurnMeterFocus,
    count: Int,
    onJump: (Int) -> Unit,
    onDirectory: (() -> Unit)? = null,
    vertical: Boolean = false,
    desktopMeter: Boolean = false,
): Modifier = pointerInput(focus, count, vertical, desktopMeter) {
    if (count <= 0) return@pointerInput
    awaitEachGesture {
        val down = if (desktopMeter) awaitMeterPress(focus, count) else awaitFirstDown()
        val mouse = down.type == PointerType.Mouse
        if (mouse && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
        val padding = (if (vertical) MeterInset else 8.dp).toPx()
        val slop = 6.dp.toPx()
        val escape = 132.dp.toPx()
        fun axis(offset: Offset) = if (vertical) offset.y else offset.x
        fun across(offset: Offset) = if (vertical) offset.x else offset.y
        fun nearest(point: Offset) = chatTurnAt(
            axis(point), (if (vertical) size.height else size.width).toFloat(), padding, count,
        )
        val base = nearest(down.position)
        focus.pressed = true
        if (!vertical) focus.index = base
        down.consume()
        var released = false
        var cancelled = false
        var dragging = false
        try {
            if (mouse && desktopMeter) {
                dragMeterMouse(down, focus, count, onJump)
                return@awaitEachGesture
            }
            val direct = withTimeoutOrNull(385L) {
                while (!released && !dragging) {
                    val p = awaitPointerEvent().changes.singleOrNull()
                    if (p == null || p.id != down.id || p.isConsumed) {
                        cancelled = true
                        break
                    }
                    val delta = p.position - down.position
                    dragging = abs(axis(delta)) > slop
                    if (abs(across(delta)) > escape || (!dragging && abs(across(delta)) > 2 * slop)) {
                        cancelled = true
                        break
                    }
                    p.consume()
                    released = !p.pressed
                    if (dragging) focus.index = nearest(p.position)
                }
                true
            }
            if (cancelled) return@awaitEachGesture
            if (direct == null && count > 1) {
                focus.precise = true
                focus.index = base
            }
            while (!released) {
                val p = awaitPointerEvent().changes.singleOrNull()
                if (p == null || p.id != down.id || p.isConsumed) return@awaitEachGesture
                val delta = p.position - down.position
                if (abs(across(delta)) > escape) return@awaitEachGesture
                p.consume()
                focus.index = if (focus.precise) chatTurnFineIndex(base, axis(delta) / density, count)
                    else nearest(p.position)
                released = !p.pressed
            }
            when {
                focus.index >= 0 -> onJump(focus.index)
                mouse || onDirectory == null -> onJump(base)
                else -> onDirectory()
            }
        } finally {
            focus.mouseIndex = -1
            focus.pressed = false
            focus.index = -1
            focus.precise = false
        }
    }
}

/** 置于消息列表上层左缘，宿主扣除顶栏和输入区高度。仅窄轨接收指针事件。 */
@Composable
internal fun ChatTurnMeter(
    lengths: List<Int>,
    currentIndex: Int,
    pendingIndices: Set<Int>,
    onPreview: (Int) -> String,
    onJump: (Int) -> Unit,
    onDirectory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = lengths.size
    if (count < 2) return
    val desktop = LocalPlatformCapabilities.current.isDesktop
    val duration = if (rememberAnimationsEnabled()) 210 else 0
    val focus = remember(count) { TurnMeterFocus() }
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val active = focus.active || focus.mouseIndex >= 0
    val engaged = focus.pressed || hovered
    // 宿主在下一帧重排列表，短暂保留落点以免指针闪回旧视口。
    var landing by remember(count) { mutableIntStateOf(-1) }
    if (landing >= 0) {
        LaunchedEffect(landing) {
            repeat(2) { withFrameNanos { } }
            landing = -1
        }
    }
    val index = when {
        focus.active -> focus.index
        landing >= 0 -> landing
        else -> currentIndex.coerceIn(lengths.indices)
    }
    val fraction = index.toFloat() / lengths.lastIndex
    val pressure by animateFloatAsState(
        if (engaged) 1f else 0f, tween(if (engaged) duration / 2 else duration), label = "读取刻度",
    )
    val jump by rememberUpdatedState(onJump)
    val directory by rememberUpdatedState(onDirectory)
    val description = stringResource(
        if (desktop) Res.string.chat_turn_meter_mouse else Res.string.chat_turn_meter_description,
    )
    val action = stringResource(Res.string.chat_turn_meter_directory)
    val position = stringResource(Res.string.chat_turn_meter_position, index + 1, count)
    val c = MaterialTheme.colorScheme
    val warning = MaterialTheme.infinityDomainColors.warning
    BoxWithConstraints(modifier.fillMaxHeight().widthIn(max = 250.dp)) {
        if (!constraints.hasBoundedHeight || maxHeight < 48.dp || maxWidth < 19.dp) return@BoxWithConstraints
        val slots = (maxHeight.value / 4.3f).toInt().coerceAtLeast(2)
        val ticks = remember(lengths, slots) { chatTurnBins(lengths, slots) }
        Canvas(
            Modifier.width(if (desktop) 24.dp else 19.dp).fillMaxHeight()
                .hoverable(interaction)
                .semantics {
                    contentDescription = description
                    stateDescription = position
                    progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..lengths.lastIndex.toFloat(), count - 2)
                    setProgress {
                        if (!it.isFinite()) return@setProgress false
                        jump(it.roundToInt().coerceIn(lengths.indices))
                        true
                    }
                    onClick(label = action) {
                        directory()
                        true
                    }
                }
                .onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> jump(max(0, index - 1))
                        Key.DirectionDown -> jump(min(lengths.lastIndex, index + 1))
                        Key.Enter, Key.Spacebar -> directory()
                        else -> return@onKeyEvent false
                    }
                    true
                }
                .focusable(interactionSource = interaction)
                .scrubTurns(
                    focus, count,
                    onJump = { target ->
                        landing = target
                        jump(target)
                    },
                    onDirectory = { directory() },
                    vertical = true,
                    desktopMeter = desktop,
                ),
        ) {
            val pad = MeterInset.toPx()
            val span = size.height - 2 * pad
            val y = pad + span * fraction
            val target = focus.mouseIndex
            val previewY = if (target >= 0) pad + span * target / lengths.lastIndex else y
            val x = 5.dp.toPx()
            val baseline = x + 4.5.dp.toPx()
            val lens = 29.dp.toPx()
            val blue = c.primary
            val track = c.outline
            val weight = pressure
            ticks.forEachIndexed { i, t ->
                val axis = pad + span * i / ticks.lastIndex
                val proximity = (1f - abs(axis - previewY) / lens).coerceIn(0f, 1f)
                val focusRatio = proximity * proximity
                val major = if (i % 5 == 0 || i == ticks.lastIndex) 1f else 0f
                val length = (2.2f + 3.2f * t + major * 2.3f + focusRatio * (2f + 4f * weight)).dp.toPx()
                val ink = (if (focusRatio > 0f) lerp(track, blue, focusRatio) else track).copy(
                    alpha = .22f + .13f * major + .18f * weight + .27f * focusRatio,
                )
                drawLine(ink, Offset(baseline + length, axis), Offset(baseline, axis), 1.2.dp.toPx(), StrokeCap.Round)
            }
            if (target >= 0 && target != index) {
                drawLine(
                    blue, Offset(baseline, previewY), Offset(21.dp.toPx(), previewY),
                    2.dp.toPx(), StrokeCap.Round,
                )
            }
            val start = Offset(x, y - 11.dp.toPx())
            val stop = Offset(x, y + 11.dp.toPx())
            if (weight > 0f) drawLine(blue.copy(.09f * weight), start, stop, 8.dp.toPx(), StrokeCap.Round)
            drawLine(blue.copy(.76f + .24f * weight), start, stop, (3f + weight).dp.toPx(), StrokeCap.Round)
            for (pending in pendingIndices) {
                if (pending !in lengths.indices) continue
                val dot = Offset(15.dp.toPx(), pad + span * pending / lengths.lastIndex)
                drawCircle(c.surface, 4.6.dp.toPx(), dot)
                drawCircle(warning, 3.dp.toPx(), dot)
            }
        }
        val previewIndex = if (focus.mouseIndex >= 0) focus.mouseIndex else focus.index
        val preview = rememberLastNonNull(previewIndex.takeIf { it >= 0 }, key = count) ?: index
        if (maxWidth > 58.dp && maxHeight >= 64.dp) {
            val progress = preview.toFloat() / lengths.lastIndex
            AnimatedVisibility(
                visible = active,
                modifier = Modifier.align(Alignment.CenterStart)
                    .padding(start = 22.dp, end = 6.dp)
                    .layout { measurable, constraints ->
                        val card = measurable.measure(constraints)
                        val height = constraints.maxHeight
                        val top = if (desktop) {
                            val pad = MeterInset.toPx()
                            (pad + (height - 2 * pad) * progress - card.height / 2f)
                                .roundToInt().coerceIn(0, (height - card.height).coerceAtLeast(0))
                        } else {
                            val travel = (height - max(140.dp.roundToPx(), card.height)).coerceAtLeast(0)
                            ((height - card.height) / 2f + travel * (progress - .5f)).roundToInt()
                        }
                        layout(card.width, height) { card.placeRelative(0, top) }
                    },
                enter = fadeIn(tween(duration)) + scaleIn(
                    tween(duration), initialScale = .94f, transformOrigin = TransformOrigin(0f, .5f),
                ),
                exit = fadeOut(tween(duration / 2)),
            ) {
                TurnMeterPreview(preview, count, onPreview(preview), focus.precise, duration)
            }
        }
    }
}

@Composable
private fun TurnMeterPreview(index: Int, count: Int, excerpt: String, precise: Boolean, duration: Int) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.width(220.dp).shadow(6.dp, shape).background(c.surfaceContainerLow, shape)
            .border(1.dp, c.outlineVariant.copy(.56f), shape).padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                (index + 1).toString().padStart(2, '0'), fontFamily = InfinityMonospace,
                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = c.primary,
                maxLines = 1, softWrap = false,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                if (precise) stringResource(Res.string.chat_turn_meter_precise)
                else stringResource(Res.string.chat_turn_meter_position, index + 1, count),
                style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            excerpt, style = MaterialTheme.typography.bodyMedium, color = c.onSurface,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        AnimatedVisibility(
            visible = precise,
            enter = fadeIn(tween(duration)) + expandVertically(tween(duration)),
            exit = fadeOut(tween(duration)) + shrinkVertically(tween(duration)),
        ) {
            TurnMeterDetail(index, count)
        }
    }
}

@Composable
internal fun TurnMeterDetail(index: Int, count: Int) {
    val c = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(26.dp)) {
        val interval = min(size.width / 12f, 17.dp.toPx())
        for (i in -6..6) {
            if (index + i !in 0 until count) continue
            val x = size.width * .5f + i * interval
            val h = (if (i == 0) 10 else if ((index + i + 1) % 5 == 0) 7 else 4).dp.toPx()
            drawLine(
                if (i == 0) c.primary else c.outline.copy(.65f),
                Offset(x, center.y - h), Offset(x, center.y + h),
                (if (i == 0) 3f else 1.4f).dp.toPx(), StrokeCap.Round,
            )
        }
    }
}
