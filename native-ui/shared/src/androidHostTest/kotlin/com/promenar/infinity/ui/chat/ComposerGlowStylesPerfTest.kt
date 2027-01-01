package com.promenar.infinity.ui.chat

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.GenerationMotionPhase
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import kotlin.math.hypot
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 验证 [ComposerGlowStyles] 的零 Path 软光栅改造、[PointList] 复用及 [RadialGradient]/[LinearGradient] 缓存。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComposerGlowStylesPerfTest {

    private class RecordingCanvas : Canvas() {
        var rectDraws = 0
        var pathDraws = 0
        var verticesBatches = 0
        var totalVertices = 0
        var pointBatches = 0
        var totalPointFloats = 0
        val drawnPoints = mutableListOf<Pair<Float, Float>>()
        val pointStyles = mutableListOf<Triple<Paint.Style, Paint.Cap, Float>>()
        val circleCenters = mutableListOf<Triple<Float, Float, Float>>()
        val circleShaders = mutableListOf<Shader?>()
        var saves = 0
        var restores = 0

        override fun save(): Int {
            saves++
            return super.save()
        }

        override fun restore() {
            restores++
            super.restore()
        }

        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
            rectDraws++
        }

        override fun drawPath(path: Path, paint: Paint) {
            pathDraws++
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
            verticesBatches++
            totalVertices += vertexCount / 2
        }

        override fun drawCircle(cx: Float, cy: Float, radius: Float, paint: Paint) {
            circleCenters += Triple(cx, cy, radius)
            circleShaders += paint.shader
        }

        override fun drawPoints(pts: FloatArray, offset: Int, count: Int, paint: Paint) {
            pointBatches++
            totalPointFloats += count
            pointStyles += Triple(paint.style, paint.strokeCap, paint.strokeWidth)
            var i = offset
            val end = offset + count
            while (i + 1 < end) {
                drawnPoints += pts[i] to pts[i + 1]
                i += 2
            }
        }
    }

    @Test
    fun `PointList 支持动态扩容并在 clear 后复用底层数组不重分配`() {
        val points = PointList(initialCapacity = 2)
        assertThat(points.isEmpty).isTrue()
        for (i in 0 until 50) {
            points.add(i * 1.5f, i * 2.5f)
        }
        assertThat(points.count).isEqualTo(50)
        assertThat(points.isEmpty).isFalse()
        assertThat(points.data[49 * 2]).isEqualTo(49 * 1.5f)
        assertThat(points.data[49 * 2 + 1]).isEqualTo(49 * 2.5f)

        val backing = points.data
        points.clear()
        assertThat(points.isEmpty).isTrue()
        assertThat(points.count).isEqualTo(0)
        for (i in 0 until 50) {
            points.add(1f, 2f)
        }
        assertThat(points.data).isSameInstanceAs(backing)
    }

    @Test
    fun `ComposerLightsPainter 按 rgb 与 radius 缓存原点 RadialGradient 且忽略入参 alpha`() {
        val painter = ComposerLightsPainter()
        val cyanFull = Color(0xFF22D3EE)
        val cyanHalf = cyanFull.copy(alpha = 0.25f)
        val amber = Color(0xFFF59E0B)

        val first = painter.meshGlowShader(cyanFull, 66f)
        val sameRgbDifferentAlpha = painter.meshGlowShader(cyanHalf, 66f)
        val differentColor = painter.meshGlowShader(amber, 66f)
        val differentRadius = painter.meshGlowShader(cyanFull, 88f)

        assertThat(sameRgbDifferentAlpha).isSameInstanceAs(first)
        assertThat(differentColor).isNotSameInstanceAs(first)
        assertThat(differentRadius).isNotSameInstanceAs(first)
        // 再次请求不同颜色和半径仍然命中原缓存实例。
        assertThat(painter.meshGlowShader(amber.copy(alpha = 0.1f), 66f)).isSameInstanceAs(differentColor)
        assertThat(painter.meshGlowShader(cyanFull, 88f)).isSameInstanceAs(differentRadius)
    }

    @Test
    fun `ComposerOutlinePaints 缓存贴边 LinearGradient，参数不变时零重新分配`() {
        val paints = ComposerOutlinePaints()
        val colorA = Color(0xFF38BDF8).toArgb()
        val colorB = Color(0xFFA855F7).toArgb()

        val first = paints.edgeGradient(400f, 120f, colorA, colorB)
        val hit = paints.edgeGradient(400f, 120f, colorA, colorB)
        val resized = paints.edgeGradient(420f, 120f, colorA, colorB)
        val recolored = paints.edgeGradient(420f, 120f, colorB, colorA)

        assertThat(hit).isSameInstanceAs(first)
        assertThat(resized).isNotSameInstanceAs(first)
        assertThat(recolored).isNotSameInstanceAs(resized)
    }

    @Test
    fun `点阵屏底格与波形帧全程走 drawRect 零 drawPath`() {
        val painter = ComposerLightsPainter()
        val motion = GenerationMotion(GenerationMotion.Source.DEMO).apply {
            repeat(30) { step(1f / 60f) }
        }
        val palette = MotionPalette(
            a = Color(0xFF38BDF8),
            b = Color(0xFFF59E0B),
            approval = Color(0xFFFB923C),
            mid = Color(0xFF818CF8),
            hot = Color(0xFFE0F2FE),
            outline = Color(0xFF475569),
            muted = Color(0xFF94A3B8),
            dark = true,
        )
        val canvas = RecordingCanvas()
        drawScopeGrid(canvas, k = 3f, sx = 0f, sy = 0f, cols = 24, rows = 7, palette = palette, p = painter)
        drawScopeFrame(
            native = canvas,
            k = 3f,
            sx = 0f,
            sy = 0f,
            cols = 32,
            rows = 7,
            phase = GenerationMotionPhase.STREAM,
            alpha = 1f,
            t = 1.5f,
            motion = motion,
            palette = palette,
            p = painter,
            digits = true,
        )

        assertThat(canvas.pathDraws).isEqualTo(0)
        // 灯珠渲染已升级为 GPU drawVertices 批处理：全程零 drawPath，并按顶点批次绘制所有点阵底格与波形灯珠。
        assertThat(canvas.verticesBatches).isGreaterThan(0)
        assertThat(canvas.totalVertices).isGreaterThan(24 * 7 * 4)
    }

    @Test
    fun `网孔背光 drawMesh 全程走 drawPoints 抗锯齿圆点与原点平移缓存渐变，避开停止键且零 drawPath`() {
        val painter = ComposerLightsPainter()
        val state = ComposerGlowState().apply {
            act = 0.85f
            timeSeconds = 1.25f
        }
        val palette = MotionPalette(
            a = Color(0xFF38BDF8),
            b = Color(0xFFF59E0B),
            approval = Color(0xFFFB923C),
            mid = Color(0xFF818CF8),
            hot = Color(0xFFE0F2FE),
            outline = Color(0xFF475569),
            muted = Color(0xFF94A3B8),
            dark = true,
        )
        val density = 3f
        val width = 1080f
        val height = 360f
        val drawScope = CanvasDrawScope()

        val frame1 = RecordingCanvas()
        val composeCanvas1 = ComposeCanvas(frame1)
        drawScope.draw(Density(density), LayoutDirection.Ltr, composeCanvas1, Size(width, height)) {
            drawMesh(composeCanvas1, GenerationMotionPhase.STREAM, alpha = 1f, t = 1.25f, state = state, palette = palette, p = painter)
        }

        assertThat(frame1.pathDraws).isEqualTo(0)
        assertThat(frame1.pointBatches).isGreaterThan(0)
        assertThat(frame1.drawnPoints).isNotEmpty()
        assertThat(frame1.saves).isEqualTo(frame1.restores)
        // 所有网孔圆点都应使用 STROKE + ROUND 且直径精确为 2 * 0.85 * density。
        frame1.pointStyles.forEach { (style, cap, strokeWidth) ->
            assertThat(style).isEqualTo(Paint.Style.STROKE)
            assertThat(cap).isEqualTo(Paint.Cap.ROUND)
            assertThat(strokeWidth).isWithin(1e-4f).of(0.85f * density * 2f)
        }
        // 所有柔光晕都在原点 (0, 0) 绘制并复用 RadialGradient。
        assertThat(frame1.circleCenters).isNotEmpty()
        frame1.circleCenters.forEach { (cx, cy, r) ->
            assertThat(cx).isEqualTo(0f)
            assertThat(cy).isEqualTo(0f)
            assertThat(r).isWithin(1e-4f).of(22f * density)
        }
        frame1.circleShaders.forEach { assertThat(it).isInstanceOf(RadialGradient::class.java) }
        // 所有网孔必须严格避开停止键圆域（半径 21dp）。
        val (sx, sy) = composerStopCenter(width, height, density)
        val minStopDistance = 21f * density - 1e-3f
        frame1.drawnPoints.forEach { (x, y) ->
            assertThat(hypot(x - sx, y - sy)).isAtLeast(minStopDistance)
        }

        // 连续第二帧复用同一组 RadialGradient 实例（无每帧重分配）。
        val frame2 = RecordingCanvas()
        val composeCanvas2 = ComposeCanvas(frame2)
        drawScope.draw(Density(density), LayoutDirection.Ltr, composeCanvas2, Size(width, height)) {
            drawMesh(composeCanvas2, GenerationMotionPhase.STREAM, alpha = 0.8f, t = 1.27f, state = state, palette = palette, p = painter)
        }
        val firstFrameShaders = frame1.circleShaders.filterNotNull().toSet()
        assertThat(frame2.circleShaders).isNotEmpty()
        frame2.circleShaders.filterNotNull().forEach { shader ->
            assertThat(firstFrameShaders.any { it === shader }).isTrue()
        }
    }

    @Test
    fun `灯珠与浮岛流光核心源码彻底移除 android graphics Path CPU 软光栅`() {
        val nativeUiRoot = findNativeUiRoot()
        val targets = listOf(
            "ui/common/motion/LedPainter.kt",
            "ui/chat/EmptyChatStyles.kt",
            "ui/chat/ComposerGlowStyles.kt",
            "ui/chat/ComposerGlowStylesAndroid.kt",
            "ui/chat/ComposerGlowStylesDesktop.kt",
        )
        val pathImport = Regex("""import\s+android\.graphics\.Path\b""")
        val pathDraw = Regex("""\.drawPath\s*\(""")
        for (rel in targets) {
            val content = resolveSharedSource(nativeUiRoot, rel).readText()
            assertThat(pathImport.containsMatchIn(content)).isFalse()
            assertThat(pathDraw.containsMatchIn(content)).isFalse()
        }
    }
}
