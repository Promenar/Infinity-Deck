package com.promenar.infinity.voice

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.inference.BackendType
import com.promenar.infinity.data.local.inference.GenerateConfig
import com.promenar.infinity.data.local.inference.InferenceBackend
import com.promenar.infinity.data.local.inference.LoadConfig
import com.promenar.infinity.data.local.inference.LocalInferenceEngine
import com.promenar.infinity.data.model.catalog.LocalModelDefaults
import com.promenar.infinity.data.model.catalog.LocalModelProjectorSpec
import com.promenar.infinity.data.model.catalog.LocalModelPurpose
import com.promenar.infinity.data.model.catalog.LocalModelRecommendation
import com.promenar.infinity.data.model.catalog.LocalModelTier
import com.promenar.infinity.data.model.catalog.ModelWorkload
import com.promenar.infinity.platform.KeyValueEditor
import com.promenar.infinity.platform.KeyValueStore
import kotlinx.coroutines.flow.MutableSharedFlow
import com.promenar.infinity.recording.RecordingEmptyOutputException
import com.promenar.infinity.recording.contracts.RecordingCloudTarget
import com.promenar.infinity.recording.contracts.RecordingTextReasoningEffort
import com.promenar.infinity.recording.contracts.RecordingTextRequest
import com.promenar.infinity.recording.contracts.RecordingTextTask
import com.promenar.infinity.voice.ai.StandaloneRecordingTextProcessingGateway
import com.promenar.infinity.voice.ai.VoiceLocalModelSelector
import com.promenar.infinity.voice.ai.VoiceTextRoute
import com.promenar.infinity.voice.ai.createVoiceLocalModelStorage
import com.promenar.infinity.voice.llm.InMemoryVoiceKeyValuePort
import com.promenar.infinity.voice.llm.InMemoryVoiceSecretPort
import com.promenar.infinity.voice.llm.VoiceByokConfig
import com.promenar.infinity.voice.llm.VoiceByokPreset
import com.promenar.infinity.voice.llm.VoiceByokStore
import com.promenar.infinity.voice.llm.VoiceHttpTimeouts
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.BufferedSource
import okio.Pipe
import okio.buffer
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir

class StandaloneRecordingTextProcessingGatewayTest {

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `路由优先级遵循云端 BYOK 启用优先、关闭或无密钥时自动回落本地 GGUF`() = runTest {
        val modelsDir = tempDir.resolve("models").toFile().apply { mkdirs() }
        val ggufFile = writeMinimalGguf(modelsDir, "Qwen3-1.7B-Q4_K_M.gguf", totalBytes = 4096)
        val byokStore = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())
        val selector = VoiceLocalModelSelector(
            storage = createVoiceLocalModelStorage(modelsDir),
            preferences = InMemoryKeyValueStore(),
            recommendationsProvider = { listOf(sampleOrganizeRecommendation(ggufFile.name, ggufFile.length())) },
        )
        val gateway = StandaloneRecordingTextProcessingGateway(
            byokStore = byokStore,
            localModelSelector = selector,
        )

        // 1. 默认 BYOK 未启用：自动路由指向已安装的本地 GGUF 模型
        assertThat(gateway.currentCloudTarget()).isNull()
        assertThat(gateway.currentLocalTarget()?.modelName).isEqualTo(ggufFile.name)
        assertThat(gateway.resolvePreferredRoute()).isInstanceOf(VoiceTextRoute.Local::class.java)

        // 2. 启用 BYOK 但未保存 API Key：云端仍不可用，继续回落本地
        byokStore.saveConfig(
            VoiceByokConfig(
                preset = VoiceByokPreset.DEEPSEEK,
                modelId = "deepseek-chat",
                enabled = true,
            ),
        )
        assertThat(gateway.currentCloudTarget()).isNull()
        assertThat(gateway.resolvePreferredRoute()).isInstanceOf(VoiceTextRoute.Local::class.java)

        // 3. 保存有效 API Key：云端 BYOK 优先，且公开 target 不包含任何明文密钥
        val secretApiKey = "sk-live-super-secret-voice-991122"
        byokStore.saveApiKey(secretApiKey)
        val cloudTarget = checkNotNull(gateway.currentCloudTarget())
        assertThat(cloudTarget.label).isEqualTo("DeepSeek · deepseek-chat")
        assertThat(cloudTarget.key).doesNotContain(secretApiKey)
        assertThat(cloudTarget.toString()).doesNotContain(secretApiKey)
        assertThat(gateway.resolvePreferredRoute()).isEqualTo(VoiceTextRoute.Cloud(cloudTarget))

