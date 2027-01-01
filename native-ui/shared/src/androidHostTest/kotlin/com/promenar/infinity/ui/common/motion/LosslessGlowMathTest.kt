package com.promenar.infinity.ui.common.motion

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test

class LosslessGlowMathTest {
    private val projectRoot = generateSequence(File(requireNotNull(System.getProperty("user.dir")))) { it.parentFile }
        .first { File(it, "shared/src/androidMain/kotlin/com/promenar/infinity/ui").isDirectory }

    @Test
    fun `erfApprox 在正负区间保持奇对称与高精渐近值`() {
        assertThat(erfApprox(0f)).isWithin(1e-6f).of(0f)
        assertThat(erfApprox(1f)).isWithin(1e-6f).of(0.8427007f)
        assertThat(erfApprox(2f)).isWithin(1e-6f).of(0.9953223f)
        assertThat(erfApprox(-1.25f)).isWithin(1e-6f).of(-erfApprox(1.25f))
        assertThat(erfApprox(6f)).isWithin(1e-6f).of(1f)
        assertThat(erfApprox(-6f)).isWithin(1e-6f).of(-1f)
    }

    @Test
    fun `skiaSigma 与 roundedBoxSdf 满足 Skia 转换与内外符号边界`() {
        assertThat(skiaSigma(0f)).isEqualTo(0f)
        assertThat(skiaSigma(-2f)).isEqualTo(0f)
        assertThat(skiaSigma(10f)).isWithin(1e-4f).of(6.2735f)

        // 100x60 半宽高圆角 12 的盒子：中心 < 0，四边中点 = 0，外缘 > 0，圆角超越半宽钳制安全。
        assertThat(roundedBoxSdf(0f, 0f, 50f, 30f, 12f)).isWithin(1e-4f).of(-30f)
        assertThat(roundedBoxSdf(50f, 0f, 50f, 30f, 12f)).isWithin(1e-4f).of(0f)
        assertThat(roundedBoxSdf(0f, 30f, 50f, 30f, 12f)).isWithin(1e-4f).of(0f)
        assertThat(roundedBoxSdf(60f, 0f, 50f, 30f, 12f)).isWithin(1e-4f).of(10f)
        assertThat(roundedBoxSdf(50f, 30f, 50f, 30f, 12f)).isGreaterThan(0f)
        assertThat(roundedBoxSdf(0f, 0f, 20f, 10f, 99f)).isWithin(1e-4f).of(-10f)
    }

    @Test
    fun `生产 UI 源码彻底零 BlurMaskFilter 残留以杜绝 Vulkan Scratch 泄漏`() {
        val uiRoot = File(projectRoot, "shared/src/androidMain/kotlin/com/promenar/infinity/ui")
        val blurUsage = Regex("""import\s+android\.graphics\.BlurMaskFilter|\bBlurMaskFilter\s*[.(]""")
        val offenders = uiRoot.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java") }
            .filter { file -> blurUsage.containsMatchIn(file.readText()) }
            .map { it.relativeTo(uiRoot).invariantSeparatorsPath }
            .toList()
        assertThat(offenders).isEmpty()
    }

