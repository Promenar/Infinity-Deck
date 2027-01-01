package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.promenar.infinity.ui.common.motion.AaRibbonBatch
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.MotionSpriteAtlas
import com.promenar.infinity.ui.common.motion.SpriteQuadBatch
import com.promenar.infinity.ui.common.motion.Tau
import com.promenar.infinity.ui.common.motion.isInspectionFallbackRenderer
import com.promenar.infinity.ui.common.motion.pow14
import com.promenar.infinity.ui.theme.InfinityPureWhite
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** 星洄复用同一帧的灯珠投影。按环带位置存取，不受字形中灯珠排列顺序的影响。 */
internal class LedMorphFilaments(private val columns: Int) {
    private val lanes = MobiusLedLanes
    private val count = columns * lanes
    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val depth = FloatArray(count)
    private val intensity = FloatArray(count)
    private val shape = FloatArray(count)
    private val flare = FloatArray(count)
    private val lastX = FloatArray(count)
    private val lastY = FloatArray(count)
    private val spread = FloatArray(count) { sin(331.47f * it).let { v -> v * v } }
    private val anchors = floatArrayOf(-.3f, .76f, 2.7f, 5f, 6.23f)

    // 静态预计算三角表：绘制阶段仅做和角公式，将每帧 ~3,160 次 sin/cos 压缩至 ~20 次。
    private val sinU = FloatArray(columns + 1) { j -> sin(j * Tau / columns) }
    private val cosU = FloatArray(columns + 1) { j -> cos(j * Tau / columns) }
    private val sin2U = FloatArray(columns + 1) { j -> sin(2f * j * Tau / columns) }
    private val cos2U = FloatArray(columns + 1) { j -> cos(2f * j * Tau / columns) }
    private val driftCount = (count + 2) / 3
    private val cosDriftX = FloatArray(driftCount) { k -> cos(k * 3 * 71.4f) }
    private val sinDriftX = FloatArray(driftCount) { k -> sin(k * 3 * 71.4f) }
    private val sinDriftY = FloatArray(driftCount) { k -> sin(k * 3 * 21.13f) }
    private val cosDriftY = FloatArray(driftCount) { k -> cos(k * 3 * 21.13f) }
    private val sinWave = FloatArray(columns) { col -> sin(col * lanes * .917f) }
    private val cosWave = FloatArray(columns) { col -> cos(col * lanes * .917f) }
    private val overCount = (count + 22) / 23
    private val cosOver = FloatArray(overCount) { k -> cos(k * 23 * 4.411f) }
    private val sinOver = FloatArray(overCount) { k -> sin(k * 23 * 4.411f) }

    // 零每帧堆分配的 GPU 批处理提交器。
    private val ribbonBatch = AaRibbonBatch(initialSegments = 1024)
    private val spriteBatch = SpriteQuadBatch(initialQuads = 1024)
    private val overDiskBatch = SpriteQuadBatch(initialQuads = 256)

    private var colors: Optics? = null
    private var hasHistory = false

    /** 莫比乌斯带的尾端反接第一列。 */
    fun index(column: Int, lane: Int): Int =
        if (column == columns) lanes - 1 - lane else column * lanes + lane

    fun sample(i: Int, u: Float, v: Float, e: Float, z: Float, level: Float, fly: Float): Float {
        x[i] = u
        y[i] = v
        depth[i] = z
        shape[i] = e
        intensity[i] = level
        flare[i] = fly
        val edge = mobiusLedV(i % lanes)
        return .19f * (1 - e) + e * (.064f + .25f * z * z * (.32f + edge * edge)) + .14f * fly
    }

    private fun optics(palette: MotionPalette): Optics =
        colors?.takeIf { it.palette == palette } ?: Optics(palette).also { colors = it }

