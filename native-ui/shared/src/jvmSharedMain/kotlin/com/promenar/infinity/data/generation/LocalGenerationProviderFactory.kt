package com.promenar.infinity.data.generation

import com.promenar.infinity.data.remote.protocol.LlmProtocol
import com.promenar.infinity.data.remote.protocol.PromptRequest
import com.promenar.infinity.data.remote.protocol.PromptResponse
import com.promenar.infinity.data.remote.protocol.StreamChunk
import com.promenar.infinity.data.remote.provider.LlmProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 本地模型的父会话、摘要与子代理共享同一个原生上下文，调用必须串行。 */
internal class LocalGenerationProviderFactory(
    private val supportsLocal: () -> Boolean = {
        val capabilities = com.promenar.infinity.platform.defaultPlatformCapabilities()
        !capabilities.isDesktop || capabilities.supportsLocalGgufInference
    },
    private val provider: (String) -> LlmProvider,
) {
    private val mutex = Mutex()

    fun create(modelId: String): LlmProvider {
        check(supportsLocal()) { "当前制品没有可用的本地 GGUF 推理后端" }
        val delegate = provider(modelId).protocol
        return LlmProvider(object : LlmProtocol by delegate {
            override suspend fun sendPrompt(request: PromptRequest): Flow<StreamChunk> = flow {
                mutex.withLock { emitAll(delegate.sendPrompt(request)) }
            }

            override suspend fun sendPromptSync(request: PromptRequest): PromptResponse =
                mutex.withLock { delegate.sendPromptSync(request) }
        })
    }
}
