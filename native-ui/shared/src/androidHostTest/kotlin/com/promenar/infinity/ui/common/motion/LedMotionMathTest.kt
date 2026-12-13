package com.promenar.infinity.ui.common.motion

import com.google.common.truth.Truth.assertThat
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import org.junit.Test

class LedMotionMathTest {

    @Test
    fun `时间槽哈希确定且落在 0 到 1 之间，大序号仍然分散`() {
        assertThat(motionHash(3f, 7f)).isEqualTo(motionHash(3f, 7f))
        // 一小时后的 50Hz 时间槽序号约为 18 万，相邻槽位仍应取到不同的值。
        val values = (0 until 200).map { motionHash(5f, 180_000f + it) }
        values.forEach { assertThat(it).isIn(com.google.common.collect.Range.closedOpen(0f, 1f)) }
        assertThat(values.toSet().size).isGreaterThan(190)
        assertThat(values.count { it < 0.5f }).isIn(com.google.common.collect.Range.closed(70, 130))
        // -0.0f 与 +0.0f 应产生一致哈希；(0, 0) 无零不动点退化；参数交换不对称。
        assertThat(motionHash(-0f, 1f)).isEqualTo(motionHash(0f, 1f))
        assertThat(motionHash(1f, -0f)).isEqualTo(motionHash(1f, 0f))
        assertThat(motionHash(0f, 0f)).isGreaterThan(0f)
        assertThat(motionHash(3f, 7f)).isNotEqualTo(motionHash(7f, 3f))
    }

    @Test
    fun `pow14 与系统 pow(14) 在 0 到 1 区间数值等价`() {
        for (i in 0..100) {
            val x = i / 100f
            val expected = x.pow(14)
            assertThat(pow14(x)).isWithin(1e-6f).of(expected)
        }
        assertThat(pow14(0f)).isEqualTo(0f)
        assertThat(pow14(1f)).isEqualTo(1f)
    }

    @Test
    fun `莫比乌斯预计算投影与原 project 在全周多视角下误差小于 1e-4`() {
        val configs = listOf(
            Triple(100f, 0f, 0.78f),
            Triple(360f, 0.45f, 0.52f),
            Triple(180f, -0.8f, 1.05f),
        )
        val expected = FloatArray(3)
        val actual = FloatArray(3)
        val tangent = FloatArray(2)
        for ((radius, yaw, pitch) in configs) {
            for (burst in listOf(0f, 0.75f)) {
                val projector = MobiusProjector().configure(
                    radius = radius,
                    cx = 420f,
                    cy = 280f,
                    yaw = yaw,
                    pitch = pitch,
                    burst = burst,
                    widthScale = 1.15f,
                )
                for (step in 0 until 72) {
                    val u = step / 72f * Tau
                    val su = sin(u)
                    val cu = cos(u)
                    val sa = sin(u * 0.5f)
                    val ca = cos(u * 0.5f)
                    mobiusUnitTangent(su, cu, tangent)
                    for (lane in -3..3) {
                        val v = (lane / 3f) * projector.halfWidth
                        val spread = 0.6f
                        projector.project(u, v, expected, spread)
                        projector.projectPrecomputed(su, cu, sa, ca, tangent[0], tangent[1], v, actual, spread)
                        assertThat(actual[0]).isWithin(1e-4f).of(expected[0])
                        assertThat(actual[1]).isWithin(1e-4f).of(expected[1])
                        assertThat(actual[2]).isWithin(1e-4f).of(expected[2])

                        // 独立双精度解析基准公式，确保非自证且相对精度 < 1e-5。
                        val ud = u.toDouble()
                        val vd = v.toDouble()
                        val ad = radius.toDouble()
                        val bd = radius.toDouble() * 0.92
                        val cd = radius.toDouble() * 0.16
                        val sud = kotlin.math.sin(ud)
                        val cud = kotlin.math.cos(ud)
                        val txd = ad * cud
                        val tyd = bd * (cud * cud - sud * sud)
                        val tld = kotlin.math.hypot(txd, tyd)
                        val sad = kotlin.math.sin(ud / 2.0)
                        val cad = kotlin.math.cos(ud / 2.0)
                        val pxd = ad * sud - vd * sad * tyd / tld
                        val pyd = bd * sud * cud + vd * sad * txd / tld
                        val pzd = cd * cud + vd * cad
                        val cyaw = kotlin.math.cos(yaw.toDouble())
                        val syaw = kotlin.math.sin(yaw.toDouble())
                        val cpitch = kotlin.math.cos(pitch.toDouble())
                        val spitch = kotlin.math.sin(pitch.toDouble())
                        val x1d = pxd * cyaw - pyd * syaw
                        val y1d = pxd * syaw + pyd * cyaw
                        val upd = pzd * cpitch + y1d * spitch
                        val depthd = pzd * spitch - y1d * cpitch
                        val distd = radius.toDouble() * 5.0
                        val fd = distd / (distd - depthd)
                        val boostd = 1.0 + burst.toDouble() * spread.toDouble()
                        val refX = (420.0 + x1d * fd * boostd).toFloat()
                        val refY = (280.0 - upd * fd * boostd).toFloat()
                        val refZ = ((depthd / (radius.toDouble() * 0.6) + 1.0) / 2.0).coerceIn(0.0, 1.0).toFloat()
                        assertThat(actual[0]).isWithin(2e-4f).of(refX)
                        assertThat(actual[1]).isWithin(2e-4f).of(refY)
                        assertThat(actual[2]).isWithin(1e-4f).of(refZ)
                    }
                }
            }
        }
    }