    /**
     * GPU 批处理星洄丝线，严格保留原始前后序：
     * ① strand 0–1 线（1 次 `AaRibbonBatch`）→ ② strand 2 径向光晕（1 次 `SpriteQuadBatch`）→ ③ strand 2–4 线（1 次 `AaRibbonBatch`）。
     */
    private fun strandsGpu(
        canvas: Canvas,
        c: Optics,
        band: Float,
        width: Float,
        k: Float,
        sinBand16: Float,
        cosBand16: Float,
    ) {
        val limit = width * width * .003f
        val band08 = band * .8f
        val sinBand08 = sin(band08)
        val cosBand08 = cos(band08)
        val strandHaloSlot = MotionSpriteAtlas.radialStrandSlot

        fun emitStrand(strand: Int, collectStrand2Halos: Boolean) {
            var hasPrev = false
            var prevX = 0f
            var prevY = 0f
            val edge = strand == 0 || strand == anchors.lastIndex
            val phase = band * (.48f + .17f * strand) + strand * 1.3f
            val sinPhase = sin(phase)
            val cosPhase = cos(phase)
            val anchor = anchors[strand]
            val amp = if (edge) .18f else .72f
            val haloWidth = 2.8f * k
            val coreWidth = k * (if (edge) .94f else .53f)
            val coreRgb = if (edge) c.beamRgb else c.iceRgb
            for (j in 0..columns) {
                val f = anchor + amp * (sin2U[j] * cosPhase + cos2U[j] * sinPhase)
                val lane = f.toInt().coerceIn(0, lanes - 2)
                val i = index(j, lane)
                val n = index(j, lane + 1)
                val e = min(shape[i], shape[n])
                if (e < .975f) {
                    hasPrev = false
                    continue
                }
                val s = f - lane
                val ptX = x[i] + (x[n] - x[i]) * s
                val ptY = y[i] + (y[n] - y[i]) * s
                if (hasPrev) {
                    val dx = ptX - prevX
                    val dy = ptY - prevY
                    if (dx * dx + dy * dy < limit) {
                        val wave = .5f + .5f * (sin2U[j] * cosBand16 - cos2U[j] * sinBand16)
                        val light = wave * wave * wave * wave
                        val fade = ((e - .975f) * 40f).coerceIn(0f, 1f)
                        val d = depth[i] * depth[i]
                        val a = fade * (.18f + .66f * d) * (.49f + .51f * light)
                        if (edge) {
                            ribbonBatch.addSegment(prevX, prevY, ptX, ptY, haloWidth, c.iceRgb, a * .32f, roundCap = false)
                        }
                        if (collectStrand2Halos && j % 2 == 0) {
                            val visibility = fade * light * light * (.35f + .65f * d)
                            if (visibility > .01f) {
                                val irisRgb = if (sinU[j] * cosBand08 - cosU[j] * sinBand08 < 0f) c.iceRgb else c.warmRgb
                                spriteBatch.addRadialHalo(
                                    slot = strandHaloSlot,
                                    cx = ptX,
                                    cy = ptY,
                                    radius = (.057f + .025f * d) * width,
                                    rgb24 = irisRgb,
                                    alpha = .09f * visibility,
                                )
                            }
                        }
                        ribbonBatch.addSegment(prevX, prevY, ptX, ptY, coreWidth, coreRgb, a, roundCap = true)
                    }
                }
                prevX = ptX
                prevY = ptY
                hasPrev = true
            }
        }

        // ① strand 0–1 丝线
        ribbonBatch.reset()
        emitStrand(0, collectStrand2Halos = false)
        emitStrand(1, collectStrand2Halos = false)
        if (!ribbonBatch.isEmpty) ribbonBatch.flush(canvas, additive = false)

        // ② strand 2 径向光晕 + strand 2 线（先刷新光晕再接续 strand 3–4 线，保持完全一致的层序）
        ribbonBatch.reset()
        spriteBatch.reset()
        emitStrand(2, collectStrand2Halos = true)
        if (!spriteBatch.isEmpty) spriteBatch.flush(canvas, MotionSpriteAtlas.commitTexture(), additive = false)

        // ③ strand 2–4 丝线合并 1 次提交
        emitStrand(3, collectStrand2Halos = false)
        emitStrand(4, collectStrand2Halos = false)
        if (!ribbonBatch.isEmpty) ribbonBatch.flush(canvas, additive = false)
    }

