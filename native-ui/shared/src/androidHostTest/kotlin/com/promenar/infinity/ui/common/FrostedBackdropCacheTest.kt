package com.promenar.infinity.ui.common

import androidx.compose.ui.geometry.Offset
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * 验证 [FrostedBlurRecordCache] 与 [FrostedRelativeOffsetPolicy]：
 * - 页面整体平移（如 NavHost 推入/弹出）时 source 与 target 同步偏移，相对位移恒定，零模糊重录；
 * - 源内容更新、尺寸变化或真实相对位移变化时精确触发重录，确保 100% 光学保真。
 */
class FrostedBackdropCacheTest {

    @Test
    fun `页面整体水平平移期间相对位移不变且吸收极微浮点噪声，零重录模糊层`() {
        val cache = FrostedBlurRecordCache()
        val margin = 60
        val radiusPx = 60f
        val width = 1080 + margin * 2
        val height = 220 + margin * 2

        // 首次进入必须录制。
        val baseSource = Offset(0f, 0f)
        val baseTarget = Offset(16f, 1800f)
        val baseDx = baseSource.x - baseTarget.x + margin
        val baseDy = baseSource.y - baseTarget.y + margin
        assertThat(cache.needsRecord(1, width, height, baseDx, baseDy, margin, radiusPx)).isTrue()
        cache.markRecorded(1, width, height, baseDx, baseDy, margin, radiusPx)

        // 模拟 NavHost 60 帧水平滑入/滑出：source 与 target 同步平移，即使带 0.02px 浮点舍入漂移也绝不击穿缓存。
        for (step in 1..60) {
            val tx = step * 17.3f
            val movedSource = Offset(baseSource.x + tx, baseSource.y)
            val movedTarget = Offset(baseTarget.x + tx + 0.02f, baseTarget.y - 0.01f)
            val dx = movedSource.x - movedTarget.x + margin
            val dy = movedSource.y - movedTarget.y + margin
            assertThat(cache.needsRecord(1, width, height, dx, dy, margin, radiusPx)).isFalse()
        }
    }

    @Test
    fun `源版本变化、真实相对位移、尺寸或模糊半径变化时立即重录`() {
        val cache = FrostedBlurRecordCache()
        cache.markRecorded(
            sourceVersion = 3,
            width = 1200,
            height = 340,
            dx = 44f,
            dy = -1740f,
            margin = 60,
            effectRadiusPx = 60f,
        )

        // 同参数命中缓存
        assertThat(cache.needsRecord(3, 1200, 340, 44f, -1740f, 60, 60f)).isFalse()
        // 列表滚动导致 sourceVersion 递增 -> 必须重录
        assertThat(cache.needsRecord(4, 1200, 340, 44f, -1740f, 60, 60f)).isTrue()
        // 键盘抬升或抽屉拖动导致相对位移改变 -> 必须重录
        assertThat(cache.needsRecord(3, 1200, 340, 44f, -1739.5f, 60, 60f)).isTrue()
        assertThat(cache.needsRecord(3, 1200, 340, 44.2f, -1740f, 60, 60f)).isTrue()
        // 输入框增高导致尺寸变化 -> 必须重录
        assertThat(cache.needsRecord(3, 1200, 380, 44f, -1740f, 60, 60f)).isTrue()
        // 密度/模糊半径变化 -> 必须重录
        assertThat(cache.needsRecord(3, 1200, 340, 44f, -1740f, 64, 64f)).isTrue()
    }

    @Test
    fun `FrostedRelativeOffsetPolicy 抑制亚像素舍入抖动并响应真实相对位移`() {
        val a = Offset(-16f, -1800f)
        assertThat(FrostedRelativeOffsetPolicy.equivalent(a, Offset(-16.03f, -1799.97f))).isTrue()
        assertThat(FrostedRelativeOffsetPolicy.equivalent(a, Offset(-16.2f, -1800f))).isFalse()
        assertThat(FrostedRelativeOffsetPolicy.equivalent(a, Offset(-16f, -1799.8f))).isFalse()
    }
}