        // 4. 同时关闭 BYOK 与本地开关：路由进入 Unavailable 并在调用时明确失败
        byokStore.saveConfig(byokStore.loadConfig().copy(enabled = false))
        selector.setLocalEnabled(false)
        assertThat(gateway.resolvePreferredRoute()).isEqualTo(VoiceTextRoute.Unavailable)
        assertThrows<IllegalStateException> {
            gateway.process(sampleRequest())
        }
    }

    @Test
    fun `云端 BYOK SSE 流式整理支持思考剥离、onDelta 增量回调与协程取消即时断流`() {
        runBlocking {
            val byokStore = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())
            byokStore.saveConfig(
                VoiceByokConfig(
                    preset = VoiceByokPreset.OPENAI,
                    baseUrl = "https://api.openai.com/v1",
                    modelId = "gpt-5.4",
                    enabled = true,
                ),
            )
            byokStore.saveApiKey("sk-test-openai-voice-token")

            val ssePayload = buildString {
                append("data: {\"choices\":[{\"delta\":{\"reasoning_content\":\"先提取议题\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"<thi\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"nk>内部推理</think>\\n\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"## 会议纪要\\n\"}}]}\n\n")
                append("data: {\"choices\":[{\"delta\":{\"content\":\"- 确认周四发布独立版\"}}]}\n\n")
                append("data: [DONE]\n\n")
            }

            val okHttp = OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "text/event-stream")
                        .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                        .build()
                })
                .build()

            val selector = VoiceLocalModelSelector(
                storage = createVoiceLocalModelStorage(tempDir.resolve("empty-models").toFile()),
                preferences = InMemoryKeyValueStore(),
                recommendationsProvider = ::emptyList,
            )
            val gateway = StandaloneRecordingTextProcessingGateway(
                byokStore = byokStore,
                localModelSelector = selector,
                httpClient = okHttp,
                timeouts = VoiceHttpTimeouts(streamCallTimeoutMs = 15_000L),
            )

            var firstOutputCalls = 0
            val deltas = mutableListOf<String>()
            val result = gateway.processStreaming(
                request = sampleRequest(
                    cloudTarget = gateway.currentCloudTarget(),
                    reasoningEffort = RecordingTextReasoningEffort.LOW,
                ),
                onFirstOutput = { firstOutputCalls += 1 },
                onDelta = { deltas += it },
            )

            assertThat(firstOutputCalls).isEqualTo(1)
            assertThat(deltas.joinToString("")).doesNotContain("内部推理")
            assertThat(result.text).isEqualTo("## 会议纪要\n- 确认周四发布独立版")
            assertThat(result.modelId).isEqualTo("OpenAI · gpt-5.4")
            assertThat(result.transcriptRevision).isEqualTo(7L)

            // 验证协程取消立即中断阻塞中的 SSE 流
            val streamOpened = CountDownLatch(1)
            val sourceClosed = AtomicBoolean(false)
            val pipe = Pipe(8192)
            val hangingClient = OkHttpClient.Builder()
                .addInterceptor(Interceptor { chain ->
                    streamOpened.countDown()
                    val body = object : ResponseBody() {
                        override fun contentType() = "text/event-stream".toMediaType()
                        override fun contentLength() = -1L
                        override fun source(): BufferedSource = pipe.source.buffer()
                        override fun close() {
                            sourceClosed.set(true)
                            pipe.source.close()
                            pipe.sink.close()
                        }
                    }
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .header("Content-Type", "text/event-stream")
                        .body(body)
                        .build()
                })
                .build()

            val cancellableGateway = StandaloneRecordingTextProcessingGateway(
                byokStore = byokStore,
                localModelSelector = selector,
                httpClient = hangingClient,
            )
            val job = launch(Dispatchers.Default) {
                cancellableGateway.process(sampleRequest(cloudTarget = cancellableGateway.currentCloudTarget()))
            }
            assertThat(streamOpened.await(3, TimeUnit.SECONDS)).isTrue()
            job.cancelAndJoin()
            assertThat(job.isCancelled).isTrue()
        }
    }

    @Test
    fun `本地端侧推理强制禁用视觉投影器 mmproj 并剥离跨分片思考标签与检测空输出`() = runBlocking {
        val modelsDir = tempDir.resolve("local-models").toFile().apply { mkdirs() }
        val mainModelFile = writeMinimalGguf(modelsDir, "Gemma-4-E2B-it-Q4_K_M.gguf", totalBytes = 4096)
        // 故意在同目录放置同名配对 mmproj 文件，并在推荐元数据中携带 mmproj，验证独立版全链路零投影加载！
        writeMinimalGguf(modelsDir, "Gemma-4-E2B-it-mmproj-f16.gguf", totalBytes = 2048)

        val recWithProjector = sampleOrganizeRecommendation(
            fileName = mainModelFile.name,
            bytes = mainModelFile.length(),
            withProjector = true,
        )
        val chatOnlyRec = sampleOrganizeRecommendation(
            fileName = "Qwen3-8B-ChatOnly.gguf",
            bytes = 8192L,
            purposes = listOf(LocalModelPurpose.CHAT),
        )

        val selector = VoiceLocalModelSelector(
            storage = createVoiceLocalModelStorage(modelsDir),
            preferences = InMemoryKeyValueStore(),
            recommendationsProvider = { listOf(recWithProjector, chatOnlyRec) },
        )

        // 1. Selector 必须只保留 RECORDING_ORGANIZE 模型且彻底剥离 mmproj
        val filteredRecs = selector.recordingRecommendations()
        assertThat(filteredRecs).hasSize(1)
        assertThat(filteredRecs.single().mmproj).isNull()
        val installedTextModels = selector.installedTextModels()
        assertThat(installedTextModels).hasSize(1)
        assertThat(installedTextModels.single().fileName).isEqualTo(mainModelFile.name)
        assertThat(installedTextModels.single().hasVisionProjector).isFalse()
        assertThat(installedTextModels.single().mmprojPath).isNull()

        // 2. 注入 Spy InferenceBackend 验证 mmprojPath == null 且 loadProjector 永远不被调用
        val fakeBackend = SpyTextOnlyBackend(
            tokens = listOf(
                "<|channel>thought\n",
                "先梳理时间线与结论",
                "<channel|>",
                "1. 完成独立同步模块\n",
                "2. 通过双端回归测试",
            ),
        )
        val engine = LocalInferenceEngine(
            mainBackend = fakeBackend,
            embeddingBackend = SpyTextOnlyBackend(emptyList()),
            rerankBackend = SpyTextOnlyBackend(emptyList()),
        )
        // 预先恶意注入非空 projector 解析器，验证网关调用时会强制覆盖为 { null }
        engine.onDemandProjectorPathResolver = { "/should/never/load/mmproj.gguf" }

        val byokStore = VoiceByokStore(InMemoryVoiceKeyValuePort(), InMemoryVoiceSecretPort())
        val gateway = StandaloneRecordingTextProcessingGateway(
            byokStore = byokStore,
            localModelSelector = selector,
            localInferenceEngineProvider = { engine },
        )

        val emittedDeltas = mutableListOf<String>()
        var firstOutputCount = 0
        val result = gateway.processStreaming(
            request = sampleRequest(localModelName = mainModelFile.name),
            onFirstOutput = { firstOutputCount += 1 },
            onDelta = { emittedDeltas += it },
        )

        assertThat(fakeBackend.lastLoadConfig.get()?.mmprojPath).isNull()
        assertThat(fakeBackend.loadProjectorCallCount).isEqualTo(0)
        assertThat(engine.mainSlot.value.mmprojPath).isNull()
        assertThat(engine.mainSlot.value.supportsVision).isFalse()
        assertThat(fakeBackend.lastPrompt.get()).contains("<|turn>model")
        assertThat(firstOutputCount).isEqualTo(1)
        assertThat(emittedDeltas.joinToString("")).doesNotContain("先梳理时间线与结论")
        assertThat(result.text).isEqualTo("1. 完成独立同步模块\n2. 通过双端回归测试")
        assertThat(result.modelId).isEqualTo(mainModelFile.name)

        // 3. 若模型仅输出未闭合的 <think> 思考块而无可见正文，必须抛出 RecordingEmptyOutputException
        fakeBackend.tokens = listOf("<think>一直思考直到 token 耗尽也没有闭合")
        assertThrows<RecordingEmptyOutputException> {
            gateway.process(sampleRequest(localModelName = mainModelFile.name))
        }
        engine.release()
    }

    private fun sampleRequest(
        cloudTarget: RecordingCloudTarget? = null,
        localModelName: String? = null,
        reasoningEffort: RecordingTextReasoningEffort = RecordingTextReasoningEffort.NONE,
    ) = RecordingTextRequest(
        task = RecordingTextTask.MEETING_SUMMARY,
        sessionId = UUID.randomUUID().toString(),
        transcriptRevision = 7L,
        systemInstruction = "请将会议发言整理为结构化要点。",
        input = "发言人 1：周四发布 Infinity Voice 独立版。",
        maxTokens = 256,
        reasoningEffort = reasoningEffort,
        cloudTarget = cloudTarget,
        localModelName = localModelName,
    )

    private fun writeMinimalGguf(dir: File, name: String, totalBytes: Int): File {
        require(totalBytes >= 24)
        val file = File(dir, name)
        val bytes = ByteArray(totalBytes)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("GGUF".encodeToByteArray())
            putInt(3) // GGUF v3
            putLong(0L) // tensorCount
            putLong(0L) // kvCount
        }
        file.writeBytes(bytes)
        return file
    }

    private fun sampleOrganizeRecommendation(
        fileName: String,
        bytes: Long,
        purposes: List<LocalModelPurpose> = listOf(LocalModelPurpose.RECORDING_ORGANIZE, LocalModelPurpose.CHAT),
        withProjector: Boolean = false,
    ) = LocalModelRecommendation(
        id = fileName.substringBeforeLast('.').lowercase(),
        displayName = fileName.substringBeforeLast('.'),
        family = "gemma4",
        purposes = purposes,
        tier = LocalModelTier.LIGHT,
        minRamGb = 4,
        minEngineBuild = 1,
        quantization = "Q4_K_M",
        format = "GGUF",
        filename = fileName,
        revision = "r1",
        bytes = bytes,
        sha256 = "a".repeat(64),
        license = "Apache-2.0",
        url = "https://huggingface.co/example/model/resolve/main/$fileName",
        fallbackUrls = emptyList(),
        defaults = LocalModelDefaults(
            workload = ModelWorkload.GENERATIVE_TEXT,
            type = "llm",
            contextTokens = 8192,
            outputTokens = 512,
            capabilities = listOf("text"),
        ),
        mmproj = if (withProjector) {
            LocalModelProjectorSpec(
                filename = "Gemma-4-E2B-it-mmproj-f16.gguf",
                quantization = "F16",
                bytes = 2048L,
                sha256 = "b".repeat(64),
                url = "https://huggingface.co/example/model/resolve/main/Gemma-4-E2B-it-mmproj-f16.gguf",
                fallbackUrls = emptyList(),
            )
        } else {
            null
        },
    )
}

