package com.promenar.infinity.data.generation

import com.promenar.infinity.data.model.Session
import com.promenar.infinity.data.remote.protocol.HistoricalImage
import com.promenar.infinity.data.remote.protocol.PromptRequest

/** 按请求中的用户消息顺序及原始图片下标淘汰；当前轮及工具媒体没有历史标识。 */
internal object HistoricalImageWindow {
    fun oldest(prompt: PromptRequest): HistoricalImage? =
        prompt.messages.asSequence().flatMap { it.imageUrls.orEmpty().asSequence() }
            .mapNotNull { it.historicalImage }.firstOrNull()

    fun remove(prompt: PromptRequest, matches: (HistoricalImage) -> Boolean): PromptRequest =
        prompt.copy(messages = prompt.messages.map { message ->
            val images = message.imageUrls.orEmpty()
            val removed = images.filter { it.historicalImage?.let(matches) == true }
            if (removed.isEmpty()) message else message.copy(
                content = (listOf(message.content) + removed.map { checkNotNull(it.historicalImage).replacement })
                    .filter(String::isNotEmpty).joinToString("\n\n"),
                imageUrls = images.filterNot { it.historicalImage?.let(matches) == true }.takeIf { it.isNotEmpty() },
            )
        })

    fun trim(session: Session, prompt: PromptRequest, budget: Long?, stableModelId: String?): PromptRequest {
        if (budget == null) return prompt
        var result = prompt
        while (PromptUsageCalibration.estimate(session, result, stableModelId) > budget) {
            val oldest = oldest(result) ?: break
            result = remove(result) { it.messageId == oldest.messageId && it.index == oldest.index }
        }
        return result
    }
}