    @Test
    fun `ACT 灯越忙越常亮`() {
        val idle = (0 until 2000).count { actLit(3, it / 50f, burst = 0f, rate = 50f) }
        val busy = (0 until 2000).count { actLit(3, it / 50f, burst = 1f, rate = 50f) }
        assertThat(idle).isLessThan(500)
        assertThat(busy).isGreaterThan(1600)
    }

    @Test
    fun `灯珠亮度不低于底亮且不超过 1，光带经过时明显变亮`() {
        val dim = (0 until 500).map { beadLevel(it, 1.7f, band = 0f, base = 0.16f) }
        val lit = (0 until 500).map { beadLevel(it, 1.7f, band = 1f, base = 0.16f) }
        (dim + lit).forEach { assertThat(it).isIn(com.google.common.collect.Range.closed(0.16f, 1f)) }
        assertThat(lit.average()).isGreaterThan(dim.average() + 0.5)
    }

    @Test
    fun `双纽线灯珠按弧长等距且左右上下对称`() {
        val points = lemniscatePoints(24)
        val n = points.size / 2
        val gaps = (0 until n).map { i ->
            val j = (i + 1) % n
            hypot(points[j * 2] - points[i * 2], points[j * 2 + 1] - points[i * 2 + 1])
        }
        assertThat(gaps.max() - gaps.min()).isLessThan(0.02f)
        assertThat(points.toList().chunked(2).maxOf { it[0] }).isWithin(0.02f).of(1f)
        assertThat(points.toList().chunked(2).minOf { it[0] }).isWithin(0.02f).of(-1f)
        // 交叉点不放灯：离中心最近的灯也错开约半个间距。
        val nearest = points.toList().chunked(2).minOf { hypot(it[0], it[1]) }
        assertThat(nearest).isGreaterThan(gaps.average().toFloat() * 0.35f)
    }

    @Test
    fun `莫比乌斯带绕一圈后翻到另一面：u 加 2π 且 v 取反是同一点`() {
        val projector = MobiusProjector().configure(radius = 100f, cx = 200f, cy = 150f, yaw = 0.3f, pitch = 0.78f)
        val a = FloatArray(3)
        val b = FloatArray(3)
        for (step in 0 until 12) {
            val u = step * 0.5f
            val v = projector.halfWidth * 0.7f
            projector.project(u, v, a)
            projector.project(u + Tau, -v, b)
            assertThat(b[0]).isWithin(0.01f).of(a[0])
            assertThat(b[1]).isWithin(0.01f).of(a[1])
            assertThat(b[2]).isWithin(0.001f).of(a[2])
        }
    }

    @Test
    fun `莫比乌斯带横向占满半径、左右两环对称`() {
        val projector = MobiusProjector().configure(radius = 100f, cx = 0f, cy = 0f, yaw = 0f, pitch = 0.78f)
        val p = FloatArray(3)
        val xs = (0 until 360).map { projector.project(it / 360f * Tau, 0f, p); p[0] }
        assertThat(xs.max()).isWithin(6f).of(100f)
        assertThat(xs.min()).isWithin(6f).of(-100f)
    }

    @Test
    fun `点按散开先冲高再回落`() {
        assertThat(burstAmount(-1f)).isEqualTo(0f)
        assertThat(burstAmount(0f)).isEqualTo(0f)
        assertThat(burstAmount(0.08f)).isGreaterThan(0.7f)
        assertThat(burstAmount(2f)).isLessThan(0.02f)
    }

    @Test
    fun `斐波那契球面点都在单位球上且南北均衡`() {
        val points = fibonacciSphere(700)
        val vectors = points.toList().chunked(3)
        vectors.forEach { assertThat(sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2])).isWithin(1e-4f).of(1f) }
        assertThat(vectors.count { it[1] > 0 }).isEqualTo(350)
    }
}
