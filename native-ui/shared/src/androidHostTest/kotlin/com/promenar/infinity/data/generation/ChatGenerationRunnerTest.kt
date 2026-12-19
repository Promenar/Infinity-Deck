package com.promenar.infinity.data.generation

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.domain.generation.GenerationChunk
import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationFailureCode
import com.promenar.infinity.domain.generation.GenerationFailureCodec
import com.promenar.infinity.domain.generation.GenerationFailedException
import com.promenar.infinity.domain.generation.GenerationEvent
import com.promenar.infinity.domain.generation.GenerationPhase
import com.promenar.infinity.domain.generation.GenerationPreparationOutcome
import com.promenar.infinity.domain.generation.GenerationRequest
import com.promenar.infinity.domain.generation.GenerationRuntimePolicy
import com.promenar.infinity.domain.generation.GenerationSnapshot
import com.promenar.infinity.domain.generation.GenerationToolDecision
import com.promenar.infinity.domain.generation.GenerationToolCall
import com.promenar.infinity.domain.generation.GenerationToolBudget
import com.promenar.infinity.domain.generation.GenerationToolUsage
import com.promenar.infinity.domain.generation.GenerationTerminalStatus
import com.promenar.infinity.domain.generation.CompletionReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.yield
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.junit.Test

