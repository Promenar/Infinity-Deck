package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * 零掩码模糊滤镜高斯光晕内核与有上限精灵缓存：
 * - 数学与光学上 1:1 对标 Skia 高斯掩码模糊（σ = 0.57735 * radius + 0.5）；
 * - 逐帧仅使用不可变预卷积 ARGB_8888 贴图或全 GPU AGSL/SkSL PlatformRuntimeShader 绘制，消除动态 Path 模糊引起的
 *   Skia Vulkan Scratch Surface 持续泄漏。
 */

private const val SQRT_2 = 1.4142135f
private const val BOX_SPRITE_CACHE_LIMIT = 96
private const val BOX_SPRITE_TABLE_SIZE = 256
private const val CIRCLE_SPRITE_CACHE_LIMIT = 48
private const val CIRCLE_SPRITE_TABLE_SIZE = 128
private const val DISK_SPRITE_CACHE_LIMIT = 32
private const val DISK_SPRITE_TABLE_SIZE = 64
private const val HALO_CACHE_LIMIT = 8
private const val EMPTY_SPRITE_KEY = 0L

/** 线程安全的有上限 LRU 缓存，跨 Android 与 Desktop 共享，不依赖 `android.util.LruCache`。 */
private class BoundedLruCache<K, V>(private val maxSize: Int) {
    private val map = object : LinkedHashMap<K, V>(maxSize, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxSize
    }

    fun get(key: K): V? = map[key]
    fun put(key: K, value: V): V? = map.put(key, value)
    fun forEachEntry(action: (K, V) -> Unit) {
        for ((k, v) in map) action(k, v)
    }
}

/**
 * 不可变开放定址原始 `Long` 键精灵只读快照表：
 * 热路径查询零对象分配、零 `Long` 装箱、零 `synchronized` 锁争用；仅冷未命中写入时在锁内整体重建快照。
 * 所有合法精灵打包键在高位均含 >= 1 的量化尺寸/模糊位，永不为 [EMPTY_SPRITE_KEY]（0L）。
 */
private class LongSpriteTable(
    private val keys: LongArray,
    private val values: Array<GaussianSprite?>,
) {
    private val mask: Int = keys.size - 1

    fun get(key: Long): GaussianSprite? {
        if (mask < 0) return null
        var slot = mixSlot(key, mask)
        while (true) {
            val existing = keys[slot]
            if (existing == key) return values[slot]
            if (existing == EMPTY_SPRITE_KEY) return null
            slot = (slot + 1) and mask
        }
    }

    companion object {
        val Empty = LongSpriteTable(LongArray(0), emptyArray())

        fun fromLru(lru: BoundedLruCache<Long, GaussianSprite>, tableSize: Int): LongSpriteTable {
            val keys = LongArray(tableSize)
            val values = arrayOfNulls<GaussianSprite>(tableSize)
            val mask = tableSize - 1
            lru.forEachEntry { key, sprite ->
                var slot = mixSlot(key, mask)
                while (keys[slot] != EMPTY_SPRITE_KEY) {
                    slot = (slot + 1) and mask
                }
                keys[slot] = key
                values[slot] = sprite
            }
            return LongSpriteTable(keys, values)
        }

        private fun mixSlot(key: Long, mask: Int): Int {
            var h = key xor (key ushr 33)
            h *= -49064778989728563L
            h = h xor (h ushr 33)
            return h.toInt() and mask
        }
    }
}

/** 量化方形光晕精灵宽高（0.5px 精度，13 位最大支持 4095.5px）。 */
internal fun quantizeBoxSpriteDim(value: Float): Int =
    (value * 2f).roundToInt().coerceIn(1, 0x1FFF)

/** 量化方形光晕精灵模糊半径（0.5px 精度，14 位最大支持 8191.5px）。 */
internal fun quantizeBoxSpriteBlur(value: Float): Int =
    (value * 2f).roundToInt().coerceIn(1, 0x3FFF)

