package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.StoryMood
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val EXPRESSION_EVENT_KIND = "EXPRESSION_EVENT"

@Serializable
data class StoryExpressionEvent(val participantId: String, val mood: String)

class StoryExpressionHistory(
    chain: List<MessageEntity>,
    artifacts: List<StoryArtifactEntity>,
    access: StoryAccessPolicy.AudiencePolicy,
    viewer: StoryReader,
) {
    private val messageOrder = chain.mapIndexed { index, message -> message.id to index }.toMap()
    private val visibleMessageIds = chain.filter { access.isVisibleToReader(it.visibleToJson, viewer) }
        .mapTo(hashSetOf()) { it.id }
    private val changes = artifacts.mapNotNull { artifact ->
        if (artifact.kind != EXPRESSION_EVENT_KIND) return@mapNotNull null
        val index = messageOrder[artifact.anchorMessageId] ?: return@mapNotNull null
        val anchor = chain[index]
        // 绑定消息本身的受众与作者，防止异常制品把后台信息投影到公开分支。
        if (artifact.sessionId != anchor.sessionId || artifact.visibleToJson != anchor.visibleToJson ||
            artifact.scopeKey != (if (anchor.visibleToJson == null) "PUBLIC" else "PRIVATE") ||
            !access.isVisibleToReader(artifact.visibleToJson, viewer)) return@mapNotNull null
        val event = runCatching { Json.decodeFromString<StoryExpressionEvent>(artifact.payloadJson) }.getOrNull()
            ?: return@mapNotNull null
        if (artifact.itemKey != "expression:${event.participantId}" ||
            event.participantId != anchor.storyParticipantId || StoryMood.fromKey(event.mood) == null) return@mapNotNull null
        Change(index, event)
    }.sortedBy { it.order }.groupBy { it.event.participantId }

    fun latestMoods(): Map<String, String> = changes.mapValues { (_, values) -> values.last().event.mood }

    fun moodAtMessage(messageId: String, participantId: String): String? {
        if (messageId !in visibleMessageIds) return null
        val order = messageOrder.getValue(messageId)
        val values = changes[participantId] ?: return null
        val index = values.binarySearchBy(order) { it.order }
        return values.getOrNull(if (index >= 0) index else -index - 2)?.event?.mood
    }

    private data class Change(val order: Int, val event: StoryExpressionEvent)
}
