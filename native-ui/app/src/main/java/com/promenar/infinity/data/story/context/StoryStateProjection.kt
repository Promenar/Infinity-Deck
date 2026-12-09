package com.promenar.infinity.data.story.context

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.state.StateBoard
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.state.*
import kotlinx.serialization.json.Json

class StoryStateProjection(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)
    private val artifacts = db.storyArtifactDao()

    suspend fun format(
        scope: StoryScope, toolsAvailable: Boolean = false, boardOverride: StoryStateBoardEnvelope? = null,
        offeredStateTools: Set<String>? = null,
    ): String = db.withTransaction {
        access.requireCurrent(scope)
        val version = if (boardOverride != null) null else scope.activeChain.asReversed().asSequence().filter { scope.allows(it.visibleToJson) && it.id !in scope.excludedStageMessageIds }
            .firstNotNullOfOrNull { message ->
                val stored = artifacts.getStateVersion(scope.sessionId, message.id) ?: return@firstNotNullOfOrNull null
                val live = db.storyRoomDao().getMessage(scope.sessionId, message.id)
                stored.takeIf { live != null && scope.allows(live.visibleToJson) }
            }
        val board = boardOverride ?: if (version == null) {
            if (!toolsAvailable) return@withTransaction ""
            StoryStateBoardEnvelope(cards = scope.participants.values
                .filter { it.presence == "PRESENT" && !it.snapshot().retired }
                .map { StoryActorStateCard(it.id, it.id, board = StateBoard(it.displayName, emptyList())) })
        } else {
            runCatching { Json.decodeFromString<StoryStateBoardEnvelope>(version.snapshotJson) }
                .getOrNull()?.takeIf { it.version == StoryStateBoardEnvelope.VERSION } ?: return@withTransaction ""
        }

        // 先用统一阶段策略约束卡和字段，再交给 WP2 formatter。GM 可读规则不能扩张出站受众。
        val shared = board.shared.copy(board = filterFields(scope, board.shared.board, board.shared.fieldAcl, board.shared.fieldIds))
        val cards = board.cards.filter {
            val participant = scope.participants[it.ownerId]
            participant?.snapshot()?.retired != true && permits(scope, StoryFieldAcl(it.visibility, it.visibleTo))
        }.map { card ->
            card.copy(board = filterFields(scope, card.board, card.fieldAcl, card.fieldIds))
        }.let { projected ->
            if (version?.source != "INITIAL") projected else {
                val publicCards = projected.filter { it.visibility == StoryVisibility.PUBLIC }.associateBy { it.ownerId }
                val currentCast = scope.participants.values.filter { !it.snapshot().retired }
                currentCast.map { participant ->
                    publicCards[participant.id]?.let { it.copy(board = it.board.copy(title = participant.displayName)) }
                        ?: StoryActorStateCard(
                            participant.id, participant.id, board = StateBoard(participant.displayName, emptyList()),
                        )
                } + projected.filter { it.visibility == StoryVisibility.SECRET }
            }
        }
        val phase = if (scope.outputAudience == null) StoryStatePhase.PUBLIC else StoryStatePhase.PRIVATE
        StoryStateBoardProjector.formatForPrompt(
            StoryStateBoardProjector.projectForViewer(board.copy(shared = shared, cards = cards), StoryStateViewer.DIRECTOR),
            toolsAvailable, phase, offeredStateTools,
        )
    }

    private fun filterFields(
        scope: StoryScope, board: StateBoard, acl: Map<String, StoryFieldAcl>, fieldIds: Map<String, String>,
    ): StateBoard = board.copy(fields = board.fields.filter { field ->
        val permission = acl[field.key]
        // WP2 为私密字段分配独立的稳定 ID。ACL 缺失时保留该字段的私密边界。
        val markedSecret = fieldIds[field.key]?.startsWith("secret-") == true
        (!markedSecret || permission?.visibility == StoryVisibility.SECRET) && permits(scope, permission)
    })

    private fun permits(scope: StoryScope, acl: StoryFieldAcl?): Boolean {
        if (acl == null || (acl.visibility == StoryVisibility.PUBLIC && acl.visibleTo == null)) return true
        // WP2 私密字段可以省略可见名单，表示仅控场方读取。
        val audience = acl.visibleTo ?: listOf("GM")
        return try {
            scope.allows(scope.access.encode(audience))
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
