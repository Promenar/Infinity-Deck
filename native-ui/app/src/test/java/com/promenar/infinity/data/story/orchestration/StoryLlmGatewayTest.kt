package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.generation.ChatProviderRouteGate
import com.promenar.infinity.data.remote.ProviderRequestRouter
import com.promenar.infinity.data.remote.ProviderResolution
import com.promenar.infinity.data.remote.ResolvedProviderModel
import com.promenar.infinity.data.remote.UnifiedLlmClient
import com.promenar.infinity.data.remote.UnifiedProviderConfig
import com.promenar.infinity.data.remote.protocol.*
import com.promenar.infinity.data.remote.provider.LlmProvider
import com.promenar.infinity.data.tailnet.TailnetConnectGate
import com.promenar.infinity.data.tailnet.TailnetConnectResult
import com.promenar.infinity.domain.generation.CompletionReason
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

class StoryLlmGatewayTest {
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
        assertTrue(events.last() is StoryLlmEvent.Error)
        coVerify(exactly = 0) { protocol.sendPrompt(any()) }
    }

    private fun model(id: String, type: ProtocolType) = ResolvedProviderModel(
        modelId = id, remoteModelId = "$id-remote", providerId = "synthetic", providerName = "测试",
        config = UnifiedProviderConfig(type, "https://theater.example", "", "$id-remote"),
    )
}
