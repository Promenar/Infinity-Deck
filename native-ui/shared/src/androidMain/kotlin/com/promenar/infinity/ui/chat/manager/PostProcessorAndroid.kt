package com.promenar.infinity.ui.chat.manager

import com.promenar.infinity.data.model.BillingUsage
import com.promenar.infinity.data.model.RagUsage
import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.model.SessionStats
import com.promenar.infinity.data.model.TokenMetric
import com.promenar.infinity.data.model.TokenUsage
import com.promenar.infinity.data.rag.EmbeddingClient
import com.promenar.infinity.data.rag.RecursiveCharacterTextSplitter
import com.promenar.infinity.data.rag.VectorStore
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.ui.chat.ChatStore
import com.promenar.infinity.utils.InfinityLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

fun PostProcessor(
    store: ChatStore,
    sessionManager: SessionManager,
    messageManager: MessageManager,
    embeddingClient: EmbeddingClient?,
    vectorStore: VectorStore? = null,
    textSplitter: RecursiveCharacterTextSplitter? = null,
    titleScope: CoroutineScope? = null,
): PostProcessor {
    val archival = AndroidMessageArchival(messageManager, embeddingClient, vectorStore, textSplitter)
    return PostProcessor(store, sessionManager, messageManager, archive = archival::archive, titleScope = titleScope)
}

private class AndroidMessageArchival(
    private val messageManager: MessageManager,
    private val embeddingClient: EmbeddingClient?,
    private val vectorStore: VectorStore?,
    private val textSplitter: RecursiveCharacterTextSplitter?,
) {
    private val TAG = "PostProcessor"

    suspend fun archive(
        sessionId: String,
        messages: List<com.promenar.infinity.data.model.Message>,
        modelId: String,
        onProgress: ((Float, String) -> Unit)?
    ) = com.promenar.infinity.data.rag.ConversationMemoryWriteCoordinator.withDirectWriter(sessionId) {
        archiveMessagesToRagCoordinated(sessionId, messages, modelId, onProgress)
    }

    private suspend fun archiveMessagesToRagCoordinated(
        sessionId: String,
        messages: List<com.promenar.infinity.data.model.Message>,
        modelId: String,
        onProgress: ((Float, String) -> Unit)?
    ) {
        if (messages.isEmpty()) return

        val msgIds = messages.map { it.id }
        messageManager.setVectorizationStatus(sessionId, msgIds, "processing")
        onProgress?.invoke(0.1f, "Preparing ${messages.size} messages")

        val client = embeddingClient
        val store = vectorStore
        val splitter = textSplitter

        if (client == null || store == null || splitter == null) {
            val missing = listOfNotNull(
                if (client == null) "EmbeddingClient" else null,
                if (store == null) "VectorStore" else null,
                if (splitter == null) "TextSplitter" else null
            ).joinToString(", ")
            InfinityLogger.log("[$TAG] archiveMessagesToRag skipped: $missing not configured — session=$sessionId msgs=${messages.size}")
            messageManager.setVectorizationStatus(sessionId, msgIds, "skipped")
            return
        }

        val archiveStart = System.currentTimeMillis()
        InfinityLogger.log("[$TAG] archiveMessagesToRag start: session=$sessionId msgs=${messages.size} msgIds=${msgIds.first().take(8)}...~${msgIds.last().take(8)}")

        try {
            val combinedText = messages.joinToString("\n\n") { msg ->
                "${msg.role.name}: ${msg.content}"
            }

            val chunks = splitter.splitText(combinedText)
            if (chunks.isEmpty()) {
                InfinityLogger.log("[$TAG] archiveMessagesToRag: 0 chunks after split, marking success — session=$sessionId")
                messageManager.setVectorizationStatus(sessionId, msgIds, "success")
                return
            }

            onProgress?.invoke(0.3f, "Split into ${chunks.size} chunks")

            val embedStart = System.currentTimeMillis()
            val embeddingResult = withContext(Dispatchers.IO) {
                client.embedDocuments(chunks)
            }
            val embedMs = System.currentTimeMillis() - embedStart
            InfinityLogger.log("[$TAG] archiveMessagesToRag embedding: ${chunks.size} chunks, dim=${embeddingResult.embeddings.firstOrNull()?.size}, time=${embedMs}ms")

            onProgress?.invoke(0.7f, "Embeddings generated")

            val vectorRecords = chunks.mapIndexed { index, chunk ->
                VectorStore.NewVectorRecord(
                    sessionId = sessionId,
                    content = chunk,
                    embedding = embeddingResult.embeddings[index],
                    metadata = """{"type":"memory","modelId":"$modelId"}""",
                    startMessageId = msgIds.first(),
                    endMessageId = msgIds.last()
                )
            }

            withContext(Dispatchers.IO) {
                store.addVectorRecords(vectorRecords)
            }

            val totalMs = System.currentTimeMillis() - archiveStart
            InfinityLogger.log("[$TAG] archiveMessagesToRag done: ${vectorRecords.size} vectors stored, session=$sessionId total=${totalMs}ms")
            onProgress?.invoke(0.95f, "Stored ${vectorRecords.size} vectors")
            messageManager.setVectorizationStatus(sessionId, msgIds, "success")
        } catch (cancelled: CancellationException) {
            messageManager.setVectorizationStatus(sessionId, msgIds, "error")
            throw cancelled
        } catch (e: Exception) {
            InfinityLogger.logError("$TAG.archiveMessagesToRag", e)
            messageManager.setVectorizationStatus(sessionId, msgIds, "error")
            throw e
        }
    }

}
