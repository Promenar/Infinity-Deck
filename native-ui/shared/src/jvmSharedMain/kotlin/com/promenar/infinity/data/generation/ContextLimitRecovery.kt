package com.promenar.infinity.data.generation

import com.promenar.infinity.domain.generation.GenerationFailure
import com.promenar.infinity.domain.generation.GenerationFailureCode

/** 实例归属一次生成；图片补救按原下标递减，文本摘要仍只允许一次。 */
class ContextLimitRecovery {
    private var attempted = false
    private val evictedImages = mutableSetOf<Pair<String, Int>>()
    internal var useExactImageRecovery = false
        private set

    internal fun applyImageEvictions(prompt: com.promenar.infinity.data.remote.protocol.PromptRequest) =
        HistoricalImageWindow.remove(prompt) { (it.messageId to it.index) in evictedImages }

    internal fun evictOldestImage(
        failure: GenerationFailure,
        prompt: com.promenar.infinity.data.remote.protocol.PromptRequest,
    ): Boolean {
        if (!isNativeOverflow(failure)) return false
        val oldest = HistoricalImageWindow.oldest(applyImageEvictions(prompt)) ?: return false
        useExactImageRecovery = true
        return evictedImages.add(oldest.messageId to oldest.index)
    }

    internal fun rememberImageEvictions(original: com.promenar.infinity.data.remote.protocol.PromptRequest,
        fitted: com.promenar.infinity.data.remote.protocol.PromptRequest) {
        val retained = fitted.messages.flatMap { it.imageUrls.orEmpty() }.mapNotNull { it.historicalImage }
            .mapTo(mutableSetOf()) { it.messageId to it.index }
        original.messages.flatMap { it.imageUrls.orEmpty() }.mapNotNull { it.historicalImage }
            .forEach { image ->
                val key = image.messageId to image.index
                if (key !in retained) evictedImages += key
            }
    }

    internal fun reset() {
        attempted = false
        useExactImageRecovery = false
        evictedImages.clear()
    }

    suspend fun attempt(failure: GenerationFailure, historySummaryAttempted: Boolean, recover: suspend () -> Boolean): Boolean {
        if (attempted || historySummaryAttempted || failure.code != GenerationFailureCode.CONTEXT_LIMIT ||
            failure.formatArgs[GenerationFailure.KEY_CONTEXT_LIMIT_REASON] != "UPSTREAM") return false
        attempted = true
        return recover()
    }

    companion object {
        internal fun isNativeOverflow(failure: GenerationFailure): Boolean =
            failure.code == GenerationFailureCode.CONTEXT_LIMIT &&
                failure.formatArgs[GenerationFailure.KEY_CONTEXT_LIMIT_REASON] == "UPSTREAM" &&
                (failure.cause as? com.promenar.infinity.data.local.inference.LocalPromptException)
                    ?.result?.status == com.promenar.infinity.data.local.inference.NativePromptStatus.CONTEXT_OVERFLOW


        internal fun meetsRecoveryBudget(result: ContextCompactionResult, budget: Int): Boolean =
            result.blockedFloor == null && result.summarizedTurns > 0 && !result.summaryFailed && result.afterTokens <= budget
    }
}
