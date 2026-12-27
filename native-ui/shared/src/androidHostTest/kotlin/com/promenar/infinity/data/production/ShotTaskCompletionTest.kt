package com.promenar.infinity.data.production

import com.promenar.infinity.data.mediagen.queue.MediaTaskCodec
import com.promenar.infinity.data.mediagen.queue.PersistentMediaTask
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.domain.mediagen.InputRole as MediaRole
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ShotTaskCompletionTest {
    private val production = planningProduction()
    private fun task(index: Int? = null): MediaTask {
        val channel = planningChannel()
        val request = MediaGenerationRequest(channel.id, if (index == null) GenerationMode.REFERENCE else GenerationMode.SPEECH, "图1：实际提交的风衣参考", listOf(if (index == null) MediaInput("productions/fog/derived/actual.png", InputKind.IMAGE, MediaRole.REFERENCE) else MediaInput("ref/voice.wav", InputKind.AUDIO, MediaRole.REFERENCE_VOICE)),
            ProductionSourceRef(production.id, "S1E01", "SC01-01", index).encode(), sessionId = "s", outputDir = "productions/fog/S1E01/${if (index == null) "takes" else "audio"}")
        return MediaTask("task", request, null, MediaTaskState.COMPLETED, outputPaths = listOf("${request.outputDir}/output.${if (index == null) "mp4" else "wav"}"))
    }
    private fun Production.shot() = seasons.single().episodes.single().scenes.single().shots.single()
    @Test fun `完成登记使用任务快照并保持用户已定候选`() {
        val original = production.mapShot("S1E01", "SC01-01") { it.copy(prompt = "提交后被改写的规划", promptUserEdited = true, status = ShotStatus.LOCKED) }
        val completed = task()
        val registered = registerShotTask(original, completed, 3)!!
        val take = registered.shot().takes.single()
        assertEquals("task", take.taskId); assertEquals(completed.request.prompt, take.planSnapshot?.prompt)
        assertEquals(completed.request.inputs, take.planSnapshot?.mediaInputs)
        assertEquals(completed.request.inputs.single().location, take.planSnapshot?.inputs?.single()?.path)
        assertEquals(ShotStatus.LOCKED, registered.shot().status)
        assertEquals(original.shot().changedBy, registered.shot().changedBy)
        assertEquals(registered, registerShotTask(registered, completed, 4))
    }
    @Test fun `重启反序列化任务后首次扫描幂等登记`() = runTest {
        val stored = PersistentMediaTask(task(), planningChannel(), "backend", "provider", "model", 1)
        val restored = MediaTaskCodec.decode(MediaTaskCodec.encode(stored)).task
        val queue = PlanningQueue().also { it.tasks.value = listOf(restored) }
        val store = PlanningStore()
        ShotTaskCompletionRegistrar(queue, store).reconcile()
        ShotTaskCompletionRegistrar(queue, store).reconcile()
        assertEquals(1, store.production.shot().takes.size)
        assertEquals(2L, store.revision)
    }
    @Test fun `失败任务与其他项目不登记`() {
        assertNull(registerShotTask(production, task().copy(state = MediaTaskState.FAILED), 2))
        assertNull(registerShotTask(production.copy(id = "other"), task(), 2))
        assertNull(registerShotTask(production, task().copy(outputPaths = listOf("elsewhere/output.mp4")), 2))
    }
    @Test fun `配音作为附属音频登记且清单往返兼容默认字段`() {
        val result = registerShotTask(production, task(0), 2)!!
        assertTrue(result.shot().takes.isEmpty()); assertEquals(0, result.shot().audio.single().dialogueIndex)
        assertEquals(GenerationMode.SPEECH, result.shot().audio.single().planSnapshot.generationMode)
        val encoded = ProductionManifestCodec.encode(result, 2)
        assertEquals(result, ProductionManifestCodec.decode(encoded).production)
        val json = Json.parseToJsonElement(encoded.toString(Charsets.UTF_8)).jsonObject
        val original = ProductionManifestCodec.encode(production, 1)
        assertTrue(ProductionManifestCodec.decode(original).production.shot().audio.isEmpty())
        assertTrue(json.toString().contains("audio"))
    }
    @Test fun `来源引用严格解析且各段可逆`() {
        val ref = ProductionSourceRef("project/含 空格", "S1E01", "SC01-01", 3)
        assertEquals(ref, ProductionSourceRef.parse(ref.encode()))
        listOf("production:p/episode:e/shot:s/unknown:1", "production:p/episode:e/shot:s/dialogue:-1", "production:%ZZ/episode:e/shot:s", "production:p/episode:e/shot:s/extra").forEach { assertNull(ProductionSourceRef.parse(it)) }
    }
    @Test fun `场解锁与多产物容量不足保留待登记任务`() = runTest {
        val unlocked = production.copy(seasons = production.seasons.map { it.copy(episodes = it.episodes.map { ep -> ep.copy(scenes = ep.scenes.map { sc -> sc.copy(storyboardLocked = false) }) }) })
        assertNull(registerShotTask(unlocked, task(), 2))
        val crowded = production.mapShot("S1E01", "SC01-01") { shot -> shot.copy(takes = List(29) { Take("take-$it", "takes/$it.mp4", TakeSource("service"), 1) }) }
        val multiple = task().let { it.copy(outputPaths = it.outputPaths + "${it.request.outputDir}/second.mp4") }
        val queue = PlanningQueue().also { it.tasks.value = listOf(multiple) }
        val store = PlanningStore(crowded)
        val registrar = ShotTaskCompletionRegistrar(queue, store)
        assertEquals(setOf("task"), registrar.reconcile())
        assertEquals(setOf("task"), registrar.pending.value)
        assertEquals(29, store.production.shot().takes.size)
    }

    @Test fun `事务内项目身份不符必须拒绝登记`() {
        assertThrows(IllegalArgumentException::class.java) {
            ProductionUserEngine.apply(ProductionSnapshot(production.copy(id = "other"), 1, ManifestSync.InSync), 1, ProductionUserAction.RegisterGeneratedTask(task()), 2)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `空闲队列启动后仅执行一次初始对账并彻底挂起零轮询`() = runTest {
        val queue = PlanningQueue()
        val store = PlanningStore()
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(queue, store, reconcileProgress = { progressCalls.incrementAndGet() })
        val job = registrar.start(this)
        runCurrent()
        assertEquals(1, progressCalls.get())

        // 长时间空闲不应产生任何周期轮询。
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(1, progressCalls.get())

        // 非制作来源任务不应唤醒制作对账轮询。
        val nonProduction = MediaTask(
            id = "chat-img",
            request = MediaGenerationRequest(planningChannel().id, GenerationMode.TEXT, "普通生图", emptyList(), "chat:session-1", sessionId = "s", outputDir = "out"),
            state = MediaTaskState.RUNNING,
        )
        queue.tasks.value = listOf(nonProduction)
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(1, progressCalls.get())
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `新增活跃制作任务自动唤醒并在完成登记后停止轮询`() = runTest {
        val queue = PlanningQueue()
        val store = PlanningStore()
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(queue, store, reconcileProgress = { progressCalls.incrementAndGet() })
        val job = registrar.start(this)
        runCurrent()
        assertEquals(1, progressCalls.get())

        // 新制作任务入队：立刻唤醒并按 2 秒节拍推进。
        val running = task().copy(state = MediaTaskState.RUNNING, outputPaths = emptyList())
        queue.tasks.value = listOf(running)
        runCurrent()
        assertEquals(2, progressCalls.get())
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(4, progressCalls.get())

        // 任务完成后立即唤醒登记并归于空闲休眠。
        queue.tasks.value = listOf(task())
        runCurrent()
        assertEquals(1, store.production.shot().takes.size)
        val countAfterDone = progressCalls.get()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(countAfterDone, progressCalls.get())
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `登记失败进入pending按节拍重试且恢复成功后停止轮询`() = runTest {
        val crowded = production.mapShot("S1E01", "SC01-01") { shot -> shot.copy(takes = List(30) { Take("take-$it", "takes/$it.mp4", TakeSource("service"), 1) }) }
        val completed = task()
        val queue = PlanningQueue().also { it.tasks.value = listOf(completed) }
        val store = PlanningStore(crowded)
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(queue, store, reconcileProgress = { progressCalls.incrementAndGet() })
        val job = registrar.start(this)
        runCurrent()
        assertEquals(setOf("task"), registrar.pending.value)
        assertEquals(1, progressCalls.get())

        // pending 期间按 2 秒节拍持续重试。
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(2, progressCalls.get())

        // 释放容量后下一拍登记成功并清空 pending。
        store.production = production
        advanceTimeBy(2_000)
        runCurrent()
        assertTrue(registrar.pending.value.isEmpty())
        assertEquals(1, store.production.shot().takes.size)

        val countAfterRecovered = progressCalls.get()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(countAfterRecovered, progressCalls.get())
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `外部唤醒信号与待处理工作状态可驱动衔接链推进并在结束后休眠`() = runTest {
        val queue = PlanningQueue()
        val store = PlanningStore()
        val wake = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val activeChain = AtomicBoolean(false)
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(
            queue = queue,
            store = store,
            reconcileProgress = { progressCalls.incrementAndGet() },
            wakeSignals = wake,
            hasPendingWork = { activeChain.get() },
        )
        val job = registrar.start(this)
        runCurrent()
        assertEquals(1, progressCalls.get())

        // 模拟外部写入新衔接链并唤醒。
        activeChain.set(true)
        wake.tryEmit(Unit)
        runCurrent()
        assertEquals(2, progressCalls.get())
        advanceTimeBy(4_000)
        runCurrent()
        assertEquals(4, progressCalls.get())

        // 衔接链进入终态后彻底停止轮询。
        activeChain.set(false)
        advanceTimeBy(2_000)
        runCurrent()
        val countAfterSettled = progressCalls.get()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(countAfterSettled, progressCalls.get())
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `长期无法登记的孤儿完成任务指数退避而不是每两秒空转`() = runTest {
        val orphanedTask = task().copy(id = "orphan-task")
        val queue = PlanningQueue().also { it.tasks.value = listOf(orphanedTask) }
        val store = object : ShotGenerationStore {
            override suspend fun load(sessionId: String): ProductionSnapshot? = null
            override suspend fun production(id: String): Production? = null
            override suspend fun recompile(sessionId: String, revision: Long, episodeId: String, shotCode: String, prompt: String) = Unit
            override suspend fun register(task: MediaTask): Boolean = false
        }
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(
            queue = queue,
            store = store,
            reconcileProgress = { progressCalls.incrementAndGet() },
            pollIntervalMs = 2_000L,
        )
        val job = registrar.start(this)
        runCurrent()
        assertEquals(setOf("orphan-task"), registrar.pending.value)
        assertEquals(1, progressCalls.get())

        // 连续 120 秒持续无变化时，退避后总唤醒次数远低于无退避的 61 次（<= 10 次）。
        advanceTimeBy(120_000)
        runCurrent()
        assertTrue("孤儿任务退避后唤醒次数过高: ${progressCalls.get()}", progressCalls.get() <= 10)
        job.cancel()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun `退避期间收到外部唤醒信号立即触发对账并重置退避`() = runTest {
        val orphanedTask = task().copy(id = "orphan-wake")
        val queue = PlanningQueue().also { it.tasks.value = listOf(orphanedTask) }
        val wake = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val store = object : ShotGenerationStore {
            override suspend fun load(sessionId: String): ProductionSnapshot? = null
            override suspend fun production(id: String): Production? = null
            override suspend fun recompile(sessionId: String, revision: Long, episodeId: String, shotCode: String, prompt: String) = Unit
            override suspend fun register(task: MediaTask): Boolean = false
        }
        val progressCalls = AtomicInteger()
        val registrar = ShotTaskCompletionRegistrar(
            queue = queue,
            store = store,
            reconcileProgress = { progressCalls.incrementAndGet() },
            pollIntervalMs = 2_000L,
            wakeSignals = wake,
        )
        val job = registrar.start(this)
        runCurrent()
        // 推进至已进入深度退避区间。
        advanceTimeBy(60_000)
        runCurrent()
        val beforeWake = progressCalls.get()

        // 发出外部唤醒信号后必须立即触发一次对账，并在 2 秒内按基准节拍再次重试（证明退避已重置）。
        wake.tryEmit(Unit)
        runCurrent()
        assertEquals(beforeWake + 1, progressCalls.get())
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(beforeWake + 2, progressCalls.get())
        job.cancel()
    }

    @Test fun `已登记任务即使后续场解锁仍保持幂等成功`() {
        val completed = task()
        val registered = registerShotTask(production, completed, 3)!!
        val unlockedAfterRegister = registered.copy(
            seasons = registered.seasons.map { season ->
                season.copy(episodes = season.episodes.map { ep ->
                    ep.copy(scenes = ep.scenes.map { sc -> sc.copy(storyboardLocked = false) })
                })
            },
        )
        assertEquals(unlockedAfterRegister, registerShotTask(unlockedAfterRegister, completed, 4))
    }

}
