package com.promenar.infinity.data.local.inference

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class LlamaCppBackend : InferenceBackend {

    private var ctx: LlamaContext? = null

    override val backendType: BackendType
        get() = when {
            ctx?.gpuAccelerated != true -> BackendType.LLAMA_CPU
            LocalHardwareProfile.current().isDesktop -> BackendType.LLAMA_METAL
            else -> BackendType.LLAMA_VULKAN
        }

    override val isLoaded: Boolean get() = ctx != null

    override val contextSize: Int get() = ctx?.contextSize ?: 0

    override val supportsVision: Boolean get() = ctx?.supportsVision == true

    override val mmprojPath: String? get() = ctx?.mmprojPath

    override suspend fun loadModel(path: String, config: LoadConfig): Result<Unit> {
        return withContext(LocalInferenceDispatcher.dispatcher) {
            try {
                val loadedCtx = LlamaContext.load(
                    modelPath = path,
                    contextSize = config.contextSize,
                    nThreads = config.threadCount,
                    useGpu = config.useGpu,
                    mmprojPath = config.mmprojPath,
                ) ?: throw IllegalStateException("Failed to load model: $path")

                ctx?.release()
                ctx = loadedCtx
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun loadProjector(path: String): Result<Boolean> = withContext(LocalInferenceDispatcher.dispatcher) {
        runCatching {
            val context = checkNotNull(ctx) { "主模型尚未加载" }
            context.loadProjector(path)
        }
    }

    override suspend fun unloadProjector(): Result<Unit> = withContext(LocalInferenceDispatcher.dispatcher) {
        runCatching {
            ctx?.unloadProjector()
            Unit
        }
    }

    override fun generate(prompt: String, config: GenerateConfig): Flow<String> =
        generate(prompt, config, emptyList())

    override fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> {
        val context = ctx ?: throw IllegalStateException("No model loaded")
        return context.generate(prompt, config, images)
    }

    override fun generateWithUsage(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: (LocalGenerationUsage) -> Unit,
    ): Flow<String> = checkNotNull(ctx) { "主模型尚未加载" }.generate(prompt, config, images, onUsage)

    override fun generateMeasured(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: ((LocalGenerationUsage) -> Unit)?,
        observer: LocalTokenObserver,
    ): Flow<String> = checkNotNull(ctx) { "No model loaded" }
        .generateMeasured(prompt, config, images, onUsage, observer)

    override suspend fun embed(text: String): Result<FloatArray> {
        val context = ctx ?: return Result.failure(IllegalStateException("No model loaded"))
        return withContext(LocalInferenceDispatcher.dispatcher) {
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
