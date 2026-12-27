package com.promenar.infinity.desktop

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.production.Episode
import com.promenar.infinity.data.production.Production
import com.promenar.infinity.data.production.ProductionKind
import com.promenar.infinity.data.production.ProductionSourceRef
import com.promenar.infinity.data.production.ProductionWorkspaceFiles
import com.promenar.infinity.data.production.RepositoryShotGenerationStore
import com.promenar.infinity.data.production.Scene
import com.promenar.infinity.data.production.Season
import com.promenar.infinity.data.production.Shot
import com.promenar.infinity.data.production.ShotStatus
import com.promenar.infinity.data.production.ShotTaskCompletionRegistrar
import com.promenar.infinity.data.production.Take
import com.promenar.infinity.data.production.TakeSource
import com.promenar.infinity.data.production.isProductionTaskAlreadyRegistered
import com.promenar.infinity.data.repository.ProductionRepository
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.MediaGenerationQueue
import com.promenar.infinity.domain.mediagen.MediaGenerationRequest
import com.promenar.infinity.domain.mediagen.MediaTask
import com.promenar.infinity.domain.mediagen.MediaTaskState
import com.promenar.infinity.domain.mediagen.ProductionMediaContext
import com.promenar.infinity.ui.chat.ComposerGlowState
import com.promenar.infinity.ui.chat.rememberComposerGlowState
import com.promenar.infinity.ui.common.motion.LocalMotionPaused
import com.promenar.infinity.ui.common.motion.MotionClock
import com.promenar.infinity.ui.common.motion.rememberMotionClock
import com.promenar.infinity.ui.common.motion.shouldTrackMotionClock
import com.promenar.infinity.ui.settings.shouldRunMotionComposerPreview
import com.promenar.infinity.ui.sync.LocalWorkspaceVisible
import com.promenar.infinity.ui.theme.LocalDesktopReduceMotion
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopIdleMotionPauseTest {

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

    private class TestLifecycleOwner(initial: Lifecycle.State = Lifecycle.State.RESUMED) : LifecycleOwner {
        private val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun `MotionComposerPreview 门禁在离屏保活或暂停或减少动态时全部停帧`() {
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = false,
            ),
        ).isTrue()

        // 切离设置页进入后台保活：必须停帧。
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = false,
                motionPaused = false,
            ),
        ).isFalse()

        // 全局暂停动效 / 系统减少动态 / 未在生成态：必须停帧。
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = true,
            ),
        ).isFalse()
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = true,
                reduceMotion = true,
                workspaceVisible = true,
                motionPaused = false,
            ),
        ).isFalse()
        assertThat(
            shouldRunMotionComposerPreview(
                generating = true,
                animationsEnabled = false,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = false,
            ),
        ).isFalse()
        assertThat(
            shouldRunMotionComposerPreview(
                generating = false,
                animationsEnabled = true,
                reduceMotion = false,
                workspaceVisible = true,
                motionPaused = false,
            ),
        ).isFalse()
    }

    @Test
    fun `rememberMotionClock 在 LocalWorkspaceVisible 为 false 时彻底停止申请帧并无缝恢复`() = runTest {
        assertThat(shouldTrackMotionClock(running = true, workspaceVisible = false, motionPaused = false)).isFalse()
        assertThat(shouldTrackMotionClock(running = true, workspaceVisible = true, motionPaused = true)).isFalse()
        assertThat(shouldTrackMotionClock(running = true, workspaceVisible = true, motionPaused = false)).isTrue()

        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)
        val owner = TestLifecycleOwner(Lifecycle.State.RESUMED)

        var workspaceVisible by mutableStateOf(false)
        var clockRef: MotionClock? = null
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
                    LocalLifecycleOwner provides owner,
                    LocalWorkspaceVisible provides workspaceVisible,
                    LocalMotionPaused provides false,
                ) {
                    clockRef = rememberMotionClock(running = true)
                }
            }
            settle()
            val clock = requireNotNull(clockRef)

            // 后台离屏：零帧申请、时钟不动。
            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isFalse()
            assertThat(clock.time).isEqualTo(0f)

            // 切回前台：开始申请帧并平滑推进。
            workspaceVisible = true
            settle()
            stepFrame(16L) // 重组启动 LaunchedEffect
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(16L) // 建立基准时间戳
            stepFrame(16L) // 推进一帧
            assertThat(clock.time).isGreaterThan(0f)

            // 再次离屏：立即取消帧申请并冻结时刻。
            workspaceVisible = false
            settle()
            stepFrame(16L)
            val frozen = clock.time
            assertThat(frameClock.hasWaiters).isFalse()
            stepFrame(500L)
            assertThat(clock.time).isEqualTo(frozen)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.cancel()
        }
    }

    @Test
    fun `rememberComposerGlowState 在后台离屏时停止逐帧推进`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        var workspaceVisible by mutableStateOf(false)
        var glowRef: ComposerGlowState? = null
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
                    LocalDesktopReduceMotion provides false,
                ) {
                    glowRef = rememberComposerGlowState(generating = true, error = false)
                }
            }
            settle()
            val glow = requireNotNull(glowRef)

            // 离屏时即使 generating=true 也不得注册动画帧等待。
            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isFalse()
            val idleDegrees = glow.headDegrees

            // 切回前台后正常推进光带相位。
            workspaceVisible = true
            settle()
            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isTrue()
            stepFrame(16L)
            stepFrame(32L)
            assertThat(glow.headDegrees).isGreaterThan(idleDegrees)

            // 再次离屏后彻底释放帧等待。
            workspaceVisible = false
            settle()
            stepFrame(16L)
            assertThat(frameClock.hasWaiters).isFalse()
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.cancel()
        }
    }

    @Test
    fun `rememberComposerGlowState 错误红光在离屏切回后不会重复播放`() = runTest {
        val frameClock = ManualFrameClock()
        val recomposer = Recomposer(coroutineContext + frameClock)
        val recomposerJob = launch(frameClock, start = CoroutineStart.UNDISPATCHED) {
            recomposer.runRecomposeAndApplyChanges()
        }
        val composition = Composition(NoOpApplier(), recomposer)

        var workspaceVisible by mutableStateOf(true)
        var hasError by mutableStateOf(true)
        var glowRef: ComposerGlowState? = null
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
                    LocalDesktopReduceMotion provides false,
                ) {
                    glowRef = rememberComposerGlowState(generating = false, error = hasError)
                }
            }
            settle()
            val glow = requireNotNull(glowRef)

            // 首次进入错误态：2.2 秒淡出结束后 error 归零。
            stepFrame(16L)
            stepFrame(2_500L)
            assertThat(glow.error.value).isEqualTo(0f)

            // 错误状态未清除时切离工作区再切回前台：不得再次拉满 1f 重播红光。
            workspaceVisible = false
            settle()
            stepFrame(16L)
            workspaceVisible = true
            settle()
            stepFrame(16L)
            assertThat(glow.error.value).isEqualTo(0f)

            // 清除错误后再次进入新错误态：正常触发新一轮红光。
            hasError = false
            settle()
            stepFrame(16L)
            hasError = true
            settle()
            stepFrame(16L)
            assertThat(glow.error.value).isGreaterThan(0f)
        } finally {
            composition.dispose()
            recomposer.cancel()
            recomposerJob.cancel()
        }
    }

    @Test
    fun `已登记的跨设备同步完成任务即使本地缺媒体文件也直接幂等短路且零磁盘探测`() = runTest {
        val taskId = "796a42c0-952d-4ff1-b375-f15df98666d0"
        val path = "productions/e2e-qa-lantern/S1E01/takes/comfy-eb85d49b.mp4"
        val prodId = "9a95e55c-9878-4856-9dcf-c4b390b7a6e6"
        val production = Production(
            id = prodId,
            title = "雨夜提灯",
            kind = ProductionKind.FILM,
            rootPath = "productions/e2e-qa-lantern",
            seasons = listOf(
                Season(
                    id = "S1",
                    number = 1,
                    title = "第一季",
                    episodes = listOf(
                        Episode(
                            id = "S1E01",
                            number = 1,
                            title = "第一集",
                            scenes = listOf(
                                Scene(
                                    code = "SC01",
                                    number = 1,
                                    heading = "外 雨夜石板巷 夜",
                                    storyboardLocked = true,
                                    shots = listOf(
                                        Shot(
                                            code = "SC01-01",
                                            title = "提灯走来",
                                            durationSeconds = 4.0,
                                            status = ShotStatus.LOCKED,
                                            takes = listOf(
                                                Take(
                                                    id = "take-1",
                                                    path = path,
                                                    source = TakeSource("comfy:h3_ref2va"),
                                                    createdAt = 1L,
                                                    taskId = taskId,
                                                ),
                                            ),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
            createdAt = 1L,
            updatedAt = 1L,
        )
        val syncedCompletedTask = MediaTask(
            id = taskId,
            request = MediaGenerationRequest(
                channelId = "comfy:h3_ref2va",
                mode = GenerationMode.REFERENCE,
                prompt = "Night rain",
                inputs = emptyList(),
                sourceRef = ProductionSourceRef(prodId, "S1E01", "SC01-01").encode(),
                sessionId = "session-lantern",
                outputDir = "productions/e2e-qa-lantern/S1E01/takes",
                productionContext = ProductionMediaContext(templateFingerprint = "fp-1"),
            ),
            state = MediaTaskState.COMPLETED,
            outputPaths = listOf(path),
        )

        assertThat(isProductionTaskAlreadyRegistered(production, syncedCompletedTask)).isTrue()

        val diskReads = AtomicInteger(0)
        val probeCalls = AtomicInteger(0)
        DesktopDatabaseFactory.openInMemory().use { handle ->
            val files = object : ProductionWorkspaceFiles {
                override suspend fun read(sessionId: String, path: String): ByteArray? {
                    diskReads.incrementAndGet()
                    return null
                }

                override suspend fun write(sessionId: String, path: String, bytes: ByteArray, expectedSha256: String?) = Unit
                override suspend fun isImageOrVideo(sessionId: String, path: String): Boolean = true
            }
            val repo = ProductionRepository(handle.database, files)
            try {
                val store = RepositoryShotGenerationStore(
                    repository = repo,
                    byId = { id -> production.takeIf { it.id == id } },
                    activeSession = { id -> "session-lantern".takeIf { id == prodId } },
                    probe = { _, _ ->
                        probeCalls.incrementAndGet()
                        error("本地磁盘缺少跨端同步的视频文件")
                    },
                )
                val queue = object : MediaGenerationQueue {
                    private val flow = MutableStateFlow(listOf(syncedCompletedTask))
                    override fun observeTasks(): Flow<List<MediaTask>> = flow
                    override fun observeTask(id: String): Flow<MediaTask?> = flow.map { list -> list.firstOrNull { it.id == id } }
                    override suspend fun submit(request: MediaGenerationRequest): MediaTask = error("unused")
                    override suspend fun cancel(id: String) = Unit
                }

                val progressCalls = AtomicInteger(0)
                val registrar = ShotTaskCompletionRegistrar(
                    queue = queue,
                    store = store,
                    reconcileProgress = { progressCalls.incrementAndGet() },
                )
                val job = registrar.start(this)
                runCurrent()

                // 首轮即通过 byId 快速短路完成登记，不读盘、不调用 probe、pending 立即清空。
                assertThat(registrar.pending.value).isEmpty()
                assertThat(diskReads.get()).isEqualTo(0)
                assertThat(probeCalls.get()).isEqualTo(0)
                assertThat(progressCalls.get()).isEqualTo(1)

                // 长时间静置不再周期唤醒。
                advanceTimeBy(60_000L)
                runCurrent()
                assertThat(progressCalls.get()).isEqualTo(1)
                assertThat(diskReads.get()).isEqualTo(0)
                assertThat(probeCalls.get()).isEqualTo(0)
                job.cancel()
            } finally {
                repo.close()
            }
        }
    }
}
