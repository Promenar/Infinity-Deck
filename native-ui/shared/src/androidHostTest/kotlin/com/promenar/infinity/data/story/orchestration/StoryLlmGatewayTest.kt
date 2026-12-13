package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.model.ModelInfo
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ProviderResolutionError
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.*
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.tailnet.TailnetConnectGate
import com.promenar.infinity.data.tailnet.TailnetConnectResult
import com.promenar.infinity.data.tailnet.TailnetUnavailableReason
import com.promenar.infinity.domain.generation.CompletionReason
import com.promenar.infinity.domain.generation.GenerationFailureCode
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class StoryLlmGatewayTest {
    @Test fun theaterDefaultPrecedesSystemModelsAndSkipsUnroutableValues() {
        fun select(theater: String?, legacy: String?, summary: String?, main: String?) =
            resolveStoryDefaultChatModelId(
                theaterDefaultModelId = theater,
                legacyModelId = legacy,
                summaryModelId = summary,
                mainConfiguredModelId = { main },
                providerModels = listOf(listedModel("listed")),
            ) { it != "stale" }

        assertEquals("theater", select("theater", "legacy", "summary", "main"))
        assertEquals("legacy", select("stale", "legacy", "summary", "main"))
        assertEquals("summary", select("stale", "stale", "summary", "main"))
        assertEquals("main", select("stale", "stale", "stale", "main"))
        assertEquals("listed", select("stale", "stale", "stale", "stale"))
    }

    @Test fun configuredDefaultModelsUseLegacyThenSummaryThenMainPriority() {
        val models = listOf(listedModel("listed"))
        val routable = setOf("legacy", "summary", "main", "listed")
        val unusedMain = { error("主模型优先级应低于旧设置和摘要模型") }
        assertEquals("legacy", resolveStoryDefaultChatModelId("legacy", "summary", unusedMain, models, routable::contains))
        assertEquals("summary", resolveStoryDefaultChatModelId("stale", "summary", unusedMain, models, routable::contains))
        assertEquals("main", resolveStoryDefaultChatModelId(null, "stale", { "main" }, models, routable::contains))
    }

    @Test fun defaultModelListUsesFirstEnabledRoutableChatModel() {
        val models = listOf(
            listedModel("disabled", enabled = false),
            listedModel("embedding-model", type = "embedding"),
            listedModel("rerank-model", type = "rerank"),
            listedModel("image-model", type = "image"),
            listedModel("video-model", type = "video"),
            listedModel("speech-model", type = "speech"),
            listedModel("music-model", type = "music"),
            listedModel("transcription-model", type = "transcription"),
            listedModel("gpt-4o-mini-tts"),
            listedModel(" "),
            listedModel("unroutable"),
            listedModel("first", type = "unknown"),
            listedModel("second"),
        )
        val checked = mutableListOf<String>()
        val selected = resolveStoryDefaultChatModelId("stale", " ", { "bad-main" }, models) { id ->
            checked += id
            id !in setOf("stale", "bad-main", "unroutable")
        }
        assertEquals("first", selected)
        assertEquals(listOf("stale", "bad-main", "unroutable", "first"), checked)
    }

    @Test fun defaultModelIsNullWhenNoCandidateCanBeRouted() {
        val models = listOf(listedModel("also-stale"))
        assertNull(resolveStoryDefaultChatModelId("stale", null, { null }, models) { false })
    }

    @Test fun defaultModelResolutionPropagatesCancellation() {
        val cancelled = CancellationException("测试取消")
        val result = runCatching { resolveStoryDefaultChatModelId("legacy", null, { null }, emptyList()) { throw cancelled } }
        assertSame(cancelled, result.exceptionOrNull())
    }

    @Test fun missingChatModelThrowsActionableFailure() = runBlocking<Unit> {
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val gateway = gateway(router, tailnet) { " " }

        assertPreflightFailure(gateway, "未配置可用聊天模型，请先在设置中启用聊天模型或为角色指定专属模型")
        verify { router wasNot Called }
        verify { tailnet wasNot Called }
    }

    @Test fun unavailableRouteThrowsActionableFailure() = runBlocking<Unit> {
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        every { router.resolve("actor") } returns ProviderResolution.Failure(ProviderResolutionError.MODEL_DISABLED, "actor")
        val gateway = gateway(router, tailnet) { error("应优先使用席位模型") }

        assertPreflightFailure(gateway, "剧场模型路由不可用，请检查角色或默认模型配置", "actor")
        verify { tailnet wasNot Called }
    }

    @Test fun unavailableNetworkThrowsActionableFailure() = runBlocking<Unit> {
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val model = model("default", ProtocolType.OpenAI_ChatCompletions)
        every { router.resolve(model.modelId) } returns ProviderResolution.Success(model)
        every { router.createClient(model) } returns mockk<UnifiedLlmClient>()
        coEvery { tailnet.await("theater.example", any(), any(), any()) } returns
            TailnetConnectResult.Unavailable(TailnetUnavailableReason.TIMEOUT)
        val gateway = gateway(router, tailnet) { model.modelId }

        assertPreflightFailure(gateway, "剧场模型网络不可用，请检查网络连接或内置网络状态")
    }

    @Test fun speakerSelectionFallsBackOnPreflightFailure() = runBlocking<Unit> {
        val gateway = gateway(mockk(), mockk()) { null }
        assertNull(gateway.selectNextSpeaker(speakerRequest()))
    }

    @Test fun preflightCancellationPropagatesToStreamAndSpeakerSelection() = runBlocking<Unit> {
        val gateway = gateway(mockk(), mockk()) { throw CancellationException("测试取消") }
        val streamFailure = runCatching { gateway.stream(StoryLlmRequest("room", null, emptyList())).toList() }
            .exceptionOrNull()
        val speakerFailure = runCatching { gateway.selectNextSpeaker(speakerRequest()) }.exceptionOrNull()
        assertTrue(streamFailure is CancellationException)
        assertTrue(speakerFailure is CancellationException)
    }

    @Test fun protocolFailurePreservesRetryMetadataWithoutTechnicalText() = runBlocking<Unit> {
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val protocol = mockk<LlmProtocol>()
        val model = model("actor-local", ProtocolType.Local)
        every { router.resolve(model.modelId) } returns ProviderResolution.Success(model)
        coEvery { tailnet.await(null, any(), any(), any()) } returns TailnetConnectResult.NotRequired
        coEvery { protocol.sendPrompt(any()) } returns flowOf(
            StreamChunk.Error(code = GenerationFailureCode.RATE_LIMIT, retryable = true,
                retryAfterSeconds = 9, technical = "内部测试诊断"),
            StreamChunk.Completed(CompletionReason.END_TURN),
        )
        val gateway = RoutedStoryLlmGateway(ChatProviderRouteGate(router), { null }, { LlmProvider(protocol) }, tailnet)

        val events = gateway.stream(StoryLlmRequest("room", model.modelId, emptyList())).toList()
        assertEquals(listOf(
            StoryLlmEvent.ModelResolved(model.modelId),
            StoryLlmEvent.Error("剧场模型请求过于频繁", failureCode = GenerationFailureCode.RATE_LIMIT,
                retryable = true, retryAfterSeconds = 9),
        ), events)
    }

    @Test fun remoteDefaultAppliesSamplingAndStructuredToolsAndPreservesTerminal() = runBlocking<Unit> {
        val protocol = mockk<LlmProtocol>()
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val model = model("default", ProtocolType.OpenAI_ChatCompletions)
        val captured = slot<PromptRequest>()
        val tool = ProtocolTool(function = ProtocolToolFunction("roll_dice", "掷骰", """{"type":"object"}"""))
        every { router.resolve(model.modelId) } returns ProviderResolution.Success(model)
        every { router.createClient(model) } returns UnifiedLlmClient({ model.config }, protocolFactory = { protocol })
        coEvery { tailnet.await("theater.example", any(), any(), any()) } returns TailnetConnectResult.Ready(false)
        coEvery { protocol.sendPrompt(capture(captured)) } returns flowOf(
            StreamChunk.Thinking("判定"),
            StreamChunk.ToolCallDelta("roll", "roll_dice", """{"expression":""", 0),
            StreamChunk.ToolCallDelta("roll", "", """"1d20"}""", 0),
            StreamChunk.Usage(ProtocolUsage(20, 5, 25)),
            StreamChunk.Completed(CompletionReason.TOOL_CALLS, listOf("roll")),
        )
        val gateway = RoutedStoryLlmGateway(ChatProviderRouteGate(router), { model.modelId },
            { error("远程模型不能使用本地工厂") }, tailnet)
        val events = gateway.stream(StoryLlmRequest("room", "", listOf(ProtocolMessage("user", "测试")),
            listOf(tool), """{"temperature":0.25,"topP":0.8,"maxTokens":64,"topK":12}""")).toList()
        assertEquals(model.remoteModelId, captured.captured.model)
        assertEquals(0.25, captured.captured.temperature)
        assertEquals(0.8, captured.captured.topP)
        assertEquals(64, captured.captured.maxTokens)
        assertEquals(12, captured.captured.topK)
        assertEquals(listOf(tool), captured.captured.tools)
        assertEquals(StoryLlmEvent.ModelResolved(model.modelId), events.first())
        assertEquals("""{"expression":"1d20"}""", events.filterIsInstance<StoryLlmEvent.ToolCall>().single().call.arguments)
        assertEquals(25, events.filterIsInstance<StoryLlmEvent.Tokens>().single().usage.total)
        assertEquals(StoryLlmEvent.Completed, events.last())
    }

    @Test fun localActorRouteTakesPriorityAndCancelsItsStream() = runBlocking<Unit> {
        val protocol = mockk<LlmProtocol>(relaxed = true)
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val model = model("actor-local", ProtocolType.Local)
        val began = CompletableDeferred<Unit>()
        val ended = CompletableDeferred<Unit>()
        every { router.resolve(model.modelId) } returns ProviderResolution.Success(model)
        coEvery { tailnet.await(null, any(), any(), any()) } returns TailnetConnectResult.NotRequired
        coEvery { protocol.sendPrompt(any()) } returns flow {
            try {
                began.complete(Unit)
                awaitCancellation()
            } finally {
                ended.complete(Unit)
            }
        }
        val gateway = RoutedStoryLlmGateway(ChatProviderRouteGate(router), { error("应优先使用席位模型") },
            { id -> assertEquals(model.remoteModelId, id); LlmProvider(protocol) }, tailnet)
        val run = launch { gateway.stream(StoryLlmRequest("room", model.modelId, emptyList())).collect() }
        withTimeout(5_000) { began.await() }
        run.cancelAndJoin()
        assertTrue(ended.isCompleted)
        verify(exactly = 1) { protocol.cancel() }
    }

    @Test fun policyRevocationWhileWaitingForTailnetPreventsProtocolDispatch() = runBlocking<Unit> {
        val protocol = mockk<LlmProtocol>()
        val router = mockk<ProviderRequestRouter>()
        val tailnet = mockk<TailnetConnectGate>()
        val model = model("default", ProtocolType.OpenAI_ChatCompletions)
        var allowed = true
        every { router.resolve(model.modelId) } returns ProviderResolution.Success(model)
        every { router.createClient(model) } returns UnifiedLlmClient({ model.config }, protocolFactory = { protocol })
        coEvery { tailnet.await("theater.example", any(), any(), any()) } coAnswers {
            allowed = false
            TailnetConnectResult.Ready(true)
        }
        val gateway = RoutedStoryLlmGateway(ChatProviderRouteGate(router), { model.modelId },
            { error("应使用远程模型") }, tailnet)
        val events = gateway.stream(StoryLlmRequest("room", null, listOf(ProtocolMessage("tool", "私密测试回执")),
            beforeDispatch = { check(allowed) })).toList()
        assertEquals(StoryLlmEvent.Error("剧场模型生成未完成"), events.last())
        coVerify(exactly = 0) { protocol.sendPrompt(any()) }
    }

    private suspend fun assertPreflightFailure(gateway: StoryLlmGateway, message: String, modelId: String? = null) {
        val events = mutableListOf<StoryLlmEvent>()
        val failure = runCatching { gateway.stream(StoryLlmRequest("room", modelId, emptyList())).toList(events) }
            .exceptionOrNull()
        assertTrue("应抛出 StoryModelFailure，实际异常为 $failure，事件为 $events", failure is StoryModelFailure)
        assertEquals(message, failure?.message)
        assertTrue(events.isEmpty())
    }

    private fun gateway(
        router: ProviderRequestRouter,
        tailnet: TailnetConnectGate,
        defaultModelId: suspend () -> String?,
    ) = RoutedStoryLlmGateway(ChatProviderRouteGate(router), defaultModelId,
        { error("应在创建本地模型之前结束") }, tailnet)

    private fun listedModel(id: String, enabled: Boolean = true, type: String = "chat") =
        ModelInfo(name = id, id = id, description = "", enabled = enabled, type = type)

    private fun speakerRequest() = StoryRouterRequest(emptyList(), listOf(StoryRouterCandidate("actor", "甲")))

    private fun model(id: String, type: ProtocolType) = ResolvedProviderModel(
        modelId = id, remoteModelId = "$id-remote", providerId = "synthetic", providerName = "测试",
        config = UnifiedProviderConfig(type, "https://theater.example", "", "$id-remote"),
    )
}
