package com.promenar.infinity.data.rag

internal open class EmbeddingBatchException(
    message: String,
    val retryable: Boolean,
    val httpStatus: Int? = null,
    val retryAfterMillis: Long? = null,
) : IllegalStateException(message)

internal class EmbeddingTimeoutException : EmbeddingBatchException("向量请求超时，请检查服务响应时间", true)
