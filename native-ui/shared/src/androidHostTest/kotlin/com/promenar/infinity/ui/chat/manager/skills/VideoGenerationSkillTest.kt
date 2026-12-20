package com.promenar.infinity.ui.chat.manager.skills

import com.promenar.infinity.data.mediagen.cloud.CloudMediaModel
import com.promenar.infinity.data.mediagen.cloud.CloudMediaModelSource
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.model.mediaModelPreset
import com.promenar.infinity.domain.media.MediaKind
import com.promenar.infinity.domain.media.MediaRef
import com.promenar.infinity.domain.media.MediaResolution
import com.promenar.infinity.domain.media.MediaSource
import com.promenar.infinity.domain.media.WorkspaceMediaResolver
import com.promenar.infinity.domain.mediagen.*
import com.promenar.infinity.domain.tool.ToolSchemaValidation
import com.promenar.infinity.domain.tool.ToolSchemaValidator
import java.io.ByteArrayInputStream
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class VideoGenerationSkillTest {
    private val jobs = MediaTestJobFixture()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val channel = MediaChannel(
        "cloud:test-video", MediaGroup.VIDEO,
        MediaCapabilities(
            modes = setOf(GenerationMode.TEXT, GenerationMode.FIRST_FRAME, GenerationMode.LAST_FRAME,
                GenerationMode.FIRST_LAST_FRAME, GenerationMode.REFERENCE),
            maxImages = 8, nativeAudio = true, resolutions = listOf("720p", "1080p"),
        ),
    )
    private val channels = MutableStateFlow(listOf(channel))
    private val configuredOrder = MutableStateFlow(listOf(channel.id))
    private val models = listOf(ModelInfo("测试视频模型", "test-video", "", true, remoteModelId = "remote-video"))
    private val registry = object : MediaChannelRegistry {
        override fun observeChannels() = channels
        override fun observeOrder(group: MediaGroup) = configuredOrder
        override suspend fun setOrder(group: MediaGroup, channelIds: List<String>) = Unit
        override suspend fun channel(id: String) = channels.value.firstOrNull { it.id == id }
    }
    private val tasks = MutableStateFlow<List<MediaTask>>(emptyList())
    private val submitted = CompletableDeferred<MediaGenerationRequest>()
    private val canceled = CompletableDeferred<String>()
    private var state = MediaTaskState.COMPLETED
    private val queue = object : MediaGenerationQueue {
        override suspend fun submit(request: MediaGenerationRequest): MediaTask {
            val task = MediaTask(
                "task-1", request, state = state,
                outputPaths = if (state == MediaTaskState.COMPLETED) listOf("${request.outputDir}/clip.mp4") else emptyList(),
                error = if (state == MediaTaskState.FAILED) "服务端生成失败" else null,
            )
            tasks.value = listOf(task)
            submitted.complete(request)
            return task
        }
        override fun observeTasks() = tasks
        override fun observeTask(id: String) = tasks.map { it.firstOrNull { task -> task.id == id } }
        override suspend fun cancel(id: String) { canceled.complete(id) }
    }
    private val resolver = object : WorkspaceMediaResolver {
        override suspend fun productionPath(sessionId: String, path: String) = "/$path"
        override suspend fun resolve(sessionId: String, path: String): MediaResolution {
            assertEquals(mediaTestContext.sessionId, sessionId)
            val normalized = "/" + path.trimStart('/')
            val ref = when {
                normalized in setOf("/media/first.png", "/media/last.png", "/media/ref.png") ->
                    MediaRef(normalized, "image/png", MediaKind.IMAGE, 32)
                normalized.startsWith("/media/") && normalized.endsWith("/clip.mp4") ->
                    MediaRef(normalized, "video/mp4", MediaKind.VIDEO, 128, "hash", 1280, 720, 6000)
                else -> return MediaResolution.Unavailable(path, com.promenar.infinity.domain.media.MediaUnavailableReason.INVALID_PATH)
            }
            return MediaResolution.Available(ref, MediaSource.LocalFile(File(normalized)))
        }
        override suspend fun open(resolution: MediaResolution.Available) = ByteArrayInputStream(byteArrayOf(1))
    }
    private val skill = VideoGenerationSkill({ registry }, { queue }, resolver, jobs.jobs, scope, models = { models })

    @After fun close() {
        scope.cancel()
        jobs.close()
    }

    private fun args(vararg values: Pair<String, JsonElement>) = JsonObject(
        mapOf("prompt" to JsonPrimitive("镜头缓慢推进"), "yield_after_seconds" to JsonPrimitive(0)) + values,
    )

    @Test fun schemaUsesSupportedKeywords() {
        assertTrue(ToolSchemaValidator().validateDefinition(skill.parametersSchema) is ToolSchemaValidation.Valid)
    }

    @Test fun rejectsUnknownMissingAndConflictingArguments() = runBlocking {
        val invalid = listOf(
            args("unknown" to JsonPrimitive(true)),
            JsonObject(emptyMap()),
            args("mode" to JsonPrimitive("first_frame")),
            args("mode" to JsonPrimitive("text"), "first_frame" to JsonPrimitive("/media/first.png")),
            args("first_frame" to JsonPrimitive("/media/first.png"), "reference_images" to JsonArray(listOf(JsonPrimitive("/media/ref.png")))),
            args("duration_seconds" to JsonPrimitive(16)),
            args("reference_images" to JsonArray(emptyList())),
            args("generate_audio" to JsonPrimitive("true")),
            args("prompt" to JsonPrimitive("字".repeat(8001))),
            args("max_runtime_minutes" to JsonPrimitive(0)),
        )
        invalid.forEach { assertEquals("error", skill.execute(it, mediaTestContext).status) }
        assertTrue(tasks.value.isEmpty())
    }

    @Test fun rejectsInvalidWorkspacePathsBeforeSubmission() = runBlocking {
        listOf("../../outside.png", "/etc/secret.png", "file:///tmp/image.png", "/media/no.png").forEach {
            val result = skill.execute(args("first_frame" to JsonPrimitive(it)), mediaTestContext)
            assertEquals("error", result.status)
        }
        assertTrue(tasks.value.isEmpty())
    }

    @Test fun autoInfersAllVideoModes() = runBlocking {
        val first = "first_frame" to JsonPrimitive("/media/first.png")
        val last = "last_frame" to JsonPrimitive("/media/last.png")
        val refs = "reference_images" to JsonArray(listOf(JsonPrimitive("/media/ref.png")))
        val cases = listOf(
            args() to GenerationMode.TEXT,
            args(first) to GenerationMode.FIRST_FRAME,
            args(last) to GenerationMode.LAST_FRAME,
            args(first, last) to GenerationMode.FIRST_LAST_FRAME,
            args(refs) to GenerationMode.REFERENCE,
        )
        cases.forEach { (arguments, expected) ->
            val result = skill.execute(arguments, mediaTestContext)
            assertEquals(result.content, "success", result.status)
            val request = tasks.value.single().request
            assertEquals(expected, request.mode)
            assertTrue(request.inputs.all { !it.location.startsWith("/") })
        }
    }

    @Test fun successReturnsVideoReferenceAndStructuredData() = runBlocking {
        val result = skill.execute(args(
            "channel_id" to JsonPrimitive("test-video"), "duration_seconds" to JsonPrimitive(6),
            "resolution" to JsonPrimitive("720p"), "aspect_ratio" to JsonPrimitive("16:9"),
            "generate_audio" to JsonPrimitive(true), "seed" to JsonPrimitive(42),
        ), mediaTestContext)
        assertEquals(result.content, "success", result.status)
        val ref = result.media!!.single()
        assertEquals(MediaKind.VIDEO, ref.kind)
        assertTrue(result.content.contains(ref.path))
        assertEquals(6000L, ref.durationMs ?: -1L)
        assertEquals(1280, ref.width ?: -1)
        assertEquals("hash", ref.sha256)
        val request = tasks.value.single().request
        assertEquals(channel.id, request.channelId)
        assertEquals(mediaTestContext.sessionId, request.sessionId)
        assertTrue(request.sourceRef.startsWith("chat-video/${mediaTestContext.sessionId}/"))
        assertTrue(request.outputDir.matches(Regex("media/\\d{4}-\\d{2}-\\d{2}")))
        assertEquals(JsonPrimitive(true), request.params["generate_audio"])
        assertEquals(JsonPrimitive("16:9"), request.params["aspect_ratio"])
        assertEquals(42L, request.specs.seed ?: -1L)
        val data = Json.parseToJsonElement(result.data!!).jsonObject
        assertEquals(ref.path, data["path"]!!.jsonPrimitive.content)
        assertEquals("task-1", data["task_id"]!!.jsonPrimitive.content)
        assertEquals(6.0, data["duration_seconds"]!!.jsonPrimitive.double, 0.0)
    }

    @Test fun defaultChannelUsesRegistryOrderAndExplicitModelName() = runBlocking {
        val other = channel.copy(id = "cloud:other")
        channels.value = listOf(channel, other)
        configuredOrder.value = listOf(other.id, channel.id)
        assertEquals("success", skill.execute(args(), mediaTestContext).status)
        assertEquals(other.id, tasks.value.single().request.channelId)
        assertEquals("success", skill.execute(args("channel_id" to JsonPrimitive("测试视频模型")), mediaTestContext).status)
        assertEquals(channel.id, tasks.value.single().request.channelId)
    }

    @Test fun defaultSkipsWorkflowWithoutQueueTemplate() = runBlocking {
        val workflowChannel = channel.copy(id = "comfy:workflow-only")
        channels.value = listOf(workflowChannel, channel)
        configuredOrder.value = listOf(workflowChannel.id, channel.id)
        val fallbackSkill = VideoGenerationSkill(
            { registry }, { queue }, resolver, jobs.jobs, scope,
            comfyTemplate = { throw IllegalArgumentException("无队列模板") },
        )
        val fallback = fallbackSkill.execute(args(), mediaTestContext)
        assertEquals(fallback.content, "success", fallback.status)
        assertEquals(channel.id, tasks.value.single().request.channelId)
        val explicit = fallbackSkill.execute(args("channel_id" to JsonPrimitive(workflowChannel.id)), mediaTestContext)
        assertEquals("error", explicit.status)
        assertTrue(explicit.content.contains("comfy_run_workflow"))
    }

    @Test fun promptOnlyUsesCompatibleDurationWhenCloudModelHasNoDefault() = runBlocking {
        val settings = requireNotNull(mediaModelPreset("doubao-seedance-2-5-pro"))
        val seedance = channel.copy(capabilities = settings.capabilities)
        channels.value = listOf(seedance)
        val cloud = CloudMediaModelSource { id ->
            if (id == seedance.id) CloudMediaModel("provider", "doubao-seedance-2-5-pro", "https://example.invalid", settings) else null
        }
        val cloudSkill = VideoGenerationSkill({ registry }, { queue }, resolver, jobs.jobs, scope, cloudModels = cloud)
        val result = cloudSkill.execute(args(), mediaTestContext)
        assertEquals(result.content, "success", result.status)
        assertEquals(6, tasks.value.single().request.specs.durationSeconds ?: -1)
    }

    @Test fun availabilityTracksVideoChannelConfiguration() = runBlocking {
        withTimeout(5_000) { while (!skill.isAvailable) delay(10) }
        channels.value = listOf(channel.copy(group = MediaGroup.IMAGE))
        withTimeout(5_000) { while (skill.isAvailable) delay(10) }
        channels.value = listOf(channel)
        withTimeout(5_000) { while (!skill.isAvailable) delay(10) }
    }

    @Test fun failedQueueTaskReturnsReason() = runBlocking {
        state = MediaTaskState.FAILED
        val result = skill.execute(args(), mediaTestContext)
        assertEquals("error", result.status)
        assertTrue(result.content.contains("服务端生成失败"))
        assertNull(result.media)
    }

    @Test fun exceptionalTerminalStatesDoNotHangOrCancelCompletedRemoteWork() = runBlocking {
        for (terminal in listOf(MediaTaskState.CANCELED, MediaTaskState.DOWNLOAD_FAILED, MediaTaskState.RESULT_UNKNOWN)) {
            state = terminal
            val result = withTimeout(5_000) { skill.execute(args(), mediaTestContext) }
            assertEquals("error", result.status)
            assertFalse(canceled.isCompleted)
        }
    }

    @Test fun cancellationCancelsSubmittedQueueTask() = runBlocking {
        state = MediaTaskState.RUNNING
        val call = launch { skill.execute(args(), mediaTestContext) }
        withTimeout(5_000) { submitted.await() }
        call.cancelAndJoin()
        assertEquals("task-1", withTimeout(5_000) { canceled.await() })
    }

    @Test fun unavailableVideoChannelReturnsSettingsGuidance() = runBlocking {
        channels.value = emptyList()
        val result = skill.execute(args(), mediaTestContext)
        assertEquals("error", result.status)
        assertTrue(result.content.contains("媒体通道"))
        assertTrue(tasks.value.isEmpty())
    }
}
