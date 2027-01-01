package com.promenar.infinity.ui.common.motion

import androidx.compose.ui.graphics.Canvas
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/*
 * 星洄与灯珠统一白精灵图集 + 零每帧堆分配 GPU `drawVertices` 批处理引擎：
 * - 单张 1024×1024 纯白预乘通道图集（4 MB 有界），所有槽位间强制保留 >= 2px 透明 gutter 防双线性渗色；
 * - 静态内置槽位：2 张 128×128 峰值 1.0 归一化 + 蓝噪声微抖动径向光晕（cold/warm 与 amber/star）、
 *   3 档 MIP 匹配抗锯齿圆盘（8×8 / 24×24 / 64×64，缩放比恒落于 0.5×–2.0×，消除微尘缩采样闪烁）；
 * - 动态货架区：1:1 按 (gwQ, ghQ, blurQ) 打包纯白方形高斯光晕，热路径走无锁原始 Long 开放定址快照，
 *   货架满载时仅清空动态区并递增 epoch，永不泄漏显存；
 * - 批处理提交器：SpriteQuadBatch（图集纹理四边形）、SolidQuadBatch（8 顶点解析 AA 精准矩形）、
 *   AaRibbonBatch（8 顶点 / 6 三角形无纹理 GPU 解析 AA 羽化丝线），全部复用静态只读不可变 ShortArray 索引池。
 */

internal const val MOTION_ATLAS_SIZE = 1024
internal const val MOTION_ATLAS_GUTTER = 2
internal const val MOTION_ATLAS_MAX_BOX_DIM = 256
internal const val MOTION_ATLAS_RADIAL_SIZE = 128
internal const val MOTION_ATLAS_DYNAMIC_START_Y = MOTION_ATLAS_GUTTER + MOTION_ATLAS_RADIAL_SIZE + MOTION_ATLAS_GUTTER

internal const val RADIAL_STRAND_MID_RATIO = 0.043f / 0.09f
internal const val RADIAL_SPARK_MID_RATIO = 0.08f / 0.5f

internal const val DISK_TIER_SMALL_MAX_RADIUS = 2.5f
internal const val DISK_TIER_MEDIUM_MAX_RADIUS = 10.0f
internal const val DISK_MIN_SUBPIXEL_RADIUS = 0.75f

private const val ATLAS_DYNAMIC_TABLE_SIZE = 1024
private const val EMPTY_ATLAS_KEY = 0L

internal const val MAX_SPRITE_QUADS_PER_DRAW = 8000
internal const val MAX_RIBBONS_PER_DRAW = 4000
internal const val MAX_AA_RECTS_PER_DRAW = 4000

private val QUAD_TIERS = intArrayOf(256, 1024, 2048, 4096, MAX_SPRITE_QUADS_PER_DRAW)
private val RIBBON_TIERS = intArrayOf(256, 1024, 2048, MAX_RIBBONS_PER_DRAW)
private val AA_RECT_TIERS = intArrayOf(256, 1024, 2048, MAX_AA_RECTS_PER_DRAW)

/** 将 24 位 RGB 与 [0, 1] 浮点透明度快速打包为非预乘 ARGB 整型，NaN 与越界输入安全钳制。 */
internal fun packVertexArgb(rgb24: Int, alpha: Float): Int {
    val rgb = rgb24 and 0x00FFFFFF
    if (alpha <= 0f || alpha.isNaN()) return rgb
    if (alpha >= 1f) return (0xFF shl 24) or rgb
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or rgb
}

/** 将纯白方形高斯光晕量化维度打包进非零 64 位原始 Long（颜色由绘制期顶点色调制，不进入图集键）。 */
internal fun packWhiteBoxGlowKey(gwQ: Int, ghQ: Int, blurQ: Int): Long {
    val wBits = gwQ.coerceIn(1, 0x1FFF).toLong()
    val hBits = ghQ.coerceIn(1, 0x1FFF).toLong()
    val bBits = blurQ.coerceIn(1, 0x3FFF).toLong()
    return wBits or (hBits shl 13) or (bBits shl 26)
}

/** 按屏幕半径选择 3 档 MIP 匹配抗锯齿圆盘槽位（0: 8×8, 1: 24×24, 2: 64×64），确保缩放比落于 0.5×–2.0×。 */
internal fun selectDiskMipTier(radiusPx: Float): Int = when {
    radiusPx <= DISK_TIER_SMALL_MAX_RADIUS -> 0
    radiusPx <= DISK_TIER_MEDIUM_MAX_RADIUS -> 1
    else -> 2
}

/** 确定性高频蓝噪声（Interleaved Gradient Noise），用于消除 8-bit 径向低透明度光晕带状伪影。 */
internal fun interleavedGradientNoise(px: Int, py: Int): Float =
    fract(52.9829189f * fract(0.06711056f * px + 0.00583715f * py))

/** 3 段线性径向光晕归一化曲线（中心 1.0 → 中点 [midRatio] → 边缘 0.0）。 */
internal fun radialHaloCoverage(t: Float, midRatio: Float): Float = when {
    t <= 0f -> 1f
    t >= 1f -> 0f
    t <= 0.5f -> 1f + (midRatio - 1f) * (t * 2f)
    else -> midRatio * (1f - (t - 0.5f) * 2f)
}

