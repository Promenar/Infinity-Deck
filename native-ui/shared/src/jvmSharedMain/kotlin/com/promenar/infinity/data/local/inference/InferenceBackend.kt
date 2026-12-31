package com.promenar.infinity.data.local.inference

import kotlinx.coroutines.flow.Flow

interface InferenceBackend {

    val backendType: BackendType

    val isLoaded: Boolean

    val contextSize: Int get() = 0

    val supportsVision: Boolean get() = false

    val mmprojPath: String? get() = null

    suspend fun loadProjector(path: String): Result<Boolean> = Result.success(false)

    suspend fun unloadProjector(): Result<Unit> = Result.success(Unit)

    suspend fun loadModel(path: String, config: LoadConfig): Result<Unit>

    fun generate(prompt: String, config: GenerateConfig): Flow<String>

    fun generate(prompt: String, config: GenerateConfig, images: List<ByteArray>): Flow<String> =
        generate(prompt, config)

    fun generateWithUsage(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: (LocalGenerationUsage) -> Unit,
    ): Flow<String> = if (images.isEmpty()) generate(prompt, config) else generate(prompt, config, images)

    /** 不支持增量计数的后端保留原始流和用量回执。 */
    fun generateMeasured(
        prompt: String,
        config: GenerateConfig,
        images: List<ByteArray>,
        onUsage: ((LocalGenerationUsage) -> Unit)?,
        observer: LocalTokenObserver,
    ): Flow<String> = when {
        onUsage != null -> generateWithUsage(prompt, config, images, onUsage)
        images.isEmpty() -> generate(prompt, config)
        else -> generate(prompt, config, images)
    }

    suspend fun embed(text: String): Result<FloatArray>

    fun release()
}

enum class BackendType(val displayName: String) {
    LLAMA_CPU("llama.cpp CPU"),
    LLAMA_METAL("llama.cpp Metal"),
    LLAMA_VULKAN("llama.cpp Vulkan"),
    LLAMA_HEXAGON("llama.cpp Hexagon NPU"),
    EXECUTORCH_QNN("ExecuTorch QNN NPU")
}

data class LoadConfig(
    val contextSize: Int = 2048,
    val threadCount: Int = recommendedInferenceThreadCount(),
    val useGpu: Boolean = false,
    val mmprojPath: String? = null,
)

data class GenerateConfig(
    val maxTokens: Int = 256,
    val temperature: Float = 0.0f,
    val topP: Float = 1.0f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.0f,
    val frequencyPenalty: Float = 0.0f,
    val presencePenalty: Float = 0.0f
)

internal fun recommendedInferenceThreadCount(): Int {
    val cores = Runtime.getRuntime().availableProcessors()
    return when {
        cores >= 8 -> 6
        cores >= 6 -> 4
        else -> 2
    }
}
