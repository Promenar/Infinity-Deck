package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.generation.ApproximateTokenEstimator
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.authorDisplayName
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.context.StoryContextBudgetResolver
import com.promenar.infinity.data.story.retrieval.StoryRetrievalService
import com.promenar.infinity.data.story.retrieval.StorySummary
import kotlinx.serialization.json.*

internal class StoryCompactionInsufficientException :
    IllegalArgumentException("可压缩的公开消息不足，需保留设定数量的最近消息")

internal data class StoryCompaction(
    val visible: List<MessageEntity>,
    val previous: StorySummary?,
    val prefix: List<MessageEntity>,
) {
    val coveredMessageIds: List<String> get() = prefix.map { it.id }

    suspend fun generate(scope: StoryScope, gateway: StoryLlmGateway, modelId: String?, trace: StoryHostTrace): String {
        val extractor = StoryBackgroundExtractor(gateway)
        val resolved = gateway.resolveModelId(modelId)
        val max = StoryContextBudgetResolver.resolve(gateway.modelContextLength(resolved)).modelContextLength
        val budget = max - maxOf(StoryBackgroundExtractor.SUMMARY_OUTPUT_TOKENS, max / 4) -
            ApproximateTokenEstimator.estimate(ProtocolMessage("system", StoryBackgroundExtractor.SUMMARY_INSTRUCTION))
        val incremental = prefix.drop(previous?.coveredMessageIds.orEmpty().size)
        var summary = previous?.text
        var round = 0
        val fragments = mutableListOf<JsonObject>()
        fun payload(messages: List<JsonObject>) = buildJsonObject {
            put("previousSummary", summary)
            put("messages", JsonArray(messages))
        }.toString()
        fun fits(messages: List<JsonObject>) =
            ApproximateTokenEstimator.estimate(ProtocolMessage("user", payload(messages))) <= budget
        suspend fun flush() {
            if (fragments.isEmpty()) return
            summary = extractor.summary(scope.sessionId, resolved, payload(fragments), trace, ++round)
            fragments.clear()
        }
        for (message in incremental) {
            val author = scope.authorDisplayName(message)
            var start = 0
            while (start < message.content.length) {
                val remaining = message.content.length - start
                val minLength = Character.charCount(message.content.codePointAt(start))
                var length = minOf(remaining, minOf(4_000, budget).coerceAtLeast(minLength))
                fun fragment(end: Int) = buildJsonObject {
                    put("author", author)
                    put("content", message.content.substring(start, end))
                }
                fun endOfFragment(): Int {
                    val end = start + length
                    return if (end < message.content.length && message.content[end].isLowSurrogate()) end - 1 else end
                }
                var next = fragment(endOfFragment())
                if (!fits(fragments + next)) flush()
                while (!fits(listOf(next))) {
                    check(length > minLength) { "摘要模型窗口不足，无法容纳已有前情与新增内容" }
                    length = (length / 2).coerceAtLeast(minLength)
                    next = fragment(endOfFragment())
                }
                fragments += next
                start = endOfFragment()
            }
        }
        flush()
        return checkNotNull(summary)
    }

    companion object {
        suspend fun scopes(scope: StoryScope, access: StoryAccessPolicy): List<StoryScope> {
            if (scope.outputAudience != null || !scope.room.playerSnapshot().roomConfig.presenceIsolationEnabled) {
                return listOf(scope)
            }
            val publicHistory = scope.stageMessages()
            val characterScopes = scope.participants.values.filter { it.kind == "CHARACTER" && it.isAvailable() }
                .map { access.withSpeaker(scope, StoryReader.Character(it.id), null) }
                .filter { it.stageMessages() != publicHistory }
            return listOf(scope) + characterScopes
        }


        suspend fun prepare(scope: StoryScope, retrieval: StoryRetrievalService): StoryCompaction? {
            val visible = scope.stageMessages()
            val previous = retrieval.findSummary(scope)
            val keep = scope.room.playerSnapshot().roomConfig.keepRecentMessages
            if (visible.size - previous?.coveredMessageIds.orEmpty().size <= keep) return null
            return StoryCompaction(visible, previous, visible.dropLast(keep))
        }
    }
}