/** 向像素缓冲烘焙峰值 1.0 归一化 + 蓝噪声微抖动的纯白径向光晕贴图。 */
internal fun fillRadialHaloPixels(
    size: Int,
    midRatio: Float,
    dst: IntArray,
    dstX: Int = 0,
    dstY: Int = 0,
    dstStride: Int = size,
) {
    val half = size * 0.5f
    val invHalf = 1f / half
    for (py in 0 until size) {
        val dy = (py + 0.5f) - half
        val rowOff = (dstY + py) * dstStride + dstX
        for (px in 0 until size) {
            val dx = (px + 0.5f) - half
            val t = hypot(dx, dy) * invHalf
            val cov = radialHaloCoverage(t, midRatio)
            val a = when {
                cov <= 0f -> 0
                cov >= 1f -> 255
                else -> {
                    val dither = (interleavedGradientNoise(px, py) - 0.5f) / 255f
                    ((cov + dither).coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
                }
            }
            dst[rowOff + px] = if (a == 0) 0 else (a shl 24) or 0x00FFFFFF
        }
    }
}

/** 向像素缓冲烘焙解析 1-texel 抗锯齿纯白圆盘贴图。 */
internal fun fillAaDiskPixels(
    size: Int,
    diskRadiusTex: Float,
    dst: IntArray,
    dstX: Int = 0,
    dstY: Int = 0,
    dstStride: Int = size,
) {
    val half = size * 0.5f
    for (py in 0 until size) {
        val dy = (py + 0.5f) - half
        val rowOff = (dstY + py) * dstStride + dstX
        for (px in 0 until size) {
            val dx = (px + 0.5f) - half
            val dist = hypot(dx, dy)
            val cov = clamp01(diskRadiusTex + 0.5f - dist)
            val a = (cov * 255f).roundToInt().coerceIn(0, 255)
            dst[rowOff + px] = if (a == 0) 0 else (a shl 24) or 0x00FFFFFF
        }
    }
}

/** 图集内一个矩形精灵槽位（像素坐标 UV 与 1:1 半宽高）。 */
internal class AtlasSlot(
    val u0: Float,
    val v0: Float,
    val u1: Float,
    val v1: Float,
    val halfW: Float,
    val halfH: Float,
)

/** 抗锯齿圆盘槽位（含紧贴 UV 窗口与按屏幕半径换算四边形半宽的系数）。 */
internal class DiskAtlasSlot(
    val u0: Float,
    val v0: Float,
    val u1: Float,
    val v1: Float,
    val diskRadiusTex: Float,
    val quadHalfPerRadius: Float,
)

/**
 * 纯几何货架打包器（强制所有槽位四周留足 [gutter] 透明隔离带），可无依赖单测校验。
 * 成功时返回 `(x shl 16) or y`，空间不足返回 `-1L`。
 */
internal class MotionAtlasShelfLayout(
    val atlasSize: Int = MOTION_ATLAS_SIZE,
    val startY: Int = MOTION_ATLAS_DYNAMIC_START_Y,
    val gutter: Int = MOTION_ATLAS_GUTTER,
) {
    var cursorX: Int = gutter
        private set
    var cursorY: Int = startY
        private set
    var rowHeight: Int = 0
        private set
    var epoch: Int = 0
        private set

    fun allocate(width: Int, height: Int): Long {
        if (width <= 0 || height <= 0) return -1L
        if (width + gutter * 2 > atlasSize || startY + height + gutter > atlasSize) return -1L
        var x = cursorX
        var y = cursorY
        if (x + width + gutter > atlasSize) {
            x = gutter
            y = cursorY + rowHeight + gutter
            if (y + height + gutter > atlasSize) return -1L
            cursorX = x + width + gutter
            cursorY = y
            rowHeight = height
            return (x.toLong() shl 16) or y.toLong()
        }
        if (y + height + gutter > atlasSize) return -1L
        cursorX = x + width + gutter
        if (height > rowHeight) rowHeight = height
        return (x.toLong() shl 16) or y.toLong()
    }

    fun reset() {
        cursorX = gutter
        cursorY = startY
        rowHeight = 0
        epoch++
    }
}

/** 无锁只读原始 Long 键图集槽位快照表（热路径零分配、零装箱、零锁争用）。 */
private class LongAtlasSlotTable(
    private val keys: LongArray,
    private val values: Array<AtlasSlot?>,
) {
    private val mask: Int = keys.size - 1

    fun get(key: Long): AtlasSlot? {
        if (mask < 0) return null
        var slot = mixSlot(key, mask)
        while (true) {
            val existing = keys[slot]
            if (existing == key) return values[slot]
            if (existing == EMPTY_ATLAS_KEY) return null
            slot = (slot + 1) and mask
        }
    }

    companion object {
        val Empty = LongAtlasSlotTable(LongArray(0), emptyArray())

        fun fromMap(map: Map<Long, AtlasSlot>, tableSize: Int): LongAtlasSlotTable {
            var cap = tableSize
            while (cap < map.size * 2) cap *= 2
            val keys = LongArray(cap)
            val values = arrayOfNulls<AtlasSlot>(cap)
            val mask = cap - 1
            for ((key, value) in map) {
                var slot = mixSlot(key, mask)
                while (keys[slot] != EMPTY_ATLAS_KEY) {
                    slot = (slot + 1) and mask
                }
                keys[slot] = key
                values[slot] = value
            }
            return LongAtlasSlotTable(keys, values)
        }

        private fun mixSlot(key: Long, mask: Int): Int {
            var h = key xor (key ushr 33)
            h *= -49064778989728563L
            h = h xor (h ushr 33)
            return h.toInt() and mask
        }
    }
}

/**
 * 统一白通道预乘精灵图集单例：
 * - 静态区（顶部 y ∈ [2, 130)）在首次初始化时烘焙 2 张 128×128 径向光晕与 3 档 8×8/24×24/64×64 AA 圆盘；
 * - 动态区（y >= 132）按需货架打包 1:1 方形高斯光晕，冷未命中标记脏位并在批次提交前合并上传一次；
 * - 稳态帧全程零锁、零上传、零堆分配。
 */
internal object MotionSpriteAtlas {
    private val lock = Any()
    private val stagingPixels = IntArray(MOTION_ATLAS_SIZE * MOTION_ATLAS_SIZE)
    private val shelf = MotionAtlasShelfLayout(
        atlasSize = MOTION_ATLAS_SIZE,
        startY = MOTION_ATLAS_DYNAMIC_START_Y,
        gutter = MOTION_ATLAS_GUTTER,
    )
    private val dynamicMap = HashMap<Long, AtlasSlot>(64)

    @Volatile
    private var readSnapshot: LongAtlasSlotTable = LongAtlasSlotTable.Empty

    @Volatile
    private var cachedTexture: PlatformAtlasTexture? = null

    @Volatile
    private var textureDirty: Boolean = true

    @Volatile
    var epoch: Int = 0
        private set

    val radialStrandSlot: AtlasSlot
    val radialSparkSlot: AtlasSlot
    val diskLargeSlot: DiskAtlasSlot
    val diskMediumSlot: DiskAtlasSlot
    val diskSmallSlot: DiskAtlasSlot

    init {
        val g = MOTION_ATLAS_GUTTER
        val rSize = MOTION_ATLAS_RADIAL_SIZE

        // 1. 丝线径向光晕（cold/warm：1.0 : 0.478 : 0.0）
        val strandX = g
        val strandY = g
        fillRadialHaloPixels(rSize, RADIAL_STRAND_MID_RATIO, stagingPixels, strandX, strandY, MOTION_ATLAS_SIZE)
        radialStrandSlot = AtlasSlot(
            u0 = strandX.toFloat(),
            v0 = strandY.toFloat(),
            u1 = (strandX + rSize).toFloat(),
            v1 = (strandY + rSize).toFloat(),
            halfW = rSize * 0.5f,
            halfH = rSize * 0.5f,
        )

        // 2. 前景星芒径向光晕（amber/star：1.0 : 0.16 : 0.0）
        val sparkX = strandX + rSize + g
        val sparkY = g
        fillRadialHaloPixels(rSize, RADIAL_SPARK_MID_RATIO, stagingPixels, sparkX, sparkY, MOTION_ATLAS_SIZE)
        radialSparkSlot = AtlasSlot(
            u0 = sparkX.toFloat(),
            v0 = sparkY.toFloat(),
            u1 = (sparkX + rSize).toFloat(),
            v1 = (sparkY + rSize).toFloat(),
            halfW = rSize * 0.5f,
            halfH = rSize * 0.5f,
        )

        // 3. 大号 AA 圆盘（64×64，用于 r > 10px，R_tex = 20px → 10..40px 缩放比严格落于 0.5×–2.0×）
        val largeX = sparkX + rSize + g
        val largeY = g
        fillAaDiskPixels(64, 20f, stagingPixels, largeX, largeY, MOTION_ATLAS_SIZE)
        diskLargeSlot = buildDiskSlot(largeX, largeY, cellSize = 64, diskRadiusTex = 20f, uvHalf = 22f)

        // 4. 中号 AA 圆盘（24×24，用于 2.5 < r <= 10px，R_tex = 5px → 2.5..10px 缩放比严格落于 0.5×–2.0×）
        val medX = largeX + 64 + g
        val medY = g
        fillAaDiskPixels(24, 5f, stagingPixels, medX, medY, MOTION_ATLAS_SIZE)
        diskMediumSlot = buildDiskSlot(medX, medY, cellSize = 24, diskRadiusTex = 5f, uvHalf = 6.5f)

        // 5. 小号 AA 圆盘（8×8，用于 r <= 2.5px，R_tex = 2px → 1.0..2.5px 缩放比严格落于 0.5×–1.25×）
        val smallX = medX + 24 + g
        val smallY = g
        fillAaDiskPixels(8, 2f, stagingPixels, smallX, smallY, MOTION_ATLAS_SIZE)
        diskSmallSlot = buildDiskSlot(smallX, smallY, cellSize = 8, diskRadiusTex = 2f, uvHalf = 3.5f)
    }

    private fun buildDiskSlot(
        cellX: Int,
        cellY: Int,
        cellSize: Int,
        diskRadiusTex: Float,
        uvHalf: Float,
    ): DiskAtlasSlot {
        val cx = cellX + cellSize * 0.5f
        val cy = cellY + cellSize * 0.5f
        return DiskAtlasSlot(
            u0 = cx - uvHalf,
            v0 = cy - uvHalf,
            u1 = cx + uvHalf,
            v1 = cy + uvHalf,
            diskRadiusTex = diskRadiusTex,
            quadHalfPerRadius = uvHalf / diskRadiusTex,
        )
    }

    fun diskSlotForRadius(radiusPx: Float): DiskAtlasSlot = when (selectDiskMipTier(radiusPx)) {
        0 -> diskSmallSlot
        1 -> diskMediumSlot
        else -> diskLargeSlot
    }

    /**
     * 获取或按需烘焙 1:1 纯白方形高斯光晕槽位；超过图集单槽上限 [MOTION_ATLAS_MAX_BOX_DIM] 时返回 null 交由单精灵兜底。
     * 命中热路径零锁、零分配。
     */
    fun getOrInsertBoxGlow(gwQ: Int, ghQ: Int, blurQ: Int, packedKey: Long): AtlasSlot? {
        readSnapshot.get(packedKey)?.let { return it }
        val gw = gwQ / 2f
        val gh = ghQ / 2f
        val blur = blurQ / 2f
        val size = computeBoxGaussianSize(gw, gh, blur)
        if (size.width > MOTION_ATLAS_MAX_BOX_DIM || size.height > MOTION_ATLAS_MAX_BOX_DIM) return null
        synchronized(lock) {
            dynamicMap[packedKey]?.let { return it }
            var packedPos = shelf.allocate(size.width, size.height)
            if (packedPos < 0L) {
                // 动态区满载时整体复位并保留静态区，保证图集有界零泄漏。
                dynamicMap.clear()
                stagingPixels.fill(0, MOTION_ATLAS_DYNAMIC_START_Y * MOTION_ATLAS_SIZE, stagingPixels.size)
                shelf.reset()
                epoch = shelf.epoch
                packedPos = shelf.allocate(size.width, size.height)
                if (packedPos < 0L) return null
            }
            val slotX = (packedPos ushr 16).toInt()
            val slotY = (packedPos and 0xFFFFL).toInt()
            fillBoxGaussianPixels(
                gw = gw,
                gh = gh,
                blur = blur,
                bmpW = size.width,
                bmpH = size.height,
                colorOpaque = 0xFFFFFFFF.toInt(),
                dst = stagingPixels,
                dstX = slotX,
                dstY = slotY,
                dstStride = MOTION_ATLAS_SIZE,
            )
            val slot = AtlasSlot(
                u0 = slotX.toFloat(),
                v0 = slotY.toFloat(),
                u1 = (slotX + size.width).toFloat(),
                v1 = (slotY + size.height).toFloat(),
                halfW = size.width * 0.5f,
                halfH = size.height * 0.5f,
            )
            dynamicMap[packedKey] = slot
            readSnapshot = LongAtlasSlotTable.fromMap(dynamicMap, ATLAS_DYNAMIC_TABLE_SIZE)
            textureDirty = true
            return slot
        }
    }

    /** 仅当存在冷未命中写入时重建一次不可变 GPU 图集纹理；稳态帧单次 volatile 读取直接命中。 */
    fun commitTexture(): PlatformAtlasTexture {
        val existing = cachedTexture
        if (existing != null && !textureDirty) return existing
        synchronized(lock) {
            val current = cachedTexture
            if (current != null && !textureDirty) return current
            val rebuilt = createPlatformAtlasTexture(MOTION_ATLAS_SIZE, MOTION_ATLAS_SIZE, stagingPixels)
            cachedTexture = rebuilt
            textureDirty = false
            return rebuilt
        }
    }
}

/* =========================== 只读不可变静态 ShortArray 索引池 =========================== */

internal fun buildQuadIndexPool(quads: Int): ShortArray {
    require(quads in 1..MAX_SPRITE_QUADS_PER_DRAW) { "四边形池档位越界：$quads" }
    val indices = ShortArray(quads * 6)
    var out = 0
    for (q in 0 until quads) {
        val v = q * 4
        indices[out++] = v.toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = v.toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 3).toShort()
    }
    return indices
}

