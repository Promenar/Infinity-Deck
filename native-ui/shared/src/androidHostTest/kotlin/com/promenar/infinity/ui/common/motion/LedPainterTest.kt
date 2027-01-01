package com.promenar.infinity.ui.common.motion

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 验证 [QuadList]、[LedBatch] 零 Path 矩形合批绘制，以及 [rememberMotionClock] 的生命周期 RESUMED 与遮挡暂停门控。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LedPainterTest {

    private data class DrawnRect(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val color: Int,
        val blendMode: BlendMode?,
    )

    private data class DrawnBitmap(
        val dst: RectF,
        val alpha: Int,
        val blendMode: BlendMode?,
    )

    private data class DrawnVertices(
        val mode: Canvas.VertexMode,
        val vertexFloats: Int,
        val hasTexCoords: Boolean,
        val indexCount: Int,
        val blendMode: BlendMode?,
        val paintAlpha: Int,
        val paintColor: Int,
        val isFilterBitmap: Boolean,
        val hasShader: Boolean,
        val firstColors: List<Int>,
    )

    /** 拦截 Canvas 绘制原语，验证零 Path 软光栅调用及精确的矩形/精灵/GPU drawVertices 批处理输出。 */
    private class RecordingCanvas : Canvas() {
        val rects = mutableListOf<DrawnRect>()
        val bitmaps = mutableListOf<DrawnBitmap>()
        val bitmapRefs = mutableListOf<Bitmap>()
        val verticesCalls = mutableListOf<DrawnVertices>()
        var pathDraws = 0

        override fun drawPath(path: Path, paint: Paint) {
            pathDraws++
        }

        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
            rects += DrawnRect(left, top, right, bottom, paint.color, paint.blendMode)
        }

        override fun drawBitmap(bitmap: Bitmap, src: Rect?, dst: RectF, paint: Paint?) {
            bitmaps += DrawnBitmap(RectF(dst), paint?.alpha ?: 255, paint?.blendMode)
            bitmapRefs += bitmap
        }

        override fun drawVertices(
            mode: VertexMode,
            vertexCount: Int,
            verts: FloatArray,
            vertOffset: Int,
            texs: FloatArray?,
            texOffset: Int,
            colors: IntArray?,
            colorOffset: Int,
            indices: ShortArray?,
            indexOffset: Int,
            indexCount: Int,
            paint: Paint,
        ) {
            val vCount = vertexCount / 2
            val capturedColors = if (colors != null) {
                (0 until minOf(vCount, 64)).map { colors[colorOffset + it] }
            } else {
                emptyList()
            }
            verticesCalls += DrawnVertices(
                mode = mode,
                vertexFloats = vertexCount,
                hasTexCoords = texs != null,
                indexCount = indexCount,
                blendMode = paint.blendMode,
                paintAlpha = paint.alpha,
                paintColor = paint.color,
                isFilterBitmap = paint.isFilterBitmap,
                hasShader = paint.shader != null,
                firstColors = capturedColors,
            )
        }
    }

    private class ControlledLifecycleOwner(initial: Lifecycle.State) : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply {
            currentState = initial
        }
        override val lifecycle: Lifecycle get() = registry
    }

    private class NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    /** 确定性可控帧时钟：精确注入帧纳秒时间戳，并可直接观测是否存在活跃帧申请。 */
    private class ManualFrameClock : MonotonicFrameClock {
        private val waiters = mutableListOf<(Long) -> Unit>()
        val hasWaiters: Boolean get() = waiters.isNotEmpty()

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R =
            suspendCancellableCoroutine { cont ->
                val callback: (Long) -> Unit = { nanos ->
                    if (cont.isActive) {
                        cont.resumeWith(runCatching { onFrame(nanos) })
                    }
                }
                waiters += callback
                cont.invokeOnCancellation { waiters.remove(callback) }
            }

        fun sendFrame(frameTimeNanos: Long) {
            val current = waiters.toList()
            waiters.clear()
            current.forEach { it(frameTimeNanos) }
        }
    }

    @Test
    fun `QuadList 支持动态扩容并在 clear 后复用底层数组不重复分配`() {
        val list = QuadList(initialCapacity = 2)
        assertThat(list.isEmpty).isTrue()
        for (i in 0 until 40) {
            list.add(i.toFloat(), i + 1f, i + 2f, i + 3f)
        }
        assertThat(list.count).isEqualTo(40)
        assertThat(list.isEmpty).isFalse()
        val backingAfterGrow = list.data
        assertThat(backingAfterGrow[39 * 4]).isEqualTo(39f)
        assertThat(backingAfterGrow[39 * 4 + 3]).isEqualTo(42f)

        list.clear()
        assertThat(list.isEmpty).isTrue()
        assertThat(list.count).isEqualTo(0)
        // 清空后再写入不应触发重新分配，复用原数组引用。
        for (i in 0 until 40) {
            list.add(10f, 20f, 30f, 40f)
        }
        assertThat(list.data).isSameInstanceAs(backingAfterGrow)
    }

    @Test
    fun `LedBatch 全程走 drawRect 零 drawPath，并正确处理亮度档、光晕精灵与 reset 清空`() {
        val batch = LedBatch(levels = 4, glowFrom = 2, colors = 2)
        val palette = listOf(Color(0xFF33AAFF), Color(0xFFFFAA33))
        val canvas = RecordingCanvas()

        batch.offDot(x = 10f, y = 20f, size = 4f)
        batch.offRect(x = 30f, y = 40f, w = 6f, h = 8f)
        // 低亮档（l = 0 < glowFrom）：只画核心矩形，不画光晕精灵。
        batch.dot(color = 0, intensity = 0.1f, x = 50f, y = 60f, size = 4f, glowSize = 8f)
        // 高亮档（l = 3 >= glowFrom）：同时画核心矩形与光晕精灵。
        batch.rect(color = 1, intensity = 0.95f, x = 70f, y = 80f, w = 10f, h = 6f, glowPad = 3f)

        batch.draw(
            canvas = canvas,
            palette = palette,
            dark = true,
            blur = 3f,
            offColor = Color(0x4033AAFF),
            whitenFrom = 3,
            glowAlpha = 0.7f,
        )

        assertThat(canvas.pathDraws).isEqualTo(0)
        assertThat(canvas.rects).hasSize(4)
        // 熄灭灯珠先画
        assertThat(canvas.rects[0].left).isEqualTo(8f)
        assertThat(canvas.rects[0].top).isEqualTo(18f)
        assertThat(canvas.rects[0].right).isEqualTo(12f)
        assertThat(canvas.rects[0].bottom).isEqualTo(22f)
        assertThat(canvas.rects[1].left).isEqualTo(30f)
        assertThat(canvas.rects[1].top).isEqualTo(40f)
        assertThat(canvas.rects[1].right).isEqualTo(36f)
        assertThat(canvas.rects[1].bottom).isEqualTo(48f)
        // 亮灯核心矩形
        assertThat(canvas.rects[2].left).isEqualTo(48f)
        assertThat(canvas.rects[2].top).isEqualTo(58f)
        assertThat(canvas.rects[2].right).isEqualTo(52f)
        assertThat(canvas.rects[2].bottom).isEqualTo(62f)
        assertThat(canvas.rects[3].left).isEqualTo(70f)
        assertThat(canvas.rects[3].top).isEqualTo(80f)
        assertThat(canvas.rects[3].right).isEqualTo(80f)
        assertThat(canvas.rects[3].bottom).isEqualTo(86f)
        // 仅高亮档产出 1 个光晕精灵，深色主题使用 PLUS 混合模式。
        assertThat(canvas.bitmaps).hasSize(1)
        assertThat(canvas.bitmaps[0].blendMode).isEqualTo(BlendMode.PLUS)

        // 浅色主题光晕走 SRC_OVER。
        val lightCanvas = RecordingCanvas()
        batch.draw(canvas = lightCanvas, palette = palette, dark = false, blur = 3f)
        assertThat(lightCanvas.pathDraws).isEqualTo(0)
        assertThat(lightCanvas.bitmaps).hasSize(1)
        assertThat(lightCanvas.bitmaps[0].blendMode).isEqualTo(BlendMode.SRC_OVER)

        // reset 后再次绘制不产生任何矩形或精灵，不残留上一帧数据。
        batch.reset()
        val emptyCanvas = RecordingCanvas()
        batch.draw(canvas = emptyCanvas, palette = palette, dark = true, blur = 3f, offColor = Color(0x4033AAFF))
        assertThat(emptyCanvas.pathDraws).isEqualTo(0)
        assertThat(emptyCanvas.rects).isEmpty()
        assertThat(emptyCanvas.bitmaps).isEmpty()
    }

    @Test
    fun `rememberMotionClock 在非 RESUMED 生命周期与 LocalMotionPaused 遮挡时停钟不申请帧，恢复后无缝续接`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        val owner = ControlledLifecycleOwner(Lifecycle.State.STARTED)
        var paused by mutableStateOf(false)
        var running by mutableStateOf(true)
        var clockRef: MotionClock? = null
        var nowNanos = 1_000_000_000L

        fun settle() {
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
        }

        fun stepFrame(deltaMs: Long) {
            nowNanos += deltaMs * 1_000_000L
            frameClock.sendFrame(nowNanos)
            settle()
        }

        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalLifecycleOwner provides owner,
                    LocalMotionPaused provides paused,
                ) {
                    clockRef = rememberMotionClock(running = running)
                }
            }
            settle()
            val clock = requireNotNull(clockRef)

            // 1. 处于 STARTED（例如被 NavHost 压入后退栈）时不推进且停止后续帧申请。
            stepFrame(16)
            stepFrame(16)
            assertThat(clock.time).isEqualTo(0f)
            assertThat(frameClock.hasWaiters).isFalse()

            // 2. 进入 RESUMED：需要一帧重组挂载 LaunchedEffect，再一帧记录基准 last，下一帧起精确推进。
            owner.registry.currentState = Lifecycle.State.RESUMED
            settle()
            stepFrame(16) // 驱动重组与 LaunchedEffect 启动
            stepFrame(16) // 首帧仅对齐 last = now，不产生跳变
            assertThat(clock.time).isEqualTo(0f)
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(16)
            assertThat(clock.time).isWithin(1e-4f).of(0.016f)
            stepFrame(20)
            assertThat(clock.time).isWithin(1e-4f).of(0.036f)

            // 3. 切回 STARTED：立即停钟并取消帧申请，即使经过很长时间也不推进。
            owner.registry.currentState = Lifecycle.State.STARTED
            settle()
            stepFrame(16) // 驱动重组取消动画协程
            val frozenOnPause = clock.time
            assertThat(frameClock.hasWaiters).isFalse()
            stepFrame(5_000)
            assertThat(clock.time).isEqualTo(frozenOnPause)

            // 4. 回到 RESUMED：last 重置为 -1L，不把后台停留的 5 秒跳加进来，仅从下一帧精确续接。
            owner.registry.currentState = Lifecycle.State.RESUMED
            settle()
            stepFrame(16) // 驱动重组重启 LaunchedEffect
            stepFrame(5_000) // 首帧重置基准 last，即便间隔 5 秒也零跳变
            assertThat(clock.time).isEqualTo(frozenOnPause)
            stepFrame(25)
            assertThat(clock.time).isWithin(1e-4f).of(frozenOnPause + 0.025f)

            // 5. LocalMotionPaused 置为 true（外层 Sheet/Dialog 遮挡）：即便处于 RESUMED 也立即停钟不申请帧。
            paused = true
            settle()
            stepFrame(16)
            val frozenOnOccluded = clock.time
            assertThat(frameClock.hasWaiters).isFalse()
            stepFrame(2_000)
            assertThat(clock.time).isEqualTo(frozenOnOccluded)

            // 6. 解除遮挡后无缝续接且无大跳变。
            paused = false
            settle()
            stepFrame(16)
            stepFrame(1_000) // 首帧重置 last
            assertThat(clock.time).isEqualTo(frozenOnOccluded)
            stepFrame(20)
            assertThat(clock.time).isWithin(1e-4f).of(frozenOnOccluded + 0.020f)

            // 7. running 置为 false 后停钟不申请帧。
            running = false
            settle()
            stepFrame(16)
            val frozenOnStopped = clock.time
            assertThat(frameClock.hasWaiters).isFalse()
            stepFrame(100)
            assertThat(clock.time).isEqualTo(frozenOnStopped)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
        }
    }

    @Test
    fun `rememberMotionClock 在预览模式 LocalInspectionMode 下安全静止不申请帧`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)
        var clockRef: MotionClock? = null

        try {
            composition.setContent {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    clockRef = rememberMotionClock(running = true)
                }
            }
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
            frameClock.sendFrame(1_000_000_000L)
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
            frameClock.sendFrame(1_016_000_000L)
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()

            assertThat(requireNotNull(clockRef).time).isEqualTo(0f)
            assertThat(frameClock.hasWaiters).isFalse()
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
        }
    }

    @Test
    fun `LedBatch ComposeCanvas 默认走 GPU drawVertices 批处理：光晕与灯芯各仅 1 次提交且锁定 paint alpha 255`() {
        val batch = LedBatch(levels = 8, glowFrom = 4, colors = 2)
        val palette = listOf(Color(0xFF33AAFF), Color(0xFFFFAA33))
        // 交错插入不同尺寸与颜色的 5 颗亮灯，验证全部高斯光晕合为 1 次图集 drawVertices、灯芯合为 1 次无纹理 drawVertices。
        batch.dot(color = 0, intensity = 0.65f, x = 10f, y = 10f, size = 3f, glowSize = 5.4f)
        batch.dot(color = 0, intensity = 0.90f, x = 20f, y = 10f, size = 5f, glowSize = 9.0f)
        batch.dot(color = 1, intensity = 0.78f, x = 30f, y = 10f, size = 3f, glowSize = 5.4f)
        batch.dot(color = 0, intensity = 0.62f, x = 40f, y = 10f, size = 5f, glowSize = 9.0f)
        batch.dot(color = 1, intensity = 0.95f, x = 50f, y = 10f, size = 3f, glowSize = 5.4f)

        val darkRecording = RecordingCanvas()
        batch.draw(
            canvas = ComposeCanvas(darkRecording),
            palette = palette,
            dark = true,
            blur = 7.5f,
            whitenFrom = 6,
            glowAlpha = 0.7f,
        )

        assertThat(darkRecording.pathDraws).isEqualTo(0)
        assertThat(darkRecording.rects).isEmpty()
        assertThat(darkRecording.bitmaps).isEmpty()
        assertThat(darkRecording.verticesCalls).hasSize(2)

        val glowDraw = darkRecording.verticesCalls[0]
        assertThat(glowDraw.mode).isEqualTo(Canvas.VertexMode.TRIANGLES)
        assertThat(glowDraw.hasTexCoords).isTrue()
        assertThat(glowDraw.hasShader).isTrue()
        assertThat(glowDraw.isFilterBitmap).isTrue()
        assertThat(glowDraw.paintAlpha).isEqualTo(255)
        assertThat(glowDraw.paintColor).isEqualTo(0xFFFFFFFF.toInt())
        assertThat(glowDraw.blendMode).isEqualTo(BlendMode.PLUS)
        assertThat(glowDraw.vertexFloats).isEqualTo(5 * 4 * 2)
        assertThat(glowDraw.indexCount).isEqualTo(5 * 6)

        val coreDraw = darkRecording.verticesCalls[1]
        assertThat(coreDraw.mode).isEqualTo(Canvas.VertexMode.TRIANGLES)
        assertThat(coreDraw.hasTexCoords).isFalse()
        assertThat(coreDraw.hasShader).isFalse()
        assertThat(coreDraw.paintAlpha).isEqualTo(255)
        assertThat(coreDraw.blendMode).isEqualTo(BlendMode.SRC_OVER)
        assertThat(coreDraw.vertexFloats).isEqualTo(5 * 8 * 2)
        assertThat(coreDraw.indexCount).isEqualTo(5 * 30)

        // 浅色主题光晕走 SRC_OVER，且严格按 (color=0, level=4..7) -> (color=1, level=4..7) 层序提交。
        val lightRecording = RecordingCanvas()
        batch.draw(
            canvas = ComposeCanvas(lightRecording),
            palette = palette,
            dark = false,
            blur = 7.5f,
            whitenFrom = 6,
            glowAlpha = 0.7f,
        )
        assertThat(lightRecording.verticesCalls).hasSize(2)
        val lightGlow = lightRecording.verticesCalls[0]
        assertThat(lightGlow.blendMode).isEqualTo(BlendMode.SRC_OVER)
        // 前 3 颗属于 color 0（0x33AAFF，按 level 4 -> 5 -> 7 单调递增），后 2 颗属于 color 1（0xFFAA33，level 6 -> 7）。
        assertThat(lightGlow.firstColors[0] and 0x00FFFFFF).isEqualTo(0x33AAFF)
        assertThat(lightGlow.firstColors[4] and 0x00FFFFFF).isEqualTo(0x33AAFF)
        assertThat(lightGlow.firstColors[8] and 0x00FFFFFF).isEqualTo(0x33AAFF)
        assertThat(lightGlow.firstColors[0] ushr 24).isLessThan(lightGlow.firstColors[4] ushr 24)
        assertThat(lightGlow.firstColors[4] ushr 24).isLessThan(lightGlow.firstColors[8] ushr 24)
        assertThat(lightGlow.firstColors[12] and 0x00FFFFFF).isEqualTo(0xFFAA33)
        assertThat(lightGlow.firstColors[16] and 0x00FFFFFF).isEqualTo(0xFFAA33)
        assertThat(lightGlow.firstColors[12] ushr 24).isLessThan(lightGlow.firstColors[16] ushr 24)

        // 关闭 useGpuBatch（静态预览/Layoutlib 回退）时回落到原逐精灵路径且零 drawPath。
        val fallbackRecording = RecordingCanvas()
        batch.useGpuBatch = false
        batch.draw(
            canvas = ComposeCanvas(fallbackRecording),
            palette = palette,
            dark = true,
            blur = 7.5f,
            whitenFrom = 6,
            glowAlpha = 0.7f,
        )
        assertThat(fallbackRecording.pathDraws).isEqualTo(0)
        assertThat(fallbackRecording.verticesCalls).isEmpty()
        assertThat(fallbackRecording.rects).hasSize(5)
        assertThat(fallbackRecording.bitmapRefs).hasSize(5)
    }

    @Test
    fun `SpriteQuadBatch、AaRibbonBatch 与 SolidQuadBatch 超单批上限时自动分片提交且零 Short 溢出`() {
        val recording = RecordingCanvas()
        val compose = ComposeCanvas(recording)
        val atlas = MotionSpriteAtlas.commitTexture()

        // 超过 8,000 Quads：自动拆为 8,000 + 200 两次 drawVertices。
        val sprites = SpriteQuadBatch()
        repeat(MAX_SPRITE_QUADS_PER_DRAW + 200) { idx ->
            sprites.addDisk(idx * 0.1f, 10f, 3f, 0x33AAFF, 0.5f)
        }
        sprites.flush(compose, atlas, additive = false)
        assertThat(recording.verticesCalls).hasSize(2)
        assertThat(recording.verticesCalls[0].indexCount).isEqualTo(MAX_SPRITE_QUADS_PER_DRAW * 6)
        assertThat(recording.verticesCalls[1].indexCount).isEqualTo(200 * 6)

        // 超过 4,000 条羽化丝线：自动拆为 4,000 + 15 两次 drawVertices。
        recording.verticesCalls.clear()
        val ribbons = AaRibbonBatch()
        repeat(MAX_RIBBONS_PER_DRAW + 15) { idx ->
            ribbons.addSegment(0f, idx.toFloat(), 10f, idx.toFloat(), 1.5f, 0x88CCFF, 0.7f, roundCap = true)
        }
        ribbons.flush(compose, additive = false)
        assertThat(recording.verticesCalls).hasSize(2)
        assertThat(recording.verticesCalls[0].indexCount).isEqualTo(MAX_RIBBONS_PER_DRAW * 18)
        assertThat(recording.verticesCalls[1].indexCount).isEqualTo(15 * 18)

        // 超过 4,000 颗解析 AA 矩形：自动拆为 4,000 + 25 两次 drawVertices。
        recording.verticesCalls.clear()
        val rects = SolidQuadBatch()
        repeat(MAX_AA_RECTS_PER_DRAW + 25) { idx ->
            rects.addRect(idx.toFloat(), 0f, idx + 2f, 2f, 0xCC33AAFF.toInt())
        }
        rects.flush(compose, additive = false)
        assertThat(recording.verticesCalls).hasSize(2)
        assertThat(recording.verticesCalls[0].indexCount).isEqualTo(MAX_AA_RECTS_PER_DRAW * 30)
        assertThat(recording.verticesCalls[1].indexCount).isEqualTo(25 * 30)
    }

    @Test
    fun `rememberMotionClock 启用节流时帧间真实挂起不向 FrameClock 空转申请帧，并支持 shouldPublish 抑制重绘`() = runTest {
        assertThat(motionThrottleDelayMs(0L)).isEqualTo(0L)
        assertThat(motionThrottleDelayMs(33_333_333L)).isEqualTo(30L)
        assertThat(motionThrottleDelayMs(16_666_667L)).isEqualTo(13L)

        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)
        val owner = ControlledLifecycleOwner(Lifecycle.State.RESUMED)
        var publishAllowed = true
        var clockRef: MotionClock? = null
        var nowNanos = 1_000_000_000L

        fun settle() {
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
        }

        fun stepFrame(deltaMs: Long) {
            nowNanos += deltaMs * 1_000_000L
            frameClock.sendFrame(nowNanos)
            settle()
        }

        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalLifecycleOwner provides owner,
                    LocalMotionPaused provides false,
                ) {
                    clockRef = rememberMotionClock(
                        running = true,
                        frameIntervalNanos = { 33_333_333L },
                        shouldPublish = { publishAllowed },
                    )
                }
            }
            settle()
            val clock = requireNotNull(clockRef)

            // 首帧对齐基准后立即进入 30ms 真实挂起，期间不向 FrameClock 注册 waiter。
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isFalse()
            advanceTimeBy(20L)
            testScheduler.runCurrent()
            assertThat(frameClock.hasWaiters).isFalse()

            // 满 30ms 唤醒并请求单帧推进。
            advanceTimeBy(10L)
            testScheduler.runCurrent()
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(33L)
            assertThat(clock.time).isWithin(1e-4f).of(0.033f)
            assertThat(frameClock.hasWaiters).isFalse()

            // shouldPublish 返回 false 时不写入快照 time，避免触发无意义 Canvas 失效。
            publishAllowed = false
            val held = clock.time
            advanceTimeBy(30L)
            testScheduler.runCurrent()
            stepFrame(33L)
            assertThat(clock.time).isEqualTo(held)

            // 恢复 publish 后直接反映真实累计时长。
            publishAllowed = true
            advanceTimeBy(30L)
            testScheduler.runCurrent()
            stepFrame(33L)
            assertThat(clock.time).isWithin(1e-4f).of(0.099f)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
        }
    }
}
