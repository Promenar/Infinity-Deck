package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.promenar.infinity.ui.common.motion.AaRibbonBatch
import com.promenar.infinity.ui.common.motion.LedBatch
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.MotionSpriteAtlas
import com.promenar.infinity.ui.common.motion.SolidQuadBatch
import com.promenar.infinity.ui.common.motion.SpriteQuadBatch
import com.promenar.infinity.ui.common.motion.packVertexArgb
import com.promenar.infinity.ui.common.motion.resolveMotionPalette
import kotlin.math.abs
import kotlin.math.log10
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Test

/**
 * E5 离线真 Skia 像素等价单测：
 * 在同一 Skia N32 Premul 光栅表面分别渲染参考路径（`useGpuBatch = false`）与 GPU `drawVertices` 批处理路径（`useGpuBatch = true`），
 * 覆盖 LedMorph 四阶段（WORD / MORPH / RING / GATHER）× 深浅双色，以及光晕/圆盘/羽化丝线/解析 AA 矩形单原语等价与零溢出检查。
 */
class LedMorphPixelEquivalenceTest {

    private data class PixelDiffReport(
        val meanAbsRgb: Double,
        val p99AbsChannel: Int,
        val psnrDb: Double,
        val energyRatio: Double,
        val refActivePixels: Int,
        val gpuActivePixels: Int,
    )

    private fun renderPixels(
        width: Int,
        height: Int,
        density: Float,
        backgroundArgb: Int,
        block: DrawScope.() -> Unit,
    ): ByteArray {
        val surface = Surface.makeRasterN32Premul(width, height)
        val bitmap = Bitmap()
        try {
            val skiaCanvas = surface.canvas
            skiaCanvas.clear(backgroundArgb)
            val scope = CanvasDrawScope()
            scope.draw(
                density = Density(density),
                layoutDirection = LayoutDirection.Ltr,
                canvas = skiaCanvas.asComposeCanvas(),
                size = Size(width.toFloat(), height.toFloat()),
                block = block,
            )
            val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
            check(bitmap.allocPixels(info)) { "无法分配读取位图" }
            check(surface.readPixels(bitmap, 0, 0)) { "无法读取 Skia 表面像素" }
            return requireNotNull(bitmap.readPixels(info, width * 4, 0, 0)) { "读取像素字节失败" }
        } finally {
            bitmap.close()
            surface.close()
        }
    }

    private fun comparePixels(ref: ByteArray, gpu: ByteArray, backgroundArgb: Int): PixelDiffReport {
        require(ref.size == gpu.size && ref.size % 4 == 0)
        val bgB = backgroundArgb and 0xFF
        val bgG = (backgroundArgb ushr 8) and 0xFF
        val bgR = (backgroundArgb ushr 16) and 0xFF
        val pixelCount = ref.size / 4
        var sumAbs = 0L
        var sumSq = 0L
        var refEnergy = 0L
        var gpuEnergy = 0L
        var refActive = 0
        var gpuActive = 0
        val hist = IntArray(256)
        var i = 0
        while (i < ref.size) {
            val rb = ref[i].toInt() and 0xFF
            val rg = ref[i + 1].toInt() and 0xFF
            val rr = ref[i + 2].toInt() and 0xFF
            val gb = gpu[i].toInt() and 0xFF
            val gg = gpu[i + 1].toInt() and 0xFF
            val gr = gpu[i + 2].toInt() and 0xFF

            val db = abs(rb - gb)
            val dg = abs(rg - gg)
            val dr = abs(rr - gr)
            sumAbs += (db + dg + dr).toLong()
            sumSq += (db * db + dg * dg + dr * dr).toLong()
            hist[db]++
            hist[dg]++
            hist[dr]++

            val refDelta = abs(rb - bgB) + abs(rg - bgG) + abs(rr - bgR)
            val gpuDelta = abs(gb - bgB) + abs(gg - bgG) + abs(gr - bgR)
            refEnergy += refDelta.toLong()
            gpuEnergy += gpuDelta.toLong()
            if (refDelta > 3) refActive++
            if (gpuDelta > 3) gpuActive++
            i += 4
        }
        val channelCount = pixelCount * 3L
        val meanAbs = sumAbs.toDouble() / channelCount
        val mse = sumSq.toDouble() / channelCount
        val psnr = if (mse <= 1e-12) 99.0 else 10.0 * log10((255.0 * 255.0) / mse)
        val targetRank = (channelCount * 99L) / 100L
        var acc = 0L
        var p99 = 0
        for (v in 0..255) {
            acc += hist[v]
            if (acc >= targetRank) {
                p99 = v
                break
            }
        }
        val ratio = if (refEnergy > 0L) gpuEnergy.toDouble() / refEnergy.toDouble() else 1.0
        return PixelDiffReport(
            meanAbsRgb = meanAbs,
            p99AbsChannel = p99,
            psnrDb = psnr,
            energyRatio = ratio,
            refActivePixels = refActive,
            gpuActivePixels = gpuActive,
        )
    }

