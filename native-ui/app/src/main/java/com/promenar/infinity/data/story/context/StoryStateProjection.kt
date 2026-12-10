package com.promenar.infinity.data.story.context

import androidx.room.withTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.orchestration.StoryStateBoardHistory
import com.promenar.infinity.data.story.orchestration.decodeBoard
import com.promenar.infinity.data.story.orchestration.filterBoardForStatePrompt
import com.promenar.infinity.data.story.orchestration.projectStoryStateBoard
import com.promenar.infinity.data.story.state.*

class StoryStateProjection(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)
    private val artifacts = db.storyArtifactDao()

    suspend fun format(
        scope: StoryScope, toolsAvailable: Boolean = false, boardOverride: StoryStateBoardEnvelope? = null,
        offeredStateTools: Set<String>? = null, publicOnly: Boolean = false, hostSettlement: Boolean = false,
        ownActorSecrets: Boolean = false, playerIntentExpansion: Boolean = false,
    ): String = db.withTransaction {
        access.requireCurrent(scope)
        val versions = artifacts.getStateVersions(scope.sessionId)
        val byAnchor = versions.associateBy { it.anchorMessageId }
        val legacy = scope.activeChain.asReversed().asSequence()
            .filter { scope.allows(it.visibleToJson) && it.id !in scope.excludedStageMessageIds }
            .mapNotNull { byAnchor[it.id] }.firstOrNull()
        if (legacy == null && boardOverride == null && !toolsAvailable && !hostSettlement) return@withTransaction ""
        val restored = StoryStateBoardHistory.restore(scope, versions)
        val board = when {
            boardOverride != null -> {
                val moves = StoryStateBoardHistory.branchFieldMoves(scope, versions)
                val rules = StoryManualStateFields.followMoves(restored.fieldNarrowing, moves)
                StoryManualStateFields.applyNarrowing(boardOverride, rules)
            }
            // 老快照曾直接用于模型投影，保留旧授权判定和授权范围内的存量字段。
            !hostSettlement && legacy != null && legacy.source == "TURN" && legacy.decodeBoard()?.commitMeta == null &&
                versions.none { it.anchorMessageId in scope.activeAncestorIds && it.decodeBoard()?.commitMeta != null } -> {
                val snapshot = legacy.decodeBoard() ?: return@withTransaction ""
                val player = restored.cards.single { it.hasPlayerCardLock() }
                val legacyBoard = snapshot.copy(cards = listOf(player) + snapshot.cards.filterNot { it.isPlayerCard() })
                StoryManualStateFields.applyNarrowing(legacyBoard, restored.fieldNarrowing)
            }
            else -> restored
        }
        val availableCards = board.copy(cards = board.cards.filter {
            val seat = scope.participants[it.ownerId]
            seat?.snapshot()?.retired != true && (legacy != null || seat == null || seat.presence == "PRESENT")
        })
        if (playerIntentExpansion) {
            check(scope.viewer == StoryReader.Player && scope.speaker == StoryReader.Player)
            val playerBoard = availableCards.copy(cards = availableCards.cards.filter {
                it.isPlayerCard() || scope.participants[it.ownerId]?.kind == "CHARACTER"
            })
            val projected = projectStoryStateBoard(scope, playerBoard)
            val shared = projected.shared.copy(fields = projected.shared.fields.filter { it.acl == PublicStoryField })
            return@withTransaction StoryStateBoardProjector.formatForPrompt(
                projected.copy(shared = shared), toolsAvailable = false, phase = StoryStatePhase.PRIVATE,
            )
        }
        val gmIds = scope.participants.values.filter { it.kind == "GM" }.mapTo(hashSetOf()) { it.id }
        val filtered = filterBoardForStatePrompt(
            availableCards, scope.speaker, scope.outputAudience, publicOnly, hostSettlement, ownActorSecrets, gmIds,
        ) { acl ->
            runCatching { scope.allows(scope.access.encode(acl.visibleTo ?: listOf("GM"))) }.getOrDefault(false)
        }
        val privilegedOutput = !publicOnly && (scope.outputAudience != null || hostSettlement || ownActorSecrets)
        StoryStateBoardProjector.formatForPrompt(
            StoryStateBoardProjector.projectForViewer(filtered, StoryStateViewer.DIRECTOR), toolsAvailable,
            phase = if (privilegedOutput) StoryStatePhase.PRIVATE else StoryStatePhase.PUBLIC,
            offeredStateTools = offeredStateTools,
        )
    }
}