internal fun buildRibbonIndexPool(segments: Int): ShortArray {
    require(segments in 1..MAX_RIBBONS_PER_DRAW) { "羽化丝线池档位越界：$segments" }
    val indices = ShortArray(segments * 18)
    var out = 0
    for (s in 0 until segments) {
        val v = s * 8
        // 左侧 1px 羽化带 (v0, v1, v5) + (v0, v5, v4)
        indices[out++] = v.toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 5).toShort()
        indices[out++] = v.toShort()
        indices[out++] = (v + 5).toShort()
        indices[out++] = (v + 4).toShort()
        // 中间内芯带 (v1, v2, v6) + (v1, v6, v5)
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 5).toShort()
        // 右侧 1px 羽化带 (v2, v3, v7) + (v2, v7, v6)
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 3).toShort()
        indices[out++] = (v + 7).toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 7).toShort()
        indices[out++] = (v + 6).toShort()
    }
    return indices
}

internal fun buildAaRectIndexPool(rects: Int): ShortArray {
    require(rects in 1..MAX_AA_RECTS_PER_DRAW) { "解析 AA 矩形池档位越界：$rects" }
    val indices = ShortArray(rects * 30)
    var out = 0
    for (r in 0 until rects) {
        val v = r * 8
        // 内芯 (0, 1, 2) + (0, 2, 3)
        indices[out++] = v.toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = v.toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 3).toShort()
        // 上羽化边 (4, 5, 1) + (4, 1, 0)
        indices[out++] = (v + 4).toShort()
        indices[out++] = (v + 5).toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 4).toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = v.toShort()
        // 右羽化边 (1, 5, 6) + (1, 6, 2)
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 5).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 1).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 2).toShort()
        // 下羽化边 (3, 2, 6) + (3, 6, 7)
        indices[out++] = (v + 3).toShort()
        indices[out++] = (v + 2).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 3).toShort()
        indices[out++] = (v + 6).toShort()
        indices[out++] = (v + 7).toShort()
        // 左羽化边 (4, 0, 3) + (4, 3, 7)
        indices[out++] = (v + 4).toShort()
        indices[out++] = v.toShort()
        indices[out++] = (v + 3).toShort()
        indices[out++] = (v + 4).toShort()
        indices[out++] = (v + 3).toShort()
        indices[out++] = (v + 7).toShort()
    }
    return indices
}