    private fun testPalette(dark: Boolean): MotionPalette = resolveMotionPalette(
        primary = Color(0xFF4BA3FF),
        tertiary = Color(0xFFFFB74D),
        warning = Color(0xFFFFB74D),
        outlineVariant = if (dark) Color(0xFF3A4150) else Color(0xFFBFC6D4),
        onSurfaceVariant = if (dark) Color(0xFF9EA8B8) else Color(0xFF5A6475),
        dark = dark,
    )

    private fun syntheticWordmarkMask(widthPx: Int, heightPx: Int, density: Float): WordmarkMask {
        val w = (widthPx / density).toInt().coerceAtLeast(60)
        val h = (heightPx / density).toInt().coerceAtLeast(40)
        val alpha = ByteArray(w * h)
        fun fill(x0: Int, y0: Int, x1: Int, y1: Int) {
            for (y in y0.coerceIn(0, h) until y1.coerceIn(0, h)) {
                val off = y * w
                for (x in x0.coerceIn(0, w) until x1.coerceIn(0, w)) {
                    alpha[off + x] = 0xFF.toByte()
                }
            }
        }
        // 模拟多笔画品牌字标，覆盖横向全幅与多高度分布。
        val cy = h / 2
        fill(w / 10, cy - 12, w * 9 / 10, cy - 4)
        fill(w / 10, cy + 4, w * 9 / 10, cy + 12)
        for (bar in 0..5) {
            val bx = w / 8 + bar * (w * 3 / 20)
            fill(bx, cy - 22, bx + 10, cy + 22)
        }
        return WordmarkMask(alpha, w, h, centerY = heightPx * 0.5f)
    }

    @Test
    fun `LedBatch 高斯光晕与解析 AA 灯芯在深色 PLUS 与浅色 SRC_OVER 下均与参考渲染逐像素等价`() {
        val w = 360
        val h = 180
        val density = 2.5f
        for (dark in listOf(true, false)) {
            val bg = if (dark) 0xFF0A0D12.toInt() else 0xFFF4F6FA.toInt()
            val palette = testPalette(dark)

            fun render(useGpuBatch: Boolean): ByteArray = renderPixels(w, h, density, bg) {
                val batch = LedBatch(levels = 8, glowFrom = 4, useGpuBatch = useGpuBatch)
                for (i in 0 until 120) {
                    val x = 24f + (i % 15) * 21.3f
                    val y = 22f + (i / 15) * 19.7f
                    val intensity = ((i % 8) + 0.5f) / 8f
                    val bead = (0.8f + (i % 5) * 0.25f) * density
                    batch.dot(if (i % 7 == 0) 1 else 0, intensity, x, y, bead, bead * 1.8f)
                }
                batch.offRect(12f, 12f, 6f, 6f)
                drawIntoCanvas { canvas ->
                    batch.draw(
                        canvas = canvas,
                        palette = palette.leds,
                        dark = dark,
                        blur = 2.5f * density,
                        offColor = palette.off,
                        whitenFrom = 6,
                        glowAlpha = 0.7f,
                    )
                }
            }

            val report = comparePixels(render(useGpuBatch = false), render(useGpuBatch = true), bg)
            assertThat(report.gpuActivePixels).isGreaterThan(500)
            assertThat(report.meanAbsRgb).isLessThan(0.8)
            assertThat(report.p99AbsChannel).isAtMost(4)
            assertThat(report.psnrDb).isAtLeast(40.0)
            assertThat(report.energyRatio).isWithin(0.05).of(1.0)
        }
    }