/** 将 24 位 RGB、13 位量化宽、13 位量化高与 14 位量化模糊精确打包进单个原始 `Long`（64 位无碰撞、永不为 0）。 */
internal fun packBoxSpriteKey(colorOpaque: Int, gwQ: Int, ghQ: Int, blurQ: Int): Long {
    val rgb24 = (colorOpaque and 0xFFFFFF).toLong()
    val wBits = gwQ.coerceIn(1, 0x1FFF).toLong()
    val hBits = ghQ.coerceIn(1, 0x1FFF).toLong()
    val bBits = blurQ.coerceIn(1, 0x3FFF).toLong()
    return rgb24 or (wBits shl 24) or (hBits shl 37) or (bBits shl 50)
}

/** Skia `SkBlurMask::ConvertRadiusToSigma` 精确标准差换算。 */
internal fun skiaSigma(blurRadius: Float): Float =
    if (blurRadius > 0f) 0.57735f * blurRadius + 0.5f else 0f

/** Abramowitz & Stegun 7.1.26 高斯误差函数近似（最大误差 < 1.5e-7）。 */
internal fun erfApprox(x: Float): Float {
    val sign = if (x < 0f) -1f else 1f
    val ax = abs(x)
    val t = 1f / (1f + 0.3275911f * ax)
    val poly = t * (0.254829592f + t * (-0.284496736f + t * (1.421413741f + t * (-1.453152027f + t * 1.061405429f))))
    val y = 1f - poly * exp(-ax * ax)
    return sign * y
}

/** 圆角矩形外距离场（边界内负、外正，边界为 0）。 */
internal fun roundedBoxSdf(px: Float, py: Float, halfW: Float, halfH: Float, r: Float): Float {
    val safeR = r.coerceIn(0f, min(halfW, halfH))
    val qx = abs(px) - halfW + safeR
    val qy = abs(py) - halfH + safeR
    val outX = max(qx, 0f)
    val outY = max(qy, 0f)
    return sqrt(outX * outX + outY * outY) + min(max(qx, qy), 0f) - safeR
}

internal class GaussianSprite(val image: ImageBitmap, val halfW: Float, val halfH: Float)

/** 计算方形高斯卷积精灵的精确像素尺寸（宽高打包入 IntSize）。 */
internal fun computeBoxGaussianSize(gw: Float, gh: Float, blur: Float): IntSize {
    val sigma = skiaSigma(blur).coerceAtLeast(0.5f)
    val pad = ceil(3f * sigma).toInt().coerceAtLeast(2)
    val bmpW = (ceil(gw).toInt() + pad * 2).coerceAtLeast(4)
    val bmpH = (ceil(gh).toInt() + pad * 2).coerceAtLeast(4)
    return IntSize(bmpW, bmpH)
}

/**
 * 方形高斯卷积单一事实源内核（可分离 erf 精确积分）：
 * 供独立精灵缓存 [GaussianBoxSpriteCache] 与统一白精灵图集 [MotionSpriteAtlas] 共用，确保逐像素覆盖度完全一致。
 */
internal fun fillBoxGaussianPixels(
    gw: Float,
    gh: Float,
    blur: Float,
    bmpW: Int,
    bmpH: Int,
    colorOpaque: Int,
    dst: IntArray,
    dstX: Int = 0,
    dstY: Int = 0,
    dstStride: Int = bmpW,
) {
    val sigma = skiaSigma(blur).coerceAtLeast(0.5f)
    val centerX = (bmpW - 1) / 2f
    val centerY = (bmpH - 1) / 2f
    val halfGw = gw / 2f
    val halfGh = gh / 2f
    val invS2 = 1f / (SQRT_2 * sigma)

    val ix = FloatArray(bmpW) { px ->
        val x = px - centerX
        0.5f * (erfApprox((x + halfGw) * invS2) - erfApprox((x - halfGw) * invS2))
    }
    val iy = FloatArray(bmpH) { py ->
        val y = py - centerY
        0.5f * (erfApprox((y + halfGh) * invS2) - erfApprox((y - halfGh) * invS2))
    }

    val r = (colorOpaque ushr 16) and 0xFF
    val g = (colorOpaque ushr 8) and 0xFF
    val b = colorOpaque and 0xFF
    val rgb = (r shl 16) or (g shl 8) or b
    for (py in 0 until bmpH) {
        val rowVal = iy[py]
        val offset = (dstY + py) * dstStride + dstX
        for (px in 0 until bmpW) {
            val cov = (ix[px] * rowVal).coerceIn(0f, 1f)
            val a = (cov * 255f).roundToInt().coerceIn(0, 255)
            dst[offset + px] = if (a == 0) 0 else (a shl 24) or rgb
        }
    }
}

