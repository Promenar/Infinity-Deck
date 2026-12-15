package com.promenar.infinity.audit

import com.promenar.infinity.data.mediagen.cloud.parseMiniMaxStatus
import com.promenar.infinity.data.mediagen.queue.MediaBackendBinding
import com.promenar.infinity.data.mediagen.queue.MediaPollingPolicy
import com.promenar.infinity.data.mediagen.queue.MemoryMediaTaskStore
import com.promenar.infinity.data.mediagen.queue.PersistentMediaGenerationQueue
import com.promenar.infinity.domain.mediagen.GenerationMode
import com.promenar.infinity.domain.mediagen.MediaCapabilities
import com.promenar.infinity.domain.mediagen.MediaChannel
import com.promenar.infinity.domain.mediagen.MediaChannelRegistry
import com.promenar.infinity.domain.mediagen.MediaGenerationBackend
import com.promenar.infinity.domain.mediagen.MediaGenerationRequest
import com.promenar.infinity.domain.mediagen.MediaGroup
import com.promenar.infinity.domain.mediagen.MediaTaskState
import com.promenar.infinity.domain.mediagen.Money
import com.promenar.infinity.domain.mediagen.RemoteOutput
import com.promenar.infinity.domain.mediagen.RemoteStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * AUD-10。jvmSharedMain 下的 data/mediagen/queue/PersistentMediaGenerationQueue.kt
 * 与 data/mediagen/cloud/MiniMaxProtocol.kt。可重试的查询错误应继续轮询同一远端编号并保留任务。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MediaPollingRecoveryAuditTest {
    @Test
    fun retryableProviderStatusPollsSameTaskAndCompletesWithoutResubmission() = runTest {
        val channel = MediaChannel("video", MediaGroup.VIDEO, MediaCapabilities(setOf(GenerationMode.TEXT)))
        val registry = object : MediaChannelRegistry {
            override fun observeChannels() = flowOf(listOf(channel))
            override fun observeOrder(group: MediaGroup) = flowOf(listOf(channel.id))
            override suspend fun channel(id: String) = channel.takeIf { it.id == id }
            override suspend fun setOrder(group: MediaGroup, channelIds: List<String>) = Unit
        }
        val statuses = ArrayDeque(listOf(
            miniMaxStatus("""{"base_resp":{"status_code":1001}}"""),
            miniMaxStatus("""{"status":"success","file_id":"video-file"}"""),
        ))
        val queried = mutableListOf<String>()
        var submitted = 0
        val backend = object : MediaGenerationBackend {
            override fun handles(channel: MediaChannel) = true
            override suspend fun estimate(channel: MediaChannel, request: MediaGenerationRequest): Money? = null
            override suspend fun submit(channel: MediaChannel, request: MediaGenerationRequest): String {
                submitted += 1
                return "remote-audit-task"
            }
            override suspend fun poll(channel: MediaChannel, remoteId: String): RemoteStatus {
                queried += remoteId
                return statuses.removeFirst()
            }
            override suspend fun download(
                channel: MediaChannel, request: MediaGenerationRequest, remoteId: String, outputs: List<RemoteOutput>,
            ): List<String> {
                assertEquals("minimax-file:video-file", outputs.single().location)
                return listOf("takes/result.mp4")
            }
            override fun actualCost(channel: MediaChannel, usage: Map<String, Long>): Money? = null
        }
        val store = MemoryMediaTaskStore()
        val queue = PersistentMediaGenerationQueue(
            store, registry, listOf(MediaBackendBinding("backend", "provider", { "model" }, backend)),
            polling = MediaPollingPolicy(initialMillis = 10, maximumMillis = 20, maxConsecutiveErrors = 2),
            clock = { testScheduler.currentTime },
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        val task = queue.submit(MediaGenerationRequest(
            channel.id, GenerationMode.TEXT, "生成视频", emptyList(), "project", sessionId = "session", outputDir = "takes",
        ))

        queue.runUntilIdle()

        assertEquals(1, submitted)
        assertEquals(listOf("remote-audit-task", "remote-audit-task"), queried)
        assertEquals(MediaTaskState.COMPLETED, store.get(task.id)?.task?.state)
    }

    private fun miniMaxStatus(body: String) =
        parseMiniMaxStatus(Json.parseToJsonElement(body).jsonObject, v2 = false, speech = false)
}