    @Test
    fun `径向光晕、3 档 AA 圆盘、解析 AA 羽化丝线与解析 AA 矩形单原语像素等价`() {
        val w = 320
        val h = 240
        val density = 2.5f
        val bg = 0xFF0C1018.toInt()
        val iceColor = Color(0xFF66C2FF)
        val amberColor = Color(0xFFFFB74D)
        val iceRgb = iceColor.toArgb() and 0x00FFFFFF
        val amberRgb = amberColor.toArgb() and 0x00FFFFFF

        val ref = renderPixels(w, h, density, bg) {
            // 1. 径向光晕（strand 与 spark 两档）
            val strandBrush = Brush.radialGradient(
                listOf(iceColor.copy(alpha = 0.09f), iceColor.copy(alpha = 0.043f), Color.Transparent),
                Offset(80f, 80f),
                64f,
            )
            drawCircle(strandBrush, 64f, Offset(80f, 80f), alpha = 0.9f)
            val sparkBrush = Brush.radialGradient(
                listOf(amberColor.copy(alpha = 0.50f), amberColor.copy(alpha = 0.08f), Color.Transparent),
                Offset(220f, 80f),
                48f,
            )
            drawCircle(sparkBrush, 48f, Offset(220f, 80f), alpha = 0.85f)
            // 2. 3 档半径圆盘
            drawCircle(iceColor, 1.8f, Offset(40f, 180f), alpha = 0.8f)
            drawCircle(iceColor, 6.2f, Offset(85f, 180f), alpha = 0.6f)
            drawCircle(iceColor, 18.5f, Offset(145f, 180f), alpha = 0.35f)
            // 3. 细线与斜线
            drawLine(iceColor, Offset(190f, 155f), Offset(295f, 178f), strokeWidth = 1.6f, alpha = 0.8f, cap = StrokeCap.Round)
            drawLine(amberColor, Offset(190f, 200f), Offset(295f, 212f), strokeWidth = 0.7f, alpha = 0.7f)
            // 4. 亚像素矩形
            drawRect(iceColor.copy(alpha = 0.9f), Offset(240.3f, 130.7f), Size(3.2f, 3.2f))
        }

        val gpu = renderPixels(w, h, density, bg) {
            drawIntoCanvas { canvas ->
                val sprites = SpriteQuadBatch()
                sprites.addRadialHalo(MotionSpriteAtlas.radialStrandSlot, 80f, 80f, 64f, iceRgb, 0.09f * 0.9f)
                sprites.addRadialHalo(MotionSpriteAtlas.radialSparkSlot, 220f, 80f, 48f, amberRgb, 0.50f * 0.85f)
                sprites.addDisk(40f, 180f, 1.8f, iceRgb, 0.8f)
                sprites.addDisk(85f, 180f, 6.2f, iceRgb, 0.6f)
                sprites.addDisk(145f, 180f, 18.5f, iceRgb, 0.35f)
                sprites.flush(canvas, MotionSpriteAtlas.commitTexture(), additive = false)

                val ribbons = AaRibbonBatch()
                ribbons.addSegment(190f, 155f, 295f, 178f, 1.6f, iceRgb, 0.8f, roundCap = true)
                ribbons.addSegment(190f, 200f, 295f, 212f, 0.7f, amberRgb, 0.7f, roundCap = false)
                ribbons.flush(canvas, additive = false)

                val rects = SolidQuadBatch()
                rects.addRect(240.3f, 130.7f, 243.5f, 133.9f, packVertexArgb(iceRgb, 0.9f))
                rects.flush(canvas, additive = false)
            }
        }

        val report = comparePixels(ref, gpu, bg)
        assertThat(report.gpuActivePixels).isGreaterThan(1000)
        assertThat(report.meanAbsRgb).isLessThan(1.0)
        assertThat(report.p99AbsChannel).isAtMost(6)
        assertThat(report.psnrDb).isAtLeast(38.0)
        assertThat(report.energyRatio).isWithin(0.06).of(1.0)
    }

