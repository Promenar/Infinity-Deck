package com.promenar.infinity.data.local.inference

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

internal fun locateCoreLocalLlmNativeUiRoot(): File =
    generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
        .flatMap { sequenceOf(it, it.resolve("native-ui")) }
        .first { it.resolve("core-local-llm/src/native/llama/native-lib.cpp").isFile }

class LlamaContextMultimodalContractTest {
    private val nativeUiRoot = locateCoreLocalLlmNativeUiRoot()
    private val nativeSource = nativeUiRoot.resolve("core-local-llm/src/native/llama/native-lib.cpp").readText()
    private val kotlinSource = nativeUiRoot.resolve(
        "core-local-llm/src/jvmSharedMain/kotlin/com/promenar/infinity/data/local/inference/LlamaContext.kt",
    ).readText()

    @Test
    fun `单源 CMake 在引入 llama 源码前配置受 INFINITY_ENABLE_MTMD 门控的独立静态视觉库`() {
        val path = "core-local-llm/src/native/llama/CMakeLists.txt"
        val cmake = nativeUiRoot.resolve(path).readText()
        val firstSourceLoad = Regex("""FetchContent_MakeAvailable\(llama_cpp\)|add_subdirectory\(""")
            .find(cmake)?.range?.first ?: error("缺少源码加载入口 $path")
        val header = cmake.substring(0, firstSourceLoad)
        assertTrue(
            "$path 缺少 INFINITY_ENABLE_MTMD 默认 ON 选项",
            Regex("""option\(\s*INFINITY_ENABLE_MTMD\s+"[^"]*"\s+ON\s*\)""").containsMatchIn(header),
        )
        for (option in listOf("BUILD_SHARED_LIBS OFF", "LLAMA_BUILD_TOOLS OFF", "MTMD_VIDEO OFF")) {
            val pattern = option.replace(" ", "\\s+")
            assertTrue(
                "$path 缺少前置配置 $option",
                Regex("""set\(\s*$pattern\s+CACHE\s+BOOL[^)]*FORCE\)""").containsMatchIn(header),
            )
        }
        assertTrue(
            "$path 缺少 LLAMA_BUILD_MTMD 绑定 INFINITY_ENABLE_MTMD",
            Regex("""set\(\s*LLAMA_BUILD_MTMD\s+\$\{INFINITY_ENABLE_MTMD\}\s+CACHE\s+BOOL[^)]*FORCE\)""").containsMatchIn(header),
        )
        assertTrue(Regex("""target_compile_definitions\(infinity_llama\s+PRIVATE\s+INFINITY_ENABLE_MTMD=\$<BOOL:\$\{INFINITY_ENABLE_MTMD\}>\)""").containsMatchIn(cmake))
        assertTrue(Regex("""target_link_libraries\(infinity_llama\b[^)]*\$<\$<BOOL:\$\{INFINITY_ENABLE_MTMD\}>:mtmd>""").containsMatchIn(cmake))
        assertTrue(Regex("""target_include_directories\(infinity_llama\s+PRIVATE[^)]*/tools/mtmd""").containsMatchIn(cmake))
    }

    @Test
    fun `多模态 JNI 声明与实例符号及 MTMD 编译开关保护匹配`() {
        val signatures = mapOf(
            "nativeLoadProjector" to ("jboolean" to "(ptr: Long, mmprojPath: ByteArray, useGpu: Boolean): Boolean"),
            "nativeUnloadProjector" to ("void" to "(ptr: Long)"),
            "nativeSupportsVision" to ("jboolean" to "(ptr: Long): Boolean"),
            "nativeIngestMultimodalPrompt" to (
                "jint" to "(ptr: Long, promptText: ByteArray, imageBuffers: Array<ByteArray>, addBos: Boolean): Int"
                ),
        )
        assertTrue(nativeSource.contains("#if INFINITY_ENABLE_MTMD"))
        for ((method, signature) in signatures) {
            val (returnType, kotlinSignature) = signature
            val symbol = "Java_com_promenar_infinity_data_local_inference_LlamaContext_$method"
            assertTrue(
                Regex("""JNIEXPORT\s+$returnType\s+JNICALL\s+$symbol\s*\(\s*JNIEnv\s*\*[^,]*,\s*jobject\b""")
                    .containsMatchIn(nativeSource),
            )
            assertTrue(kotlinSource.contains("private external fun $method$kotlinSignature"))
            assertTrue(!Regex("""@JvmStatic\s+private external fun $method\(""").containsMatchIn(kotlinSource))
            assertTrue(!nativeSource.contains("LlamaContext_00024Companion_$method"))
        }
    }

