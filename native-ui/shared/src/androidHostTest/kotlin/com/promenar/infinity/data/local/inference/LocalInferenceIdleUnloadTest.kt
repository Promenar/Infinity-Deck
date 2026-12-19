package com.promenar.infinity.data.local.inference

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.util.findNativeUiRoot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalInferenceIdleUnloadTest {
    @Test
    fun `主槽空闲到期释放后端重置状态并通知监听者`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        val observed = mutableListOf<SlotState>()
        engine.onStateChanged = { observed += engine.mainSlot.value }
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()

        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        assertThat(observed).hasSize(1)

        advanceTimeBy(1)
        runCurrent()
        assertThat(fixture.main.releaseCalls).isEqualTo(1)
        assertThat(fixture.main.isLoaded).isFalse()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        assertThat(observed).hasSize(2)
        assertThat(observed.last()).isEqualTo(SlotState())
        engine.release()
        runCurrent()
    }

    @Test
    fun `生成时长超过空闲阈值后从生成结束重新计时`() = runTest {
        val finish = CompletableDeferred<Unit>()
        val fixture = fixture(main = RecordingBackend(generationFinish = finish))
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        val output = mutableListOf<String>()
        val generation = backgroundScope.launch { engine.generate("生成").toList(output) }
        runCurrent()
        assertThat(fixture.main.generateCalls).isEqualTo(1)

        advanceTimeBy(TIMEOUT * 3)
        runCurrent()
        assertThat(generation.isActive).isTrue()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        assertThat(engine.mainSlot.value.isLoaded).isTrue()

        finish.complete(Unit)
        runCurrent()
        assertThat(output).containsExactly("token")
        assertThat(generation.isCompleted).isTrue()
        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        assertThat(fixture.main.releaseCalls).isEqualTo(1)
        engine.release()
        runCurrent()
    }

    @Test
    fun `取消生成后恢复空闲计时`() = runTest {
        val fixture = fixture(main = RecordingBackend(generationFinish = CompletableDeferred()))
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        val generation = backgroundScope.launch { engine.generate("取消").collect {} }
        runCurrent()
        advanceTimeBy(TIMEOUT * 2)
        runCurrent()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)

        generation.cancel()
        runCurrent()
        assertThat(generation.isCompleted).isTrue()
        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        engine.release()
        runCurrent()
    }

    @Test
    fun `生成失败后恢复空闲计时`() = runTest {
        val finish = CompletableDeferred<Unit>()
        val fixture = fixture(main = RecordingBackend(generationFinish = finish))
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        var failure: Throwable? = null
        val generation = backgroundScope.launch {
            failure = runCatching { engine.generate("失败").collect {} }.exceptionOrNull()
        }
        runCurrent()
        advanceTimeBy(TIMEOUT * 2)
        finish.completeExceptionally(IllegalStateException("推理失败"))
        runCurrent()
        assertThat(generation.isCompleted).isTrue()
        assertThat(failure?.message).isEqualTo("推理失败")
        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        engine.release()
        runCurrent()
    }

    @Test
    fun `触碰已加载主模型时不重载模型并刷新计时`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        advanceTimeBy(TIMEOUT - 1)
        engine.ensureMainModelLoaded(MAIN_PATH).getOrThrow()
        assertThat(fixture.main.loadCalls).isEqualTo(1)

        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        engine.release()
        runCurrent()
    }

    @Test
    fun `常驻和非正数超时均取消待执行卸载`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        advanceTimeBy(TIMEOUT - 1)

        listOf(LocalIdleUnloadTimeout.NEVER.timeoutMillis, 0L, -1L).forEach { timeout ->
            engine.setIdleUnloadTimeoutMillis(TIMEOUT)
            engine.setIdleUnloadTimeoutMillis(timeout)
            assertThat(engine.idleUnloadTimeoutMillis.value).isNull()
            advanceTimeBy(TIMEOUT * 3)
            runCurrent()
            assertThat(engine.mainSlot.value.isLoaded).isTrue()
            assertThat(fixture.main.releaseCalls).isEqualTo(0)
        }
        engine.release()
        runCurrent()
    }

    @Test
    fun `动态修改超时立即重算已加载槽位的倒计时`() = runTest {
        val fixture = fixture(initialTimeout = null)
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        engine.loadModel(SlotType.EMBEDDING, "embedding.gguf").getOrThrow()
        val embeddingGeneration = engine.embeddingModelGeneration
        advanceTimeBy(TIMEOUT * 2)
        engine.setIdleUnloadTimeoutMillis(TIMEOUT)
        assertThat(engine.idleUnloadTimeoutMillis.value).isEqualTo(TIMEOUT)
        advanceTimeBy(TIMEOUT - 1)
        engine.setIdleUnloadTimeoutMillis(TIMEOUT * 2)

        advanceTimeBy(TIMEOUT * 2 - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        assertThat(engine.embeddingSlot.value.isLoaded).isTrue()
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        assertThat(engine.embeddingSlot.value).isEqualTo(SlotState())
        assertThat(engine.embeddingModelGeneration).isEqualTo(embeddingGeneration + 1)
        engine.release()
        runCurrent()
    }

    @Test
    fun `嵌入与重排槽位拥有独立的空闲计时`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        engine.loadModel(SlotType.EMBEDDING, "embedding.gguf").getOrThrow()
        advanceTimeBy(200)
        engine.loadModel(SlotType.RERANK, "rerank.gguf").getOrThrow()
        advanceTimeBy(200)
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        advanceTimeBy(200)
        engine.embed("刷新").getOrThrow()

        advanceTimeBy(600)
        runCurrent()
        assertThat(engine.rerankSlot.value).isEqualTo(SlotState())
        assertThat(fixture.rerank.releaseCalls).isEqualTo(1)
        assertThat(engine.embeddingSlot.value.isLoaded).isTrue()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(100)
        engine.ensureMainModelLoaded(MAIN_PATH).getOrThrow()
        advanceTimeBy(300)
        runCurrent()
        assertThat(engine.embeddingSlot.value).isEqualTo(SlotState())
        assertThat(fixture.embedding.releaseCalls).isEqualTo(1)
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        engine.release()
        runCurrent()
    }

    @Test
    fun `批量嵌入与重排执行超时后从各自结束时重新计时`() = runTest {
        for (slot in listOf(SlotType.EMBEDDING, SlotType.RERANK)) {
            val finish = CompletableDeferred<Unit>()
            val backend = RecordingBackend(embeddingFinish = finish)
            val fixture = if (slot == SlotType.EMBEDDING) fixture(embedding = backend)
            else fixture(rerank = backend)
            val engine = fixture.engine
            engine.loadModel(slot, "${slot.name}.gguf").getOrThrow()
            val state = if (slot == SlotType.EMBEDDING) engine.embeddingSlot else engine.rerankSlot
            val work = backgroundScope.launch {
                if (slot == SlotType.EMBEDDING) {
                    assertThat(engine.embedBatch(listOf("一", "二")).getOrThrow()).hasSize(2)
                } else {
                    assertThat(engine.rerank("查询", listOf("一", "二")).getOrThrow()).hasSize(2)
                }
            }
            runCurrent()
            advanceTimeBy(TIMEOUT * 2)
            runCurrent()
            assertThat(work.isActive).isTrue()
            assertThat(state.value.isLoaded).isTrue()
            assertThat(backend.releaseCalls).isEqualTo(0)
            finish.complete(Unit)
            runCurrent()
            assertThat(work.isCompleted).isTrue()
            advanceTimeBy(TIMEOUT - 1)
            runCurrent()
            assertThat(state.value.isLoaded).isTrue()
            advanceTimeBy(1)
            runCurrent()
            assertThat(state.value).isEqualTo(SlotState())
            assertThat(backend.releaseCalls).isEqualTo(1)
            engine.release()
            runCurrent()
        }
    }

    @Test
    fun `其他槽位到期等待持锁生成退出且不卸载主槽`() = runTest {
        val finish = CompletableDeferred<Unit>()
        val fixture = fixture(main = RecordingBackend(generationFinish = finish))
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        engine.loadModel(SlotType.EMBEDDING, "embedding.gguf").getOrThrow()
        engine.loadModel(SlotType.RERANK, "rerank.gguf").getOrThrow()
        val generation = backgroundScope.launch { engine.generate("生成").collect {} }
        runCurrent()
        advanceTimeBy(TIMEOUT * 2)
        runCurrent()
        assertThat(generation.isActive).isTrue()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        assertThat(fixture.embedding.releaseCalls).isEqualTo(0)
        assertThat(fixture.rerank.releaseCalls).isEqualTo(0)

        finish.complete(Unit)
        runCurrent()
        assertThat(engine.embeddingSlot.value).isEqualTo(SlotState())
        assertThat(engine.rerankSlot.value).isEqualTo(SlotState())
        assertThat(fixture.embedding.releaseCalls).isEqualTo(1)
        assertThat(fixture.rerank.releaseCalls).isEqualTo(1)
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        engine.release()
        runCurrent()
    }

    @Test
    fun `更新超时取消已经到期但仍在等待引擎锁的任务`() = runTest {
        val finish = CompletableDeferred<Unit>()
        val fixture = fixture(main = RecordingBackend(generationFinish = finish))
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        engine.loadModel(SlotType.EMBEDDING, "embedding.gguf").getOrThrow()
        backgroundScope.launch { engine.generate("生成").collect {} }
        runCurrent()
        advanceTimeBy(TIMEOUT * 2)
        runCurrent()

        engine.setIdleUnloadTimeoutMillis(TIMEOUT)
        finish.complete(Unit)
        runCurrent()
        assertThat(engine.embeddingSlot.value.isLoaded).isTrue()
        assertThat(engine.mainSlot.value.isLoaded).isTrue()
        advanceTimeBy(TIMEOUT)
        runCurrent()
        assertThat(engine.embeddingSlot.value).isEqualTo(SlotState())
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        engine.release()
        runCurrent()
    }

    @Test
    fun `手动卸载后重新加载不受旧计时任务影响`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        engine.loadModel(SlotType.MAIN, MAIN_PATH).getOrThrow()
        advanceTimeBy(TIMEOUT - 1)
        engine.unloadModel(SlotType.MAIN)
        engine.loadModel(SlotType.MAIN, "new-model.gguf").getOrThrow()

        advanceTimeBy(TIMEOUT - 1)
        runCurrent()
        assertThat(engine.mainSlot.value.modelPath).isEqualTo("new-model.gguf")
        assertThat(fixture.main.releaseCalls).isEqualTo(1)
        advanceTimeBy(1)
        runCurrent()
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        assertThat(fixture.main.releaseCalls).isEqualTo(2)
        engine.release()
        runCurrent()
    }

    @Test
    fun `释放引擎取消所有槽位的待执行计时任务`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        SlotType.entries.forEach { engine.loadModel(it, "${it.name}.gguf").getOrThrow() }
        var notifications = 0
        engine.onStateChanged = { notifications++ }
        engine.release()
        runCurrent()
        advanceTimeBy(TIMEOUT * 3)
        runCurrent()
        assertThat(notifications).isEqualTo(1)
        assertThat(listOf(fixture.main, fixture.embedding, fixture.rerank).map { it.releaseCalls })
            .containsExactly(1, 1, 1)
        assertThat(engine.mainSlot.value).isEqualTo(SlotState())
        assertThat(engine.embeddingSlot.value).isEqualTo(SlotState())
        assertThat(engine.rerankSlot.value).isEqualTo(SlotState())
    }

    @Test
    fun `Apple Metal 驻留时间在两个 JNI 后端初始化入口生效且保留环境变量覆盖`() {
        val source = findNativeUiRoot().resolve("app/src/main/cpp/native-lib.cpp").readText()
        val initializer = source.substringAfter("static void init_llama_backend() {", "")
            .substringBefore("\n}")
        val appleBlock = initializer.substringAfter("#if defined(__APPLE__)", "")
            .substringBefore("#endif", "")

        assertThat(appleBlock).contains("kMetalResidencyKeepAliveSeconds = \"86400\"")
        assertThat(appleBlock).contains("setenv(\"GGML_METAL_RESIDENCY_KEEP_ALIVE_S\", kMetalResidencyKeepAliveSeconds, 0);")
        assertThat(initializer.substringAfter("#endif", "")).contains("llama_backend_init();")
        assertThat(initializer.indexOf("setenv(")).isLessThan(initializer.indexOf("llama_backend_init();"))
        listOf("nativeSupportsGpuOffload(", "nativeLoadModel(").forEach { entry ->
            assertThat(source.substringAfter(entry, "").substringBefore("\n}"))
                .contains("std::call_once(backend_once, init_llama_backend);")
        }
    }

    private fun TestScope.fixture(
        main: RecordingBackend = RecordingBackend(),
        embedding: RecordingBackend = RecordingBackend(),
        rerank: RecordingBackend = RecordingBackend(),
        initialTimeout: Long? = TIMEOUT,
    ): Fixture {
        return Fixture(
            LocalInferenceEngine(
                main, embedding, rerank, StandardTestDispatcher(testScheduler),
                initialIdleUnloadTimeoutMillis = initialTimeout,
            ),
            main, embedding, rerank,
        )
    }

    private data class Fixture(
        val engine: LocalInferenceEngine,
        val main: RecordingBackend,
        val embedding: RecordingBackend,
        val rerank: RecordingBackend,
    )

    private class RecordingBackend(
        private val generationFinish: CompletableDeferred<Unit>? = null,
        private val embeddingFinish: CompletableDeferred<Unit>? = null,
    ) : InferenceBackend {
        override val backendType = BackendType.LLAMA_CPU
        override var isLoaded = false
            private set
        var loadCalls = 0
            private set
        var releaseCalls = 0
            private set
        var generateCalls = 0
            private set

        override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
            loadCalls++
            isLoaded = true
            return Result.success(Unit)
        }

        override fun generate(prompt: String, config: GenerateConfig): Flow<String> = flow {
            generateCalls++
            check(isLoaded)
            generationFinish?.await()
            check(isLoaded)
            emit("token")
        }

        override suspend fun embed(text: String): Result<FloatArray> {
            check(isLoaded)
            embeddingFinish?.await()
            check(isLoaded)
            return Result.success(floatArrayOf(1f, 0f))
        }

        override fun release() {
            releaseCalls++
            isLoaded = false
        }
    }

    private companion object {
        const val TIMEOUT = 1_000L
        const val MAIN_PATH = "main.gguf"
    }
}