private object StaticIndexPools {
    private val quadPools = arrayOfNulls<ShortArray>(QUAD_TIERS.size)
    private val ribbonPools = arrayOfNulls<ShortArray>(RIBBON_TIERS.size)
    private val aaRectPools = arrayOfNulls<ShortArray>(AA_RECT_TIERS.size)

    fun quadTierIndex(count: Int): Int {
        for (i in QUAD_TIERS.indices) {
            if (count <= QUAD_TIERS[i]) return i
        }
        return QUAD_TIERS.lastIndex
    }

    fun quadTierCapacity(tierIndex: Int): Int = QUAD_TIERS[tierIndex]

    fun quadIndices(tierIndex: Int): ShortArray {
        quadPools[tierIndex]?.let { return it }
        return synchronized(quadPools) {
            quadPools[tierIndex] ?: buildQuadIndexPool(QUAD_TIERS[tierIndex]).also { quadPools[tierIndex] = it }
        }
    }

    fun ribbonTierIndex(count: Int): Int {
        for (i in RIBBON_TIERS.indices) {
            if (count <= RIBBON_TIERS[i]) return i
        }
        return RIBBON_TIERS.lastIndex
    }

    fun ribbonTierCapacity(tierIndex: Int): Int = RIBBON_TIERS[tierIndex]