class ChatGenerationRunnerTest {
    @Test fun `Runner自身限制上下文补救次数不依赖运行时实现`() = runTest {
        val failure = GenerationFailure(GenerationFailureCode.CONTEXT_LIMIT,
            mapOf(GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UPSTREAM"))
        val base = FakeRuntime(listOf(flowOf(GenerationChunk.Failure(failure))))
        val runtime = object : ChatGenerationRuntime by base {
            override suspend fun recoverContextLimit(request: GenerationRequest, failure: GenerationFailure, beforeRetry: suspend () -> Unit): Boolean {
                beforeRetry()
                return true
            }
        }
        val thrown = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()
        assertThat((thrown as GenerationFailedException).failure.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
        assertThat(base.streamAttempts).isEqualTo(2)
        assertThat(base.terminals).containsExactly(GenerationTerminalStatus.ERROR)
    }
    @Test fun `原生超限允许逐张回退后继续请求`() = runTest {
        val error = com.promenar.infinity.data.local.inference.LocalPromptException(
            com.promenar.infinity.data.local.inference.LocalPromptResult(
                com.promenar.infinity.data.local.inference.NativePromptStatus.CONTEXT_OVERFLOW, 9000, 9500, 8192,
            ), 3,
        )
        val failure = checkNotNull(com.promenar.infinity.data.remote.protocol.ProtocolContextLimit.localFailure(error))
        var requests = 0
        val base = FakeRuntime(listOf(flow {
            requests++
            if (requests <= 2) {
                emit(GenerationChunk.Failure(failure))
            } else {
                emit(GenerationChunk.Text("完成"))
                emit(GenerationChunk.Completed(CompletionReason.END_TURN))
            }
        }))
        var recovered = 0
        val runtime = object : ChatGenerationRuntime by base {
            override suspend fun recoverContextLimit(request: GenerationRequest, failure: GenerationFailure, beforeRetry: suspend () -> Unit): Boolean {
                beforeRetry()
                recovered++
                return recovered <= 2
            }
        }
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(recovered).isEqualTo(2)
        assertThat(base.streamAttempts).isEqualTo(3)
        assertThat(base.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test fun `上游超限先回退部分输出再唯一补救且重试正文不重复`() = runTest {
        var requests = 0
        val failure = GenerationFailure(GenerationFailureCode.CONTEXT_LIMIT,
            mapOf(GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UPSTREAM"))
        val runtime = FakeRuntime(listOf(flow {
            requests++
            if (requests == 1) {
                emit(GenerationChunk.Text("半截回复"))
                emit(GenerationChunk.Failure(failure))
            } else {
                emit(GenerationChunk.Text("完整回复"))
                emit(GenerationChunk.Completed(CompletionReason.END_TURN))
            }
        })).apply { contextRecoveryEnabled = true }
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(requests).isEqualTo(2)
        assertThat(runtime.contextRecoveries).isEqualTo(1)
        assertThat(runtime.recoverySnapshots.single().content).isEmpty()
        assertThat(runtime.recoverySnapshots.single().failure).isNull()
        assertThat(runtime.persisted.last().content).isEqualTo("完整回复")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test fun `补救请求仍超限时终止且不进入普通网络重试`() = runTest {
        val failure = GenerationFailure(GenerationFailureCode.CONTEXT_LIMIT,
            mapOf(GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UPSTREAM"))
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.Failure(failure)))).apply { contextRecoveryEnabled = true }
        val thrown = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()
        assertThat((thrown as GenerationFailedException).failure.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
        assertThat(runtime.streamAttempts).isEqualTo(2)
        assertThat(runtime.contextRecoveries).isEqualTo(1)
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.ERROR)
        assertThat(runtime.persisted.last().failure?.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
    }

    @Test fun `回退后补救抛异常时恢复已收到的部分回复`() = runTest {
        val failure = GenerationFailure(GenerationFailureCode.CONTEXT_LIMIT,
            mapOf(GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UPSTREAM"))
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.Text("部分回复"), GenerationChunk.Failure(failure)))).apply {
            contextRecoveryEnabled = true
            contextRecoveryFailure = java.io.IOException("补救持久化失败")
        }
        val thrown = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()
        assertThat((thrown as GenerationFailedException).failure.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
        assertThat(runtime.contextRecoveries).isEqualTo(1)
        assertThat(runtime.persisted.last().content).isEqualTo("部分回复")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.ERROR)
    }

    @Test fun `未达补救预算且恢复写入失败时仍保留原输出与上下文原因`() = runTest {
        val failure = GenerationFailure(GenerationFailureCode.CONTEXT_LIMIT,
            mapOf(GenerationFailure.KEY_CONTEXT_LIMIT_REASON to "UPSTREAM"))
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.Text("已收到的回复"), GenerationChunk.Failure(failure)))).apply {
            contextRecoveryEnabled = true
            contextRecoverySucceeds = false
            failFailureSnapshotRestore = true
        }
        val thrown = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()
        assertThat((thrown as GenerationFailedException).failure.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
        assertThat(runtime.streamAttempts).isEqualTo(1)
        // 失败快照回写失败时，内存快照已回到失败现场，由终态写入保留原输出与原因。
        assertThat(runtime.terminalSnapshots.last().content).isEqualTo("已收到的回复")
        assertThat(runtime.terminalSnapshots.last().failure?.code).isEqualTo(GenerationFailureCode.CONTEXT_LIMIT)
    }

    @Test
    fun `工具结果提交后排队注入同一循环并继续生成`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("call", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
        ), flowOf(GenerationChunk.Text("不应续写"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.toolDecisions += GenerationToolDecision.CONTINUE
        runtime.yieldAtBoundary = true
        val events = mutableListOf<GenerationEvent>()
        ChatGenerationRunner(runtime).run(request(), events::add)
        assertThat(runtime.streamAttempts).isEqualTo(2)
        assertThat(runtime.handledToolRounds).isEqualTo(1)
        assertThat(events.filterIsInstance<GenerationEvent.TargetChanged>().map { it.assistantMessageId })
            .containsExactly("assistant-next")
        assertThat(runtime.streamRequests.last().userMessageId).isEqualTo("steered-user")
        assertThat(runtime.persisted.last().content).isEqualTo("不应续写")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
        assertThat(runtime.yieldChecks).isEqualTo(2)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.COMPLETED)
    }

    @Test
    fun `纯文字结束边界同样注入排队`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.Text("完成"), GenerationChunk.Completed(CompletionReason.END_TURN)),
            flowOf(GenerationChunk.Text("新指令回复"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.yieldAtBoundary = true
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(runtime.yieldChecks).isEqualTo(2)
        assertThat(runtime.streamAttempts).isEqualTo(2)
        assertThat(runtime.persisted.last().content).isEqualTo("新指令回复")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test fun `普通排队在工具批末和END_TURN各送队首一条`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
            com.promenar.infinity.data.chat.queue.QueuedMessage("one", "第一条", createdAt = 0),
            com.promenar.infinity.data.chat.queue.QueuedMessage("two", "第二条", createdAt = 1))))
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("a", "search", "{}"), GenerationChunk.ToolCall("b", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("a", "b"))),
            flowOf(GenerationChunk.Text("第一条答复"), GenerationChunk.Completed(CompletionReason.END_TURN)),
            flowOf(GenerationChunk.Text("第二条答复"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.pendingQueue = queue
        runtime.toolDecisions += GenerationToolDecision.CONTINUE
        runtime.onTools = { assertThat(queue.value.items.map { it.id }).containsExactly("one", "two").inOrder() }
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(runtime.handledCalls).containsExactly("a", "b").inOrder()
        assertThat(runtime.streamRequests.map { it.userMessageId }).containsExactly("user", "one", "two").inOrder()
        assertThat(queue.value.items).isEmpty()
        assertThat(runtime.interrupted).isEmpty()
    }

    @Test fun `插队取消未结束Provider流并保留正文思考和调用配对`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState())
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        var streamClosed = false
        val runtime = FakeRuntime(listOf(flow {
            try {
                emit(GenerationChunk.Text("部分正文"))
                emit(GenerationChunk.Thinking("部分思考"))
                emit(GenerationChunk.ToolCall("unfinished", "search", "{\"query\":"))
                started.complete(Unit)
                awaitCancellation()
            } finally { streamClosed = true }
        }, flowOf(GenerationChunk.Text("新指令答复"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.pendingQueue = queue
        val running = launch { ChatGenerationRunner(runtime).run(request()) {} }
        started.await()
        queue.value = com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
            com.promenar.infinity.data.chat.queue.QueuedMessage("urgent", "新指令", createdAt = 0, steering = true)))
        running.join()
        assertThat(running.isCancelled).isFalse()
        assertThat(streamClosed).isTrue()
        assertThat(runtime.interrupted.single().content).isEqualTo("部分正文")
        assertThat(runtime.interrupted.single().reasoning).isEqualTo("部分思考")
        assertThat(runtime.interrupted.single().toolCalls.single().arguments).isEqualTo("{}")
        assertThat(runtime.rejectedCalls).containsExactly("unfinished")
        assertThat(runtime.handledCalls).isEmpty()
        assertThat(runtime.streamRequests.map { it.userMessageId }).containsExactly("user", "urgent").inOrder()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test fun `插队打断后认领为空立即取消且不重新请求旧输入`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState())
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        val runtime = FakeRuntime(listOf(flow {
            emit(GenerationChunk.Text("部分正文"))
            emit(GenerationChunk.Thinking("部分思考"))
            started.complete(Unit)
            awaitCancellation()
        }))
        runtime.pendingQueue = queue
        runtime.rejectSteeringClaim = true
        val events = mutableListOf<GenerationEvent>()
        var failure: Throwable? = null
        val operation = launch { failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull() }
        started.await()
        queue.value = com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
            com.promenar.infinity.data.chat.queue.QueuedMessage("urgent", "插队", createdAt = 0, steering = true)))
        operation.join()
        assertThat(failure).isInstanceOf(CancellationException::class.java)
        assertThat(runtime.streamAttempts).isEqualTo(1)
        assertThat(runtime.steeringClaims).isEqualTo(1)
        assertThat(runtime.boundaryClaims).isEqualTo(0)
        assertThat(events.filterIsInstance<GenerationEvent.TargetChanged>()).isEmpty()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.CANCELLED)
        assertThat(runtime.resourceReleases).containsExactly(false)
        assertThat(runtime.persisted.last().content).isEqualTo("部分正文")
        assertThat(runtime.persisted.last().reasoning).isEqualTo("部分思考")
        assertThat(queue.value.items.single().id).isEqualTo("urgent")
    }

    @Test fun `同步END_TURN与插队同时就绪时认领插队入口`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState())
        val runtime = FakeRuntime(listOf(flow {
            emit(GenerationChunk.Text("本步正文"))
            queue.value = com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
                com.promenar.infinity.data.chat.queue.QueuedMessage("urgent", "插队", createdAt = 0, steering = true)))
            emit(GenerationChunk.Completed(CompletionReason.END_TURN))
        }, flowOf(GenerationChunk.Text("新指令答复"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.pendingQueue = queue
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(runtime.steeringClaims).isEqualTo(1)
        assertThat(runtime.boundaryClaims).isEqualTo(1)
        assertThat(runtime.streamRequests.map { it.userMessageId }).containsExactly("user", "urgent").inOrder()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test fun `工具批末插队认领为空也结束而不重发旧请求`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState())
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.ToolCall("call", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")))))
        runtime.pendingQueue = queue
        runtime.rejectSteeringClaim = true
        runtime.toolDecisions += GenerationToolDecision.CONTINUE
        runtime.onTools = { queue.value = com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
            com.promenar.infinity.data.chat.queue.QueuedMessage("urgent", "插队", createdAt = 0, steering = true))) }
        val events = mutableListOf<GenerationEvent>()
        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()
        assertThat(failure).isInstanceOf(CancellationException::class.java)
        assertThat(runtime.streamAttempts).isEqualTo(1)
        assertThat(runtime.steeringClaims).isEqualTo(1)
        assertThat(events.filterIsInstance<GenerationEvent.TargetChanged>()).isEmpty()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.CANCELLED)
    }

    @Test fun `插队到达审批创建窗口时先关闭等待再注入`() = runTest {
        val queue = kotlinx.coroutines.flow.MutableStateFlow(com.promenar.infinity.data.chat.queue.ComposerQueueState())
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.ToolCall("approval", "write", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("approval"))),
            flowOf(GenerationChunk.Text("新答复"), GenerationChunk.Completed(CompletionReason.END_TURN))))
        runtime.pendingQueue = queue
        runtime.toolDecisions += GenerationToolDecision.WAIT_FOR_APPROVAL
        runtime.onTools = { queue.value = com.promenar.infinity.data.chat.queue.ComposerQueueState(items = listOf(
            com.promenar.infinity.data.chat.queue.QueuedMessage("urgent", "新指令", createdAt = 0, steering = true))) }
        val events = mutableListOf<GenerationEvent>()
        ChatGenerationRunner(runtime).run(request(), events::add)
        assertThat(events.phases()).doesNotContain(GenerationPhase.WAITING_APPROVAL)
        assertThat(events.phases()).doesNotContain(GenerationPhase.WAITING_INPUT)
        assertThat(runtime.closedPending).containsExactly("approval")
        assertThat(runtime.streamRequests.map { it.userMessageId }).containsExactly("user", "urgent").inOrder()
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `显式完成后上游迟到的失败分片不得污染成功终态`() = runTest {
        val lateFailure = GenerationFailure(
            code = GenerationFailureCode.NETWORK,
            technical = "late provider failure",
        )
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("done"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
            GenerationChunk.Failure(lateFailure),
        )))
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(runtime.persisted.last().content).isEqualTo("done")
        assertThat(runtime.persisted.last().failure).isNull()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.COMPLETED)
    }

    @Test
    fun `固定阶段顺序且每个流分片持久化并在完成时flush`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("A"),
            GenerationChunk.Text("B"),
            GenerationChunk.Thinking("R"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        )))
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases()).containsExactly(
            GenerationPhase.PREPARING,
            GenerationPhase.BUILDING_CONTEXT,
            GenerationPhase.CONNECTING,
            GenerationPhase.THINKING,
            GenerationPhase.STREAMING,
            GenerationPhase.POST_PROCESSING,
            GenerationPhase.COMPLETED,
        ).inOrder()
        assertThat(runtime.persisted.map { it.content to it.reasoning })
            .containsExactly("A" to "", "AB" to "", "AB" to "R").inOrder()
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `工具等待完成后继续下一轮流`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("tool-1", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1")),
            ),
            flowOf(GenerationChunk.Text("continued"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply { toolDecisions += GenerationToolDecision.CONTINUE }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases()).containsExactly(
            GenerationPhase.PREPARING, GenerationPhase.BUILDING_CONTEXT,
            GenerationPhase.CONNECTING, GenerationPhase.THINKING, GenerationPhase.STREAMING,
            GenerationPhase.EXECUTING_TOOLS,
            GenerationPhase.BUILDING_CONTEXT,
            GenerationPhase.CONNECTING, GenerationPhase.THINKING, GenerationPhase.STREAMING,
            GenerationPhase.POST_PROCESSING, GenerationPhase.COMPLETED,
        ).inOrder()
        assertThat(runtime.streamAttempts).isEqualTo(2)
        assertThat(runtime.persisted.last().toolCalls).isEmpty()
        assertThat(runtime.persisted.last().failure).isNull()
        assertThat(runtime.flushCount).isEqualTo(2)
        assertThat(events.filterIsInstance<GenerationEvent.TargetChanged>().map { it.assistantMessageId })
            .containsExactly("assistant-next")
    }

    @Test
    fun `流式工具调用参数首个分片即进入STREAMING且每片增量持久化`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("tool-1", "write_file", "{\"path\":"),
                GenerationChunk.ToolCall("tool-1", "", "\"a.kt\",\"content\":"),
                GenerationChunk.ToolCall("tool-1", "", "\"hello\"}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1")),
            ),
            flowOf(GenerationChunk.Text("ok"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply { toolDecisions += GenerationToolDecision.CONTINUE }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        val round1Phases = events.phases().takeWhile { it != GenerationPhase.EXECUTING_TOOLS }
        assertThat(round1Phases).containsExactly(
            GenerationPhase.PREPARING,
            GenerationPhase.BUILDING_CONTEXT,
            GenerationPhase.CONNECTING,
            GenerationPhase.THINKING,
            GenerationPhase.STREAMING,
        ).inOrder()
        assertThat(runtime.persisted.take(3).map { it.toolCalls.single().arguments }).containsExactly(
            "{\"path\":",
            "{\"path\":\"a.kt\",\"content\":",
            "{\"path\":\"a.kt\",\"content\":\"hello\"}",
        ).inOrder()
    }

    @Test
    fun `等待人工工具审批时flush并停在等待阶段`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("tool-1", "write", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1")),
            ),
        )).apply { toolDecisions += GenerationToolDecision.WAIT_FOR_APPROVAL }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases().takeLast(2))
            .containsExactly(GenerationPhase.EXECUTING_TOOLS, GenerationPhase.WAITING_APPROVAL)
            .inOrder()
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.terminals).isEmpty()
        assertThat(runtime.resourceReleases).containsExactly(true)
        assertThat(runtime.flushCountsAtRelease).containsExactly(1)
    }

    @Test
    fun `等待用户回答时flush并停在等待阶段`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("tool-1", "ask_user", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1")),
            ),
        )).apply { toolDecisions += GenerationToolDecision.WAIT_FOR_INPUT }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases().takeLast(2))
            .containsExactly(GenerationPhase.EXECUTING_TOOLS, GenerationPhase.WAITING_INPUT).inOrder()
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.terminals).isEmpty()
        assertThat(runtime.resourceReleases).containsExactly(true)
        assertThat(runtime.flushCountsAtRelease).containsExactly(1)
    }

    @Test
    fun `已有部分文本后收到Failure仍落ERROR且不进入完成态`() = runTest {
        val streamFailure = GenerationFailure(
            code = GenerationFailureCode.TIMEOUT,
            formatArgs = emptyMap(),
            technical = "stream broken",
        )
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("partial"),
            GenerationChunk.Failure(streamFailure),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        )))
        val events = mutableListOf<GenerationEvent>()

        val executionFailure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(executionFailure).isInstanceOf(GenerationFailedException::class.java)
        assertThat((executionFailure as GenerationFailedException).failure).isSameInstanceAs(streamFailure)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.FAILED)
        assertThat(events.phases()).doesNotContain(GenerationPhase.COMPLETED)
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.ERROR)
        assertThat(runtime.persisted.last().content).isEqualTo("partial")
        assertThat(runtime.persisted.last().failure).isEqualTo(streamFailure)
        assertThat(runtime.persisted.last().failure?.code).isEqualTo(GenerationFailureCode.TIMEOUT)
        assertThat(runtime.persisted.last().failure?.technical).isEqualTo("stream broken")
    }

    @Test
    fun `失败时标记FAILED并flush`() = runTest {
        val runtime = FakeRuntime(listOf(flow { throw IllegalStateException("network") }))
        val events = mutableListOf<GenerationEvent>()

        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(IllegalStateException::class.java)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.FAILED)
        assertThat(runtime.flushCount).isEqualTo(1)
    }

    @Test
    fun `业务异常后终态持久化失败发布PERSISTENCE_FAILED且保留原异常`() = runTest {
        val original = IllegalStateException("network")
        val runtime = FakeRuntime(listOf(flow { throw original })).apply {
            terminalFailure = IllegalStateException("terminal db")
        }
        val events = mutableListOf<GenerationEvent>()

        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(failure).isSameInstanceAs(original)
        val persistence = events.filterIsInstance<GenerationEvent.PersistenceFailed>().single()
        assertThat(persistence.failure.code).isEqualTo(GenerationFailureCode.PERSISTENCE)
        assertThat(persistence.failure.technical).isEqualTo("terminal db")
        assertThat(persistence.originalCause).isSameInstanceAs(original)
        assertThat(persistence.persistenceCause.message).isEqualTo("terminal db")
        assertThat(persistence.persistenceCause.suppressed.asList()).contains(original)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.PERSISTENCE_FAILED)
        assertThat(GenerationFailureCodec.encode(persistence.failure))
            .doesNotContain("terminal db")
        assertThat(events.phases()).doesNotContain(GenerationPhase.FAILED)
        assertThat(runtime.flushCount).isEqualTo(1)
    }

    @Test
    fun `成功结果终态持久化失败不得发布COMPLETED`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("done"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        ))).apply {
            terminalFailure = IllegalStateException("missing row")
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases().last()).isEqualTo(GenerationPhase.PERSISTENCE_FAILED)
        assertThat(events.phases()).doesNotContain(GenerationPhase.COMPLETED)
        assertThat(events.filterIsInstance<GenerationEvent.PersistenceFailed>().single().failure.code)
            .isEqualTo(GenerationFailureCode.PERSISTENCE)
        assertThat(events.filterIsInstance<GenerationEvent.PersistenceFailed>().single().failure.technical)
            .isEqualTo("missing row")
    }

    @Test
    fun `CONTINUE轮次强刷重试仍失败时停止下一轮并发布PERSISTENCE_FAILED`() = runTest {
        val runtime = FakeRuntime(
            listOf(flowOf(
                GenerationChunk.ToolCall("call", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
            )),
        ).apply {
            toolDecisions += GenerationToolDecision.CONTINUE
            flushFailuresRemaining = 2
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(runtime.streamAttempts).isEqualTo(1)
        assertThat(runtime.flushCount).isEqualTo(2)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.PERSISTENCE_FAILED)
        assertThat(events.phases()).doesNotContain(GenerationPhase.COMPLETED)
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `续轮上下文已处理失败时释放工具资源且不留下审批租约`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("call", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
        ))).apply {
            toolDecisions += GenerationToolDecision.CONTINUE
            preparationOutcomes += GenerationPreparationOutcome.Ready
            preparationOutcomes += GenerationPreparationOutcome.Handled(GenerationFailure.unknown("continuation"))
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(runtime.streamAttempts).isEqualTo(1)
        assertThat(runtime.terminals).isEmpty()
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.FAILED)
        assertThat(runtime.resourceReleases).containsExactly(false)
        assertThat(runtime.flushCount).isEqualTo(2)
    }

    @Test
    fun `审批等待持久化失败时释放工具资源而不暂停保留`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("call", "write", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
        ))).apply {
            toolDecisions += GenerationToolDecision.WAIT_FOR_APPROVAL
            flushFailuresRemaining = 1
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases()).contains(GenerationPhase.WAITING_APPROVAL)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.PERSISTENCE_FAILED)
        assertThat(runtime.resourceReleases).containsExactly(false)
        assertThat(runtime.flushCount).isEqualTo(1)
    }

    @Test
    fun `审批持久化失败后释放错误附加到原持久化失败`() = runTest {
        val releaseFailure = IllegalStateException("resource-release")
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("call", "write", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
        ))).apply {
            toolDecisions += GenerationToolDecision.WAIT_FOR_APPROVAL
            flushFailuresRemaining = 1
            resourceReleaseFailure = releaseFailure
        }
        val events = mutableListOf<GenerationEvent>()

        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(failure).isNull()
        val persistence = events.filterIsInstance<GenerationEvent.PersistenceFailed>().single()
        assertThat(persistence.persistenceCause.suppressed.toList()).contains(releaseFailure)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.PERSISTENCE_FAILED)
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `审批强刷期间用户取消后释放资源而不留下等待租约`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.ToolCall("call", "write", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call")),
        ))).apply {
            toolDecisions += GenerationToolDecision.WAIT_FOR_APPROVAL
            suspendFlush = true
        }
        val events = mutableListOf<GenerationEvent>()
        val job = launch { ChatGenerationRunner(runtime).run(request(), events::add) }
        yield()
        yield()
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.flushCompleted).isFalse()

        job.cancel()
        job.join()

        assertThat(runtime.flushCompleted).isTrue()
        assertThat(runtime.resourceReleases).containsExactly(false)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.CANCELLED)
    }

    @Test
    fun `释放失败不得跳过最终flush或覆盖用户取消`() = runTest {
        val original = CancellationException("user-cancelled")
        val releaseFailure = IllegalStateException("resource-release")
        val runtime = FakeRuntime(listOf(flow { throw original })).apply {
            terminalFailure = CancellationException("terminal-cleanup")
            resourceReleaseFailure = releaseFailure
        }

        val failure = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()

        assertThat(failure).isSameInstanceAs(original)
        assertThat(original.suppressed.toList()).contains(releaseFailure)
        assertThat(runtime.resourceReleases).containsExactly(false)
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.flushCompleted).isTrue()
    }

    @Test
    fun `释放失败只作为原生成失败的suppressed`() = runTest {
        val original = IllegalStateException("provider-failure")
        val releaseFailure = IllegalStateException("resource-release")
        val runtime = FakeRuntime(listOf(flow { throw original })).apply {
            resourceReleaseFailure = releaseFailure
        }

        val failure = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()

        assertThat(failure).isSameInstanceAs(original)
        assertThat(original.suppressed.toList()).contains(releaseFailure)
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `成功生成后的释放错误在完成flush后向上传播`() = runTest {
        val releaseFailure = IllegalStateException("resource-release")
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("answer"), GenerationChunk.Completed(CompletionReason.END_TURN),
        ))).apply { resourceReleaseFailure = releaseFailure }

        val failure = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()

        assertThat(generateSequence(failure) { it.cause }.last()).isSameInstanceAs(releaseFailure)
        assertThat(runtime.flushCompleted).isTrue()
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `失败与取消时observer异常只作为suppressed且不阻断flush`() = runTest {
        val originalFailure = IllegalStateException("network")
        val failedRuntime = FakeRuntime(listOf(flow { throw originalFailure }))
        val failed = runCatching {
            ChatGenerationRunner(failedRuntime).run(request()) { event ->
                if (event is GenerationEvent.PhaseChanged && event.phase == GenerationPhase.FAILED) {
                    throw IllegalStateException("failed observer")
                }
            }
        }.exceptionOrNull()
        assertThat(failed).isSameInstanceAs(originalFailure)
        assertThat(failed!!.suppressed.map { it.message }).contains("failed observer")
        assertThat(failedRuntime.flushCount).isEqualTo(1)

        val cancelledRuntime = FakeRuntime(listOf(flow { throw CancellationException("cancel") }))
        val cancelled = runCatching {
            ChatGenerationRunner(cancelledRuntime).run(request()) { event ->
                if (event is GenerationEvent.PhaseChanged && event.phase == GenerationPhase.CANCELLED) {
                    throw IllegalStateException("cancel observer")
                }
            }
        }.exceptionOrNull()
        assertThat(cancelled).isInstanceOf(CancellationException::class.java)
        assertThat(cancelled!!.suppressed.map { it.message }).contains("cancel observer")
        assertThat(cancelledRuntime.flushCount).isEqualTo(1)
    }

    @Test
    fun `observer 自身抛出 CancellationException 时必须原样传播`() = runTest {
        val observerCancellation = CancellationException("observer cancelled")
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("done"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        )))

        val failure = runCatching {
            ChatGenerationRunner(runtime).run(request()) { event ->
                if (event == GenerationEvent.PhaseChanged(GenerationPhase.PREPARING)) {
                    throw observerCancellation
                }
            }
        }.exceptionOrNull()

        assertThat(failure).isSameInstanceAs(observerCancellation)
        assertThat(runtime.providerCancelCount).isEqualTo(1)
        assertThat(runtime.flushCount).isEqualTo(1)
    }

    @Test
    fun `SUCCESS后COMPLETED observer异常不得重标ERROR`() = runTest {
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("done"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        )))

        val failure = runCatching {
            ChatGenerationRunner(runtime).run(request()) { event ->
                if (event is GenerationEvent.PhaseChanged && event.phase == GenerationPhase.COMPLETED) {
                    throw IllegalStateException("observer gone")
                }
            }
        }.exceptionOrNull()

        assertThat(failure).isNull()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
        assertThat(runtime.flushCount).isEqualTo(1)
    }

    @Test
    fun `成功终态严格按mark再flush再COMPLETED发布`() = runTest {
        val trace = mutableListOf<String>()
        val runtime = FakeRuntime(listOf(flowOf(
            GenerationChunk.Text("done"),
            GenerationChunk.Completed(CompletionReason.END_TURN),
        )), trace)

        ChatGenerationRunner(runtime).run(request()) { event ->
            if (event is GenerationEvent.PhaseChanged) trace += "phase:${event.phase}"
        }

        assertThat(trace.takeLast(3)).containsExactly(
            "terminal:SUCCESS",
            "flush",
            "phase:COMPLETED",
        ).inOrder()
    }

    @Test
    fun `上下文或路由错误已由adapter处理时停止连接并flush`() = runTest {
        val handledFailure = GenerationFailure.unknown(technical = "handled failure")
        val runtime = FakeRuntime(listOf(flowOf(GenerationChunk.Completed(CompletionReason.END_TURN)))).apply {
            preparationOutcome = GenerationPreparationOutcome.Handled(handledFailure)
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(events.phases()).containsExactly(
            GenerationPhase.PREPARING, GenerationPhase.BUILDING_CONTEXT, GenerationPhase.FAILED,
        ).inOrder()
        val rejected = events.filterIsInstance<GenerationEvent.Rejected>().single()
        assertThat(rejected.failure.code).isEqualTo(GenerationFailureCode.UNKNOWN)
        assertThat(rejected.failure.technical).isEqualTo("handled failure")
        assertThat(GenerationFailureCodec.encode(rejected.failure))
            .doesNotContain("handled failure")
        assertThat(runtime.streamAttempts).isEqualTo(0)
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.terminals).isEmpty()
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `取消传递到provider Flow并标记CANCELLED且flush`() = runTest {
        var providerCancelled = false
        val cancellingFlow = flow<GenerationChunk> {
            try {
                emit(GenerationChunk.Text("partial"))
                throw CancellationException("stop")
            } finally {
                providerCancelled = true
            }
        }
        val runtime = FakeRuntime(listOf(cancellingFlow))
        val events = mutableListOf<GenerationEvent>()

        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(CancellationException::class.java)
        assertThat(providerCancelled).isTrue()
        assertThat(runtime.providerCancelCount).isEqualTo(1)
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.CANCELLED)
        assertThat(runtime.flushCount).isEqualTo(1)
        assertThat(runtime.persisted.last().content).isEqualTo("partial")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.CANCELLED)
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `外部取消时挂起中的终态flush在NonCancellable内完成`() = runTest {
        val runtime = FakeRuntime(listOf(flow { awaitCancellation() })).apply {
            suspendFlush = true
            suspendResourceRelease = true
        }
        val events = mutableListOf<GenerationEvent>()
        val job = launch { ChatGenerationRunner(runtime).run(request(), events::add) }
        yield()

        job.cancel()
        job.join()

        assertThat(runtime.flushCompleted).isTrue()
        assertThat(events.phases().last()).isEqualTo(GenerationPhase.CANCELLED)
        assertThat(runtime.resourceReleaseCompleted).isTrue()
        assertThat(runtime.resourceReleases).containsExactly(false)
    }

    @Test
    fun `审批前已消耗的工具轮次计入预算，恢复后首个超额轮即转入收尾`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("call-1", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call-1")),
            ),
            flowOf(
                GenerationChunk.Text("summary"),
                GenerationChunk.Completed(CompletionReason.END_TURN),
            ),
        )).apply {
            budget = GenerationToolBudget(maxRounds = 2)
            consumed = GenerationToolUsage(rounds = 2, calls = 2)
        }

        ChatGenerationRunner(runtime).run(request()) {}

        assertThat(runtime.rejectedCalls).containsExactly("call-1")
        assertThat(runtime.handledToolRounds).isEqualTo(0)
        assertThat(runtime.finalAnswerModeEntered).isTrue()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test
    fun `工具轮次后空正文结束时提醒一次并在同一回复上重新请求`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(GenerationChunk.ToolCall("tool-1", "search", "{}"), GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1"))),
            flowOf(GenerationChunk.Completed(CompletionReason.END_TURN)),
            flowOf(GenerationChunk.Text("结果如下"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply {
            toolDecisions += GenerationToolDecision.CONTINUE
            replyReminderSupported = true
        }
        val events = mutableListOf<GenerationEvent>()

        ChatGenerationRunner(runtime).run(request(), events::add)

        assertThat(runtime.streamAttempts).isEqualTo(3)
        assertThat(runtime.replyReminders).isEqualTo(1)
        assertThat(runtime.persisted.last().content).isEqualTo("结果如下")
        // 提醒重发沿用续轮创建的回复，不再新建占位。
        assertThat(events.filterIsInstance<GenerationEvent.TargetChanged>().map { it.assistantMessageId })
            .containsExactly("assistant-next")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.SUCCESS)
    }

    @Test
    fun `空正文提醒每次生成只发一次，无工具轮次或不支持时不提醒`() = runTest {
        val toolRound = flowOf(GenerationChunk.ToolCall("tool-1", "search", "{}"), GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("tool-1")))
        val empty = { flowOf<GenerationChunk>(GenerationChunk.Completed(CompletionReason.END_TURN)) }
        val twice = FakeRuntime(listOf(toolRound, empty(), empty())).apply {
            toolDecisions += GenerationToolDecision.CONTINUE
            replyReminderSupported = true
        }
        val failed = runCatching { ChatGenerationRunner(twice).run(request()) {} }.exceptionOrNull()
        assertThat((failed as GenerationFailedException).failure.code).isEqualTo(GenerationFailureCode.EMPTY_REPLY)
        assertThat(twice.streamAttempts).isEqualTo(3)
        assertThat(twice.replyReminders).isEqualTo(1)
        assertThat(twice.terminals).containsExactly(GenerationTerminalStatus.ERROR)

        val unsupported = FakeRuntime(listOf(toolRound, empty())).apply { toolDecisions += GenerationToolDecision.CONTINUE }
        ChatGenerationRunner(unsupported).run(request()) {}
        assertThat(unsupported.streamAttempts).isEqualTo(2)

        val textOnly = FakeRuntime(listOf(flowOf(GenerationChunk.Text("完成"), GenerationChunk.Completed(CompletionReason.END_TURN))))
            .apply { replyReminderSupported = true }
        ChatGenerationRunner(textOnly).run(request()) {}
        assertThat(textOnly.replyReminders).isEqualTo(0)
    }

    @Test
    fun `收尾轮仍只返回工具调用时以工具预算失败结束而非空回答成功`() = runTest {
        val toolRound = { id: String ->
            flowOf(
                GenerationChunk.ToolCall(id, "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf(id)),
            )
        }
        val runtime = FakeRuntime(listOf(toolRound("call-1"), toolRound("call-2"))).apply {
            budget = GenerationToolBudget(maxRounds = 1)
            consumed = GenerationToolUsage(rounds = 1, calls = 1)
        }
        val events = mutableListOf<GenerationEvent>()

        val failure = runCatching { ChatGenerationRunner(runtime).run(request(), events::add) }.exceptionOrNull()

        assertThat(failure).isInstanceOf(GenerationFailedException::class.java)
        assertThat((failure as GenerationFailedException).failure.code)
            .isEqualTo(GenerationFailureCode.TOOL_BUDGET_EXHAUSTED)
        assertThat(runtime.rejectedCalls).containsExactly("call-1", "call-2").inOrder()
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.ERROR)
    }

    @Test
    fun `不限模式允许超过固定轮次与调用上限后执行工具`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.ToolCall("call-unlimited", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("call-unlimited")),
            ),
            flowOf(GenerationChunk.Text("done"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply {
            budget = GenerationToolBudget(maxRounds = 0, maxCalls = 0)
            consumed = GenerationToolUsage(rounds = 1_000, calls = 10_000)
            toolDecisions += GenerationToolDecision.CONTINUE
        }
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(runtime.handledToolRounds).isEqualTo(1)
        assertThat(runtime.rejectedCalls).isEmpty()
        assertThat(runtime.finalAnswerModeEntered).isFalse()
    }

    @Test
    fun `流式用量按轮累计并在token预算达到时拒绝工具进入收尾`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.Usage(10, 10, 20),
                GenerationChunk.Usage(50, 50, 100),
                GenerationChunk.ToolCall("budget-call", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("budget-call")),
            ),
            flowOf(GenerationChunk.Text("summary"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply { budget = GenerationToolBudget(maxTokens = 100) }
        val events = mutableListOf<GenerationEvent>()
        ChatGenerationRunner(runtime).run(request(), events::add)
        assertThat(runtime.rejectedCalls).containsExactly("budget-call")
        assertThat(runtime.handledToolRounds).isEqualTo(0)
        assertThat(runtime.finalAnswerModeEntered).isTrue()
        val progress = events.filterIsInstance<GenerationEvent.ProgressChanged>()
        assertThat(progress.any { it.progress.tokens == 100L && !it.progress.estimated }).isTrue()
    }

    @Test
    fun `无Usage时估算预算仍进入收尾且显示估算`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.Text("long".repeat(100)),
                GenerationChunk.ToolCall("estimated-call", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("estimated-call")),
            ),
            flowOf(GenerationChunk.Text("summary"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply { budget = GenerationToolBudget(maxTokens = 50) }
        val events = mutableListOf<GenerationEvent>()
        ChatGenerationRunner(runtime).run(request(), events::add)
        assertThat(runtime.finalAnswerModeEntered).isTrue()
        assertThat(events.filterIsInstance<GenerationEvent.ProgressChanged>().last().progress.estimated).isTrue()
    }

    @Test
    fun `重复调用停止时不执行触发调用并保持结果配对的拒绝路径`() = runTest {
        val streams = (1..3).map { n -> flowOf(
            GenerationChunk.ToolCall("repeat-$n", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("repeat-$n")),
        ) }
        val runtime = FakeRuntime(streams).apply {
            repeat(3) { toolDecisions += GenerationToolDecision.CONTINUE }
        }
        val failure = runCatching { ChatGenerationRunner(runtime).run(request()) {} }.exceptionOrNull()
        assertThat(failure).isInstanceOf(CancellationException::class.java)
        assertThat(runtime.handledToolRounds).isEqualTo(2)
        assertThat(runtime.rejectedCalls).containsExactly("repeat-3")
        assertThat(runtime.terminals).containsExactly(GenerationTerminalStatus.CANCELLED)
    }

    @Test
    fun `继续重复调用后重新计数且累计用量不重复累加同轮Usage`() = runTest {
        val streams = (1..6).map { n -> flowOf(
            GenerationChunk.Usage(1, 1, 2), GenerationChunk.Usage(5, 5, 10),
            GenerationChunk.ToolCall("repeat-$n", "search", "{}"),
            GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("repeat-$n")),
        ) } + flowOf(GenerationChunk.Text("done"), GenerationChunk.Completed(CompletionReason.END_TURN))
        val runtime = FakeRuntime(streams).apply {
            loopContinue = true
            repeat(6) { toolDecisions += GenerationToolDecision.CONTINUE }
        }
        val events = mutableListOf<GenerationEvent>()
        ChatGenerationRunner(runtime).run(request(), events::add)
        assertThat(runtime.loopPrompts).isEqualTo(2)
        assertThat(runtime.handledToolRounds).isEqualTo(6)
        assertThat(events.filterIsInstance<GenerationEvent.ProgressChanged>().any {
            it.progress.tokens == 60L && !it.progress.estimated
        }).isTrue()
    }

    @Test
    fun `后续Usage只报告输出时保留已报告输入并按合计触发预算`() = runTest {
        val runtime = FakeRuntime(listOf(
            flowOf(
                GenerationChunk.Usage(100, 1, 101),
                GenerationChunk.Usage(0, 5, 0),
                GenerationChunk.ToolCall("usage-partial", "search", "{}"),
                GenerationChunk.Completed(CompletionReason.TOOL_CALLS, listOf("usage-partial")),
            ),
            flowOf(GenerationChunk.Text("summary"), GenerationChunk.Completed(CompletionReason.END_TURN)),
        )).apply { budget = GenerationToolBudget(maxTokens = 105) }
        ChatGenerationRunner(runtime).run(request()) {}
        assertThat(runtime.rejectedCalls).containsExactly("usage-partial")
        assertThat(runtime.handledToolRounds).isEqualTo(0)
        assertThat(runtime.finalAnswerModeEntered).isTrue()
    }

    private fun request() = GenerationRequest(
        sessionId = "session",
        assistantMessageId = "assistant",
        userMessageId = "user",
        userContent = "hello",
        imageDataUrls = emptyList(),
        runtimePolicy = GenerationRuntimePolicy.BACKGROUND_ALLOWED,
    )

    private fun List<GenerationEvent>.phases() = filterIsInstance<GenerationEvent.PhaseChanged>().map { it.phase }

    private class FakeRuntime(
        private val streams: List<Flow<GenerationChunk>>,
        private val trace: MutableList<String> = mutableListOf(),
    ) : ChatGenerationRuntime {
        val persisted = mutableListOf<GenerationSnapshot>()
        var contextRecoveryEnabled = false
        var contextRecoveries = 0
        var contextRecoveryFailure: Throwable? = null
        var contextRecoverySucceeds = true
        var failFailureSnapshotRestore = false
        val terminalSnapshots = mutableListOf<GenerationSnapshot>()
        override suspend fun restoreContextSnapshot(request: GenerationRequest, snapshot: GenerationSnapshot) {
            if (snapshot.failure != null && failFailureSnapshotRestore) throw java.io.IOException("恢复写入失败")
            persist(request, snapshot)
        }
        private val contextRecovery = ContextLimitRecovery()
        val recoverySnapshots = mutableListOf<GenerationSnapshot>()
        override suspend fun recoverContextLimit(request: GenerationRequest, failure: GenerationFailure, beforeRetry: suspend () -> Unit): Boolean {
            if (!contextRecoveryEnabled) return false
            return contextRecovery.attempt(failure, false) {
                beforeRetry()
                recoverySnapshots += persisted.last()
                contextRecoveries++
                contextRecoveryFailure?.let { throw it }
                contextRecoverySucceeds
            }
        }
        val toolDecisions = ArrayDeque<GenerationToolDecision>()
        var yieldAtBoundary = false
        var yieldChecks = 0
        var pendingQueue: kotlinx.coroutines.flow.MutableStateFlow<com.promenar.infinity.data.chat.queue.ComposerQueueState>? = null
        val interrupted = mutableListOf<GenerationSnapshot>()
        val streamRequests = mutableListOf<GenerationRequest>()
        val handledCalls = mutableListOf<String>()
        val closedPending = mutableListOf<String>()
        var onTools: suspend () -> Unit = {}
        override suspend fun steeringContext(request: GenerationRequest) = pendingQueue?.let { com.promenar.infinity.data.exec.SteeringContext(it) }
        override suspend fun markStepInterrupted(request: GenerationRequest, snapshot: GenerationSnapshot) { interrupted += snapshot }
        override suspend fun interruptPendingTools(request: GenerationRequest, toolCalls: List<GenerationToolCall>): Boolean {
            closedPending += toolCalls.map { it.id }
            return true
        }
        var rejectSteeringClaim = false
        var steeringClaims = 0
        var boundaryClaims = 0
        override suspend fun injectSteering(request: GenerationRequest): GenerationRequest? {
            steeringClaims++
            if (rejectSteeringClaim) {
                check(steeringClaims == 1) { "空认领后不得再次认领或重发旧请求" }
                return null
            }
            return inject(request, true)
        }
        override suspend fun injectQueuedAtBoundary(request: GenerationRequest): GenerationRequest? {
            boundaryClaims++
            return inject(request, false)
        }
        private fun inject(request: GenerationRequest, steeringOnly: Boolean): GenerationRequest? {
            yieldChecks++
            pendingQueue?.let { queue ->
                val item = queue.value.items.firstOrNull { !steeringOnly || it.steering } ?: return null
                queue.value = queue.value.copy(items = queue.value.items.filterNot { it.id == item.id })
                return request.copy(userMessageId = item.id, userContent = item.text)
            }
            if (!yieldAtBoundary) return null
            yieldAtBoundary = false
            return request.copy(userMessageId = "steered-user", userContent = "新指令")
        }
        var streamAttempts = 0
        var flushCount = 0
        var providerCancelCount = 0
        var suspendFlush = false
        var flushCompleted = false
        var preparationOutcome: GenerationPreparationOutcome = GenerationPreparationOutcome.Ready
        val preparationOutcomes = ArrayDeque<GenerationPreparationOutcome>()
        val resourceReleases = mutableListOf<Boolean>()
        val flushCountsAtRelease = mutableListOf<Int>()
        var resourceReleaseFailure: Throwable? = null
        var suspendResourceRelease = false
        var resourceReleaseCompleted = false
        val terminals = mutableListOf<GenerationTerminalStatus>()
        var terminalFailure: Throwable? = null
        var flushFailuresRemaining = 0
        var nextAssistantId: String? = "assistant-next"
        var budget = GenerationToolBudget()
        var consumed = GenerationToolUsage()
        val rejectedCalls = mutableListOf<String>()
        var handledToolRounds = 0
        var finalAnswerModeEntered = false
        var replyReminderSupported = false
        var replyReminders = 0
        override fun requestReplyAfterEmptyTurn(request: GenerationRequest): Boolean {
            if (replyReminderSupported) replyReminders++
            return replyReminderSupported
        }
        var loopContinue = false
        var loopPrompts = 0
        override suspend fun confirmLoopContinuation(request: GenerationRequest): Boolean {
            loopPrompts++
            return loopContinue
        }

        override fun toolBudget(request: GenerationRequest): GenerationToolBudget = budget
        override suspend fun consumedToolUsage(request: GenerationRequest): GenerationToolUsage = consumed
        override suspend fun rejectToolCalls(
            request: GenerationRequest,
            toolCalls: List<GenerationToolCall>,
            reason: String,
        ) {
            rejectedCalls += toolCalls.map { it.id }
        }
        override fun enterFinalAnswerMode(request: GenerationRequest) {
            finalAnswerModeEntered = true
        }

        override suspend fun prepare(request: GenerationRequest) = Unit
        override suspend fun buildContext(request: GenerationRequest) =
            preparationOutcomes.removeFirstOrNull() ?: preparationOutcome
        override suspend fun stream(request: GenerationRequest, attempt: Int): Flow<GenerationChunk> {
            streamAttempts++
            streamRequests += request
            return streams[attempt]
        }
        override suspend fun persist(request: GenerationRequest, snapshot: GenerationSnapshot) {
            persisted += snapshot
        }
        override fun knownToolNames(request: GenerationRequest): Set<String> =
            setOf("search", "write", "read_file")
        override suspend fun handleTools(
            request: GenerationRequest,
            toolCalls: List<GenerationToolCall>,
        ): GenerationToolDecision {
            handledToolRounds++
            handledCalls += toolCalls.map { it.id }
            onTools()
            return toolDecisions.removeFirstOrNull() ?: GenerationToolDecision.COMPLETE
        }
        override suspend fun prepareContinuation(request: GenerationRequest): String? =
            nextAssistantId.also { nextAssistantId = null }
        override suspend fun postProcess(request: GenerationRequest, snapshot: GenerationSnapshot) = Unit
        override suspend fun markTerminal(
            request: GenerationRequest,
            status: GenerationTerminalStatus,
            snapshot: GenerationSnapshot,
            cause: Throwable?,
        ) {
            terminals += status
            terminalSnapshots += snapshot
            trace += "terminal:$status"
            terminalFailure?.let { throw it }
        }
        override suspend fun flush(request: GenerationRequest) {
            flushCount++
            trace += "flush"
            if (flushFailuresRemaining > 0) {
                flushFailuresRemaining--
                throw IllegalStateException("flush db")
            }
            if (suspendFlush) yield()
            flushCompleted = true
        }
        override suspend fun releaseToolResources(request: GenerationRequest, awaitingApproval: Boolean) {
            resourceReleases += awaitingApproval
            flushCountsAtRelease += flushCount
            if (suspendResourceRelease) {
                yield()
                currentCoroutineContext().ensureActive()
            }
            resourceReleaseFailure?.let { throw it }
            resourceReleaseCompleted = true
        }
        override fun cancelProvider() { providerCancelCount++ }
    }
}
