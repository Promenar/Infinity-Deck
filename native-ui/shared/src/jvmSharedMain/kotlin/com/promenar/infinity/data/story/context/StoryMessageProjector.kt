package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.*
import com.promenar.infinity.data.story.orchestration.stripStorySpeechPrefixes

data class StoryPromptMessage(val role: String, val content: String)

class StoryMessageProjector(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)

    suspend fun project(scope: StoryScope): List<StoryPromptMessage> = db.runInDatabaseTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        attributed(scope).map { it.second }
    }

    internal fun attributed(scope: StoryScope): List<Pair<String, StoryPromptMessage>> = scope.stageMessages().mapNotNull { message ->
        val body = scope.cleanStoryHistoryText(message)
        if (body.isBlank()) return@mapNotNull null
        val prompt = if (message.storyAuthorKind == "DIRECTOR") {
            StoryPromptMessage("user", "【戏外导演指令】\n$body")
        } else if (isOwnMessage(scope, message)) StoryPromptMessage("assistant", body) else {
            val names = scope.access.decode(message.visibleToJson)
                ?.mapNotNull(scope::audienceDisplayName)?.distinct()?.joinToString("、")
            val channel = when {
                names == null -> "在公开场景中发言"
                names.isBlank() -> "在私聊中发言"
                else -> "在仅 $names 可见的私聊中发言"
            }
            StoryPromptMessage("user", "${scope.authorDisplayName(message)}$channel：\n$body")
        }
        message.id to prompt
    }

    private fun isOwnMessage(scope: StoryScope, message: MessageEntity): Boolean = when (val speaker = scope.speaker) {
        StoryReader.Gm -> message.storyAuthorKind == "GM" && message.storyParticipantId == scope.gmSeat?.id
        is StoryReader.Character -> message.storyAuthorKind == "CHARACTER" && message.storyParticipantId == speaker.participantId
        StoryReader.Player, StoryReader.Director -> false
    }
}

internal fun StoryScope.cleanStoryHistoryText(message: MessageEntity): String =
    stripStorySpeechPrefixes(message.content, speechAuthorName(message))
