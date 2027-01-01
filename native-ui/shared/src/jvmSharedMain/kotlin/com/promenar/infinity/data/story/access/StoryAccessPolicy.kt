package com.promenar.infinity.data.story.access

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.catalog.STORY_HOST_DISPLAY_NAME
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.catalog.playerName
import com.promenar.infinity.data.story.catalog.playerSnapshot
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryDiceRollEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryVisibilityCodec
import com.promenar.infinity.data.story.storage.validateStoryAuthor

sealed interface StoryMessageUi {
    data class Visible(
        val messageId: String,
        val authorDisplayName: String,
        val authorKind: String,
        val content: String,
        val privateAudienceDisplayNames: List<String>?,
        val createdAt: Long,
    ) : StoryMessageUi
    data class HiddenPrivateEvent(val participantDisplayNames: List<String>) : StoryMessageUi
}

sealed interface StoryDiceUi {
    data class Visible(val roll: StoryDiceRollEntity) : StoryDiceUi
    data object Hidden : StoryDiceUi
}

class StoryAccessPolicy(private val db: InfinityDatabase) {
    private val rooms = db.storyRoomDao()

    suspend fun openScope(
        sessionId: String,
        viewer: StoryReader,
        speaker: StoryReader,
        outputAudience: List<String>? = null,
    ): StoryScope = db.runInDatabaseTransaction {
        val room = requireNotNull(rooms.getRoom(sessionId)) { "剧场房间不存在" }
        val participants = rooms.getParticipants(sessionId)
        val byId = participants.associateBy { it.id }
        val access = AudiencePolicy(byId.keys)
        require(viewer != StoryReader.Director || (room.perspectiveMode == "DIRECTOR" && room.allowsDirector())) {
            "当前房间未启用导演模式"
        }
        if (viewer == StoryReader.Gm) require(participants.count { it.kind == "GM" && it.presence == "PRESENT" } == 1)
        if (viewer is StoryReader.Character) require(byId[viewer.participantId]?.presence == "PRESENT")
        validateSpeaker(speaker, byId)

        val chainIds = mutableListOf<String>()
        val visited = hashSetOf<String>()
        var messageId = room.activeHeadMessageId
        if (messageId != null) {
            val links = rooms.getMessageParentLinks(sessionId)
            val parentById = HashMap<String, String?>(links.size)
            for (link in links) {
                parentById[link.id] = link.parentMessageId
            }
            while (messageId != null) {
                check(visited.add(messageId)) { "剧场消息链存在循环" }
                check(parentById.containsKey(messageId)) { "剧场消息链缺失祖先" }
                chainIds += messageId
                messageId = parentById[messageId]
            }
        }
        val loadedById = HashMap<String, MessageEntity>(chainIds.size)
        for (batch in chainIds.chunked(900)) {
            for (msg in rooms.getMessagesByIds(sessionId, batch)) {
                loadedById[msg.id] = msg
            }
        }
        val chain = ArrayList<MessageEntity>(chainIds.size)
        for (id in chainIds) {
            val message = checkNotNull(loadedById[id]) { "剧场消息链缺失祖先" }
            validateStoryAuthor(message.storyAuthorKind, message.storyParticipantId, byId[message.storyParticipantId]?.kind)
            chain += message
        }
        chain.reverse()
        val presence = presence(room, visited, viewer, speaker)
        StoryScope(room, chain, participants, viewer, speaker, access.normalize(outputAudience), access,
            presenceByMessage = presence)
    }

    internal suspend fun withSpeaker(scope: StoryScope, speaker: StoryReader, audience: List<String>?): StoryScope {
        validateSpeaker(speaker, scope.participants)
        return StoryScope(scope.room, scope.activeChain, scope.participants.values.toList(), speaker, speaker,
            scope.access.normalize(audience), scope.access, scope.storedParticipants,
            presence(scope.room, scope.activeAncestorIds, speaker, speaker), scope.excludedStageMessageIds)
    }

