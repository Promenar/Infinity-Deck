package com.promenar.infinity.ui.common.motion

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 机房灯语动效共用的数学：时间槽哈希、值噪声、∞ 曲线、莫比乌斯带投影与球面取点。
 * 闪烁都按 `hash(id, floor(t * rate))` 取时间槽，频率与屏幕刷新率无关。
 */
internal const val Tau = (2 * PI).toFloat()

internal fun fract(x: Float): Float = x - floor(x)

internal fun clamp01(x: Float): Float = x.coerceIn(0f, 1f)

internal fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = clamp01((x - edge0) / (edge1 - edge0))
    return t * t * (3 - 2 * t)
}

private const val HashPrime1 = 0x9E3779B1.toInt()
private const val HashPrime2 = 0x85EBCA77.toInt()
private const val HashPrime3 = 0xC2B2AE3D.toInt()
private const val HashMix1 = 0x85EBCA6B.toInt()
private const val HashMix2 = 0xC2B2AE35.toInt()
private const val HashSeed = 0x165667B1
private const val InvTwoPow24 = 1f / 16_777_216f

/** 精确计算 x^14：4 次浮点乘法替代 libm pow()，数值等价且零原生库调用开销。 */
internal fun pow14(x: Float): Float {
    val x2 = x * x
    val x4 = x2 * x2
    val x8 = x4 * x4
    return x8 * x4 * x2
}

/**
 * 0..1（左闭右开）的确定性伪随机哈希：基于 32 位整数位混合（xxHash32 + Murmur3 fmix32），
 * 零三角函数调用，时间槽序号很大时仍具备完全雪崩均匀性。
 */
internal fun motionHash(a: Float, b: Float): Float {
    // 统一 -0.0f 与 +0.0f 的位模式，再做不对称素数混合与 Murmur3 终结混淆。
    var h = (a + 0f).toRawBits() * HashPrime1 + HashSeed
    h = (h xor ((b + 0f).toRawBits() * HashPrime2)) * HashPrime3
    h = h xor (h ushr 16)
    h *= HashMix1
    h = h xor (h ushr 13)
    h *= HashMix2
    h = h xor (h ushr 16)
    // 取高 24 位无符号整数除以 2^24，严格落在 [0f, 1f) 且无舍入到 1.0f 的风险。
    return (h ushr 8) * InvTwoPow24
}

/** 一维值噪声，输出 0..1。 */
internal fun valueNoise(x: Float): Float {
    val i = floor(x)
    val f = x - i
    val u = f * f * (3 - 2 * f)
    return motionHash(i, 0.37f) * (1 - u) + motionHash(i + 1, 0.37f) * u
}

/** 二维值噪声，输出 0..1。 */
internal fun valueNoise2(x: Float, y: Float): Float {
    val i = floor(x)
    val j = floor(y)
    val fx = x - i
    val fy = y - j
    val u = fx * fx * (3 - 2 * fx)
    val v = fy * fy * (3 - 2 * fy)
    val a = motionHash(i, j)
    val b = motionHash(i + 1, j)
    val c = motionHash(i, j + 1)
    val d = motionHash(i + 1, j + 1)
    return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v
}

/** ACT 灯：按 [rate] Hz 的时间槽决定亮灭，[burst] 为当前忙碌度（0..1），越忙越常亮。 */
internal fun actLit(id: Int, time: Float, burst: Float, rate: Float): Boolean =
    motionHash(id * 3.3f, floor(time * rate + id * 5.1f)) < 0.15f + 0.75f * burst

/**
 * 灯珠亮度：[base] 常暗打底，数据光带（[band]，0..1）经过时按 24–50Hz 高频闪，另有零星随机亮起。
 * 灯珠字标、灯珠环与灯珠星球共用。
 */
internal fun beadLevel(id: Int, time: Float, band: Float, base: Float = 0.07f): Float {
    var level = base
    if (band > 0.05f && motionHash(id.toFloat(), floor(time * (24 + motionHash(id.toFloat(), 2f) * 26))) > 0.18f) {
        level = maxOf(level, base + (1 - base) * band)
    }
    if (motionHash(id.toFloat(), floor(time * 3 + motionHash(id.toFloat(), 9f) * 3)) < 0.012f) level = maxOf(level, 0.75f)
    return level
}

/** 伯努利双纽线（横躺的 ∞），参数 s 在 π/2 处经过中心；a = 1 时横向半宽为 1。 */
internal fun lemniscateAt(s: Float, out: FloatArray) {
    val sn = sin(s)
    val cs = cos(s)
    val d = 1 + sn * sn
    out[0] = cs / d
    out[1] = sn * cs / d
}

/**
 * 沿双纽线按弧长等距取 [count] 个点（单位坐标，x、y 交替），从中心出发错开半个间距，
 * 两股在中心交叉时不会有两颗灯重叠在同一点。
 */
internal fun lemniscatePoints(count: Int, samples: Int = 720): FloatArray {
    val xs = FloatArray(samples + 1)
    val ys = FloatArray(samples + 1)
    val cumulative = FloatArray(samples + 1)
    val p = FloatArray(2)
    for (i in 0..samples) {
        lemniscateAt(PI.toFloat() / 2 + i.toFloat() / samples * Tau, p)
        xs[i] = p[0]
        ys[i] = p[1]
        if (i > 0) cumulative[i] = cumulative[i - 1] + hypot(xs[i] - xs[i - 1], ys[i] - ys[i - 1])
    }
    val out = FloatArray(count * 2)
    var j = 0
    for (i in 0 until count) {
        val target = (i + 0.5f) / count * cumulative[samples]
        while (j < samples - 1 && cumulative[j + 1] < target) j++
        val f = ((target - cumulative[j]) / (cumulative[j + 1] - cumulative[j])).coerceIn(0f, 1f)
        out[i * 2] = xs[j] + (xs[j + 1] - xs[j]) * f
        out[i * 2 + 1] = ys[j] + (ys[j + 1] - ys[j]) * f
    }
    return out
}

