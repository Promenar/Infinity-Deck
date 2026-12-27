package com.promenar.infinity.ui.common.motion

import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.InfinityPureWhite

/**
 * 零每帧分配的四元组平铺浮点缓冲：存矩形的 (left, top, right, bottom) 或精灵的 (cx, cy, gw, gh)。
 * 替代 `Path.addRect` + `drawPath`，绘制时直接走 HWUI/Skia 原生 GPU `FillRectOp` 自动合批，避免 CPU 软光栅。
 */
internal class QuadList(initialCapacity: Int = 32) {
    var data = FloatArray(initialCapacity.coerceAtLeast(1) * 4)
        private set
    var count = 0
        private set

    val isEmpty: Boolean get() = count == 0

    fun clear() {
        count = 0
    }

    fun add(a: Float, b: Float, c: Float, d: Float) {
        val offset = count * 4
        if (offset + 4 > data.size) data = data.copyOf(data.size * 2)
        data[offset] = a
        data[offset + 1] = b
        data[offset + 2] = c
        data[offset + 3] = d
        count++
    }

    inline fun drawRects(canvas: Canvas, paint: Paint) {
        val buf = data
        val total = count * 4
        var i = 0
        while (i < total) {
            canvas.drawRect(buf[i], buf[i + 1], buf[i + 2], buf[i + 3], paint)
            i += 4
        }
    }
}

/**
 * 批量绘制方形灯珠：亮度量化为 [levels] 档，核心灯芯按色与亮度档平铺缓存在 [QuadList] 中，
 * 绘制时直接调用 `Canvas.drawRect` 交由 GPU `FillRectOp` 自动合批；
 * 第 [glowFrom] 档以上通过预卷积 2D 高斯精灵贴图绘制零泄漏柔光晕，深色主题叠加混合，视觉像素与原版等价。
 * 颜色 0 为主色、1 为琥珀/第三色。
 */
internal class LedBatch(
    internal val levels: Int,
    internal val glowFrom: Int = 2,
    internal val colors: Int = 2,
) {
    internal val core = Array(colors) { Array(levels) { QuadList() } }
    internal val glows = Array(colors) { Array(levels) { QuadList() } }
    internal val off = QuadList()
    private val corePaint = Paint().apply {
        isAntiAlias = true
        style = PaintingStyle.Fill
    }
    private val haloPaint = Paint().apply {
        isAntiAlias = true
        filterQuality = FilterQuality.Low
    }

    fun reset() {
        for (c in 0 until colors) for (l in 0 until levels) {
            core[c][l].clear()
            glows[c][l].clear()
        }
        off.clear()
    }

    private fun level(intensity: Float) = (intensity * levels).toInt().coerceIn(0, levels - 1)

    /** 以 (x, y) 为中心、边长 [size] 的灯，光晕边长 [glowSize]。 */
    fun dot(color: Int, intensity: Float, x: Float, y: Float, size: Float, glowSize: Float) {
        val l = level(intensity)
        val half = size * 0.5f
        core[color][l].add(x - half, y - half, x + half, y + half)
        if (l >= glowFrom) glows[color][l].add(x, y, glowSize, glowSize)
    }

    /** 左上角为 (x, y) 的矩形灯，光晕向四周外扩 [glowPad]。 */
    fun rect(color: Int, intensity: Float, x: Float, y: Float, w: Float, h: Float, glowPad: Float) {
        val l = level(intensity)
        core[color][l].add(x, y, x + w, y + h)
        if (l >= glowFrom) glows[color][l].add(x + w * 0.5f, y + h * 0.5f, w + 2f * glowPad, h + 2f * glowPad)
    }

    fun offDot(x: Float, y: Float, size: Float) {
        val half = size * 0.5f
        off.add(x - half, y - half, x + half, y + half)
    }

    fun offRect(x: Float, y: Float, w: Float, h: Float) {
        off.add(x, y, x + w, y + h)
    }

    /**
     * [palette] 依次为各颜色；[offColor] 为熄灭灯的底色（透明则不画）；[whitenFrom] 档起深色主题灯芯混入白色；
     * [glowAlpha] 为光晕相对灯芯的透明度。
     */
    fun draw(
        canvas: Canvas,
        palette: List<Color>,
        dark: Boolean,
        blur: Float,
        offColor: Color = Color.Transparent,
        whitenFrom: Int = 0,
        glowAlpha: Float = 0.8f,
        alpha: Float = 1f,
    ) {
        if (offColor.alpha > 0f && !off.isEmpty) {
            corePaint.blendMode = BlendMode.SrcOver
            corePaint.color = offColor.copy(alpha = offColor.alpha * alpha)
            off.drawRects(canvas, corePaint)
        }
        if (blur > 0f) {
            for (c in 0 until colors) {
                val baseRgb = palette[c].toArgb()
                for (l in glowFrom until levels) {
                    val list = glows[c][l]
                    if (list.isEmpty) continue
                    val layerAlpha = clamp01((l + 1f) / levels * glowAlpha * alpha)
                    val data = list.data
                    val totalFloats = list.count * 4
                    var i = 0
                    while (i < totalFloats) {
                        val cx = data[i]
                        val cy = data[i + 1]
                        val gw = data[i + 2]
                        val gh = data[i + 3]
                        val sprite = GaussianBoxSpriteCache.get(baseRgb, gw, gh, blur)
                        canvas.drawGaussianSpriteHalo(sprite, cx, cy, layerAlpha, dark, haloPaint)
                        i += 4
                    }
                }
            }
        }
        corePaint.blendMode = BlendMode.SrcOver
        for (c in 0 until colors) for (l in 0 until levels) {
            val list = core[c][l]
            if (list.isEmpty) continue
            val base = palette[c]
            val tint = if (dark && l >= whitenFrom) lerp(base, InfinityPureWhite, 0.3f) else base
            corePaint.color = tint.copy(alpha = clamp01((l + 1f) / levels * alpha))
            list.drawRects(canvas, corePaint)
        }
    }
}

