package com.promenar.infinity.data.rag

/** 可核验时固定索引路由；旧适配器无法提供身份时保留原行为且不记录来源。 */
internal suspend fun EmbeddingClient.embedDocumentsForIndex(texts: List<String>): Pair<EmbeddingResult, String?> {
    val client = runCatching { frozenForIndex() }.getOrNull() ?: return embedDocuments(texts) to null
    val key = runCatching { client.vectorSpaceKey() }.getOrNull() ?: return client.embedDocuments(texts) to null
    val generation = client.localModelGeneration()
    val result = client.embedDocuments(texts)
    check(vectorSpaceKey() == key && localModelGeneration() == generation) { "向量模型在索引期间发生变化" }
    return result to key
}