    /** 只有聚成环带的相邻灯珠才连线，飞行中或跨过空隙时断开（参考/预览路径）。 */
    private fun DrawScope.strandsLegacy(c: Optics, band: Float, width: Float) {
        val limit = width * width * .003f
        for (strand in anchors.indices) {
            var prev = Offset.Unspecified
            val edge = strand == 0 || strand == anchors.lastIndex
            val phase = band * (.48f + .17f * strand) + strand * 1.3f
            for (j in 0..columns) {
                val u = j * Tau / columns
                val f = anchors[strand] + (if (edge) .18f else .72f) * sin(u * 2 + phase)
                val lane = f.toInt().coerceIn(0, lanes - 2)
                val i = index(j, lane)
                val n = index(j, lane + 1)
                val e = min(shape[i], shape[n])
                if (e < .975f) {
                    prev = Offset.Unspecified
                    continue
                }
                val s = f - lane
                val pt = Offset(x[i] + (x[n] - x[i]) * s, y[i] + (y[n] - y[i]) * s)
                if (prev.isSpecified && (pt - prev).getDistanceSquared() < limit) {
                    val light = (.5f + .5f * sin(2 * u - band * 1.6f)).let { it * it * it * it }
                    val fade = ((e - .975f) * 40f).coerceIn(0f, 1f)
                    val d = depth[i] * depth[i]
                    val a = fade * (.18f + .66f * d) * (.49f + .51f * light)
                    if (edge) drawLine(c.ice, prev, pt, 2.8f * density, alpha = a * .32f)
                    if (strand == 2 && j % 2 == 0) {
                        val visibility = fade * light * light * (.35f + .65f * d)
                        if (visibility > .01f) {
                            val iris = if (sin(u - band * .8f) < 0) c.cold else c.warm
                            halo(iris, pt, (.057f + .025f * d) * width, visibility)
                        }
                    }
                    drawLine(
                        if (edge) c.beam else c.ice, prev, pt, density * (if (edge) .94f else .53f),
                        alpha = a, cap = StrokeCap.Round,
                    )
                }
                prev = pt
            }
        }
    }