internal object GaussianBoxSpriteCache {
    private val lock = Any()
    private val cache = BoundedLruCache<Long, GaussianSprite>(BOX_SPRITE_CACHE_LIMIT)
    @Volatile
    private var readSnapshot: LongSpriteTable = LongSpriteTable.Empty

    fun get(colorOpaque: Int, gw: Float, gh: Float, blur: Float): GaussianSprite {
        val gwQ = quantizeBoxSpriteDim(gw)
        val ghQ = quantizeBoxSpriteDim(gh)
        val blurQ = quantizeBoxSpriteBlur(blur)
        val packedKey = packBoxSpriteKey(colorOpaque, gwQ, ghQ, blurQ)
        return getQuantized(colorOpaque, gwQ, ghQ, blurQ, packedKey)
    }

    /** 热路径直查入口：由批次合批器预量化并打包 `packedKey` 后调用，命中时零对象分配、零加锁。 */
    fun getQuantized(
        colorOpaque: Int,
        gwQ: Int,
        ghQ: Int,
        blurQ: Int,
        packedKey: Long,
    ): GaussianSprite {
        readSnapshot.get(packedKey)?.let { return it }
        val opaque = colorOpaque or (0xFF shl 24)
        val built = buildBoxSprite(opaque, gwQ / 2f, ghQ / 2f, blurQ / 2f)
        synchronized(lock) {
            cache.get(packedKey)?.let { return it }
            cache.put(packedKey, built)
            readSnapshot = LongSpriteTable.fromLru(cache, BOX_SPRITE_TABLE_SIZE)
            return built
        }
    }

    private fun buildBoxSprite(colorOpaque: Int, gw: Float, gh: Float, blur: Float): GaussianSprite {
        val size = computeBoxGaussianSize(gw, gh, blur)
        val pixels = IntArray(size.width * size.height)
        fillBoxGaussianPixels(gw, gh, blur, size.width, size.height, colorOpaque, pixels)
        return GaussianSprite(createArgbImageBitmap(size.width, size.height, pixels), size.width / 2f, size.height / 2f)
    }
}

internal object GaussianCircleSpriteCache {
    private val lock = Any()
    private val cache = BoundedLruCache<Long, GaussianSprite>(CIRCLE_SPRITE_CACHE_LIMIT)
    @Volatile
    private var readSnapshot: LongSpriteTable = LongSpriteTable.Empty

    fun get(colorOpaque: Int, blur: Float): GaussianSprite {
        val blurQ = (blur * 4f).roundToInt().coerceIn(1, 0xFFFF)
        val packedKey = ((colorOpaque and 0xFFFFFF).toLong()) or (blurQ.toLong() shl 24)
        readSnapshot.get(packedKey)?.let { return it }
        val built = buildCircleSprite(colorOpaque or (0xFF shl 24), blurQ / 4f)
        synchronized(lock) {
            cache.get(packedKey)?.let { return it }
            cache.put(packedKey, built)
            readSnapshot = LongSpriteTable.fromLru(cache, CIRCLE_SPRITE_TABLE_SIZE)
            return built
        }
    }

