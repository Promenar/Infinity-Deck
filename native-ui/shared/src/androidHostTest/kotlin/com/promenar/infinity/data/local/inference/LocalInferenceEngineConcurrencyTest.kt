package com.promenar.infinity.data.local.inference

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.generation.LocalGenerationProviderFactory
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.remote.provider.LlmProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocalInferenceEngineConcurrencyTest {
    @Test
    fun `设置直接Provider与生成工厂共用引擎互斥`() = runTest {
        val fixture = fixture()
        val factory = LocalGenerationProviderFactory { model -> LlmProvider.local(fixture.engine, model) }
        val parent = backgroundScope.launch {
            factory.create("parent").sendPrompt(request("parent")).collect {}
        }
        runCurrent()

        val settings = backgroundScope.launch {
            LlmProvider.local(fixture.engine, "settings").sendPromptSync(request("settings"))
        }
        runCurrent()

        assertThat(fixture.main.generationPrompts).hasSize(1)
        parent.cancel()
        runCurrent()
        assertThat(fixture.main.generationPrompts).hasSize(2)
        settings.cancel()
    }

    @Test
    fun `取消生成后等待底层消费退出才允许下一次生成`() = runTest {
        val nativeExit = CompletableDeferred<Unit>()
        val fixture = fixture(main = ControlledBackend(nativeExit = nativeExit))
        val first = backgroundScope.launch { fixture.engine.generate("first").collect {} }
        runCurrent()

        try {
            first.cancel()
            runCurrent()
            assertThat(fixture.main.generationClosing.isCompleted).isTrue()
            assertThat(first.isCompleted).isFalse()

            val second = backgroundScope.launch { fixture.engine.generate("second").collect {} }
            runCurrent()
            assertThat(fixture.main.generationPrompts).containsExactly("first")

            nativeExit.complete(Unit)
            runCurrent()
            assertThat(first.isCompleted).isTrue()
            assertThat(fixture.main.generationPrompts).containsExactly("first", "second").inOrder()
            second.cancel()
        } finally {
            nativeExit.complete(Unit)
        }
    }

    @Test
    fun `生成持有模型时加载和卸载等待同一边界`() = runTest {
        val generationFinish = CompletableDeferred<Unit>()
        val fixture = fixture(main = ControlledBackend(generationFinish = generationFinish))
        val generation = backgroundScope.launch { fixture.engine.generate("first").collect {} }
        runCurrent()

        try {
            val unload = backgroundScope.launch { fixture.engine.unloadModel(SlotType.MAIN) }
            val reload = backgroundScope.launch {
                fixture.engine.loadModel(SlotType.MAIN, "second-model.gguf", loadConfig).getOrThrow()
            }
            runCurrent()
            assertThat(fixture.main.releaseCalls).isEqualTo(0)
            assertThat(fixture.main.loadedPaths).containsExactly("first-model.gguf")
            assertThat(unload.isCompleted).isFalse()
            assertThat(reload.isCompleted).isFalse()

            generationFinish.complete(Unit)
            runCurrent()
            assertThat(generation.isCompleted).isTrue()
            assertThat(unload.isCompleted).isTrue()
            assertThat(reload.isCompleted).isTrue()
            assertThat(fixture.main.releaseCalls).isEqualTo(1)
            assertThat(fixture.main.loadedPaths)
                .containsExactly("first-model.gguf", "second-model.gguf").inOrder()
            assertThat(fixture.engine.mainSlot.value.modelPath).isEqualTo("second-model.gguf")
            assertThat(fixture.engine.mainSlot.value.isLoaded).isTrue()
        } finally {
            generationFinish.complete(Unit)
        }
    }

    @Test
    fun `排队调用取消不会中断持锁生成也不会进入后端`() = runTest {
        val fixture = fixture()
        val first = backgroundScope.launch { fixture.engine.generate("first").collect {} }
        runCurrent()
        val waiting = backgroundScope.launch { fixture.engine.generate("waiting").collect {} }
        runCurrent()
        waiting.cancel()
        runCurrent()

        assertThat(first.isActive).isTrue()
        assertThat(fixture.main.generationPrompts).containsExactly("first")
        first.cancel()
    }

    @Test
    fun `批量嵌入消费结束前不释放对应模型`() = runTest {
        val embeddingFinish = CompletableDeferred<Unit>()
        val fixture = fixture(embedding = ControlledBackend(embeddingFinish = embeddingFinish))
        fixture.engine.loadModel(SlotType.EMBEDDING, "embedding-model.gguf", loadConfig).getOrThrow()
        val embedded = backgroundScope.async { fixture.engine.embedBatch(listOf("one", "two")) }
        runCurrent()

        try {
            val unload = backgroundScope.launch { fixture.engine.unloadModel(SlotType.EMBEDDING) }
            runCurrent()
            assertThat(fixture.embedding.releaseCalls).isEqualTo(0)
            assertThat(unload.isCompleted).isFalse()

            embeddingFinish.complete(Unit)
            runCurrent()
            assertThat(embedded.await().getOrThrow()).hasSize(2)
            assertThat(fixture.embedding.embeddedTexts).containsExactly("one", "two").inOrder()
            assertThat(fixture.embedding.releaseCalls).isEqualTo(1)
        } finally {
            embeddingFinish.complete(Unit)
        }
    }

    @Test
    fun `关闭引擎先等待活跃消费退出再释放并拒绝新调用`() = runTest {
        val nativeExit = CompletableDeferred<Unit>()
        val fixture = fixture(main = ControlledBackend(nativeExit = nativeExit))
        val generation = backgroundScope.launch { fixture.engine.generate("first").collect {} }
        runCurrent()

        try {
            fixture.engine.release()
            runCurrent()
            assertThat(fixture.main.releaseCalls).isEqualTo(0)
            assertThat(generation.isCompleted).isFalse()

            val rejected = backgroundScope.async {
                runCatching { fixture.engine.generate("after-close").toList() }
            }
            runCurrent()
            nativeExit.complete(Unit)
            runCurrent()
            assertThat(rejected.await().isFailure).isTrue()
            assertThat(fixture.main.releaseCalls).isEqualTo(1)
            assertThat(fixture.embedding.releaseCalls).isEqualTo(1)
            assertThat(fixture.rerank.releaseCalls).isEqualTo(1)
            assertThat(fixture.engine.mainSlot.value.isLoaded).isFalse()
            assertThat(fixture.main.generationPrompts).containsExactly("first")
        } finally {
            nativeExit.complete(Unit)
        }
    }

    @Test
    fun `按需同步视觉编码器并透传图像而不重载主模型`() = runTest {
        val finish = CompletableDeferred(Unit)
        val fixture = fixture(main = ControlledBackend(generationFinish = finish))
        var projector: String? = "first-mmproj.gguf"
        fixture.engine.onDemandProjectorPathResolver = { name ->
            assertThat(name).isEqualTo("first-model.gguf")
            projector
        }
        fixture.engine.ensureMainModelLoadedByName("local::first-model.gguf").getOrThrow()
        assertThat(fixture.engine.mainSlot.value.supportsVision).isTrue()
        assertThat(fixture.engine.mainSlot.value.mmprojPath).isEqualTo(projector)
        val images = listOf(byteArrayOf(1, 2), byteArrayOf(3))
        assertThat(fixture.engine.generate("有图", images = images).toList()).containsExactly("token")
        assertThat(fixture.main.lastImages).isSameInstanceAs(images)
        projector = "second-mmproj.gguf"
        assertThat(fixture.engine.syncMainProjector(projector).getOrThrow()).isTrue()
        assertThat(fixture.engine.mainSlot.value.mmprojPath).isEqualTo(projector)
        projector = null
        fixture.engine.ensureMainModelLoaded("first-model.gguf", loadConfig).getOrThrow()
        assertThat(fixture.engine.mainSlot.value.supportsVision).isFalse()
        assertThat(fixture.engine.mainSlot.value.mmprojPath).isNull()
        assertThat(fixture.main.loadedPaths).containsExactly("first-model.gguf")
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        fixture.engine.release()
        runCurrent()
    }

    @Test
    fun `首轮加载仅为主槽传入自动解析的视觉编码器`() = runTest {
        val fixture = fixture()
        fixture.engine.onDemandProjectorPathResolver = { "paired-mmproj.gguf" }
        fixture.engine.loadModel(SlotType.MAIN, "second-model.gguf", loadConfig).getOrThrow()
        assertThat(fixture.main.mmprojPath).isEqualTo("paired-mmproj.gguf")
        assertThat(fixture.engine.mainSlot.value.supportsVision).isTrue()
        fixture.engine.loadModel(SlotType.EMBEDDING, "embedding.gguf", loadConfig).getOrThrow()
        assertThat(fixture.embedding.mmprojPath).isNull()
        fixture.engine.release()
        runCurrent()
    }

    @Test
    fun `真实互斥锁区分持有和等待并在排队取消后清理`() = runTest {
        val fixture = fixture()
        val engine = fixture.engine
        val first = backgroundScope.launch { engine.generate("first").collect {} }
        runCurrent()
        val owner = checkNotNull(engine.runtime.value.owner)
        assertThat(owner.kind).isEqualTo(LocalOperationKind.GENERATE)
        assertThat(owner.startedAtMs).isNotNull()
        val embed = backgroundScope.launch { engine.embed("embed") }
        val rank = backgroundScope.launch { engine.rerank("query", listOf("item")) }
        runCurrent()
        val queue = engine.runtime.value.waiting
        assertThat(queue.map { it.slot }).containsExactly(SlotType.EMBEDDING, SlotType.RERANK).inOrder()
        assertThat(queue.all { it.startedAtMs == null && it.id != owner.id }).isTrue()
        assertThat(engine.unloadIfIdle(SlotType.MAIN)).isFalse()
        assertThat(fixture.main.releaseCalls).isEqualTo(0)
        rank.cancel()
        runCurrent()
        assertThat(engine.runtime.value.waiting).containsExactly(queue.first())
        first.cancel()
        runCurrent()
        embed.join()
        val end = engine.runtimeSnapshot()
        assertThat(end.owner).isNull()
        assertThat(end.waiting).isEmpty()
        assertThat(end.lastGeneration?.id).isEqualTo(owner.id)
        assertThat(end.lastGeneration?.cancelled).isTrue()
        assertThat(end.lastGeneration?.completionTokens).isNull()
        assertThat(engine.unloadIfIdle(SlotType.MAIN)).isTrue()
        assertThat(engine.unloadIfIdle(SlotType.MAIN)).isFalse()
        assertThat(fixture.main.releaseCalls).isEqualTo(1)
        engine.release()
        runCurrent()
    }

    @Test
    fun `解码计数不依赖字符数且计数增长不逐次发布事件`() = runTest {
        val countMore = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val main = object : ControlledBackend() {
            override fun generateMeasured(
                prompt: String,
                config: GenerateConfig,
                images: List<ByteArray>,
                onUsage: ((LocalGenerationUsage) -> Unit)?,
                observer: LocalTokenObserver,
            ): Flow<String> = flow {
                observer.update(55, 0)
                observer.update(55, 2)
                emit("一个文本片段")
                countMore.await()
                repeat(100) { observer.update(55, it + 3) }
                finish.await()
                onUsage?.invoke(LocalGenerationUsage(55, 102))
            }
        }
        val engine = fixture(main).engine
        var reported: LocalGenerationUsage? = null
        val job = backgroundScope.async {
            engine.generateWithUsage("文本", GenerateConfig(), emptyList(), { reported = it }).toList()
        }
        runCurrent()
        val events = engine.runtime.value
        val live = checkNotNull(engine.runtimeSnapshot().owner)
        assertThat(live.firstTokenAtMs).isNotNull()
        assertThat(live.promptTokens).isEqualTo(55)
        assertThat(live.completionTokens).isEqualTo(2)
        countMore.complete(Unit)
        runCurrent()
        assertThat(engine.runtimeSnapshot().owner?.completionTokens).isEqualTo(102)
        assertThat(engine.runtime.value).isSameInstanceAs(events)
        finish.complete(Unit)
        runCurrent()
        assertThat(job.await()).containsExactly("一个文本片段")
        val closed = checkNotNull(engine.runtime.value.lastGeneration)
        assertThat(closed.endedAtMs).isNotNull()
        assertThat(closed.completionTokens).isEqualTo(102)
        assertThat(closed.failed || closed.cancelled).isFalse()
        assertThat(reported).isEqualTo(LocalGenerationUsage(55, 102))
        engine.release()
        runCurrent()
    }

    @Test
    fun `无模型生成失败释放锁且未报告用量保持缺测`() = runTest {
        val engine = fixture().engine
        engine.unloadModel(SlotType.MAIN)
        assertThat(runCatching { engine.generate("空").toList() }.isFailure).isTrue()
        val end = engine.runtimeSnapshot()
        assertThat(end.owner).isNull()
        assertThat(end.lastGeneration?.failed).isTrue()
        assertThat(end.lastGeneration?.firstTokenAtMs).isNull()
        assertThat(end.lastGeneration?.completionTokens).isNull()
        engine.release()
        runCurrent()
    }

    private suspend fun TestScope.fixture(
        main: ControlledBackend = ControlledBackend(),
        embedding: ControlledBackend = ControlledBackend(),
        rerank: ControlledBackend = ControlledBackend(),
    ): Fixture {
        val engine = LocalInferenceEngine(main, embedding, rerank, StandardTestDispatcher(testScheduler))
        engine.loadModel(SlotType.MAIN, "first-model.gguf", loadConfig).getOrThrow()
        return Fixture(engine, main, embedding, rerank)
    }

    private fun request(text: String) = PromptRequest(
        model = "fake-local-model",
        messages = listOf(ProtocolMessage(role = "user", content = text)),
    )

    private data class Fixture(
        val engine: LocalInferenceEngine,
        val main: ControlledBackend,
        val embedding: ControlledBackend,
        val rerank: ControlledBackend,
    )

    private open class ControlledBackend(
        private val generationFinish: CompletableDeferred<Unit>? = null,
        private val nativeExit: CompletableDeferred<Unit>? = null,
        private val embeddingFinish: CompletableDeferred<Unit>? = null,
    ) : InferenceBackend {
        override val backendType = BackendType.LLAMA_CPU
        final override var isLoaded = false
            private set
        final override var mmprojPath: String? = null
            private set
        override val supportsVision: Boolean get() = mmprojPath != null
        var lastImages: List<ByteArray> = emptyList()
            private set
        val loadedPaths = mutableListOf<String>()
        val generationPrompts = mutableListOf<String>()
        val embeddedTexts = mutableListOf<String>()
        val generationClosing = CompletableDeferred<Unit>()
        var releaseCalls = 0
            private set

        override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
            loadedPaths += path
            mmprojPath = config.mmprojPath
            isLoaded = true
            return Result.success(Unit)
        }

        override suspend fun loadProjector(path: String): Result<Boolean> {
            mmprojPath = path
            return Result.success(true)
        }

        override suspend fun unloadProjector(): Result<Unit> {
            mmprojPath = null
            return Result.success(Unit)
        }

        override fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> {
            lastImages = images
            return generate(prompt, config)
        }

        override fun generate(prompt: String, config: GenerateConfig): Flow<String> = flow {
            generationPrompts += prompt
            try {
                if (generationFinish != null) {
                    generationFinish.await()
                    emit("token")
                } else {
                    awaitCancellation()
                }
            } finally {
                generationClosing.complete(Unit)
                withContext(NonCancellable) { nativeExit?.await() }
            }
        }

        override suspend fun embed(text: String): Result<FloatArray> {
            embeddedTexts += text
            embeddingFinish?.await()
            return if (isLoaded) Result.success(floatArrayOf(1f, 0f))
            else Result.failure(IllegalStateException("model released during embedding"))
        }

        override fun release() {
            releaseCalls += 1
            mmprojPath = null
            isLoaded = false
        }
    }

    private companion object {
        val loadConfig = LoadConfig(threadCount = 1)
    }
}
