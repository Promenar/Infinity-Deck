package com.promenar.infinity.data.story.context

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.access.*

data class StoryPromptMessage(val role: String, val content: String)

class StoryMessageProjector(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)

    suspend fun project(scope: StoryScope): List<StoryPromptMessage> = db.withTransaction {
        access.requireCurrent(scope, verifyHistory = true)
        attributed(scope).map { it.second }
    }

    internal fun attributed(scope: StoryScope): List<Pair<String, StoryPromptMessage>> = scope.stageMessages().map { message ->
        val own = isOwnMessage(scope, message)
        val audience = scope.access.decode(message.visibleToJson)
        val privacy = audience?.mapNotNull(scope::audienceDisplayName)?.distinct()?.joinToString("、")
            ?.let { "[私聊：$it] " }.orEmpty()
        val author = if (own) "" else "[${scope.authorDisplayName(message)}]: "
        message.id to StoryPromptMessage(if (own) "assistant" else "user", privacy + author + message.content)
    }

    private fun isOwnMessage(scope: StoryScope, message: MessageEntity): Boolean = when (val speaker = scope.speaker) {
        StoryReader.Gm -> message.storyAuthorKind == "GM" && message.storyParticipantId == scope.gmSeat?.id
        is StoryReader.Character -> message.storyAuthorKind == "CHARACTER" && message.storyParticipantId == speaker.participantId
        StoryReader.Player, StoryReader.Director -> false
    }
}
