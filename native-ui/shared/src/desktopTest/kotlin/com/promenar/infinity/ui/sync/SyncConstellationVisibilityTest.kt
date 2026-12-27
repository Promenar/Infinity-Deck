package com.promenar.infinity.ui.sync

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.ui.common.motion.GenerationMotion
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.rememberDemoGenerationMotion
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncConstellationVisibilityTest {

    private class NoOpApplier : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }

    private class ManualFrameClock : MonotonicFrameClock {
        private val waiters = mutableListOf<(Long) -> Unit>()
        val hasWaiters: Boolean get() = waiters.isNotEmpty()

        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
            suspendCancellableCoroutine { cont ->
                val callback: (Long) -> Unit = { nanos ->
                    if (cont.isActive) {
                        cont.resumeWith(runCatching { onFrame(nanos) })
                    }
                }
                waiters += callback
                cont.invokeOnCancellation { waiters.remove(callback) }
            }

        fun sendFrame(frameTimeNanos: Long) {
            val current = waiters.toList()
            waiters.clear()
            current.forEach { it(frameTimeNanos) }
        }
    }

    @Test
    fun `SyncConstellation 在 LocalWorkspaceVisible 为 false 时彻底停帧，前台激活按需节流且传输时提速`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        var workspaceVisible by mutableStateOf(false)
        var transferring by mutableStateOf(false)
        var clockRef: FloatState? = null
        var nowNanos = 1_000_000_000L

        fun settle() {
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
        }

        fun stepFrame(deltaMs: Long) {
            nowNanos += deltaMs * 1_000_000L
            frameClock.sendFrame(nowNanos)
            settle()
        }

        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalWorkspaceVisible provides workspaceVisible,
                    LocalMotionPaused provides false,
                ) {
                    clockRef = rememberSyncConstellationClock(
                        motion = true,
                        visible = true,
                        started = true,
                        enabled = true,
                        transferring = transferring,
                    )
                }
            }
            settle()
            val clock = requireNotNull(clockRef)

            // 1. 后台保活态（LocalWorkspaceVisible = false）：零帧申请、时钟完全静止。
            advanceTimeBy(1_000L)
            stepFrame(1_000L)
            assertThat(clock.floatValue).isEqualTo(0f)
            assertThat(frameClock.hasWaiters).isFalse()

            // 2. 切到前台（LocalWorkspaceVisible = true）：先对齐首帧，帧间挂起期间不向 FrameClock 注册空帧等待。
            workspaceVisible = true
            settle()
            stepFrame(16L) // 重组启动 LaunchedEffect
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(16L) // 对齐基准时间戳 last，不跳变
            assertThat(clock.floatValue).isEqualTo(0f)
            assertThat(frameClock.hasWaiters).isFalse()

            // 休眠未满 33ms 期间绝不向 120Hz VSync 空转申请帧。
            advanceTimeBy(20L)
            testScheduler.runCurrent()
            assertThat(frameClock.hasWaiters).isFalse()

            // 满 33ms 后精确申请 1 帧并推进相位，推进后立即回落无 waiter 状态。
            advanceTimeBy(SYNC_CONSTELLATION_AMBIENT_FRAME_MS - 20L)
            testScheduler.runCurrent()
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(SYNC_CONSTELLATION_AMBIENT_FRAME_MS)
            assertThat(clock.floatValue).isWithin(1e-4f).of(0.033f)
            assertThat(frameClock.hasWaiters).isFalse()

            // 3. 切入实时传输态后，下一拍自动按 16ms 高流畅节奏申请帧。
            transferring = true
            settle()
            stepFrame(16L) // 重组更新 frameIntervalMs
            advanceTimeBy(SYNC_CONSTELLATION_AMBIENT_FRAME_MS)
            testScheduler.runCurrent()
            stepFrame(SYNC_CONSTELLATION_AMBIENT_FRAME_MS)
            val beforeBurst = clock.floatValue
            assertThat(frameClock.hasWaiters).isFalse()

            advanceTimeBy(SYNC_CONSTELLATION_TRANSFER_FRAME_MS)
            testScheduler.runCurrent()
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(SYNC_CONSTELLATION_TRANSFER_FRAME_MS)
            assertThat(clock.floatValue).isWithin(1e-4f).of(beforeBurst + 0.016f)

            // 4. 再次切入后台保活：立即取消帧申请并冻结相位，长时间停留后切回前台零跳变续接。
            workspaceVisible = false
            settle()
            stepFrame(16L)
            val frozen = clock.floatValue
            assertThat(frameClock.hasWaiters).isFalse()
            advanceTimeBy(5_000L)
            stepFrame(5_000L)
            assertThat(clock.floatValue).isEqualTo(frozen)
            assertThat(frameClock.hasWaiters).isFalse()

            workspaceVisible = true
            settle()
            stepFrame(16L) // 重组重启协程
            stepFrame(5_000L) // 对齐新基准时间戳，不把后台 5 秒跳入相位
            assertThat(clock.floatValue).isEqualTo(frozen)
            advanceTimeBy(SYNC_CONSTELLATION_TRANSFER_FRAME_MS)
            testScheduler.runCurrent()
            stepFrame(SYNC_CONSTELLATION_TRANSFER_FRAME_MS)
            assertThat(clock.floatValue).isWithin(1e-4f).of(frozen + 0.016f)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
        }
    }

    @Test
    fun `rememberDemoGenerationMotion 在 LocalWorkspaceVisible 为 false 时立即停帧且恢复后无缝继续`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        var workspaceVisible by mutableStateOf(false)
        var motionRef: GenerationMotion? = null
        var nowNanos = 1_000_000_000L

        fun settle() {
            Snapshot.sendApplyNotifications()
            testScheduler.runCurrent()
        }

        fun stepFrame(deltaMs: Long) {
            nowNanos += deltaMs * 1_000_000L
            frameClock.sendFrame(nowNanos)
            settle()
        }

        try {
            composition.setContent {
                CompositionLocalProvider(
                    LocalDesktopReduceMotion provides false,
                    LocalWorkspaceVisible provides workspaceVisible,
                    LocalMotionPaused provides false,
                ) {
                    motionRef = rememberDemoGenerationMotion()
                }
            }
            settle()
            val motion = requireNotNull(motionRef)

            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isFalse()
            assertThat(motion.writtenTokens(0f)).isEqualTo(0f)
            assertThat(motion.demoThinking).isFalse()

            workspaceVisible = true
            settle()
            stepFrame(16L) // 重组启动动画协程
            stepFrame(16L) // 首帧记录基准
            repeat(5) { stepFrame(50L) } // 推进演示思考段并累计 demoTokens
            assertThat(motion.demoThinking).isTrue()
            assertThat(motion.writtenTokens(0f)).isGreaterThan(0f)
            assertThat(frameClock.hasWaiters).isTrue()

            workspaceVisible = false
            settle()
            stepFrame(16L) // 取消动画协程
            val frozenTokens = motion.writtenTokens(0f)
            assertThat(frameClock.hasWaiters).isFalse()
            repeat(5) { stepFrame(200L) }
            assertThat(motion.writtenTokens(0f)).isEqualTo(frozenTokens)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.join()
        }
    }
}