/**
 * 动效遮挡暂停信号：外层 Sheet、Dialog 或全屏遮罩层将其置为 true 时，
 * 下方动效时钟自动停钟不再申请渲染帧，遮罩关闭后从当前时间无缝续接。
 */
internal val LocalMotionPaused = compositionLocalOf { false }

/** 动效时钟：秒数与上一帧间隔只在绘制阶段读取，推进时只重绘、不重组。 */
@Stable
internal class MotionClock {
    var time by mutableFloatStateOf(0f)
    var delta = 0f
}

/** 判定动效时钟是否应跟踪生命周期并申请帧；离屏保活或显式暂停时直接停帧。 */
internal fun shouldTrackMotionClock(
    running: Boolean,
    workspaceVisible: Boolean,
    motionPaused: Boolean,
): Boolean = running && workspaceVisible && !motionPaused

/**
 * 逐帧推进的动效时钟；[running] 为 false、[LocalWorkspaceVisible] 为 false、[LocalMotionPaused] 为 true
 * 或宿主生命周期未处于 [Lifecycle.State.RESUMED] 时停在当前时刻且不申请帧；回到前台或解除遮挡后重置帧间隔基准，无缝续接不跳变。
 * [speed] 可整体放慢或加快（设置页预览用 1）；[minFrameIntervalNanos] > 0 时按目标帧间隔节流，兼顾无线充电底座发热控制。
 */
@Composable
internal fun rememberMotionClock(
    running: Boolean,
    speed: Float = 1f,
    minFrameIntervalNanos: Long = 0L,
): MotionClock {
    val clock = remember { MotionClock() }
    if (LocalInspectionMode.current) return clock
    val workspaceVisible = LocalWorkspaceVisible.current
    val paused = LocalMotionPaused.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val shouldTrack = shouldTrackMotionClock(running, workspaceVisible, paused)
    var resumed by remember(lifecycle, shouldTrack) {
        mutableStateOf(shouldTrack && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycle, shouldTrack) {
        if (!shouldTrack) {
            resumed = false
            return@DisposableEffect onDispose {}
        }
        // 同步注册瞬间的状态，避免组合完成与观察者挂载之间错过生命周期变化。
        resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { source, _ ->
            resumed = source.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val active = shouldTrack && resumed
    LaunchedEffect(active, speed, minFrameIntervalNanos) {
        if (!active) {
            clock.delta = 0f
            return@LaunchedEffect
        }
        var last = -1L
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                if (last > 0) {
                    val elapsedNanos = now - last
                    if (minFrameIntervalNanos > 0L && elapsedNanos < minFrameIntervalNanos) {
                        return@withInfiniteAnimationFrameNanos
                    }
                    // 切到后台再回来时间隔很大，限制单帧推进量，粒子不会一下飞出去。
                    val delta = (elapsedNanos / 1_000_000_000f).coerceAtMost(0.1f) * speed
                    clock.delta = delta
                    clock.time += delta
                }
                last = now
            }
        }
    }
    return clock
}
