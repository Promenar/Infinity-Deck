package com.promenar.infinity.data.rag

import kotlinx.serialization.Serializable

@Serializable
data class KgTokenUsage(
    val inputTokens: Long = 0,
    val outputTokens: Long = 0,
    val estimated: Boolean = false,
) {
    operator fun plus(other: KgTokenUsage) = KgTokenUsage(
        inputTokens + other.inputTokens, outputTokens + other.outputTokens, estimated || other.estimated,
    )
}

@Serializable
enum class KgExtractionStopReason { CALLS, OUTPUT_TOKENS, DURATION, CONFIRMATION_REQUIRED }

/** processedChunks 与 totalChunks 分别表示已完成及全部图谱窗口数。 */
@Serializable
data class KgExtractionProgress(
    val processedChunks: Int,
    val totalChunks: Int,
    val reason: KgExtractionStopReason? = null,
    val calls: Int = 0,
    val elapsedMs: Long = 0,
) {
    val isPartial: Boolean get() = reason != null || processedChunks < totalChunks
    val description: String get() = "已处理 $processedChunks / $totalChunks 分块"
}