private class SpyTextOnlyBackend(
    @Volatile var tokens: List<String>,
) : InferenceBackend {
    override val backendType: BackendType = BackendType.LLAMA_CPU
    @Volatile
    override var isLoaded: Boolean = false
        private set
    @Volatile
    var loadProjectorCallCount: Int = 0
        private set
    val lastLoadConfig = AtomicReference<LoadConfig?>()
    val lastPrompt = AtomicReference<String?>()

    override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
        lastLoadConfig.set(config)
        isLoaded = true
        return Result.success(Unit)
    }

    override suspend fun loadProjector(path: String): Result<Boolean> {
        loadProjectorCallCount += 1
        return Result.failure(AssertionError("独立录音应用禁止加载任何 mmproj 视觉投影器：$path"))
    }

    override fun generate(prompt: String, config: GenerateConfig): Flow<String> = flow {
        lastPrompt.set(prompt)
        for (token in tokens) {
            emit(token)
        }
    }

    override suspend fun embed(text: String): Result<FloatArray> =
        Result.failure(UnsupportedOperationException("不支持向量化"))

    override fun release() {
        isLoaded = false
    }
}

internal class InMemoryKeyValueStore(
    override val name: String = "in_memory_test",
) : KeyValueStore {
    private val map = ConcurrentHashMap<String, Any>()
    private val changes = MutableSharedFlow<String?>(extraBufferCapacity = 32)

    override fun contains(key: String): Boolean = map.containsKey(key)
    override fun all(): Map<String, Any?> = map.toMap()
    override fun getString(key: String, defaultValue: String?): String? = map[key] as? String ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = map[key] as? Boolean ?: defaultValue
    override fun getInt(key: String, defaultValue: Int): Int = map[key] as? Int ?: defaultValue
    override fun getLong(key: String, defaultValue: Long): Long = map[key] as? Long ?: defaultValue
    override fun getFloat(key: String, defaultValue: Float): Float = map[key] as? Float ?: defaultValue
    override fun getStringSet(key: String, defaultValue: Set<String>?): Set<String>? {
        @Suppress("UNCHECKED_CAST")
        return (map[key] as? Set<String>)?.toSet() ?: defaultValue
    }

    override fun observeKeys(): Flow<String?> = changes

    override fun edit(): KeyValueEditor = object : KeyValueEditor {
        private var clearRequested = false
        private val pending = LinkedHashMap<String, Any?>()

        override fun putString(key: String, value: String?) = apply { pending[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
        override fun putInt(key: String, value: Int) = apply { pending[key] = value }
        override fun putLong(key: String, value: Long) = apply { pending[key] = value }
        override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
        override fun putStringSet(key: String, value: Set<String>?) = apply { pending[key] = value?.toSet() }
        override fun remove(key: String) = apply { pending[key] = null }
        override fun clear() = apply {
            clearRequested = true
            pending.clear()
        }

        override fun apply() {
            commit()
        }

        override fun commit(): Boolean {
            if (clearRequested) {
                map.clear()
                changes.tryEmit(null)
            }
            for ((k, v) in pending) {
                if (v == null) map.remove(k) else map[k] = v
                changes.tryEmit(k)
            }
            return true
        }
    }
}
