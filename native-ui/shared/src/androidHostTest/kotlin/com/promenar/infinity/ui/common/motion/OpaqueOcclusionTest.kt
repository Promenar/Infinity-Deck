package com.promenar.infinity.ui.common.motion

import android.os.Trace
import android.util.Log
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.chat.EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.chat.EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS
import com.promenar.infinity.ui.chat.emptyChatStyleFrameIntervalNanos
import com.promenar.infinity.ui.chat.particleWordmarkFrameIntervalNanos
import com.promenar.infinity.ui.theme.EmptyChatStyle
import com.promenar.infinity.util.findNativeUiRoot
import com.promenar.infinity.util.resolveSharedSource
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OpaqueOcclusionTest {

    private class NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    @Test
    fun `OpaqueOcclusionRegistry 仅在完全包含非空目标或存在全屏不透明遮挡时返回 true，绝不误冻结可见区域`() {
        val registry = OpaqueOcclusionRegistry()
        val target = Rect(left = 100f, top = 200f, right = 300f, bottom = 400f)

        assertThat(registry.isFullyCovered(target)).isFalse()
        assertThat(registry.isFullyCovered(Rect.Zero)).isFalse()

        // 注册严格覆盖目标的矩形 -> 返回 true。
        registry.registerRect("sheet-1", Rect(80f, 180f, 320f, 420f))
        assertThat(registry.isFullyCovered(target)).isTrue()
        // 空目标矩形不被局部卡片误判覆盖。
        assertThat(registry.isFullyCovered(Rect.Zero)).isFalse()

        // 边界刚好齐平也算完全覆盖。
        registry.registerRect("sheet-1", target)
        assertThat(registry.isFullyCovered(target)).isTrue()

        // 任一边露出 1px 即为部分可见，必须返回 false 以免误冻结窗口内仍可见的动效。
        registry.registerRect("sheet-1", Rect(101f, 200f, 300f, 400f))
        assertThat(registry.isFullyCovered(target)).isFalse()
        registry.registerRect("sheet-1", Rect(100f, 201f, 300f, 400f))
        assertThat(registry.isFullyCovered(target)).isFalse()
        registry.registerRect("sheet-1", Rect(100f, 200f, 299f, 400f))
        assertThat(registry.isFullyCovered(target)).isFalse()
        registry.registerRect("sheet-1", Rect(100f, 200f, 300f, 399f))
        assertThat(registry.isFullyCovered(target)).isFalse()

        // 第二个矩形覆盖目标 -> 返回 true；注销后立刻恢复 false。
        registry.registerRect("dialog-2", Rect(50f, 100f, 350f, 500f))
        assertThat(registry.isFullyCovered(target)).isTrue()
        registry.unregisterRect("dialog-2")
        assertThat(registry.isFullyCovered(target)).isFalse()

        // 空矩形或非有限坐标自动清除旧条目。
        registry.registerRect("sheet-1", target)
        assertThat(registry.isFullyCovered(target)).isTrue()
        registry.registerRect("sheet-1", Rect(Float.NaN, 0f, 100f, 100f))
        assertThat(registry.rects).doesNotContainKey("sheet-1")
        assertThat(registry.isFullyCovered(target)).isFalse()
    }

    @Test
    fun `fullscreenOpaqueCount 成对加减并防负计数`() {
        val registry = OpaqueOcclusionRegistry()
        val target = Rect(10f, 10f, 50f, 50f)

        // 初始释放不会变负。
        registry.releaseFullscreen()
        assertThat(registry.fullscreenOpaqueCount).isEqualTo(0)
        assertThat(registry.isFullyCovered(target)).isFalse()

        registry.acquireFullscreen()
        registry.acquireFullscreen()
        assertThat(registry.fullscreenOpaqueCount).isEqualTo(2)
        assertThat(registry.isFullyCovered(target)).isTrue()
        assertThat(registry.isFullyCovered(Rect.Zero)).isTrue()

        registry.releaseFullscreen()
        assertThat(registry.fullscreenOpaqueCount).isEqualTo(1)
        assertThat(registry.isFullyCovered(target)).isTrue()

        registry.releaseFullscreen()
        assertThat(registry.fullscreenOpaqueCount).isEqualTo(0)
        assertThat(registry.isFullyCovered(target)).isFalse()

        // 多余释放仍保持 0。
        registry.releaseFullscreen()
        assertThat(registry.fullscreenOpaqueCount).isEqualTo(0)
    }

    @Test
    fun `insetOpaqueRect 正确扣除四周圆角并在退化时返回空矩形`() {
        val raw = Rect(left = 20f, top = 40f, right = 220f, bottom = 340f)
        assertThat(insetOpaqueRect(raw, 0f)).isEqualTo(raw)
        assertThat(insetOpaqueRect(raw, -5f)).isEqualTo(raw)
        assertThat(insetOpaqueRect(raw, 18f)).isEqualTo(Rect(38f, 58f, 202f, 322f))
        // 内缩超过半宽或半高时退化为 Rect.Zero，防止注册反向无效矩形。
        assertThat(insetOpaqueRect(raw, 100f)).isEqualTo(Rect.Zero)
        assertThat(insetOpaqueRect(Rect.Zero, 10f)).isEqualTo(Rect.Zero)
    }

    @Test
    fun `rootBoundsToScreenRect 仅对 boundsInRoot 平移一次宿主屏幕坐标，杜绝双重偏移`() {
        val activityRootBounds = Rect(left = 10f, top = 20f, right = 410f, bottom = 520f)
        val activityScreen = rootBoundsToScreenRect(activityRootBounds, viewScreenX = 0, viewScreenY = 120)
        assertThat(activityScreen).isEqualTo(Rect(10f, 140f, 410f, 640f))

        // Dialog/Sheet 独立窗口位于屏幕 (0, 80)，其 boundsInRoot 从 (0, 0) 起算，换算后与 Activity 同坐标系对齐。
        val sheetRootBounds = Rect(left = 0f, top = 60f, right = 420f, bottom = 600f)
        val sheetScreen = rootBoundsToScreenRect(sheetRootBounds, viewScreenX = 0, viewScreenY = 80)
        assertThat(sheetScreen).isEqualTo(Rect(0f, 140f, 420f, 680f))

        val registry = OpaqueOcclusionRegistry()
        registry.registerRect("sheet", sheetScreen)
        assertThat(registry.isFullyCovered(activityScreen)).isTrue()

        // 空矩形不平移出非空幽灵坐标。
        assertThat(rootBoundsToScreenRect(Rect.Zero, viewScreenX = 50, viewScreenY = 80)).isEqualTo(Rect.Zero)
    }

    @Test
    fun `OcclusionVisibilityState 联合追踪视口与屏幕遮挡并在预览模式下豁免冻结`() {
        val registry = OpaqueOcclusionRegistry()
        val state = OcclusionVisibilityState(registry = registry, inspection = false)
        assertThat(state.inViewport).isTrue()
        assertThat(state.occluded).isFalse()
        assertThat(state.visible).isTrue()

        state.updateBounds(Rect(100f, 100f, 300f, 200f))
        assertThat(state.visible).isTrue()

        registry.registerRect("sheet", Rect(80f, 80f, 320f, 220f))
        assertThat(state.occluded).isTrue()
        assertThat(state.visible).isFalse()

        registry.unregisterRect("sheet")
        assertThat(state.occluded).isFalse()
        assertThat(state.visible).isTrue()

        // 滚出视口 -> inViewport 置 false。
        state.updateBounds(Rect.Zero)
        assertThat(state.inViewport).isFalse()
        assertThat(state.visible).isFalse()

        // 预览模式下永不因遮挡注册表停帧。
        val previewState = OcclusionVisibilityState(registry = registry, inspection = true)
        registry.acquireFullscreen()
        assertThat(previewState.occluded).isFalse()
        assertThat(previewState.visible).isTrue()
    }

    @Test
    fun `ProvideIsolatedOcclusionScope 隔离外层遮挡与暂停信号，FullscreenOpaqueOcclusionEffect 成对增减`() = runTest {
        mockkStatic(Log::class, Trace::class)
        every { Log.e(any(), any(), any()) } answers { throw thirdArg<Throwable>() }
        every { Trace.beginSection(any()) } returns Unit
        every { Trace.endSection() } returns Unit
        val frameClock = BroadcastFrameClock()
        val context = coroutineContext + frameClock
        val recomposer = Recomposer(context)
        val recomposerJob = launch(context, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        val outerRegistry = OpaqueOcclusionRegistry()
        var fullscreenActive by mutableStateOf(true)
        var observedInnerRegistry: OpaqueOcclusionRegistry? = null
        var observedInnerPaused: Boolean? = null

        fun settle() {
            Snapshot.sendApplyNotifications()
            runCurrent()
            frameClock.sendFrame(16_000_000L)
            Snapshot.sendApplyNotifications()
            runCurrent()
        }

        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalOpaqueOcclusionRegistry provides outerRegistry,
                    LocalMotionPaused provides true,
                ) {
                    FullscreenOpaqueOcclusionEffect(active = fullscreenActive)
                    ProvideIsolatedOcclusionScope {
                        observedInnerRegistry = LocalOpaqueOcclusionRegistry.current
                        observedInnerPaused = LocalMotionPaused.current
                    }
                }
            }
            settle()

            assertThat(outerRegistry.fullscreenOpaqueCount).isEqualTo(1)
            assertThat(observedInnerRegistry).isNotNull()
            assertThat(observedInnerRegistry).isNotSameInstanceAs(outerRegistry)
            assertThat(observedInnerRegistry!!.fullscreenOpaqueCount).isEqualTo(0)
            assertThat(observedInnerPaused).isFalse()

            fullscreenActive = false
            settle()
            assertThat(outerRegistry.fullscreenOpaqueCount).isEqualTo(0)

            fullscreenActive = true
            settle()
            assertThat(outerRegistry.fullscreenOpaqueCount).isEqualTo(1)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
            unmockkStatic(Log::class, Trace::class)
        }

        // 卸载组合后全屏遮挡计数必须对称归零。
        assertThat(outerRegistry.fullscreenOpaqueCount).isEqualTo(0)
    }

    @Test
    fun `空会话动效帧间隔策略区分稳态 30fps 与交互变形 60fps`() {
        // 稳态 LED 样式 30fps，交互或点按爆发 60fps。
        assertThat(
            emptyChatStyleFrameIntervalNanos(
                style = EmptyChatStyle.LED_WORDMARK,
                interacting = false,
                burstActive = false,
                morphTransitioning = false,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS)

        assertThat(
            emptyChatStyleFrameIntervalNanos(
                style = EmptyChatStyle.LED_GLOBE,
                interacting = false,
                burstActive = true,
                morphTransitioning = false,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS)

        assertThat(
            emptyChatStyleFrameIntervalNanos(
                style = EmptyChatStyle.MORPH,
                interacting = false,
                burstActive = false,
                morphTransitioning = true,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS)

        // 小预览统一 30fps。
        assertThat(
            emptyChatStyleFrameIntervalNanos(
                style = EmptyChatStyle.MOBIUS,
                interacting = true,
                burstActive = true,
                morphTransitioning = true,
                isPreviewScale = true,
            ),
        ).isEqualTo(EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS)

        // ParticleWordmark：入场/散开/交互 60fps，稳态微呼吸 30fps。
        assertThat(
            particleWordmarkFrameIntervalNanos(
                simTime = 0.8f,
                lastTransitionTime = 0f,
                dispersed = false,
                interacting = false,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS)

        assertThat(
            particleWordmarkFrameIntervalNanos(
                simTime = 5.0f,
                lastTransitionTime = 0f,
                dispersed = false,
                interacting = false,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_STEADY_FRAME_INTERVAL_NANOS)

        assertThat(
            particleWordmarkFrameIntervalNanos(
                simTime = 5.0f,
                lastTransitionTime = 0f,
                dispersed = false,
                interacting = true,
                isPreviewScale = false,
            ),
        ).isEqualTo(EMPTY_CHAT_ACTIVE_FRAME_INTERVAL_NANOS)
    }

    @Test
    fun `Android 屏幕坐标转换禁叠加 boundsInWindow 且 ART 基线配置覆盖全量核心热点`() {
        val nativeUiRoot = findNativeUiRoot()
        val androidCoords = resolveSharedSource(nativeUiRoot, "ui/common/motion/PlatformWindowCoordsAndroid.kt").readText()
        assertThat(androidCoords).contains("coords.boundsInRoot()")
        assertThat(androidCoords).contains("getLocationOnScreen")
        assertThat(androidCoords).doesNotContain("coords.boundsInWindow()")

        val screensaver = resolveSharedSource(nativeUiRoot, "ui/screensaver/OledScreensaverContent.kt").readText()
        assertThat(screensaver).contains("driftSeconds.floatValue")

        val baseline = nativeUiRoot.resolve("app/src/main/baseline-prof.txt").readText()
        listOf(
            "Lcom/promenar/infinity/ui/story/**;",
            "Lcom/promenar/infinity/data/story/**;",
            "Lcom/promenar/infinity/ui/runtime/**;",
            "Lcom/promenar/infinity/ui/media/**;",
            "Lcom/promenar/infinity/recording/**;",
            "Lcom/promenar/infinity/ui/rag/**;",
            "Lcom/promenar/infinity/ui/sync/**;",
            "Lcoil3/**;",
        ).forEach { rule ->
            assertThat(baseline).contains(rule)
        }
    }
}
