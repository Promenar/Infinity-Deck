package com.promenar.infinity.data.rag

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable
data class GeneratedImage(
    val url: String? = null,
    val b64Json: String? = null,
    val revisedPrompt: String? = null
)

/**
 * 图像生成结果。
 */
@Serializable
data class ImageGenResult(
    val images: List<GeneratedImage>,
    val created: Long? = null,
    val size: String? = null,
    val quality: String? = null,
    val background: String? = null,
    val outputFormat: String? = null,
    val usage: ImageGenUsage? = null,
)

data class ImageGenInput(val bytes: ByteArray, val mimeType: String, val fileName: String)

@Serializable
data class ImageGenUsage(
    @SerialName("input_tokens") val inputTokens: Long? = null,
    @SerialName("output_tokens") val outputTokens: Long? = null,
    @SerialName("total_tokens") val totalTokens: Long? = null,
    @SerialName("input_tokens_details") val inputTokensDetails: JsonObject? = null,
    @SerialName("output_tokens_details") val outputTokensDetails: JsonObject? = null,
)
