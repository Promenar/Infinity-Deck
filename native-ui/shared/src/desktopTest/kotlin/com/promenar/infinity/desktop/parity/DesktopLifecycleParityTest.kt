package com.promenar.infinity.desktop.parity

import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.model.Message
import com.promenar.infinity.data.model.MessageRole
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.ProtocolType
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.desktop.DesktopAppGraph
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.StartGenerationResult
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.platform.DesktopKeyValueStoreFactory
import com.promenar.infinity.utils.AtomicFileOps
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

class DesktopLifecycleParityTest {
    @TempDir lateinit var directory: File

    @Test
    fun `关闭应用图等待流式生成退出后释放数据库`() = runBlocking<Unit> {
        val paths = desktopParityPaths(directory)
        val entered = CompletableDeferred<Unit>()
        val released = CompletableDeferred<Unit>()
        val protocol = object : LlmProtocol {
            override val protocolType = ProtocolType.OpenAI_ChatCompletions

            override suspend fun sendPrompt(request: PromptRequest) = flow<StreamChunk> {
                emit(StreamChunk.TextDelta("部分输出"))
                entered.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    released.complete(Unit)
                }
            }

            override suspend fun sendPromptSync(request: PromptRequest) = PromptResponse("测试标题")
            override fun cancel() = Unit
        }
        val router = object : ProviderRequestRouter {
            private val config = UnifiedProviderConfig(protocol.protocolType, "https://fixture.example.test/v1", "fixture", "chat")

            override fun resolve(modelId: String): ProviderResolution =
                ProviderResolution.Success(ResolvedProviderModel(modelId, "chat", "fixture", "受控流", config))

            override fun createClient(resolved: ResolvedProviderModel) =
                UnifiedLlmClient({ config }, protocolFactory = { protocol })
        }

        DesktopAppGraph.createEphemeral(paths, router = router).use { graph ->
            val db = graph.database
            db.agentDao().insert(AgentEntity("stream-agent", "流式测试", createdAt = 1))
            db.sessionDao().insert(SessionEntity(
                "stream", "stream-agent", modelId = "fixture::chat", runMode = SessionRunMode.BUILTIN.name,
                createdAt = 1, updatedAt = 1,
            ))
            graph.wave2S2.prepareSession("stream")
            graph.messageManager.addMessage("stream", Message("user", MessageRole.USER, "开始"))
            graph.messageManager.addMessage("stream", Message("assistant", MessageRole.ASSISTANT, ""))
            val result = graph.wave2S2.start(GenerationRequest(
                "stream", "assistant", "user", "开始", emptyList(), GenerationRuntimePolicy.BACKGROUND_ALLOWED,
            ))
            assertTrue(result is StartGenerationResult.Started)
            withTimeout(5_000) { entered.await() }
            graph.close()
            assertTrue(released.isCompleted)
        }
        DesktopAppGraph.createEphemeral(paths).use { reopened ->
            assertEquals("stream", reopened.sessionRepository.getById("stream")?.id)
            assertEquals("开始", reopened.database.messageDao().getById("user")?.content)
        }
    }

    @Test
    fun `关闭应用图重试一次瞬时失败的偏好异步写入`() {
        val paths = desktopParityPaths(directory)
        val graph = DesktopAppGraph.createEphemeral(paths)
        val failNext = AtomicBoolean(true)
        val prefsDir = graph.platformPaths.prefsDir
        val factory = DesktopKeyValueStoreFactory(prefsDir) { file, text ->
            if (failNext.getAndSet(false)) throw IOException("模拟瞬时落盘失败")
            AtomicFileOps.writeTextAtomically(file, text)
        }
        val store = factory.open("close_fixture")
        val persisted = prefsDir.resolve("close_fixture.json")
        try {
            assertTrue(graph.preferences.open("close_fixture").edit().putInt("sequence", 1).commit())
            store.edit().putInt("sequence", 2).apply()
            factory.awaitPendingWrites()
            assertEquals(1, readDiskSequence(persisted))
            assertEquals(2, store.getInt("sequence", 0))

            graph.close()

            assertEquals(2, readDiskSequence(persisted))
        } finally {
            // 失败断言后回收夹具中的待写状态，避免 JVM 关闭钩子再写临时目录。
            store.edit().commit()
            graph.close()
        }
    }

    private fun readDiskSequence(file: File): Int =
        Json.parseToJsonElement(file.readText()).jsonObject.getValue("sequence")
            .jsonObject.getValue("value").jsonPrimitive.int
}
