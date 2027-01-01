package com.promenar.infinity.ui.chat

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.resources.Res
import com.promenar.infinity.resources.brand_wordmark
import com.promenar.infinity.resources.chat_empty_prompt
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.motionThrottleDelayMs
import com.promenar.infinity.ui.common.motion.rasterizeWordmarkAlpha
import com.promenar.infinity.ui.common.motion.rememberMotionPalette
import com.promenar.infinity.ui.common.motion.rememberOcclusionVisibility
import com.promenar.infinity.ui.common.motion.trackOcclusionVisibility
import com.promenar.infinity.ui.common.motion.vividAccent as motionVividAccent
import com.promenar.infinity.ui.common.network.rememberAnimationsEnabled
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.testing.UiTags
import com.promenar.infinity.ui.theme.EmptyChatStyle
import com.promenar.infinity.ui.theme.LocalInfinityMotionStyles
import com.promenar.infinity.ui.theme.infinityDomainColors
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** 字标中心所在的纵向比例：略高于正中，给下方的提示语留位置。 */
internal const val WordmarkCenterFraction = 0.42f
private const val WordmarkLogoLimit = 900
private const val WordmarkAmbientCount = 260
private const val WordmarkSampleStepDp = 2
internal const val WordmarkMaxTextSizeDp = 68f

/**
 * 字标的指针位置（根坐标）。字标画在消息列表下层、不拦截触摸，由外层容器在 Initial 阶段旁路记录手指位置，
 * 不消费事件，下层与上层控件的点击都不受影响。
 */
@Stable
internal class WordmarkPointer {
    /** 按下时为根坐标，抬起后为 NaN。 */
    val root = floatArrayOf(Float.NaN, Float.NaN)
}

/** 挂在包含字标的容器上：记录按下中的手指位置，不消费事件。 */
internal fun Modifier.trackWordmarkPointer(pointer: WordmarkPointer): Modifier {
    var origin = Offset.Zero
    return this
        .onGloballyPositioned { origin = it.positionInRoot() }
        .pointerInput(pointer) {
            awaitPointerEventScope {
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull()
                    if (change != null && change.pressed) {
                        pointer.root[0] = origin.x + change.position.x
                        pointer.root[1] = origin.y + change.position.y
                    } else {
                        pointer.root[0] = Float.NaN
                        pointer.root[1] = Float.NaN
                    }
                }
            }
        }
}

