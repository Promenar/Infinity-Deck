package com.promenar.infinity.data.local.inference

data class StoredModel(
    val id: String,
    val fileName: String,
    val filePath: String,
    val sizeBytes: Long,
    val format: String,
    val addedAt: Long,
    val architecture: String = "",
    val quantization: String = "",
    val contextLength: Int = 0,
    val embeddingLength: Int = 0,
    val parameterCount: String = "",
    val modelName: String = "",
    val poolingType: Int? = null,
    val shardCount: Int = 1,
    val shardPaths: List<String> = listOf(filePath),
)
