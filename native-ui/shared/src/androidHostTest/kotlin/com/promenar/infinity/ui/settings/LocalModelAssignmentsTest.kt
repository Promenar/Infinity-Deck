package com.promenar.infinity.ui.settings

import com.promenar.infinity.data.local.inference.LocalModelOverride
import com.promenar.infinity.data.local.inference.SlotType
import com.promenar.infinity.data.local.inference.StoredModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class LocalModelAssignmentsTest {
    @Test
    fun `按文件元数据提供可分配的用途`() {
        val model = StoredModel("example", "model.gguf", "/models/model.gguf", 0, "GGUF", 0)
        for ((pooling, slot) in mapOf(null to SlotType.MAIN, 0 to SlotType.MAIN, -1 to SlotType.MAIN,
            1 to SlotType.EMBEDDING, 2 to SlotType.EMBEDDING, 3 to SlotType.EMBEDDING, 4 to SlotType.RERANK)) {
            assertEquals(listOf(slot), SlotType.entries.filter { model.copy(poolingType = pooling).supportsAssignment(it) })
        }
        assertEquals(emptyList<SlotType>(), SlotType.entries.filter { model.copy(format = "Unknown").supportsAssignment(it) })
    }

    @Test
    fun `缺少池化信息时从文件名或模型名识别重排模型`() {
        val model = StoredModel("example", "model.gguf", "/models/model.gguf", 0, "GGUF", 0)
        for (named in listOf(model.copy(fileName = "RERANKER.gguf"), model.copy(modelName = "BGE-Rerank"))) {
            assertEquals(listOf(SlotType.RERANK), SlotType.entries.filter { named.supportsAssignment(it) })
            assertEquals(listOf(SlotType.EMBEDDING), SlotType.entries.filter {
                named.copy(poolingType = 2).supportsAssignment(it)
            })
            assertEquals(listOf(SlotType.MAIN), SlotType.entries.filter {
                named.copy(poolingType = 0).supportsAssignment(it)
            })
        }
    }

    @Test
    fun `用户类型覆写优先于池化信息与名称推断且保持格式限制`() {
        val model = StoredModel("example", "rerank.gguf", "/models/rerank.gguf", 0, "GGUF", 0, poolingType = 4)
        for ((type, slot) in mapOf(
            "chat" to SlotType.MAIN,
            "reasoning" to SlotType.MAIN,
            "embedding" to SlotType.EMBEDDING,
            "rerank" to SlotType.RERANK,
        )) {
            val override = LocalModelOverride(model.fileName, type = type)
            assertEquals(listOf(slot), SlotType.entries.filter { model.supportsAssignment(it, override) })
            assertEquals(emptyList<SlotType>(), SlotType.entries.filter {
                model.copy(format = "Unknown").supportsAssignment(it, override)
            })
        }
        val noPooling = model.copy(poolingType = null)
        val chat = LocalModelOverride(model.fileName, type = "chat")
        assertEquals(listOf(SlotType.MAIN), SlotType.entries.filter { noPooling.supportsAssignment(it, chat) })
        val invalid = LocalModelOverride(model.fileName, type = "invalid")
        assertEquals(listOf(SlotType.RERANK), SlotType.entries.filter { model.supportsAssignment(it, invalid) })
    }
}