    fun ribbonIndices(tierIndex: Int): ShortArray {
        ribbonPools[tierIndex]?.let { return it }
        return synchronized(ribbonPools) {
            ribbonPools[tierIndex] ?: buildRibbonIndexPool(RIBBON_TIERS[tierIndex]).also { ribbonPools[tierIndex] = it }
        }
    }

    fun aaRectTierIndex(count: Int): Int {
        for (i in AA_RECT_TIERS.indices) {
            if (count <= AA_RECT_TIERS[i]) return i
        }
        return AA_RECT_TIERS.lastIndex
    }

    fun aaRectTierCapacity(tierIndex: Int): Int = AA_RECT_TIERS[tierIndex]

    fun aaRectIndices(tierIndex: Int): ShortArray {
        aaRectPools[tierIndex]?.let { return it }
        return synchronized(aaRectPools) {
            aaRectPools[tierIndex] ?: buildAaRectIndexPool(AA_RECT_TIERS[tierIndex]).also { aaRectPools[tierIndex] = it }
        }
    }
}

/* =========================== 零每帧堆分配 GPU 批处理提交器 =========================== */

/**
 * 精灵图集四边形批处理器：
 * 复用原始浮点/整型顶点缓冲，单批最多 8,000 个四边形（32,000 顶点 <= Short.MAX_VALUE），超限时自动分段提交。
 */
internal class SpriteQuadBatch(initialQuads: Int = 256) {
    private var capacityQuads = QUAD_TIERS[StaticIndexPools.quadTierIndex(initialQuads.coerceAtLeast(1))]
    private var positions = FloatArray(capacityQuads * 8)
    private var texCoords = FloatArray(capacityQuads * 8)
    private var colors = IntArray(capacityQuads * 4)
    private var chunkPositions: FloatArray? = null
    private var chunkTexCoords: FloatArray? = null
    private var chunkColors: IntArray? = null

    var quadCount: Int = 0
        private set

    val isEmpty: Boolean get() = quadCount == 0

    fun reset() {
        quadCount = 0
    }

    private fun ensureCapacity(neededQuads: Int) {
        if (neededQuads <= capacityQuads) return
        val newCap = if (neededQuads <= MAX_SPRITE_QUADS_PER_DRAW) {
            QUAD_TIERS[StaticIndexPools.quadTierIndex(neededQuads)]
        } else {
            var cap = capacityQuads
            while (cap < neededQuads) cap *= 2
            cap
        }
        positions = positions.copyOf(newCap * 8)
        texCoords = texCoords.copyOf(newCap * 8)
        colors = colors.copyOf(newCap * 4)
        capacityQuads = newCap
    }

    fun addQuad(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        u0: Float,
        v0: Float,
        u1: Float,
        v1: Float,
        argb: Int,
    ) {
        if ((argb ushr 24) == 0) return
        val q = quadCount
        ensureCapacity(q + 1)
        val pOff = q * 8
        val pos = positions
        pos[pOff] = x0
        pos[pOff + 1] = y0
        pos[pOff + 2] = x1
        pos[pOff + 3] = y0
        pos[pOff + 4] = x1
        pos[pOff + 5] = y1
        pos[pOff + 6] = x0
        pos[pOff + 7] = y1

        val uv = texCoords
        uv[pOff] = u0
        uv[pOff + 1] = v0
        uv[pOff + 2] = u1
        uv[pOff + 3] = v0
        uv[pOff + 4] = u1
        uv[pOff + 5] = v1
        uv[pOff + 6] = u0
        uv[pOff + 7] = v1

        val cOff = q * 4
        val col = colors
        col[cOff] = argb
        col[cOff + 1] = argb
        col[cOff + 2] = argb
        col[cOff + 3] = argb
        quadCount = q + 1
    }

    fun addSlotCentered(slot: AtlasSlot, cx: Float, cy: Float, argb: Int) {
        addQuad(
            x0 = cx - slot.halfW,
            y0 = cy - slot.halfH,
            x1 = cx + slot.halfW,
            y1 = cy + slot.halfH,
            u0 = slot.u0,
            v0 = slot.v0,
            u1 = slot.u1,
            v1 = slot.v1,
            argb = argb,
        )
    }