    private fun buildCircleSprite(colorOpaque: Int, blur: Float): GaussianSprite {
        val sigma = skiaSigma(blur).coerceAtLeast(0.5f)
        val radius = ceil(3f * sigma).toInt().coerceAtLeast(2)
        val size = radius * 2 + 1
        val inv2S2 = 1f / (2f * sigma * sigma)
        val r = (colorOpaque ushr 16) and 0xFF
        val g = (colorOpaque ushr 8) and 0xFF
        val b = colorOpaque and 0xFF
        val pixels = IntArray(size * size)
        for (py in 0 until size) {
            val dy = py - radius
            val dy2 = dy * dy
            val off = py * size
            for (px in 0 until size) {
                val dx = px - radius
                val cov = exp(-(dx * dx + dy2) * inv2S2).coerceIn(0f, 1f)
                val a = (cov * 255f).roundToInt().coerceIn(0, 255)
                pixels[off + px] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return GaussianSprite(createArgbImageBitmap(size, size, pixels), size / 2f, size / 2f)
    }
}

/** 实心圆盘高斯卷积精灵贴图缓存：用精确柱面高斯基元为桌宠云朵光晕等大半径圆盘生成无模糊滤镜贴图。 */
internal object GaussianDiskSpriteCache {
    private val lock = Any()
    private val cache = BoundedLruCache<Long, GaussianSprite>(DISK_SPRITE_CACHE_LIMIT)
    @Volatile
    private var readSnapshot: LongSpriteTable = LongSpriteTable.Empty

    fun get(colorOpaque: Int, diskRadius: Float, blur: Float): GaussianSprite {
        val radiusQ = diskRadius.roundToInt().coerceIn(1, 0xFFFF)
        val blurQ = blur.roundToInt().coerceIn(1, 0xFFFF)
        val packedKey = ((colorOpaque and 0xFFFFFF).toLong()) or (radiusQ.toLong() shl 24) or (blurQ.toLong() shl 40)
        readSnapshot.get(packedKey)?.let { return it }
        val built = buildDiskSprite(colorOpaque or (0xFF shl 24), radiusQ.toFloat(), blurQ.toFloat())
        synchronized(lock) {
            cache.get(packedKey)?.let { return it }
            cache.put(packedKey, built)
            readSnapshot = LongSpriteTable.fromLru(cache, DISK_SPRITE_TABLE_SIZE)
            return built
        }
    }

    private fun buildDiskSprite(colorOpaque: Int, diskRadius: Float, blur: Float): GaussianSprite {
        val sigma = skiaSigma(blur).coerceAtLeast(0.5f)
        val outerR = ceil(diskRadius + 3f * sigma).toInt().coerceAtLeast(2)
        val size = outerR * 2 + 1
        // 用一维径向采样查表计算圆盘与 2D 可分离高斯的精确卷积，仅需数十步积分即可线性插值全图。
        val lutSize = outerR + 4
        val sliceCount = 48
        val dyStep = (2f * diskRadius) / sliceCount
        val invSqrt2PiSigma = 1f / (sqrt(2f * PI.toFloat()) * sigma)
        val invS2 = 1f / (SQRT_2 * sigma)
        val inv2S2 = 1f / (2f * sigma * sigma)
        val lut = FloatArray(lutSize)
        for (ri in 0 until lutSize) {
            val dist = ri.toFloat()
            var acc = 0f
            for (s in 0 until sliceCount) {
                val y = -diskRadius + (s + 0.5f) * dyStep
                val chord = sqrt(max(0f, diskRadius * diskRadius - y * y))
                val gy = exp(-(y * y) * inv2S2) * invSqrt2PiSigma
                val gx = 0.5f * (erfApprox((dist + chord) * invS2) - erfApprox((dist - chord) * invS2))
                acc += gx * gy * dyStep
            }
            lut[ri] = acc.coerceIn(0f, 1f)
        }

        val r = (colorOpaque ushr 16) and 0xFF
        val g = (colorOpaque ushr 8) and 0xFF
        val b = colorOpaque and 0xFF
        val pixels = IntArray(size * size)
        for (py in 0 until size) {
            val dy = (py - outerR).toFloat()
            val dy2 = dy * dy
            val off = py * size
            for (px in 0 until size) {
                val dx = (px - outerR).toFloat()
                val dist = sqrt(dx * dx + dy2)
                val idx = floor(dist).toInt()
                val cov = if (idx >= lutSize - 1) 0f else {
                    val f = dist - idx
                    lut[idx] + (lut[idx + 1] - lut[idx]) * f
                }
                val a = (cov.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                pixels[off + px] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return GaussianSprite(createArgbImageBitmap(size, size, pixels), size / 2f, size / 2f)
    }
}

/** 供 API 31–32 与静态预览兜底的圆角外圈柔光缓存（SDF + erf 解析积分，对标原版 drawHaloRing）。 */
internal object RoundedRingHaloCache {
    private data class Key(
        val wPx: Int,
        val hPx: Int,
        val blurPx: Int,
        val strokePxQ: Int,
        val cornerPxQ: Int,
        val colorA: Int,
        val colorB: Int,
    )

    internal class Entry(val image: ImageBitmap, val padPx: Float)

    private val lock = Any()
    private val cache = BoundedLruCache<Key, Entry>(HALO_CACHE_LIMIT)
    private val paint = Paint().apply {
        isAntiAlias = true
        filterQuality = FilterQuality.Low
    }

    internal fun getEntry(
        width: Float,
        height: Float,
        blurPx: Float,
        strokeWidthPx: Float,
        cornerPx: Float,
        colorA: Color,
        colorB: Color,
    ): Entry {
        val blurKey = blurPx.roundToInt().coerceAtLeast(1)
        val key = Key(
            wPx = width.roundToInt().coerceAtLeast(1),
            hPx = height.roundToInt().coerceAtLeast(1),
            blurPx = blurKey,
            strokePxQ = (strokeWidthPx * 2f).roundToInt().coerceAtLeast(1),
            cornerPxQ = (cornerPx * 2f).roundToInt().coerceAtLeast(1),
            colorA = colorA.toArgb() or (0xFF shl 24),
            colorB = colorB.toArgb() or (0xFF shl 24),
        )
        return synchronized(lock) { cache.get(key) } ?: buildEntry(
            w = width,
            h = height,
            blurPx = blurKey.toFloat(),
            strokeWidthPx = strokeWidthPx,
            cornerPx = cornerPx,
            colorA = key.colorA,
            colorB = key.colorB,
        ).also { built ->
            synchronized(lock) { cache.put(key, built) }
        }
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        alpha: Float,
        blurPx: Float,
        strokeWidthPx: Float,
        cornerPx: Float,
        colorA: Color,
        colorB: Color,
    ) {
        if (alpha <= 0.004f || width <= 0f || height <= 0f) return
        val entry = getEntry(width, height, blurPx, strokeWidthPx, cornerPx, colorA, colorB)
        val pad = entry.padPx
        synchronized(paint) {
            paint.alpha = clamp01(alpha)
            canvas.drawImageRect(
                image = entry.image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(entry.image.width, entry.image.height),
                dstOffset = IntOffset((-pad).roundToInt(), (-pad).roundToInt()),
                dstSize = IntSize((width + pad * 2f).roundToInt(), (height + pad * 2f).roundToInt()),
                paint = paint,
            )
        }
    }

    private fun buildEntry(
        w: Float,
        h: Float,
        blurPx: Float,
        strokeWidthPx: Float,
        cornerPx: Float,
        colorA: Int,
        colorB: Int,
    ): Entry {
        val sigma = skiaSigma(blurPx).coerceAtLeast(0.5f)
        val halfStroke = strokeWidthPx / 2f
        val pad = ceil(3.2f * sigma + halfStroke).coerceAtLeast(4f)
        val scale = 0.5f
        val totalW = w + pad * 2f
        val totalH = h + pad * 2f
        val bmpW = (totalW * scale).roundToInt().coerceAtLeast(8)
        val bmpH = (totalH * scale).roundToInt().coerceAtLeast(8)
        val halfBoxW = w / 2f
        val halfBoxH = h / 2f
        val invS2 = 1f / (SQRT_2 * sigma)
        val ar = (colorA ushr 16) and 0xFF
        val ag = (colorA ushr 8) and 0xFF
        val ab = colorA and 0xFF
        val br = (colorB ushr 16) and 0xFF
        val bg = (colorB ushr 8) and 0xFF
        val bb = colorB and 0xFF
        val diagDenom = max(1f, w * w + h * h)

        val pixels = IntArray(bmpW * bmpH)
        for (py in 0 until bmpH) {
            val fy = (py + 0.5f) / scale - pad
            val relY = fy - halfBoxH
            val rowOffset = py * bmpW
            for (px in 0 until bmpW) {
                val fx = (px + 0.5f) / scale - pad
                val relX = fx - halfBoxW
                val d = roundedBoxSdf(relX, relY, halfBoxW, halfBoxH, cornerPx)
                val band = 0.5f * (erfApprox((d + halfStroke) * invS2) - erfApprox((d - halfStroke) * invS2))
                val cov = band.coerceIn(0f, 1f)
                if (cov <= 0.001f) {
                    pixels[rowOffset + px] = 0
                } else {
                    val tGrad = ((fx * w + fy * h) / diagDenom).coerceIn(0f, 1f)
                    val rr = (ar + (br - ar) * tGrad).roundToInt().coerceIn(0, 255)
                    val gg = (ag + (bg - ag) * tGrad).roundToInt().coerceIn(0, 255)
                    val bbb = (ab + (bb - ab) * tGrad).roundToInt().coerceIn(0, 255)
                    val dither = (motionHash(px.toFloat(), py.toFloat()) - 0.5f) / 255f
                    val a = ((cov + dither).coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                    pixels[rowOffset + px] = (a shl 24) or (rr shl 16) or (gg shl 8) or bbb
                }
            }
        }
        return Entry(createArgbImageBitmap(bmpW, bmpH, pixels), pad)
    }
}

/** 全 GPU 解析高斯环带光圈着色器源码（复用跨平台单一事实源 [RoundedRingHaloAgslSource]）。 */
internal const val RoundedRingHaloAgsl = RoundedRingHaloAgslSource

/** 构造跨平台圆角环带光圈着色器；不支持运行时着色器时返回 null（自动走 [RoundedRingHaloCache]）。 */
internal fun createRoundedRingHaloPlatformShader(): PlatformRuntimeShader? =
    createPlatformRuntimeShader(RoundedRingHaloAgsl)

internal fun updateRoundedRingHaloShader(
    shader: PlatformRuntimeShader,
    width: Float,
    height: Float,
    alpha: Float,
    blurPx: Float,
    strokeWidthPx: Float,
    cornerPx: Float,
    colorA: Color,
    colorB: Color,
) {
    val sigma = skiaSigma(blurPx).coerceAtLeast(0.5f)
    shader.setFloatUniform("boxSize", width, height)
    shader.setFloatUniform("radius", cornerPx)
    shader.setFloatUniform("halfStroke", strokeWidthPx * 0.5f)
    shader.setFloatUniform("invS2", 1f / (SQRT_2 * sigma))
    shader.setFloatUniform("ringAlpha", clamp01(alpha))
    shader.setColorUniform("colorA", colorA)
    shader.setColorUniform("colorB", colorB)
}

/**
 * 以与原掩码高斯模糊线段卷积等价的面积权重 `dA / (2πσ²)` 沿直线段绘制无模糊柔光。
 * 供 ∞ 轨迹生成与索引指示共用。
 */
internal fun drawGaussianGlowSegment(
    canvas: Canvas,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    strokeWidthPx: Float,
    color: Color,
    alpha: Float,
    blurPx: Float,
    additive: Boolean,
    paint: Paint,
    subSteps: Int = 3,
) {
    val safeAlpha = clamp01(alpha)
    if (safeAlpha <= 0.002f || strokeWidthPx <= 0f || blurPx <= 0f) return
    val segLen = hypot(x1 - x0, y1 - y0)
    val steps = if (segLen <= 0.5f) 1 else subSteps
    val ds = max(0.1f, segLen / steps)
    val sigma = skiaSigma(blurPx).coerceAtLeast(0.5f)
    val normDenom = (2f * PI.toFloat() * sigma * sigma).coerceAtLeast(1f)
    val sampleAlpha = clamp01(safeAlpha * (strokeWidthPx * ds / normDenom))
    if (sampleAlpha <= 0.002f) return
    val sprite = GaussianCircleSpriteCache.get(color.toArgb(), blurPx)
    paint.blendMode = if (additive) BlendMode.Plus else BlendMode.SrcOver
    paint.alpha = sampleAlpha
    val hs = sprite.halfW
    for (step in 0 until steps) {
        val f = (step + 0.5f) / steps
        val x = x0 + (x1 - x0) * f
        val y = y0 + (y1 - y0) * f
        canvas.drawImage(sprite.image, Offset(x - hs, y - hs), paint)
    }
}