    @Test
    fun `LedMorph 四阶段 WORD_MORPH_RING_GATHER × 深浅双色全管线像素等价且零 NaN 零退化`() {
        val w = 540
        val h = 270
        val density = 2.5f
        val particleScale = 1f
        val columns = mobiusLedColumns(particleScale)
        val mask = syntheticWordmarkMask(w, h, density)
        val precomputed = buildLedMorphBeads(mask, w.toFloat(), density, columns, mobiusRadius(w.toFloat(), h.toFloat()))

        // 四个典型时刻：WORD(1.3s)、MORPH(4.1s)、RING(6.8s)、GATHER(11.4s)。
        val stageTimes = listOf(
            "WORD" to 1.3f,
            "MORPH" to 4.1f,
            "RING" to 6.8f,
            "GATHER" to 11.4f,
        )

        for (dark in listOf(true, false)) {
            val bg = if (dark) 0xFF0A0D12.toInt() else 0xFFF5F7FB.toInt()
            val palette = testPalette(dark)

            for ((stageName, clockSec) in stageTimes) {
                fun renderStage(useGpuBatch: Boolean): ByteArray {
                    val scene = LedMorphScene(particleScale)
                    // 预热上一帧使 MORPH / GATHER 的运动拖尾（hasHistory = true）同时受检。
                    val prevClock = (clockSec - 0.016f).coerceAtLeast(0f)
                    scene.clock = prevClock
                    scene.bandClock = prevClock
                    renderPixels(w, h, density, bg) {
                        drawLedMorph(
                            scene = scene,
                            precomputedBeads = precomputed,
                            centerY = h * 0.5f,
                            t = prevClock,
                            delta = 0f,
                            tapped = false,
                            palette = palette,
                            particleScale = particleScale,
                            useGpuBatch = useGpuBatch,
                        )
                    }
                    return renderPixels(w, h, density, bg) {
                        drawLedMorph(
                            scene = scene,
                            precomputedBeads = precomputed,
                            centerY = h * 0.5f,
                            t = clockSec,
                            delta = 0.016f,
                            tapped = false,
                            palette = palette,
                            particleScale = particleScale,
                            useGpuBatch = useGpuBatch,
                        )
                    }
                }

                val ref = renderStage(useGpuBatch = false)
                val gpu = renderStage(useGpuBatch = true)
                val report = comparePixels(ref, gpu, bg)
                val tag = "${if (dark) "dark" else "light"}/$stageName"

                assertWithMessage("$tag refActivePixels").that(report.refActivePixels).isGreaterThan(1000)
                assertWithMessage("$tag gpuActivePixels").that(report.gpuActivePixels).isGreaterThan(1000)
                assertWithMessage("$tag meanAbsRgb").that(report.meanAbsRgb).isLessThan(2.5)
                assertWithMessage("$tag p99AbsChannel").that(report.p99AbsChannel).isAtMost(14)
                assertWithMessage("$tag psnrDb").that(report.psnrDb).isAtLeast(32.0)
                assertWithMessage("$tag energyRatio").that(report.energyRatio).isWithin(0.10).of(1.0)
            }
        }
    }
}