    @Test
    fun `投影器先于主模型释放且非因果视觉编码受 ubatch 约束`() {
        val free = nativeSource.substringAfter("LlamaContext_nativeFree(")
        val projectorFree = free.indexOf("mtmd_free(session->mtmd)")
        val contextFree = free.indexOf("llama_free(session->ctx)")
        val modelFree = free.indexOf("llama_model_free(session->model)")
        assertTrue(projectorFree >= 0 && contextFree > projectorFree && modelFree > contextFree)

        val load = nativeSource.substringAfter("LlamaContext_nativeLoadProjector(")
            .substringBefore("LlamaContext_nativeUnloadProjector(")
        assertTrue(load.contains("llama_n_ubatch(session->ctx)"))
        assertTrue(load.contains("mtmd_get_memory_usage(path.c_str(), mparams)"))
        assertTrue(load.contains("mem.use_non_causal && mem.image_max_tokens > n_ubatch"))
        assertTrue(load.contains("mparams.image_max_tokens = n_ubatch"))
        assertTrue(load.contains("mparams.image_min_tokens > n_ubatch"))
        assertTrue(load.contains("mparams.image_min_tokens = n_ubatch"))
        assertTrue(
            Regex("""ctx_params\.n_batch\s*=\s*std::min<uint32_t>\([^;]*2048u\)""")
                .containsMatchIn(nativeSource),
        )
        assertTrue(Regex("""ctx_params\.n_ubatch\s*=\s*ctx_params\.n_batch""").containsMatchIn(nativeSource))
    }

    @Test
    fun `图文评估使用 RAII 且生成按实际多模态位置续写`() {
        val ingest = nativeSource.substringAfter("LlamaContext_nativeIngestMultimodalPrompt(")
            .substringBefore("LlamaContext_nativeSample(")
        assertTrue(ingest.contains("mtmd::bitmap_ptr"))
        assertTrue(ingest.contains("mtmd::input_chunks_ptr"))
        assertTrue(ingest.contains("DeleteLocalRef"))
        assertTrue(ingest.contains("mtmd_tokenize("))
        assertTrue(ingest.contains("mtmd_helper_get_n_tokens("))
        assertTrue(ingest.contains("total_tokens >= llama_n_ctx(session->ctx)"))
        assertTrue(ingest.contains("mtmd_helper_eval_chunk_single("))
        assertTrue(ingest.contains("session->n_past = new_n_past"))

        val decode = nativeSource.substringAfter("LlamaContext_nativeDecode(")
            .substringBefore("LlamaContext_nativeEmbed(")
        assertTrue(decode.contains("pos_val = session->n_past"))
        assertTrue(decode.contains("batch.pos = &pos_val"))
        assertTrue(decode.contains("session->n_past++"))
        assertTrue(decode.contains("if (!session->has_multimodal_prefix)"))
        assertTrue(kotlinSource.contains("images: List<ByteArray> = emptyList()"))
        assertTrue(kotlinSource.contains("contextSize - promptTokens"))
    }

    @Test
    fun `图文缓存不会进入纯文本前缀复用且清除操作重置位置`() {
        val textIngest = nativeSource.substringAfter("LlamaContext_nativeIngestPrompt(")
            .substringBefore("LlamaContext_nativeIngestMultimodalPrompt(")
        val resetPrefix = textIngest.substringAfter("if (session->has_multimodal_prefix) {")
            .substringBefore("}")
        assertTrue(resetPrefix.contains("llama_memory_clear(mem, true)"))
        assertTrue(resetPrefix.contains("session->active_tokens.clear()"))
        assertTrue(resetPrefix.contains("session->n_past = 0"))
        assertTrue(resetPrefix.contains("session->has_multimodal_prefix = false"))
        assertTrue(textIngest.contains("session->n_past = static_cast<llama_pos>(session->active_tokens.size())"))

        for ((method, nextMethod) in listOf("nativeEmbed" to "nativeIsEndToken", "nativeClear" to "nativeFree")) {
            val source = nativeSource.substringAfter("LlamaContext_$method(")
                .substringBefore("LlamaContext_$nextMethod(")
            assertTrue(source.contains("session->n_past = 0"))
            assertTrue(source.contains("session->has_multimodal_prefix = false"))
        }
    }
}