    fun addRadialHalo(slot: AtlasSlot, cx: Float, cy: Float, radius: Float, rgb24: Int, alpha: Float) {
        if (radius <= 0f || alpha <= 0.0005f) return
        val argb = packVertexArgb(rgb24, alpha)
        addQuad(
            x0 = cx - radius,
            y0 = cy - radius,
            x1 = cx + radius,
            y1 = cy + radius,
            u0 = slot.u0,
            v0 = slot.v0,
            u1 = slot.u1,
            v1 = slot.v1,
            argb = argb,
        )
    }

    fun addDisk(cx: Float, cy: Float, radius: Float, rgb24: Int, alpha: Float) {
        if (radius <= 0f || alpha <= 0.001f) return
        val drawRadius: Float
        val effAlpha: Float
        if (radius < DISK_MIN_SUBPIXEL_RADIUS) {
            // 极小亚像素微尘按面积守恒拓宽至 0.75px 并等比降 alpha，消除低 DPI 像素中心间隙闪烁。
            val ratio = radius / DISK_MIN_SUBPIXEL_RADIUS
            drawRadius = DISK_MIN_SUBPIXEL_RADIUS
            effAlpha = alpha * ratio * ratio
        } else {
            drawRadius = radius
            effAlpha = alpha
        }
        val argb = packVertexArgb(rgb24, effAlpha)
        if ((argb ushr 24) == 0) return
        val slot = MotionSpriteAtlas.diskSlotForRadius(drawRadius)
        val half = drawRadius * slot.quadHalfPerRadius
        addQuad(
            x0 = cx - half,
            y0 = cy - half,
            x1 = cx + half,
            y1 = cy + half,
            u0 = slot.u0,
            v0 = slot.v0,
            u1 = slot.u1,
            v1 = slot.v1,
            argb = argb,
        )
    }

    fun flush(canvas: Canvas, atlas: PlatformAtlasTexture, additive: Boolean) {
        val count = quadCount
        if (count == 0) return
        if (count <= MAX_SPRITE_QUADS_PER_DRAW) {
            val tierIdx = StaticIndexPools.quadTierIndex(count)
            val tierCap = StaticIndexPools.quadTierCapacity(tierIdx)
            ensureCapacity(tierCap)
            canvas.drawTexturedQuadVertices(
                atlas = atlas,
                vertexCount = count * 4,
                tierVertexCount = tierCap * 4,
                positions = positions,
                texCoords = texCoords,
                colors = colors,
                indices = StaticIndexPools.quadIndices(tierIdx),
                indexCount = count * 6,
                additive = additive,
            )
            return
        }
        val cPos = chunkPositions ?: FloatArray(MAX_SPRITE_QUADS_PER_DRAW * 8).also { chunkPositions = it }
        val cUv = chunkTexCoords ?: FloatArray(MAX_SPRITE_QUADS_PER_DRAW * 8).also { chunkTexCoords = it }
        val cCol = chunkColors ?: IntArray(MAX_SPRITE_QUADS_PER_DRAW * 4).also { chunkColors = it }
        var start = 0
        while (start < count) {
            val chunk = min(MAX_SPRITE_QUADS_PER_DRAW, count - start)
            positions.copyInto(cPos, 0, start * 8, (start + chunk) * 8)
            texCoords.copyInto(cUv, 0, start * 8, (start + chunk) * 8)
            colors.copyInto(cCol, 0, start * 4, (start + chunk) * 4)
            val tierIdx = StaticIndexPools.quadTierIndex(chunk)
            val tierCap = StaticIndexPools.quadTierCapacity(tierIdx)
            canvas.drawTexturedQuadVertices(
                atlas = atlas,
                vertexCount = chunk * 4,
                tierVertexCount = tierCap * 4,
                positions = cPos,
                texCoords = cUv,
                colors = cCol,
                indices = StaticIndexPools.quadIndices(tierIdx),
                indexCount = chunk * 6,
                additive = additive,
            )
            start += chunk
        }
    }
}

/**
 * 无纹理 GPU 解析抗锯齿矩形批处理器（8 顶点 / 10 三角形，等价 Skia `GrAAFillRectOp`）：
 * 1 次 `drawVertices` 替代 1,190+ 次 `drawRect`，同时在任意亚像素尺寸与移动轨迹下保持严格面积守恒抗锯齿。
 */
internal class SolidQuadBatch(initialRects: Int = 256) {
    private var capacityRects = AA_RECT_TIERS[StaticIndexPools.aaRectTierIndex(initialRects.coerceAtLeast(1))]
    private var positions = FloatArray(capacityRects * 16)
    private var colors = IntArray(capacityRects * 8)
    private var chunkPositions: FloatArray? = null
    private var chunkColors: IntArray? = null

    var rectCount: Int = 0
        private set

    val isEmpty: Boolean get() = rectCount == 0

    fun reset() {
        rectCount = 0
    }

    private fun ensureCapacity(neededRects: Int) {
        if (neededRects <= capacityRects) return
        val newCap = if (neededRects <= MAX_AA_RECTS_PER_DRAW) {
            AA_RECT_TIERS[StaticIndexPools.aaRectTierIndex(neededRects)]
        } else {
            var cap = capacityRects
            while (cap < neededRects) cap *= 2
            cap
        }
        positions = positions.copyOf(newCap * 16)
        colors = colors.copyOf(newCap * 8)
        capacityRects = newCap
    }