    fun under(
        g: DrawScope,
        palette: MotionPalette,
        time: Float,
        band: Float,
        ring: Boolean,
        reset: Boolean,
        useGpuBatch: Boolean = true,
    ) = with(g) {
        if (!useGpuBatch || isInspectionFallbackRenderer()) {
            underLegacy(palette, time, band, ring, reset)
            return@with
        }
        val c = optics(palette)
        val width = min(size.width, size.height * 1.375f)
        val k = density
        val band16 = band * 1.6f
        val sinBand16 = sin(band16)
        val cosBand16 = cos(band16)
        val t27 = time * .27f
        val cosT27 = cos(t27)
        val sinT27 = sin(t27)
        val t34 = time * .34f
        val cosT34 = cos(t34)
        val sinT34 = sin(t34)
        val t41 = time * .41f
        val cosT41 = cos(t41)
        val sinT41 = sin(t41)
        val maxTrailLen = k * 34f
        val maxTrailLen2 = maxTrailLen * maxTrailLen
        val trailWidth = k * .61f

        drawIntoCanvas { canvas ->
            if (ring) strandsGpu(canvas, c, band, width, k, sinBand16, cosBand16)
            ribbonBatch.reset()
            spriteBatch.reset()
            for (i in 0 until count) {
                val xi = x[i]
                val yi = y[i]
                val e = shape[i]
                val f = flare[i]
                val d = depth[i]
                if (i % 4 == 0) {
                    if (!reset && hasHistory && f > .02f) {
                        val vx = lastX[i] - xi
                        val vy = lastY[i] - yi
                        val m2 = vx * vx + vy * vy
                        if (m2 > 0.0625f && m2 < maxTrailLen2) {
                            val m = sqrt(m2)
                            val scale = min(2.1f, 10f * k / m)
                            ribbonBatch.addSegment(xi, yi, xi + vx * scale, yi + vy * scale, trailWidth, c.iceRgb, .38f * f, roundCap = false)
                        }
                    }
                    lastX[i] = xi
                    lastY[i] = yi
                }
                if (i % 5 == 0) {
                    val a = intensity[i].coerceIn(0f, 1f)
                    val r = (1.6f + 2.65f * a + d * e * 2.3f) * k
                    spriteBatch.addDisk(xi, yi, r, c.iceRgb, (.04f + .068f * a) * (1f + .54f * f))
                    if (a > .32f) spriteBatch.addDisk(xi, yi, r * 1.8f, c.iceRgb, a * .028f)
                }
                if (e <= .5f) continue
                if (i % 3 == 0) {
                    val col = i / lanes
                    val light = .5f + .5f * (sin2U[col] * cosBand16 - cos2U[col] * sinBand16)
                    val distance = spread[i]
                    val dk = i / 3
                    val driftX = cosDriftX[dk] * cosT27 - sinDriftX[dk] * sinT27
                    val driftY = sinDriftY[dk] * cosT34 + cosDriftY[dk] * sinT34
                    val span = (.003f + .064f * distance) * width
                    val power = (e - .5f) * 2f * (.19f + .81f * light * light) * (.18f + .82f * d)
                    spriteBatch.addDisk(
                        cx = xi + driftX * span,
                        cy = yi + driftY * span,
                        radius = k * (.34f + .59f * distance),
                        rgb24 = if (i % 13 == 0) c.approvalRgb else c.beamRgb,
                        alpha = power * .82f,
                    )
                }
                if (i % lanes == 0) {
                    val acrossX = xi - x[i + lanes - 1]
                    val acrossY = yi - y[i + lanes - 1]
                    val col = i / lanes
                    val wave = sinWave[col] * cosT41 + cosWave[col] * sinT41
                    val factor = .22f + .44f * wave * wave
                    spriteBatch.addDisk(
                        cx = xi + acrossX * factor,
                        cy = yi + acrossY * factor,
                        radius = k * (.34f + .49f * d),
                        rgb24 = c.iceRgb,
                        alpha = (e - .5f) * (.21f + .64f * d),
                    )
                }
            }
            if (!ribbonBatch.isEmpty) ribbonBatch.flush(canvas, additive = false)
            if (!spriteBatch.isEmpty) spriteBatch.flush(canvas, MotionSpriteAtlas.commitTexture(), additive = false)
        }
        hasHistory = true
    }

