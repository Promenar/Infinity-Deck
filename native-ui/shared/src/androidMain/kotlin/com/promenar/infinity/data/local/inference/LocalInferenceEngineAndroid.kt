package com.promenar.infinity.data.local.inference

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class LlamaCppBackend : InferenceBackend {

    private var ctx: LlamaContext? = null

    override val backendType: BackendType
        get() = if (ctx?.gpuAccelerated == true) BackendType.LLAMA_VULKAN else BackendType.LLAMA_CPU

    override val isLoaded: Boolean get() = ctx != null

    override val contextSize: Int get() = ctx?.contextSize ?: 0

    override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val loadedCtx = LlamaContext.load(
                    modelPath = path,
                    contextSize = config.contextSize,
                    nThreads = config.threadCount,
                    useGpu = config.useGpu
                ) ?: throw IllegalStateException("Failed to load model: $path")

                ctx?.release()
                ctx = loadedCtx
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun generate(prompt: String, config: GenerateConfig): Flow<String> {
        val context = ctx ?: throw IllegalStateException("No model loaded")
        return context.generate(prompt, config)
    }

    override suspend fun embed(text: String): Result<FloatArray> {
        val context = ctx ?: return Result.failure(IllegalStateException("No model loaded"))
        return withContext(Dispatchers.IO) {
            try {
                Result.success(context.embed(text))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override fun release() {
        ctx?.release()
        ctx = null
    }
}

private fun resolveDefaultMainContextSize(appContext: Context): Int = try {
    com.promenar.infinity.recording.RecordingHardwareAdvisor.recommendedLocalContextSize(appContext)
} catch (_: Throwable) {
    8192
}

fun LocalInferenceEngine(appContext: Context): LocalInferenceEngine = LocalInferenceEngine(
    LlamaCppBackend(),
    LlamaCppBackend(),
    LlamaCppBackend(),
    defaultMainContextSize = resolveDefaultMainContextSize(appContext),
)
