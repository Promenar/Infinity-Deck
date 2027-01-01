package com.promenar.infinity.ui.chat

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.promenar.infinity.ui.common.motion.MotionPalette
import com.promenar.infinity.ui.common.motion.Tau
import com.promenar.infinity.ui.common.motion.pow14
import com.promenar.infinity.ui.theme.InfinityPureWhite
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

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

    /** 只有聚成环带的相邻灯珠才连线，飞行中或跨过空隙时断开。 */
    private fun DrawScope.strands(c: Optics, band: Float, width: Float) {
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

    fun under(g: DrawScope, palette: MotionPalette, time: Float, band: Float, ring: Boolean, reset: Boolean) = with(g) {
        val c = optics(palette)
        val width = min(size.width, size.height * 1.375f)
        val k = density
        if (ring) strands(c, band, width)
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

    fun over(g: DrawScope, palette: MotionPalette, t: Float) = with(g) {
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

/** 主题变化时才重建渐变，逐帧只变换画布上的位置和半径。 */
private class Optics(val palette: MotionPalette) {
    private val hue = hue(lerp(palette.a, palette.b, .33f))
    val ice = Color.hsv((hue + 348f) % 360f, if (palette.dark) .88f else .94f, if (palette.dark) 1f else .81f)
    val beam = if (palette.dark) lerp(ice, InfinityPureWhite, .46f) else lerp(palette.a, palette.outline, .25f)
    val spark = if (palette.dark) lerp(palette.b, InfinityPureWhite, .8f) else palette.a
    val cold = glow(ice, .09f, .043f)
    val warm = glow(Color.hsv((hue + 32f) % 360f, .73f, .97f), .09f, .043f)
    val amber = glow(palette.approval, .5f, .08f)
    val star = glow(spark, .5f, .08f)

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
