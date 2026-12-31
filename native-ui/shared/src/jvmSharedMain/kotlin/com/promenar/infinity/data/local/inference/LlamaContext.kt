package com.promenar.infinity.data.local.inference

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext

class LlamaContext private constructor(
    nativePtr: Long,
    val modelPath: String,
    val contextSize: Int,
    val gpuAccelerated: Boolean,
) {
    private val handle = AtomicLong(nativePtr)
    // 热挂卸载、推理及释放共享同一原生会话，避免 JNI 调用期间释放指针。
    private val nativeLock = Any()
    private val nativePtr get() = handle.get().also { check(it != 0L) }

    @Volatile
    var mmprojPath: String? = null
        private set

    val supportsVision: Boolean
        get() = synchronized(nativeLock) {
            val ptr = handle.get()
            ptr != 0L && nativeSupportsVision(ptr)
        }

    companion object {
        init {
            LocalNativeLibraryLoader.load()
        }

        fun supportsGpuOffload(): Boolean = runCatching { nativeSupportsGpuOffload() }.getOrDefault(false)

        suspend fun load(
            modelPath: String,
            contextSize: Int = LocalHardwareProfile.current().defaultContextSize,
            nThreads: Int = LocalHardwareProfile.current().recommendedThreads,
            useGpu: Boolean = false,
            mmprojPath: String? = null,
        ): LlamaContext? = withContext(LocalInferenceDispatcher.dispatcher) {
            val effectiveGpu = useGpu && supportsGpuOffload()
            val ptr = nativeLoadModel(modelPath.encodeToByteArray(), contextSize, nThreads, effectiveGpu)
            if (ptr == 0L) null
            else {
                val actualContext = nativeGetContextSize(ptr).takeIf { it > 0 } ?: contextSize
                val context = LlamaContext(ptr, modelPath, actualContext, effectiveGpu)
                try {
                    if (!mmprojPath.isNullOrBlank()) {
                        context.loadProjector(mmprojPath)
                    }
                    context
                } catch (e: CancellationException) {
                    context.release()
                    throw e
                }
            }
        }

        private external fun nativeLoadModel(
            modelPath: ByteArray, nCtx: Int, nThreads: Int, useGpu: Boolean,
        ): Long

        @JvmStatic
        private external fun nativeGetContextSize(ptr: Long): Int

        private external fun nativeSupportsGpuOffload(): Boolean
    }

    suspend fun loadProjector(path: String): Boolean = withContext(LocalInferenceDispatcher.dispatcher) {
        synchronized(nativeLock) {
            mmprojPath = null
            val loaded = nativeLoadProjector(nativePtr, path.encodeToByteArray(), gpuAccelerated)
            if (loaded) mmprojPath = path
            loaded
        }
    }

    suspend fun unloadProjector() = withContext(LocalInferenceDispatcher.dispatcher) {
        synchronized(nativeLock) {
            val ptr = handle.get()
            if (ptr != 0L) nativeUnloadProjector(ptr)
            mmprojPath = null
        }
    }

    suspend fun tokenize(text: String, addBos: Boolean = true): IntArray =
        withContext(LocalInferenceDispatcher.dispatcher) {
            synchronized(nativeLock) { nativeTokenize(nativePtr, text.encodeToByteArray(), addBos) }
        }

    suspend fun detokenize(tokens: IntArray): String =
        withContext(LocalInferenceDispatcher.dispatcher) {
            synchronized(nativeLock) { nativeDetokenize(nativePtr, tokens).decodeToString() }
        }

    suspend fun ingestPrompt(tokens: IntArray, reserve: Int = 1) {
        withContext(LocalInferenceDispatcher.dispatcher) {
            synchronized(nativeLock) {
                if (!nativeIngestPrompt(nativePtr, tokens, reserve)) throw LocalPromptException(promptResultLocked(), 0)
            }
        }
    }

    private fun promptResultLocked(): LocalPromptResult {
        val values = nativeGetPromptResult(nativePtr)
        return LocalPromptResult(
            NativePromptStatus.entries.getOrElse(values[0].toInt()) { NativePromptStatus.EVAL_ERROR },
            values[1], values[2], values[3], values[4],
        )
    }

    fun lastPromptResult(): LocalPromptResult = synchronized(nativeLock) { promptResultLocked() }


    suspend fun sample(): Int = withContext(LocalInferenceDispatcher.dispatcher) {
        synchronized(nativeLock) { nativeSample(nativePtr) }
    }

    suspend fun decode(token: Int): Int = withContext(LocalInferenceDispatcher.dispatcher) {
        synchronized(nativeLock) { nativeDecode(nativePtr, token) }
    }

    suspend fun embed(text: String): FloatArray = withContext(LocalInferenceDispatcher.dispatcher) {
        synchronized(nativeLock) { nativeEmbed(nativePtr, text.encodeToByteArray()) }
    }

    fun clear() {
        synchronized(nativeLock) { nativeClear(nativePtr) }
    }

    fun release() {
        synchronized(nativeLock) {
            val pointer = handle.getAndSet(0L)
            if (pointer != 0L) nativeFree(pointer)
            mmprojPath = null
        }
    }

    protected fun finalize() {
        release()
    }

    // 图文提示词中的 <__media__> 标记须与图片数量及顺序对应。
    fun generate(
        prompt: String,
        config: GenerateConfig = GenerateConfig(),
        images: List<ByteArray> = emptyList(),
        onUsage: ((LocalGenerationUsage) -> Unit)? = null,
    ): Flow<String> = generateMeasured(prompt, config, images, onUsage, null)

    internal fun generateMeasured(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: ((LocalGenerationUsage) -> Unit)?,
        observer: LocalTokenObserver?,
    ): Flow<String> = flow {
        // Gemma 4 模板已写入 BOS，分词时直接使用模板中的标记。
        val addBos = !prompt.startsWith("<bos><|turn>")
        val reserve = config.maxTokens.coerceAtLeast(1)
        val promptTokens = if (images.isEmpty()) {
            val tokens = tokenize(prompt, addBos = addBos)
            ingestPrompt(tokens, reserve)
            tokens.size
        } else {
            withContext(LocalInferenceDispatcher.dispatcher) {
                synchronized(nativeLock) {
                    val count = nativeIngestMultimodalPrompt(
                        nativePtr, prompt.encodeToByteArray(), images.toTypedArray(), addBos = addBos, reserve = reserve,
                    )
                    if (count <= 0) throw LocalPromptException(promptResultLocked(), images.size)
                    count
                }
            }
        }

        observer?.update(promptTokens, 0)
        val imageTokens = lastPromptResult().imageTokens.toInt()
        val utf8 = Utf8TokenBuffer()
        var currentToken = sample()
        val limit = minOf(config.maxTokens, contextSize - promptTokens)
        check(limit > 0 && currentToken >= 0) { "本地模型上下文不足或采样失败" }
        var completionTokens = 0
        repeat(limit) { index ->
            completionTokens++
            observer?.update(promptTokens, completionTokens)
            if (synchronized(nativeLock) { nativeIsEndToken(nativePtr, currentToken) }) {
                utf8.finish().takeIf(String::isNotEmpty)?.let { emit(it) }
                onUsage?.invoke(LocalGenerationUsage(promptTokens, completionTokens, imageTokens, images.size))
                return@flow
            }
            val bytes = withContext(LocalInferenceDispatcher.dispatcher) {
                synchronized(nativeLock) { nativeDetokenize(nativePtr, intArrayOf(currentToken)) }
            }
            utf8.append(bytes).takeIf(String::isNotEmpty)?.let { emit(it) }
            if (index + 1 < limit) {
                currentToken = decode(currentToken)
                check(currentToken >= 0) { "本地模型生成中断" }
            }
        }
        utf8.finish().takeIf(String::isNotEmpty)?.let { emit(it) }
        onUsage?.invoke(LocalGenerationUsage(promptTokens, completionTokens, imageTokens, images.size))
    }

    private external fun nativeTokenize(ptr: Long, text: ByteArray, addBos: Boolean): IntArray
    private external fun nativeDetokenize(ptr: Long, tokens: IntArray): ByteArray
    private external fun nativeIngestPrompt(ptr: Long, tokens: IntArray, reserve: Int): Boolean
    private external fun nativeGetPromptResult(ptr: Long): LongArray
    private external fun nativeLoadProjector(ptr: Long, mmprojPath: ByteArray, useGpu: Boolean): Boolean
    private external fun nativeUnloadProjector(ptr: Long)
    private external fun nativeSupportsVision(ptr: Long): Boolean
    private external fun nativeIngestMultimodalPrompt(ptr: Long, promptText: ByteArray, imageBuffers: Array<ByteArray>, addBos: Boolean, reserve: Int): Int
    private external fun nativeSample(ptr: Long): Int
    private external fun nativeDecode(ptr: Long, token: Int): Int
    private external fun nativeEmbed(ptr: Long, text: ByteArray): FloatArray
    private external fun nativeIsEndToken(ptr: Long, token: Int): Boolean
    private external fun nativeClear(ptr: Long)
    private external fun nativeFree(ptr: Long)
}