    private fun DrawScope.underLegacy(palette: MotionPalette, time: Float, band: Float, ring: Boolean, reset: Boolean) {
        val c = optics(palette)
        val width = min(size.width, size.height * 1.375f)
        val k = density
        if (ring) strandsLegacy(c, band, width)
        for (i in 0 until count) {
            val e = shape[i]
            val at = Offset(x[i], y[i])
            val f = flare[i]
            val d = depth[i]
            if (i % 4 == 0) {
                if (!reset && hasHistory && f > .02f) {
                    val v = Offset(lastX[i], lastY[i]) - at
                    val m = v.getDistance()
                    if (m > .25f && m < k * 34) {
                        drawLine(c.ice, at, at + v * min(2.1f, 10 * k / m), k * .61f, alpha = .38f * f)
                    }
                }
                lastX[i] = at.x
                lastY[i] = at.y
            }
            if (i % 5 == 0) {
                val a = intensity[i].coerceIn(0f, 1f)
                val r = (1.6f + 2.65f * a + d * e * 2.3f) * k
                drawCircle(c.ice, r, at, alpha = (.04f + .068f * a) * (1 + .54f * f))
                if (a > .32f) drawCircle(c.ice, r * 1.8f, at, alpha = a * .028f)
            }
            if (e <= .5f) continue
            if (i % 3 == 0) {
                val u = i / lanes * Tau / columns
                val light = .5f + .5f * sin(2 * u - band * 1.6f)
                val distance = spread[i]
                val drift = Offset(cos(i * 71.4f + time * .27f), sin(i * 21.13f + time * .34f))
                val dust = at + drift * (.003f + .064f * distance) * width
                val power = (e - .5f) * 2f * (.19f + .81f * light * light) * (.18f + .82f * d)
                drawCircle(if (i % 13 == 0) palette.approval else c.beam, k * (.34f + .59f * distance), dust, alpha = power * .82f)
            }
            if (i % lanes == 0) {
                val across = at - Offset(x[i + lanes - 1], y[i + lanes - 1])
                val wave = sin(i * .917f + time * .41f)
                val dust = at + across * (.22f + .44f * wave * wave)
                drawCircle(c.ice, k * (.34f + .49f * d), dust, alpha = (e - .5f) * (.21f + .64f * d))
            }
        }
        hasHistory = true
    }

    fun over(g: DrawScope, palette: MotionPalette, t: Float, useGpuBatch: Boolean = true) = with(g) {
        if (!useGpuBatch || isInspectionFallbackRenderer()) {
            overLegacy(palette, t)
            return@with
        }
        val optics = optics(palette)
        val k = density
        val t24 = t * 2.4f
        val cosT24 = cos(t24)
        val sinT24 = sin(t24)
        val sparkHaloSlot = MotionSpriteAtlas.radialSparkSlot
        val hStroke = .58f * k
        val vStroke = .56f * k

        spriteBatch.reset()
        overDiskBatch.reset()
        ribbonBatch.reset()
        var idx = 0
        var i = 0
        while (i < count) {
            val f = .5f + .5f * (cosOver[idx] * cosT24 - sinOver[idx] * sinT24)
            val a = (.5f + .5f * depth[i]) * pow14(f) * (.4f + .58f * intensity[i])
            if (a >= .043f) {
                val xi = x[i]
                val yi = y[i]
                val r = (1.2f + 1.9f * a) * k
                val rgb = if (i % 4 == 0) optics.approvalRgb else optics.sparkRgb
                if (a > .13f) {
                    spriteBatch.addRadialHalo(sparkHaloSlot, xi, yi, r * 4.5f, rgb, .5f * a)
                }
                overDiskBatch.addDisk(xi, yi, r * 2.55f, rgb, .07f * a)
                overDiskBatch.addDisk(xi, yi, r * 1.49f, rgb, .19f * a)
                overDiskBatch.addDisk(xi, yi, r * .52f, rgb, a)
                if (a > .18f) {
                    val hx = 3.6f * r
                    val vy = 1.58f * r
                    ribbonBatch.addSegment(xi - hx, yi, xi + hx, yi, hStroke, rgb, .66f * a, roundCap = false)
                    ribbonBatch.addSegment(xi, yi - vy, xi, yi + vy, vStroke, rgb, .66f * a, roundCap = false)
                }
            }
            idx++
            i += 23
        }
        drawIntoCanvas { canvas ->
            val needAtlas = !spriteBatch.isEmpty || !overDiskBatch.isEmpty
            val atlasTex = if (needAtlas) MotionSpriteAtlas.commitTexture() else null
            if (!spriteBatch.isEmpty && atlasTex != null) spriteBatch.flush(canvas, atlasTex, additive = false)
            if (!overDiskBatch.isEmpty && atlasTex != null) overDiskBatch.flush(canvas, atlasTex, additive = false)
            if (!ribbonBatch.isEmpty) ribbonBatch.flush(canvas, additive = false)
        }
    }

