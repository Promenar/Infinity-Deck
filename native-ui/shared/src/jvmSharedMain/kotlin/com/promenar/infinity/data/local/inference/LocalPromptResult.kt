package com.promenar.infinity.data.local.inference

/** 与原生 PromptStatus 的数值协议一致。 */
enum class NativePromptStatus {
    OK, CONTEXT_OVERFLOW, IMAGE_DECODE_ERROR, TOKENIZE_ERROR, EVAL_ERROR, PROJECTOR_UNAVAILABLE
}

data class LocalPromptResult(
    val status: NativePromptStatus,
    val promptTokens: Long,
    val requiredTokens: Long,
    val contextSize: Long,
    val imageTokens: Long = 0,
)

class LocalPromptException(val result: LocalPromptResult, val imageCount: Int) : IllegalStateException(
    "本地提示词摄入失败：${result.status}，需要 ${result.requiredTokens} token，上下文 ${result.contextSize}，图片 $imageCount 张"
)

data class LocalGenerationUsage(
    val promptTokens: Int, val completionTokens: Int, val imageTokens: Int = 0, val imageCount: Int = 0,
)

internal const val DEFAULT_LOCAL_OUTPUT_TOKENS = 1536
