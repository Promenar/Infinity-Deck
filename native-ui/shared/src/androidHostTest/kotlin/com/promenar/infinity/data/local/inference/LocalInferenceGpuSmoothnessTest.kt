package com.promenar.infinity.data.local.inference

import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalInferenceGpuSmoothnessTest {
    private val nativeUiRoot = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .flatMap { sequenceOf(it, it.resolve("native-ui")) }
        .first { it.resolve("app/src/main/cpp/native-lib.cpp").isFile }
    private val nativeSource = nativeUiRoot.resolve("app/src/main/cpp/native-lib.cpp").readText()
    private val kotlinRoot = nativeUiRoot.resolve(
        "shared/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference",
    )

    @Test
    fun `专用推理线程为低优先级守护线程`() = runBlocking {
        withContext(LocalInferenceDispatcher.dispatcher) {
            val thread = Thread.currentThread()
            assertTrue(thread.isDaemon)
            assertTrue(thread.name.startsWith("infinity-local-inference-"))
            assertTrue(thread.priority < Thread.NORM_PRIORITY)
        }
    }

    @Test
    fun `纯文本 GPU 分块让出执行时间且 CPU 保留完整批次`() {
        val ingest = nativeFunction("nativeIngestPrompt")
        assertTrue(nativeSource.contains("constexpr uint32_t kGpuPrefillChunkTokens = 256u;"))
        assertTrue(nativeSource.contains("constexpr auto kGpuChunkYield = std::chrono::milliseconds(2);"))
        assertTrue(ingest.contains("session->use_gpu ? std::min<uint32_t>(n_batch, kGpuPrefillChunkTokens) : n_batch"))
        assertTrue(ingest.contains("i += static_cast<jsize>(chunk_tokens)"))
        assertTrue(ingest.contains("std::min(static_cast<jsize>(chunk_tokens), len - i)"))
        assertTrue(Regex("""if \(session->use_gpu && i \+ batch_size < len\) \{ llama_synchronize\(session->ctx\); std::this_thread::sleep_for\(kGpuChunkYield\); \}""")
            .containsMatchIn(ingest))
    }

    @Test
    fun `图文逐块评估仅限制 GPU 文本批次并保留视觉位置与末块输出`() {
        val ingest = nativeFunction("nativeIngestMultimodalPrompt")
        val context = nativeSource.replace(Regex("""\s+"""), " ")
        assertTrue(Regex("""ctx_params\.n_batch\s*=\s*std::min<uint32_t>\(n_ctx, 2048u\);""")
            .containsMatchIn(context))
        assertTrue(Regex("""ctx_params\.n_ubatch\s*=\s*ctx_params\.n_batch;""").containsMatchIn(context))
        assertTrue(ingest.contains("n_chunks = mtmd_input_chunks_size(chunks.get())"))
        assertTrue(ingest.contains("for (size_t i = 0; i < n_chunks; ++i)"))
        assertTrue(ingest.contains("mtmd_input_chunks_get(chunks.get(), i)"))
        assertTrue(ingest.contains("session->use_gpu && mtmd_input_chunk_get_type(chunk) == MTMD_INPUT_CHUNK_TYPE_TEXT"))
        assertTrue(ingest.contains("std::min<int32_t>(n_batch, static_cast<int32_t>(kGpuPrefillChunkTokens)) : n_batch"))
        assertTrue(ingest.contains("n_batch = static_cast<int32_t>(llama_n_batch(session->ctx))"))
        assertTrue(ingest.contains("logits_last = (i == n_chunks - 1)"))
        assertTrue(ingest.contains("mtmd_helper_eval_chunk_single( session->mtmd, session->ctx, chunk, new_n_past, 0, chunk_batch, logits_last, &new_n_past)"))
        assertTrue(ingest.contains("if (session->use_gpu && i + 1 < n_chunks) { llama_synchronize(session->ctx); std::this_thread::sleep_for(kGpuChunkYield);"))
        assertTrue(ingest.contains("session->n_past = new_n_past"))
    }

    @Test
    fun `GPU 加载预热失败仍清除缓存并完成模型加载`() {
        val load = nativeFunction("nativeLoadModel")
        val warmup = load.substringAfter("if (session->use_gpu && llama_vocab_n_tokens(session->vocab) > 0) {", "")
        val decode = warmup.indexOf("llama_decode(session->ctx, warmup_batch)")
        val clear = warmup.indexOf("llama_memory_clear(llama_get_memory(session->ctx), true)")
        val resetPosition = warmup.indexOf("session->n_past = 0")
        val resetTokens = warmup.indexOf("session->active_tokens.clear()")
        val failureLog = warmup.indexOf("if (warmup_res != 0)")
        assertTrue(warmup.contains("llama_vocab_bos(session->vocab)"))
        assertTrue(warmup.contains("warmup_token = bos >= 0 ? bos : 0"))
        assertTrue(warmup.contains("llama_batch_get_one(&warmup_token, 1)"))
        assertTrue(decode >= 0 && clear > decode && resetPosition > clear && resetTokens > clear)
        assertTrue(failureLog > resetPosition && failureLog > resetTokens)
        assertTrue(!warmup.contains("return 0;"))
        assertTrue(warmup.contains("return reinterpret_cast<jlong>(session);"))
    }

    @Test
    fun `引擎保留可注入调度器且 JNI 挂起调用统一进入专用线程池`() {
        val engine = kotlinRoot.resolve("LocalInferenceEngine.kt").readText()
        assertTrue(engine.contains("ioDispatcher: CoroutineDispatcher = LocalInferenceDispatcher.dispatcher"))
        assertTrue(engine.contains("withContext(ioDispatcher)"))
        assertTrue(engine.contains("flowOn(ioDispatcher)"))

        for ((file, callCount) in listOf("LlamaContext.kt" to 11, "LlamaCppBackend.kt" to 4)) {
            val source = kotlinRoot.resolve(file).readText()
            val dispatchers = Regex("""withContext\(([^)]+)\)""").findAll(source)
                .map { it.groupValues[1] }.toList()
            assertEquals(file, List(callCount) { "LocalInferenceDispatcher.dispatcher" }, dispatchers)
        }
    }

    private fun nativeFunction(name: String): String = nativeSource
        .substringAfter("_${name}(", "")
        .substringBefore("extern \"C\"")
        .replace(Regex("""\s+"""), " ")
}