    internal suspend fun onBranch(
        scope: StoryScope, chain: List<MessageEntity>, cast: List<SessionParticipantEntity>,
    ): StoryScope = StoryScope(
        scope.room, chain, cast, scope.viewer, scope.speaker, scope.outputAudience, scope.access,
        scope.storedParticipants, presence(scope.room, chain.mapTo(hashSetOf()) { it.id }, scope.viewer, scope.speaker),
        scope.excludedStageMessageIds,
    )

    internal fun excludingStageMessages(scope: StoryScope, ids: Set<String>): StoryScope =
        if (scope.excludedStageMessageIds == ids) scope else StoryScope(
            scope.room, scope.activeChain, scope.participants.values.toList(), scope.viewer, scope.speaker,
            scope.outputAudience, scope.access, scope.storedParticipants, scope.presenceByMessage, ids,
        )

    private suspend fun presence(
        room: StoryRoomEntity, ids: Set<String>,
        viewer: StoryReader, speaker: StoryReader,
    ): Map<String, Set<String>> {
        if (!room.playerSnapshot().roomConfig.presenceIsolationEnabled ||
            (speaker !is StoryReader.Character && viewer !is StoryReader.Character)
        ) return emptyMap()
        return db.storyArtifactDao().getArtifacts(room.sessionId, StoryArtifactKind.PRESENCE_SNAPSHOT.name)
            .filter { it.anchorMessageId in ids }
            .associate { row ->
                row.anchorMessageId to (runCatching { StoryPresenceWitnesses.decode(row.payloadJson).forBranch(ids) }
                    .getOrNull() ?: emptySet())
            }
    }

    private fun validateSpeaker(
        speaker: StoryReader, byId: Map<String, SessionParticipantEntity>,
    ) {
        when (speaker) {
            StoryReader.Director -> error("导演模式不能作为发言主体")
            StoryReader.Gm -> require(byId.values.count { it.kind == "GM" && it.presence == "PRESENT" } == 1) {
                "当前房间须恰有一名在场主持人"
            }
            is StoryReader.Character -> require(byId[speaker.participantId]?.let {
                it.kind == "CHARACTER" && it.presence == "PRESENT"
            } == true) { "发言席位须为同房间在场角色" }
            StoryReader.Player -> Unit
        }

    }

    /** 本策略仅接受规范编码。未知、空或损坏的私密范围一律关闭。 */
    class AudiencePolicy(roomParticipantIds: Set<String>) {
        private val roomIds = roomParticipantIds.toSet()

        internal fun normalize(audience: List<String>?): List<String>? =
            decode(StoryVisibilityCodec.encode(audience, roomIds))?.sorted()

        internal fun decode(visibleToJson: String?): Set<String>? =
            StoryVisibilityCodec.decode(visibleToJson, roomIds)

        internal fun encode(subjects: Collection<String>?): String? = StoryVisibilityCodec.encode(subjects, roomIds)

        fun isVisibleToReader(visibleToJson: String?, reader: StoryReader): Boolean {
            if (reader is StoryReader.Character && reader.participantId !in roomIds) return false
            return authorized(visibleToJson) { reader == StoryReader.Director || reader.key in it }
        }

        fun isAllowedForStage(visibleToJson: String?, speaker: StoryReader, outputAudience: List<String>?): Boolean {
            if (speaker == StoryReader.Director || (speaker is StoryReader.Character && speaker.participantId !in roomIds)) return false
            return try {
                val audience = normalize(outputAudience)
                authorized(visibleToJson) {
                    audience != null && speaker.key in it && it.containsAll(audience)
                }
            } catch (_: IllegalArgumentException) {
                false
            }
        }