    private fun DrawScope.overLegacy(palette: MotionPalette, t: Float) {
        val optics = optics(palette)
        for (i in 0 until count step 23) {
            val f = .5f + .5f * cos(t * 2.4f + i * 4.411f)
            val a = (.5f + .5f * depth[i]) * pow14(f) * (.4f + .58f * intensity[i])
            if (a < .043f) continue
            val at = Offset(x[i], y[i])
            val r = (1.2f + 1.9f * a) * density
            val accent = i % 4 == 0
            val c = if (accent) palette.approval else optics.spark
            if (a > .13f) halo(if (accent) optics.amber else optics.star, at, r * 4.5f, a)
            drawCircle(c, r * 2.55f, at, alpha = .07f * a)
            drawCircle(c, r * 1.49f, at, alpha = .19f * a)
            drawCircle(c, r * .52f, at, alpha = a)
            if (a > .18f) {
                val h = Offset(3.6f * r, 0f)
                val v = Offset(0f, 1.58f * r)
                drawLine(c, at - h, at + h, strokeWidth = .58f * density, alpha = .66f * a)
                drawLine(c, at - v, at + v, strokeWidth = .56f * density, alpha = .66f * a)
            }
        }
    }
}

/** 主题变化时才重建色值与参考渐变，逐帧零分配。 */
private class Optics(val palette: MotionPalette) {
    private val hue = hue(lerp(palette.a, palette.b, .33f))
    val ice = Color.hsv((hue + 348f) % 360f, if (palette.dark) .88f else .94f, if (palette.dark) 1f else .81f)
    val beam = if (palette.dark) lerp(ice, InfinityPureWhite, .46f) else lerp(palette.a, palette.outline, .25f)
    val spark = if (palette.dark) lerp(palette.b, InfinityPureWhite, .8f) else palette.a
    val warmColor = Color.hsv((hue + 32f) % 360f, .73f, .97f)
    val iceRgb = ice.toArgb() and 0x00FFFFFF
    val beamRgb = beam.toArgb() and 0x00FFFFFF
    val sparkRgb = spark.toArgb() and 0x00FFFFFF
    val warmRgb = warmColor.toArgb() and 0x00FFFFFF
    val approvalRgb = palette.approval.toArgb() and 0x00FFFFFF

    val cold by lazy(LazyThreadSafetyMode.NONE) { glow(ice, .09f, .043f) }
    val warm by lazy(LazyThreadSafetyMode.NONE) { glow(warmColor, .09f, .043f) }
    val amber by lazy(LazyThreadSafetyMode.NONE) { glow(palette.approval, .5f, .08f) }
    val star by lazy(LazyThreadSafetyMode.NONE) { glow(spark, .5f, .08f) }

    private fun glow(color: Color, center: Float, edge: Float) = Brush.radialGradient(
        listOf(color.copy(alpha = center), color.copy(alpha = edge), Color.Transparent), Offset.Zero, 1f,
    )

    private fun hue(c: Color): Float {
        val peak = max(c.red, max(c.green, c.blue))
        val delta = peak - min(c.red, min(c.green, c.blue))
        if (delta < .016f) return 210f
        val sector = when (peak) {
            c.red -> (c.green - c.blue) / delta
            c.green -> 2f + (c.blue - c.red) / delta
            else -> 4f + (c.red - c.green) / delta
        }
        return (360f + sector * 60f) % 360f
    }
}

private fun DrawScope.halo(brush: Brush, at: Offset, radius: Float, alpha: Float) {
    withTransform({
        translate(at.x, at.y)
        scale(radius, radius, Offset.Zero)
    }) {
        drawCircle(brush, 1f, Offset.Zero, alpha = alpha)
    }
}
