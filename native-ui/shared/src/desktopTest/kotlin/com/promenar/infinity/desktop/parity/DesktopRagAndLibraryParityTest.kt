package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.local.db.DesktopDatabaseFactory
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.VectorEntity
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.model.toEntity
import com.promenar.infinity.data.rag.MemoryManager
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.platform.DesktopPlatformPaths
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.content.TextContent
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopRagAndLibraryParityTest {
    @TempDir lateinit var directory: File
    private val paths by lazy { desktopParityPaths(directory) }

    @Test
    fun `冷启动清除过期孤儿并恢复重新出现的对话记忆`() = runBlocking<Unit> {
        paths.ensureCreated()
        DesktopDatabaseFactory.open(paths.databaseFile).use { handle ->
            val db = handle.database
            db.sessionDao().insert(SessionEntity("memory-session", "agent", createdAt = 1, updatedAt = 1))
            db.messageDao().insert(Message("restored", MessageRole.ASSISTANT, "已恢复").toEntity("memory-session"))
            val vector = VectorEntity(
                id = "old-orphan",
                sessionId = "memory-session",
                content = "测试记忆",
                embedding = ByteArray(12),
                metadata = """{"type":"memory"}""",
                endMessageId = "absent",
                stale = true,
                createdAt = 1,
                updatedAt = 1,
            )
            db.vectorDao().insertAll(listOf(
                vector,
                vector.copy(id = "restored-memory", endMessageId = "restored"),
                vector.copy(id = "new-orphan", stale = false),
            ))
        }

        DesktopAppGraph.createEphemeral(paths).use { graph ->
            val vectors = graph.database.vectorDao()
            suspend fun rawStale(id: String): Int? = graph.database.withReadSql(
                "SELECT stale FROM vectors WHERE id = ?",
                arrayOf(id),
            ) { cursor -> if (cursor.step()) cursor.getInt(0) else null }

            assertNull(rawStale("old-orphan"))
            assertFalse(requireNotNull(vectors.getById("restored-memory")).stale)
            assertEquals(0, rawStale("restored-memory"))
            // getById 仅返回 stale=0 的活跃记忆，新孤儿应进入撤销窗口（stale=1）而非物理删除。
            assertNull(vectors.getById("new-orphan"))
            assertEquals(1, rawStale("new-orphan"))
        }
    }

    @Test
    fun `运行中的检索采用更换后的重排模型并遵循会话范围`() = runBlocking<Unit> {
        val settings = DesktopKeyValueStoreFactory(DesktopPlatformPaths(paths).prefsDir).open("infinity_settings")
        assertTrue(settings.edit()
            .putString("preset_embedding_model", EMBEDDING)
            .putString("preset_rerank_model", FIRST_RERANK)
            .commit())
        val rerankModels = ConcurrentLinkedQueue<String>()
        val http = HttpClient(MockEngine { request ->
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            when (request.url.encodedPath) {
                "/v1/embeddings" -> {
                    val rows = body.getValue("input").jsonArray.indices.joinToString(",") { index ->
                        """{"index":$index,"embedding":[1.0,0.0,0.0]}"""
                    }
                    respondOk("""{"data":[$rows],"usage":{"total_tokens":1}}""")
                }
                "/v1/rerank" -> {
                    val docs = body.getValue("documents").jsonArray.map { it.jsonPrimitive.content }
                    assertEquals(2, docs.size)
                    assertTrue(docs.all { it.contains("本会话") })
                    rerankModels.add(body.getValue("model").jsonPrimitive.content)
                    respondOk("""{"results":[{"index":1,"relevance_score":0.99},{"index":0,"relevance_score":0.20}]}""")
                }
                else -> error("未安排的测试请求路径：${request.url.encodedPath}")
            }
        }) { install(HttpTimeout) }

        try {
            DesktopAppGraph.createEphemeral(paths, router = fixtureRouter(), embeddingHttp = http).use { graph ->
                val db = graph.database
                db.agentDao().insert(AgentEntity("rag-agent", "检索助手", createdAt = 1))
                db.sessionDao().insert(SessionEntity("local", "rag-agent", createdAt = 1, updatedAt = 1))
                db.sessionDao().insert(SessionEntity("other", "rag-agent", createdAt = 1, updatedAt = 1))
                seedTurn(graph, "local", "first", "本会话的第一份证据")
                seedTurn(graph, "local", "second", "本会话的第二份证据")
                seedTurn(graph, "other", "other", "其它会话的证据")

                val memory = graph.wave3.memoryManager
                val options = MemoryManager.RetrieveOptions(enableDocs = false, enableRerank = true, allowQueryRewrite = false)
                val initial = memory.retrieveContext("证据", "local", options)
                assertEquals(listOf("rerank-first"), rerankModels.toList())
                assertEquals(listOf(0.99f, 0.20f), initial.references.map { it.rerankScore })

                assertTrue(settings.edit().putString("preset_rerank_model", SECOND_RERANK).commit())
                graph.providerManager.refreshAll()
                assertEquals(SECOND_RERANK, graph.providerManager.rerankModelId.value)
                val updated = memory.retrieveContext("证据", "local", options)
                assertEquals(listOf("rerank-first", "rerank-second"), rerankModels.toList())
                assertEquals(listOf(0.99f, 0.20f), updated.references.map { it.rerankScore })
            }
        } finally {
            http.close()
            http.coroutineContext[Job]?.join()
        }
    }

    private suspend fun seedTurn(graph: DesktopAppGraph, session: String, id: String, text: String) {
        val messages = graph.database.messageDao()
        messages.insert(Message("$id-user", MessageRole.USER, "记录证据", createdAt = 10).toEntity(session))
        messages.insert(Message("$id-assistant", MessageRole.ASSISTANT, text, createdAt = 11).toEntity(session))
        assertEquals(1, graph.wave3.memoryManager.addTurnToMemory(session, "记录证据", text, "$id-user", "$id-assistant"))
    }

    private fun fixtureRouter() = object : ProviderRequestRouter {
        override fun resolve(modelId: String): ProviderResolution {
            val remoteId = when (modelId) {
                EMBEDDING -> "embed-fixture"
                FIRST_RERANK -> "rerank-first"
                SECOND_RERANK -> "rerank-second"
                else -> error("未安排的测试模型：$modelId")
            }
            val config = UnifiedProviderConfig(
                ProtocolType.OpenAI_ChatCompletions, "https://models.example.test/v1", "fixture", remoteId,
            )
            return ProviderResolution.Success(ResolvedProviderModel(modelId, remoteId, "fixture", "受控路由", config))
        }

        override fun createClient(resolved: ResolvedProviderModel): UnifiedLlmClient =
            error("检索测试只应访问受控嵌入和重排接口")
    }

    private companion object {
        const val EMBEDDING = "fixture::embed-fixture"
        const val FIRST_RERANK = "fixture::rerank-first"
        const val SECOND_RERANK = "fixture::rerank-second"
    }
}