@Composable
internal fun EmptyChatWordmark(dispersed: Boolean, pointer: WordmarkPointer, modifier: Modifier = Modifier) {
    val prompt = stringResource(Res.string.chat_empty_prompt)
    BoxWithConstraints(modifier.fillMaxSize().testTag(UiTags.CHAT_EMPTY_WORDMARK)) {
        val centerY = constraints.maxHeight * WordmarkCenterFraction
        val style = LocalInfinityMotionStyles.current.emptyChat
        if (style == EmptyChatStyle.FLOW) {
            ParticleWordmark(dispersed = dispersed, pointer = pointer, modifier = Modifier.fillMaxSize())
        } else {
            LedEmptyChat(style = style, dispersed = dispersed, pointer = pointer, modifier = Modifier.fillMaxSize())
        }

        val promptAlphaState = animateFloatAsState(if (dispersed) 0f else 1f, tween(500), label = "empty_prompt_alpha")
        // 提示语放在图形下方：字标下方 56dp，莫比乌斯带与球体按各自的尺寸往下让。
        val promptGap = emptyChatPromptGapDp(style, maxWidth.value, maxHeight.value).dp
        val promptTop by animateDpAsState(with(LocalDensity.current) { centerY.toDp() } + promptGap, label = "empty_prompt_top")
        Box(
            Modifier
                .fillMaxWidth()
                .offset(y = promptTop)
                .padding(horizontal = 24.dp)
                .graphicsLayer { alpha = promptAlphaState.value },
            contentAlignment = Alignment.TopCenter,
        ) {
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 粒子字标帧间隔策略：入场聚拢、散开/复原及手指划动维持 60fps，稳态微呼吸或小预览降为 30fps。 */
internal fun particleWordmarkFrameIntervalNanos(
    simTime: Float,
    lastTransitionTime: Float,
    dispersed: Boolean,
    interacting: Boolean,
    isPreviewScale: Boolean,
): Long = when {
    isPreviewScale -> EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS
    interacting || dispersed || (simTime - lastTransitionTime) < 2.5f -> EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS
    else -> EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS
}

/**
 * 粒子字标画布：会话空态与首次引导共用。粒子飞入拼成品牌字标并轻微呼吸，[dispersed] 时散成流场，复原时重新聚拢；
 * [pointer] 非空时手指按住划过让开。系统关闭动画或静态预览时直接显示静止的字标。纯装饰，不进入无障碍树。
 */
@Composable
internal fun ParticleWordmark(
    dispersed: Boolean,
    modifier: Modifier = Modifier,
    pointer: WordmarkPointer? = null,
    centerFraction: Float = WordmarkCenterFraction,
    maxTextSizeDp: Float = WordmarkMaxTextSizeDp,
    logoLimit: Int = WordmarkLogoLimit,
    ambientCount: Int = WordmarkAmbientCount,
) {
    val wordmark = stringResource(Res.string.brand_wordmark)
    val density = LocalDensity.current.density
    val inspection = LocalInspectionMode.current
    val animate = rememberAnimationsEnabled() && !inspection
    val visibility = rememberOcclusionVisibility()
    val shouldTrack = animate && LocalWorkspaceVisible.current && !LocalMotionPaused.current && visibility.visible
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var resumed by remember(lifecycle, shouldTrack) {
        mutableStateOf(shouldTrack && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle, shouldTrack) {
        if (!shouldTrack) {
            resumed = false
            return@DisposableEffect onDispose {}
        }
        resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { source, _ ->
            resumed = source.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val running = shouldTrack && resumed
    val dark = MaterialTheme.infinityDomainColors.isDark
    val motionPalette = rememberMotionPalette()
    val secondary = MaterialTheme.colorScheme.secondary.let { if (dark) it else motionVividAccent(it) }
    val palette = remember(motionPalette.a, motionPalette.b, secondary) { listOf(motionPalette.a, motionPalette.b, secondary) }
    val shape = remember(maxTextSizeDp, logoLimit, ambientCount) { WordmarkShape(maxTextSizeDp, logoLimit, ambientCount) }

    BoxWithConstraints(modifier.trackOcclusionVisibility(visibility)) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val centerY = heightPx * centerFraction
        // 只按宽度重建：高度随键盘和输入框变化，交给 recenter 平移，粒子不会因此重置。
        // 静态预览同步生成，截图才有确定内容；运行时放到后台线程。
        val preview = remember(wordmark, widthPx, density, shape) {
            if (inspection) buildWordmarkParticles(wordmark, widthPx, heightPx, centerY, density, shape).also { it.settle() } else null
        }
        // 宽度变化（开合屏、首页会话列展开）时按新宽度重建；重建完成前沿用旧粒子。
        val particles by produceState(preview, wordmark, widthPx, density, shape) {
            value = preview ?: withContext(Dispatchers.Default) {
                buildWordmarkParticles(wordmark, widthPx, heightPx, centerY, density, shape)
            }
        }
        var frame by remember { mutableLongStateOf(0L) }
        // index 0 = 累计模拟秒数；index 1 = 最近一次散开/聚拢切换时刻（仅循环内读写，零快照开销）。
        val simClock = remember(particles) { floatArrayOf(0f, 0f) }
        val origin = remember { floatArrayOf(0f, 0f) }

        LaunchedEffect(particles, centerY, animate) {
            val system = particles ?: return@LaunchedEffect
            system.recenter(centerY, heightPx)
            if (!animate) {
                system.settle()
                frame++
            }
        }

        LaunchedEffect(particles, dispersed) {
            val system = particles ?: return@LaunchedEffect
            simClock[1] = simClock[0]
            if (dispersed) system.disperse(widthPx / 2f, centerY) else system.reform()
        }
        LaunchedEffect(particles, running, logoLimit) {
            val system = particles ?: return@LaunchedEffect
            if (!running) return@LaunchedEffect
            var last = withInfiniteAnimationFrameNanos { it }
            while (true) {
                val interacting = pointer != null && !pointer.root[0].isNaN()
                val intervalNanos = particleWordmarkFrameIntervalNanos(
                    simTime = simClock[0],
                    lastTransitionTime = simClock[1],
                    dispersed = system.dispersed,
                    interacting = interacting,
                    isPreviewScale = logoLimit < WordmarkLogoLimit,
                )
                val delayMs = motionThrottleDelayMs(intervalNanos)
                if (delayMs > 0L) delay(delayMs)
                withInfiniteAnimationFrameNanos { now ->
                    val delta = ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                    if (delta > 0f) {
                        simClock[0] += delta
                        val pointerX = pointer?.let { it.root[0] - origin[0] } ?: Float.NaN
                        val pointerY = pointer?.let { it.root[1] - origin[1] } ?: Float.NaN
                        system.step(delta, simClock[0], pointerX, pointerY)
                        frame = now
                    }
                    last = now
                }
            }
        }

        val paint = remember {
            Paint().apply {
                isAntiAlias = true
                strokeCap = StrokeCap.Round
                style = PaintingStyle.Stroke
            }
        }
        // 绘制阶段先于重组读到新的粒子系统，缓冲区在绘制时按需扩容。
        val lineBuffer = remember { arrayOf(FloatArray(0)) }
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer()
                .clearAndSetSemantics {}
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    origin[0] = position.x
                    origin[1] = position.y
                },
        ) {
            val system = particles ?: return@Canvas
            if (lineBuffer[0].size < system.count * 4) lineBuffer[0] = FloatArray(system.count * 4)
            val lines = lineBuffer[0]
            val time = frame / 1_000_000_000f
            paint.blendMode = if (dark) BlendMode.Plus else BlendMode.SrcOver
            drawIntoCanvas { canvas ->
                for (bucket in 0 until WordmarkParticles.TwinkleBuckets) {
                    val twinkle = 0.65f + 0.35f * sin(time * 3f + bucket * 1.57f)
                    for (layer in 0..WordmarkParticles.LogoLayer) {
                        paint.strokeWidth = ParticleSizeDp[layer] * density
                        for (hue in 0..2) {
                            var n = 0
                            for (i in 0 until system.count) {
                                if (system.twinkle[i] != bucket || system.layer[i] != layer || system.hue[i] != hue) continue
                                lines[n++] = system.x[i] - system.vx[i] * 1.5f
                                lines[n++] = system.y[i] - system.vy[i] * 1.5f
                                lines[n++] = system.x[i]
                                lines[n++] = system.y[i]
                            }
                            if (n == 0) continue
                            val alpha = ParticleAlpha[layer] * twinkle * (if (dark) 1f else 0.75f)
                            paint.color = palette[hue].copy(alpha = alpha.coerceIn(0f, 1f))
                            var idx = 0
                            while (idx + 3 < n) {
                                canvas.drawLine(
                                    Offset(lines[idx], lines[idx + 1]),
                                    Offset(lines[idx + 2], lines[idx + 3]),
                                    paint,
                                )
                                idx += 4
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 字标的字号上限与粒子数量。 */
private data class WordmarkShape(val maxTextSizeDp: Float, val logoLimit: Int, val ambientCount: Int)

/** 按层：远、中、近三层环境粒子，最后一项是字标粒子。 */
private val ParticleSizeDp = floatArrayOf(0.7f, 1.1f, 1.7f, 1.6f)
private val ParticleAlpha = floatArrayOf(0.35f, 0.6f, 0.9f, 1f)

/** 字标的透明度栅格：按 dp 网格绘制，宽高单位为 dp；[centerY] 为栅格化时字标中心的像素纵坐标。 */
internal class WordmarkMask(val alpha: ByteArray, val width: Int, val height: Int, val centerY: Float) {
    /** dp 坐标处的透明度 0..255，越界为 0。 */
    fun at(xDp: Float, yDp: Float): Int {
        val x = xDp.toInt()
        val y = yDp.toInt()
        if (x < 0 || y < 0 || x >= width || y >= height) return 0
        return alpha[y * width + x].toInt() and 0xFF
    }
}

/** 把字标按 dp 网格栅格化；栅格只有屏幕的 1/density² 大小，几毫秒内完成。 */
internal fun rasterizeWordmark(
    wordmark: String,
    widthPx: Float,
    heightPx: Float,
    centerY: Float,
    density: Float,
    maxTextSizeDp: Float = WordmarkMaxTextSizeDp,
): WordmarkMask {
    val width = (widthPx / density).toInt().coerceAtLeast(1)
    val height = (heightPx / density).toInt().coerceAtLeast(1)
    val alpha = rasterizeWordmarkAlpha(
        wordmark = wordmark,
        width = width,
        height = height,
        centerYDp = centerY / density,
        maxTextSizeDp = maxTextSizeDp,
        fitTextSize = ::fitWordmarkTextSize,
    )
    return WordmarkMask(alpha, width, height, centerY)
}

/** 把字标栅格化后采样笔画点，再换算成像素坐标。 */
private fun buildWordmarkParticles(
    wordmark: String,
    widthPx: Float,
    heightPx: Float,
    centerY: Float,
    density: Float,
    shape: WordmarkShape,
): WordmarkParticles {
    val mask = rasterizeWordmark(wordmark, widthPx, heightPx, centerY, density, shape.maxTextSizeDp)
    val targets = sampleWordmarkTargets(mask.alpha, mask.width, mask.height, WordmarkSampleStepDp, shape.logoLimit)
    for (i in targets.indices) targets[i] *= density
    return WordmarkParticles(targets, shape.ambientCount, widthPx, heightPx, density).also { it.recenter(centerY, heightPx) }
}
