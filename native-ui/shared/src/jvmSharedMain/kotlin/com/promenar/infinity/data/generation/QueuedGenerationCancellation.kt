package com.promenar.infinity.data.generation

import com.promenar.infinity.domain.generation.GenerationRequest

/** 排队时尚未运行的任务也需要结清已写入的消息和发送租约。 */
internal interface QueuedGenerationCancellation {
    suspend fun cancelBeforeStart(request: GenerationRequest)
}