    fun addRect(left: Float, top: Float, right: Float, bottom: Float, argb: Int) {
        val alphaByte = argb ushr 24
        if (alphaByte == 0) return
        val w = right - left
        val h = bottom - top
        if (w <= 0f || h <= 0f) return

        val ix0: Float
        val ix1: Float
        val ox0: Float
        val ox1: Float
        val covX: Float
        if (w >= 1f) {
            ix0 = left + 0.5f
            ix1 = right - 0.5f
            ox0 = left - 0.5f
            ox1 = right + 0.5f
            covX = 1f
        } else {
            val cx = (left + right) * 0.5f
            ix0 = cx
            ix1 = cx
            ox0 = cx - 1f
            ox1 = cx + 1f
            covX = w
        }

        val iy0: Float
        val iy1: Float
        val oy0: Float
        val oy1: Float
        val covY: Float
        if (h >= 1f) {
            iy0 = top + 0.5f
            iy1 = bottom - 0.5f
            oy0 = top - 0.5f
            oy1 = bottom + 0.5f
            covY = 1f
        } else {
            val cy = (top + bottom) * 0.5f
            iy0 = cy
            iy1 = cy
            oy0 = cy - 1f
            oy1 = cy + 1f
            covY = h
        }

        val rgb = argb and 0x00FFFFFF
        val innerArgb = if (covX >= 1f && covY >= 1f) {
            argb
        } else {
            val scaledA = (alphaByte * covX * covY + 0.5f).toInt().coerceIn(0, 255)
            if (scaledA == 0) return
            (scaledA shl 24) or rgb
        }

        val r = rectCount
        ensureCapacity(r + 1)
        val pOff = r * 16
        val pos = positions
        // 内芯 4 顶点 (0..3)
        pos[pOff] = ix0
        pos[pOff + 1] = iy0
        pos[pOff + 2] = ix1
        pos[pOff + 3] = iy0
        pos[pOff + 4] = ix1
        pos[pOff + 5] = iy1
        pos[pOff + 6] = ix0
        pos[pOff + 7] = iy1
        // 外沿 4 顶点 (4..7)
        pos[pOff + 8] = ox0
        pos[pOff + 9] = oy0
        pos[pOff + 10] = ox1
        pos[pOff + 11] = oy0
        pos[pOff + 12] = ox1
        pos[pOff + 13] = oy1
        pos[pOff + 14] = ox0
        pos[pOff + 15] = oy1

        val cOff = r * 8
        val col = colors
        col[cOff] = innerArgb
        col[cOff + 1] = innerArgb
        col[cOff + 2] = innerArgb
        col[cOff + 3] = innerArgb
        // 外沿保持同 RGB 且 alpha = 0，避免未预乘插值暗边。
        col[cOff + 4] = rgb
        col[cOff + 5] = rgb
        col[cOff + 6] = rgb
        col[cOff + 7] = rgb
        rectCount = r + 1
    }

    fun addQuadList(list: QuadList, argb: Int) {
        if (list.isEmpty || (argb ushr 24) == 0) return
        ensureCapacity(rectCount + list.count)
        val data = list.data
        val total = list.count * 4
        var i = 0
        while (i < total) {
            addRect(data[i], data[i + 1], data[i + 2], data[i + 3], argb)
            i += 4
        }
    }

    fun flush(canvas: Canvas, additive: Boolean = false) {
        val count = rectCount
        if (count == 0) return
        if (count <= MAX_AA_RECTS_PER_DRAW) {
            val tierIdx = StaticIndexPools.aaRectTierIndex(count)
            val tierCap = StaticIndexPools.aaRectTierCapacity(tierIdx)
            ensureCapacity(tierCap)
            canvas.drawColoredTrianglesVertices(
                vertexCount = count * 8,
                tierVertexCount = tierCap * 8,
                positions = positions,
                colors = colors,
                indices = StaticIndexPools.aaRectIndices(tierIdx),
                indexCount = count * 30,
                additive = additive,
            )
            return
        }
        val cPos = chunkPositions ?: FloatArray(MAX_AA_RECTS_PER_DRAW * 16).also { chunkPositions = it }
        val cCol = chunkColors ?: IntArray(MAX_AA_RECTS_PER_DRAW * 8).also { chunkColors = it }
        var start = 0
        while (start < count) {
            val chunk = min(MAX_AA_RECTS_PER_DRAW, count - start)
            positions.copyInto(cPos, 0, start * 16, (start + chunk) * 16)
            colors.copyInto(cCol, 0, start * 8, (start + chunk) * 8)
            val tierIdx = StaticIndexPools.aaRectTierIndex(chunk)
            val tierCap = StaticIndexPools.aaRectTierCapacity(tierIdx)
            canvas.drawColoredTrianglesVertices(
                vertexCount = chunk * 8,
                tierVertexCount = tierCap * 8,
                positions = cPos,
                colors = cCol,
                indices = StaticIndexPools.aaRectIndices(tierIdx),
                indexCount = chunk * 30,
                additive = additive,
            )
            start += chunk
        }
    }
}

/**
 * 无纹理 GPU 解析抗锯齿羽化丝线批处理器（8 顶点 / 6 三角形）：
 * 内芯 + 两侧 1px 顶点 alpha=0（同 RGB）羽化边，零纹理、零圆帽 CPU 细分、支持任意每段连续 alpha 与亚像素细线覆盖度守恒。
 */
internal class AaRibbonBatch(initialSegments: Int = 256) {
    private var capacitySegments = RIBBON_TIERS[StaticIndexPools.ribbonTierIndex(initialSegments.coerceAtLeast(1))]
    private var positions = FloatArray(capacitySegments * 16)
    private var colors = IntArray(capacitySegments * 8)
    private var chunkPositions: FloatArray? = null
    private var chunkColors: IntArray? = null

    var segmentCount: Int = 0
        private set

    val isEmpty: Boolean get() = segmentCount == 0