    @Test
    fun `packBoxSpriteKey 精确打包 64 位原始 Long 键，永不为零且四字段严格隔离`() {
        val k1 = packBoxSpriteKey(0xFF33AAFF.toInt(), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val k1DifferentAlpha = packBoxSpriteKey(0x1033AAFF, quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val kDiffColor = packBoxSpriteKey(0xFFFFAA33.toInt(), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val kDiffW = packBoxSpriteKey(0xFF33AAFF.toInt(), quantizeBoxSpriteDim(7.0f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val kDiffH = packBoxSpriteKey(0xFF33AAFF.toInt(), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(7.0f), quantizeBoxSpriteBlur(7.5f))
        val kDiffBlur = packBoxSpriteKey(0xFF33AAFF.toInt(), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(8.0f))
        val kZeroRgb = packBoxSpriteKey(0x00000000, quantizeBoxSpriteDim(0f), quantizeBoxSpriteDim(0f), quantizeBoxSpriteBlur(0f))

        assertThat(k1).isNotEqualTo(0L)
        assertThat(kZeroRgb).isNotEqualTo(0L)
        assertThat(k1DifferentAlpha).isEqualTo(k1)
        assertThat(setOf(k1, kDiffColor, kDiffW, kDiffH, kDiffBlur, kZeroRgb)).hasSize(6)
    }

    @Test
    fun `packWhiteBoxGlowKey 非零且三维度严格隔离无碰撞`() {
        val k1 = packWhiteBoxGlowKey(quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val kDiffW = packWhiteBoxGlowKey(quantizeBoxSpriteDim(7.0f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(7.5f))
        val kDiffH = packWhiteBoxGlowKey(quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(7.0f), quantizeBoxSpriteBlur(7.5f))
        val kDiffBlur = packWhiteBoxGlowKey(quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteDim(6.5f), quantizeBoxSpriteBlur(8.0f))
        val kMin = packWhiteBoxGlowKey(quantizeBoxSpriteDim(0f), quantizeBoxSpriteDim(0f), quantizeBoxSpriteBlur(0f))

        assertThat(k1).isNotEqualTo(0L)
        assertThat(kMin).isNotEqualTo(0L)
        assertThat(setOf(k1, kDiffW, kDiffH, kDiffBlur, kMin)).hasSize(5)
    }

    @Test
    fun `MotionAtlasShelfLayout 强制四周至少 2px 透明隔离带且满载复位递增 epoch`() {
        val shelf = MotionAtlasShelfLayout(atlasSize = 256, startY = 132, gutter = MOTION_ATLAS_GUTTER)
        val rects = mutableListOf<IntArray>()
        while (true) {
            val packed = shelf.allocate(40, 40)
            if (packed < 0L) break
            val x = (packed ushr 16).toInt()
            val y = (packed and 0xFFFFL).toInt()
            assertThat(x).isAtLeast(MOTION_ATLAS_GUTTER)
            assertThat(y).isAtLeast(132)
            assertThat(x + 40 + MOTION_ATLAS_GUTTER).isAtMost(256)
            assertThat(y + 40 + MOTION_ATLAS_GUTTER).isAtMost(256)
            // 任意两槽位间必须存在 >= 2px 透明 gutter，绝不紧贴渗色。
            for (prev in rects) {
                val sepX = (x >= prev[0] + prev[2] + MOTION_ATLAS_GUTTER) || (prev[0] >= x + 40 + MOTION_ATLAS_GUTTER)
                val sepY = (y >= prev[1] + prev[3] + MOTION_ATLAS_GUTTER) || (prev[1] >= y + 40 + MOTION_ATLAS_GUTTER)
                assertThat(sepX || sepY).isTrue()
            }
            rects += intArrayOf(x, y, 40, 40)
        }
        assertThat(rects).isNotEmpty()
        assertThat(shelf.epoch).isEqualTo(0)

        shelf.reset()
        assertThat(shelf.epoch).isEqualTo(1)
        assertThat(shelf.allocate(40, 40)).isNotEqualTo(-1L)
    }

    @Test
    fun `径向光晕烘焙按峰值 1_0 归一化、精准还原中点比例且四角完全透明`() {
        val size = MOTION_ATLAS_RADIAL_SIZE
        val strand = IntArray(size * size)
        fillRadialHaloPixels(size, RADIAL_STRAND_MID_RATIO, strand)
        val spark = IntArray(size * size)
        fillRadialHaloPixels(size, RADIAL_SPARK_MID_RATIO, spark)

        fun alphaAt(buf: IntArray, x: Int, y: Int): Int = (buf[y * size + x] ushr 24) and 0xFF

        // 中心 4 像素接近 255 峰值归一化（消除 8-bit 23 级带状伪影），四角严格为 0。
        assertThat(alphaAt(strand, 63, 63)).isAtLeast(248)
        assertThat(alphaAt(spark, 63, 63)).isAtLeast(245)
        assertThat(alphaAt(strand, 0, 0)).isEqualTo(0)
        assertThat(alphaAt(strand, size - 1, size - 1)).isEqualTo(0)
        assertThat(alphaAt(spark, 0, 0)).isEqualTo(0)
        assertThat(alphaAt(spark, size - 1, size - 1)).isEqualTo(0)

        // 半径中点 t = 0.5（距中心 32px，x = 96, y = 64）分别对齐 0.478 与 0.16。
        assertThat(alphaAt(strand, 95, 63) / 255f).isWithin(0.03f).of(RADIAL_STRAND_MID_RATIO)
        assertThat(alphaAt(spark, 95, 63) / 255f).isWithin(0.03f).of(RADIAL_SPARK_MID_RATIO)

        // 非零像素必须为纯白 RGB = 0xFFFFFF。
        for (px in strand) {
            if ((px ushr 24) > 0) assertThat(px and 0x00FFFFFF).isEqualTo(0x00FFFFFF)
        }
    }

    @Test
    fun `3 档 AA 圆盘 MIP 分级与烘焙圆盘边界守恒`() {
        assertThat(selectDiskMipTier(1.0f)).isEqualTo(0)
        assertThat(selectDiskMipTier(2.5f)).isEqualTo(0)
        assertThat(selectDiskMipTier(2.51f)).isEqualTo(1)
        assertThat(selectDiskMipTier(10.0f)).isEqualTo(1)
        assertThat(selectDiskMipTier(10.01f)).isEqualTo(2)
        assertThat(selectDiskMipTier(32.0f)).isEqualTo(2)

        // 验证 8×8 / 24×24 / 64×64 三档圆盘中心满不透明、边缘完全透明。
        for ((size, rTex) in listOf(8 to 2f, 24 to 5f, 64 to 20f)) {
            val buf = IntArray(size * size)
            fillAaDiskPixels(size, rTex, buf)
            val center = size / 2
            assertThat((buf[center * size + center] ushr 24) and 0xFF).isEqualTo(255)
            assertThat((buf[0] ushr 24) and 0xFF).isEqualTo(0)
            assertThat((buf[size * size - 1] ushr 24) and 0xFF).isEqualTo(0)
        }
    }

    @Test
    fun `静态只读 ShortArray 索引池永不越界有符号 Short 上限且 packVertexArgb 防 NaN`() {
        val quadPool = buildQuadIndexPool(MAX_SPRITE_QUADS_PER_DRAW)
        assertThat(quadPool.size).isEqualTo(MAX_SPRITE_QUADS_PER_DRAW * 6)
        assertThat(quadPool.min().toInt()).isEqualTo(0)
        assertThat(quadPool.max().toInt()).isEqualTo(MAX_SPRITE_QUADS_PER_DRAW * 4 - 1)
        assertThat(quadPool.max().toInt()).isAtMost(Short.MAX_VALUE.toInt())

        val ribbonPool = buildRibbonIndexPool(MAX_RIBBONS_PER_DRAW)
        assertThat(ribbonPool.size).isEqualTo(MAX_RIBBONS_PER_DRAW * 18)
        assertThat(ribbonPool.min().toInt()).isEqualTo(0)
        assertThat(ribbonPool.max().toInt()).isEqualTo(MAX_RIBBONS_PER_DRAW * 8 - 1)

        val rectPool = buildAaRectIndexPool(MAX_AA_RECTS_PER_DRAW)
        assertThat(rectPool.size).isEqualTo(MAX_AA_RECTS_PER_DRAW * 30)
        assertThat(rectPool.min().toInt()).isEqualTo(0)
        assertThat(rectPool.max().toInt()).isEqualTo(MAX_AA_RECTS_PER_DRAW * 8 - 1)

        assertThat(packVertexArgb(0x123456, Float.NaN)).isEqualTo(0x00123456)
        assertThat(packVertexArgb(0x123456, -0.5f)).isEqualTo(0x00123456)
        assertThat(packVertexArgb(0x123456, 1.5f)).isEqualTo(0xFF123456.toInt())
        assertThat(packVertexArgb(0xFF123456.toInt(), 0.5f)).isEqualTo(0x80123456.toInt())
    }
}