        private inline fun authorized(visibleToJson: String?, predicate: (Set<String>) -> Boolean): Boolean = try {
            decode(visibleToJson)?.let(predicate) ?: true
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    suspend fun projectMessages(scope: StoryScope): List<StoryMessageUi> = db.runInDatabaseTransaction {
        requireCurrent(scope, verifyHistory = true)
        scope.activeChain.mapNotNull { message ->
            if (message.content.isBlank() || !scope.knows(message, scope.viewer)) return@mapNotNull null
            val names = runCatching { scope.access.decode(message.visibleToJson) }.getOrNull()
                ?.mapNotNull { scope.audienceDisplayName(it) }
            val author = scope.authorDisplayName(message)
            when {
                scope.access.isVisibleToReader(message.visibleToJson, scope.viewer) -> StoryMessageUi.Visible(
                    message.id, author, requireNotNull(message.storyAuthorKind), message.content, names, message.createdAt,
                )
                scope.viewer == StoryReader.Player ->
                    StoryMessageUi.HiddenPrivateEvent((listOf(author) + names.orEmpty()).distinct())
                else -> null
            }
        }
    }

    suspend fun projectDice(scope: StoryScope, roll: StoryDiceRollEntity): StoryDiceUi? = db.runInDatabaseTransaction {
        requireCurrent(scope)
        if (roll.sessionId != scope.sessionId || roll.anchorMessageId !in scope.activeAncestorIds) return@runInDatabaseTransaction null
        val anchor = rooms.getMessage(scope.sessionId, roll.anchorMessageId) ?: return@runInDatabaseTransaction null
        val persisted = db.storyArtifactDao().getDiceRolls(scope.sessionId, anchor.id).firstOrNull { it.id == roll.id }
            ?: return@runInDatabaseTransaction null
        if (!(scope.viewer == StoryReader.Player && persisted.visibleToJson != null) &&
            scope.knows(anchor, scope.viewer) && scope.access.isVisibleToReader(anchor.visibleToJson, scope.viewer) &&
            scope.access.isVisibleToReader(persisted.visibleToJson, scope.viewer)
        ) StoryDiceUi.Visible(persisted) else StoryDiceUi.Hidden
    }

    internal suspend fun requireCurrent(scope: StoryScope, verifyHistory: Boolean = false) {
        val current = rooms.getRoom(scope.sessionId)
        check(current != null && current.activeHeadMessageId == scope.room.activeHeadMessageId &&
            current.headRevision == scope.headRevision && current.policyRevision == scope.policyRevision &&
            (current.playerSnapshotJson == scope.room.playerSnapshotJson ||
                current.playerSnapshot().roomConfig.externalKnowledge == scope.room.playerSnapshot().roomConfig.externalKnowledge)
        ) { "剧场分支或授权已变化，请重建作用域" }
        if (verifyHistory) {
            val currentChain = scope.activeAncestorIds.chunked(900)
                .flatMap { batch -> rooms.getMessagesByIds(scope.sessionId, batch) }
                .associateBy { it.id }
            check(scope.activeChain.all { currentChain[it.id] == it }) { "剧场消息已变化，请重建作用域" }
        }
    }
}

internal fun StoryScope.authorDisplayName(message: MessageEntity): String = when (message.storyAuthorKind) {
    "PLAYER" -> playerName(room)
    "NARRATOR" -> "旁白"
    "DIRECTOR" -> "导演指令"
    "GM" -> STORY_HOST_DISPLAY_NAME
    else -> participants[message.storyParticipantId]?.storyDisplayName ?: "演员"
}

internal fun StoryScope.audienceDisplayName(subject: String): String? = when (subject) {
    "PLAYER" -> playerName(room)
    "GM" -> STORY_HOST_DISPLAY_NAME
    else -> participants[subject]?.storyDisplayName
}

internal fun StoryScope.outputAudienceNames(): List<String>? =
    outputAudience?.mapNotNull(this::audienceDisplayName)?.distinct()

internal fun StoryScope.speechAuthorName(message: MessageEntity): String? = when (message.storyAuthorKind) {
    "PLAYER", "NARRATOR", "GM" -> authorDisplayName(message)
    "DIRECTOR" -> null
    else -> participants[message.storyParticipantId]?.storyDisplayName
}