/** 莫比乌斯带 y 轴相对半径的比例，与 [MobiusProjector.configure] 一致。 */
internal const val MobiusAxisRatioB = 0.92f

/**
 * 计算莫比乌斯带参数 u 处的归一化切线分量 (unitTx, unitTy)，与缩放半径无关。
 * 供静态灯珠布局预计算后传入 [MobiusProjector.projectPrecomputed]。
 */
internal fun mobiusUnitTangent(sinU: Float, cosU: Float, out: FloatArray) {
    val ux = cosU
    val uy = MobiusAxisRatioB * (cosU * cosU - sinU * sinU)
    val len = hypot(ux, uy)
    if (len > 0f) {
        out[0] = ux / len
        out[1] = uy / len
    } else {
        out[0] = ux
        out[1] = uy
    }
}

/**
 * 横躺的 ∞ 形莫比乌斯带：中线是 x = A·sin u、y = B·sin u·cos u 的 8 字曲线，两次穿过中心时用 z = C·cos u 错开高度，
 * 一股从上方越过另一股。带宽方向在“竖直”与“水平法线”之间随 u/2 旋转，绕一圈恰好转过半圈，
 * 所以 (u + 2π, v) 与 (u, −v) 是同一点，粒子越过 2π 时把 v 取反即可无缝续上。
 * 视图从斜上方俯视（pitch 约 0.78），弱透视。
 */
internal class MobiusProjector {
    private var a = 1f
    private var b = MobiusAxisRatioB
    private var c = 0.16f
    private var cosYaw = 1f
    private var sinYaw = 0f
    private var cosPitch = 1f
    private var sinPitch = 0f
    private var distance = 5f
    private var depthRange = 0.6f
    private var centerX = 0f
    private var centerY = 0f

    /** 带半宽，带面上的 v 取 −halfWidth..halfWidth。 */
    var halfWidth = 0.2f
        private set

    /** 点按后的散开量 0..1；投影时按每颗粒子的 spread 向外推开。 */
    var burst = 0f
        private set

    fun configure(radius: Float, cx: Float, cy: Float, yaw: Float, pitch: Float, burst: Float = 0f, widthScale: Float = 1f): MobiusProjector {
        a = radius
        b = radius * MobiusAxisRatioB
        c = radius * 0.16f
        halfWidth = radius * 0.2f * widthScale
        cosYaw = cos(yaw)
        sinYaw = sin(yaw)
        cosPitch = cos(pitch)
        sinPitch = sin(pitch)
        distance = radius * 5
        depthRange = radius * 0.6f
        centerX = cx
        centerY = cy
        this.burst = burst
        return this
    }

    /** 投影到屏幕：out[0]、out[1] 为坐标，out[2] 为 0（远）..1（近）的纵深。 */
    fun project(u: Float, v: Float, out: FloatArray, spread: Float = 0f) {
        val su = sin(u)
        val cu = cos(u)
        val ux = cu
        val uy = MobiusAxisRatioB * (cu * cu - su * su)
        val len = hypot(ux, uy)
        val unitTx = if (len > 0f) ux / len else ux
        val unitTy = if (len > 0f) uy / len else uy
        projectPrecomputed(
            sinU = su,
            cosU = cu,
            sinHalfU = sin(u * 0.5f),
            cosHalfU = cos(u * 0.5f),
            unitTx = unitTx,
            unitTy = unitTy,
            v = v,
            out = out,
            spread = spread,
        )
    }

    /**
     * 使用预计算的三角函数与归一化切线分量投影到屏幕，与 [project] 数值等价且零 sin/cos/hypot 开销。
     * [unitTx] 与 [unitTy] 由 [mobiusUnitTangent] 生成。
     */
    fun projectPrecomputed(
        sinU: Float,
        cosU: Float,
        sinHalfU: Float,
        cosHalfU: Float,
        unitTx: Float,
        unitTy: Float,
        v: Float,
        out: FloatArray,
        spread: Float = 0f,
    ) {
        val px = a * sinU - v * sinHalfU * unitTy
        val py = b * sinU * cosU + v * sinHalfU * unitTx
        val pz = c * cosU + v * cosHalfU
        val x1 = px * cosYaw - py * sinYaw
        val y1 = px * sinYaw + py * cosYaw
        val up = pz * cosPitch + y1 * sinPitch
        val depth = pz * sinPitch - y1 * cosPitch
        val f = distance / (distance - depth)
        val boost = 1f + burst * spread
        out[0] = centerX + x1 * f * boost
        out[1] = centerY - up * f * boost
        out[2] = clamp01((depth / depthRange + 1f) * 0.5f)
    }
}

/** 点按后的散开量：0.08 秒内冲到峰值，再按指数回落。 */
internal fun burstAmount(sinceTap: Float): Float =
    if (sinceTap < 0f) 0f else exp(-sinceTap * 2.2f) * minOf(1f, sinceTap * 12)

/** 斐波那契球面上均匀分布的 [count] 个单位向量（x、y、z 交替）。 */
internal fun fibonacciSphere(count: Int): FloatArray {
    val out = FloatArray(count * 3)
    for (i in 0 until count) {
        val y = 1 - 2 * (i + 0.5f) / count
        val r = sqrt(1 - y * y)
        val phi = i * 2.399963f
        out[i * 3] = cos(phi) * r
        out[i * 3 + 1] = y
        out[i * 3 + 2] = sin(phi) * r
    }
    return out
}