    fun reset() {
        segmentCount = 0
    }

    private fun ensureCapacity(neededSegments: Int) {
        if (neededSegments <= capacitySegments) return
        val newCap = if (neededSegments <= MAX_RIBBONS_PER_DRAW) {
            RIBBON_TIERS[StaticIndexPools.ribbonTierIndex(neededSegments)]
        } else {
            var cap = capacitySegments
            while (cap < neededSegments) cap *= 2
            cap
        }
        positions = positions.copyOf(newCap * 16)
        colors = colors.copyOf(newCap * 8)
        capacitySegments = newCap
    }

    fun addSegment(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        strokeWidth: Float,
        rgb24: Int,
        alpha: Float,
        roundCap: Boolean = false,
    ) {
        if (strokeWidth <= 0f || alpha <= 0.001f) return
        val dx = x1 - x0
        val dy = y1 - y0
        val len2 = dx * dx + dy * dy
        if (len2 < 1e-8f) return
        val invLen = 1f / sqrt(len2)
        val tx = dx * invLen
        val ty = dy * invLen
        val nx = -ty
        val ny = tx

        val innerHalf: Float
        val outerHalf: Float
        val effAlpha: Float
        if (strokeWidth >= 1f) {
            innerHalf = (strokeWidth - 1f) * 0.5f
            outerHalf = innerHalf + 1f
            effAlpha = alpha
        } else {
            innerHalf = 0f
            outerHalf = 1f
            effAlpha = alpha * strokeWidth
        }

        val innerArgb = packVertexArgb(rgb24, effAlpha)
        if ((innerArgb ushr 24) == 0) return
        val outerArgb = rgb24 and 0x00FFFFFF

        val sx0: Float
        val sy0: Float
        val sx1: Float
        val sy1: Float
        if (roundCap) {
            // 折线节点按半圆帽面积等效延展，弥合曲率拐角微缝且保持线端平滑。
            val ext = strokeWidth * 0.38f
            sx0 = x0 - tx * ext
            sy0 = y0 - ty * ext
            sx1 = x1 + tx * ext
            sy1 = y1 + ty * ext
        } else {
            sx0 = x0
            sy0 = y0
            sx1 = x1
            sy1 = y1
        }

        val s = segmentCount
        ensureCapacity(s + 1)
        val pOff = s * 16
        val pos = positions
        val ox = nx * outerHalf
        val oy = ny * outerHalf
        val ix = nx * innerHalf
        val iy = ny * innerHalf

        // 起点横截面 4 顶点 (v0..v3)
        pos[pOff] = sx0 - ox
        pos[pOff + 1] = sy0 - oy
        pos[pOff + 2] = sx0 - ix
        pos[pOff + 3] = sy0 - iy
        pos[pOff + 4] = sx0 + ix
        pos[pOff + 5] = sy0 + iy
        pos[pOff + 6] = sx0 + ox
        pos[pOff + 7] = sy0 + oy

        // 终点横截面 4 顶点 (v4..v7)
        pos[pOff + 8] = sx1 - ox
        pos[pOff + 9] = sy1 - oy
        pos[pOff + 10] = sx1 - ix
        pos[pOff + 11] = sy1 - iy
        pos[pOff + 12] = sx1 + ix
        pos[pOff + 13] = sy1 + iy
        pos[pOff + 14] = sx1 + ox
        pos[pOff + 15] = sy1 + oy

        val cOff = s * 8
        val col = colors
        col[cOff] = outerArgb
        col[cOff + 1] = innerArgb
        col[cOff + 2] = innerArgb
        col[cOff + 3] = outerArgb
        col[cOff + 4] = outerArgb
        col[cOff + 5] = innerArgb
        col[cOff + 6] = innerArgb
        col[cOff + 7] = outerArgb
        segmentCount = s + 1
    }

    fun flush(canvas: Canvas, additive: Boolean = false) {
        val count = segmentCount
        if (count == 0) return
        if (count <= MAX_RIBBONS_PER_DRAW) {
            val tierIdx = StaticIndexPools.ribbonTierIndex(count)
            val tierCap = StaticIndexPools.ribbonTierCapacity(tierIdx)
            ensureCapacity(tierCap)
            canvas.drawColoredTrianglesVertices(
                vertexCount = count * 8,
                tierVertexCount = tierCap * 8,
                positions = positions,
                colors = colors,
                indices = StaticIndexPools.ribbonIndices(tierIdx),
                indexCount = count * 18,
                additive = additive,
            )
            return
        }
        val cPos = chunkPositions ?: FloatArray(MAX_RIBBONS_PER_DRAW * 16).also { chunkPositions = it }
        val cCol = chunkColors ?: IntArray(MAX_RIBBONS_PER_DRAW * 8).also { chunkColors = it }
        var start = 0
        while (start < count) {
            val chunk = min(MAX_RIBBONS_PER_DRAW, count - start)
            positions.copyInto(cPos, 0, start * 16, (start + chunk) * 16)
            colors.copyInto(cCol, 0, start * 8, (start + chunk) * 8)
            val tierIdx = StaticIndexPools.ribbonTierIndex(chunk)
            val tierCap = StaticIndexPools.ribbonTierCapacity(tierIdx)
            canvas.drawColoredTrianglesVertices(
                vertexCount = chunk * 8,
                tierVertexCount = tierCap * 8,
                positions = cPos,
                colors = cCol,
                indices = StaticIndexPools.ribbonIndices(tierIdx),
                indexCount = chunk * 18,
                additive = additive,
            )
            start += chunk
        }
    }
}
