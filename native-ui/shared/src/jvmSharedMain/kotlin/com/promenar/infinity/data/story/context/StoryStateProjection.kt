package com.promenar.infinity.data.story.context

import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.state.jsonNumberPattern
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryScope
import com.promenar.infinity.data.story.catalog.isDirectorParticipation
import com.promenar.infinity.data.story.catalog.isActiveOnBranch
import com.promenar.infinity.data.story.orchestration.StoryStateBoardHistory
import com.promenar.infinity.data.story.orchestration.decodeBoard
import com.promenar.infinity.data.story.orchestration.filterBoardForStatePrompt
import com.promenar.infinity.data.story.orchestration.projectStoryStateBoard
import com.promenar.infinity.data.story.state.*
import java.math.MathContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

class StoryStateProjection(private val db: InfinityDatabase) {
    private val access = StoryAccessPolicy(db)
    private val artifacts = db.storyArtifactDao()

    suspend fun format(
        scope: StoryScope, toolsAvailable: Boolean = false, boardOverride: StoryStateBoardEnvelope? = null,
        offeredStateTools: Set<String>? = null, publicOnly: Boolean = false, hostSettlement: Boolean = false,
        ownActorSecrets: Boolean = false, playerIntentExpansion: Boolean = false,
    ): String = db.runInDatabaseTransaction {
        access.requireCurrent(scope)
        val versions = artifacts.getStateVersions(scope.sessionId)
        val byAnchor = versions.associateBy { it.anchorMessageId }
        val legacy = scope.activeChain.asReversed().asSequence()
            .filter { scope.allows(it.visibleToJson) && it.id !in scope.excludedStageMessageIds }
            .mapNotNull { byAnchor[it.id] }.firstOrNull()
        if (legacy == null && boardOverride == null && !toolsAvailable && !hostSettlement) return@runInDatabaseTransaction ""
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
                val snapshot = legacy.decodeBoard() ?: return@runInDatabaseTransaction ""
                val player = restored.cards.single { it.hasPlayerCardLock() }
                val legacyBoard = snapshot.copy(cards = listOf(player) + snapshot.cards.filterNot { it.isPlayerCard() })
                StoryManualStateFields.applyNarrowing(legacyBoard, restored.fieldNarrowing)
            }
            else -> restored
        }
        val directorParticipation = scope.room.isDirectorParticipation()
        val availableCards = board.copy(cards = board.cards.filter {
            val seat = scope.participants[it.ownerId]
            (!directorParticipation || !it.isPlayerCard()) &&
                seat?.isActiveOnBranch() != false && (legacy != null || seat == null || seat.presence == "PRESENT")
        })
        val clockCardIds = availableCards.cards.filter { card -> card.board.fields.any { it.type == "clock" } }
            .mapTo(hashSetOf()) { it.id }
        if (playerIntentExpansion) {
            check(scope.viewer == StoryReader.Player && scope.speaker == StoryReader.Player)
            val playerBoard = availableCards.copy(cards = availableCards.cards.filter {
                it.isPlayerCard() || scope.participants[it.ownerId]?.kind == "CHARACTER"
            })
            val projected = projectStoryStateBoard(scope, playerBoard)
            val shared = projected.shared.copy(fields = projected.shared.fields.filter { it.acl == PublicStoryField })
            return@runInDatabaseTransaction formatProjection(
                projected.copy(shared = shared), clockCardIds,
                phase = if (publicOnly) StoryStatePhase.PUBLIC else StoryStatePhase.PRIVATE, toolsAvailable = false,
            )
        }
        val gmIds = scope.participants.values.filter { it.kind == "GM" }.mapTo(hashSetOf()) { it.id }
        val filtered = filterBoardForStatePrompt(
            filterClockFields(availableCards, scope, publicOnly, hostSettlement, ownActorSecrets),
            scope.speaker, scope.outputAudience, publicOnly, hostSettlement, ownActorSecrets, gmIds,
        ) { acl ->
            runCatching { scope.allows(scope.access.encode(acl.visibleTo ?: listOf("GM"))) }.getOrDefault(false)
        }
        val privilegedOutput = !publicOnly && (scope.outputAudience != null || hostSettlement || ownActorSecrets)
        formatProjection(
            StoryStateBoardProjector.projectForViewer(filtered, StoryStateViewer.DIRECTOR), clockCardIds,
            phase = if (privilegedOutput) StoryStatePhase.PRIVATE else StoryStatePhase.PUBLIC,
            toolsAvailable = toolsAvailable, offeredStateTools = offeredStateTools,
        )
    }

    private fun filterClockFields(
        board: StoryStateBoardEnvelope, scope: StoryScope, publicOnly: Boolean,
        hostSettlement: Boolean, ownActorSecrets: Boolean,
    ): StoryStateBoardEnvelope {
        fun permits(acl: StoryFieldAcl, ownerId: String?): Boolean {
            if (acl == PublicStoryField) return true
            if (publicOnly) return false
            val audience = scope.outputAudience
            if (hostSettlement && scope.speaker == StoryReader.Gm && audience == null) return acl.isHostReadable()
            val actor = scope.speaker as? StoryReader.Character
            if (ownActorSecrets && audience == null && actor != null && actor.participantId == ownerId) {
                return acl.isActorOwnedSecret(actor.participantId)
            }
            // 私聊出站受众必须完整包含在时钟的有效授权中。
            val recipients = acl.visibleTo ?: return false
            return runCatching { scope.allows(scope.access.encode(recipients)) }.getOrDefault(false)
        }
        fun StoryBoardPartition.filtered(card: StoryActorStateCard? = null): StoryBoardPartition {
            val cardAcl = card?.cardAcl() ?: PublicStoryField
            return copy(board = this.board.copy(fields = this.board.fields.filter {
                it.type != "clock" || permits(acl(it.key).within(cardAcl), card?.ownerId)
            }))
        }
        return board.copy(shared = board.shared.filtered(), cards = board.cards.map { card ->
            val acl = card.cardAcl()
            card.copy(visibility = acl.visibility, visibleTo = acl.visibleTo).withPartition(card.toPartition().filtered(card))
        })
    }

    private fun formatProjection(
        projected: StoryProjectedStateBoard, clockCardIds: Set<String>, phase: StoryStatePhase, toolsAvailable: Boolean,
        offeredStateTools: Set<String>? = null,
    ): String {
        val visible = projected.visibleInPhase(phase).let { board ->
            board.copy(cards = board.cards.filterNot { it.id in clockCardIds && it.partition.fields.isEmpty() })
        }
        return StoryStateBoardProjector.formatForPrompt(visible, toolsAvailable, phase, offeredStateTools) +
            formatTriggeredClocksReminder(visible, phase)
    }
}

internal fun formatTriggeredClocksReminder(projected: StoryProjectedStateBoard, phase: StoryStatePhase): String {
    val visible = projected.visibleInPhase(phase)
    val partitions = listOf(visible.shared) + visible.cards.map { it.partition }
    val lines = buildList {
        for (partition in partitions) for (field in partition.fields) {
            if (field.type != "clock") continue
            val raw = field.value as? JsonObject ?: continue
            val clock = StoryStateBoardProjector.compactClock(raw) ?: continue
            if (clock["status"] != JsonPrimitive("TRIGGERED")) continue
            val current = raw.progressText("current")
            val max = raw.progressText("max")
            add(buildString {
                append("- ")
                if (field.acl.visibility == StoryVisibility.SECRET) append("[暗时钟] ")
                append(partition.title.singleLine()).append(" / ").append(field.label.singleLine())
                append("（").append(current).append('/').append(max).append('）')
                (clock["deadline"] as? JsonPrimitive)?.contentOrNull?.let { append("，截止 ").append(it.singleLine()) }
                (clock["on_trigger"] as? JsonPrimitive)?.contentOrNull?.let { append("，触发 ").append(it.singleLine()) }
            })
        }
    }
    return if (lines.isEmpty()) "" else lines.joinToString("\n", prefix = "\n【已到期时钟】\n", postfix = "\n")
}

private val lineBreak = Regex("[\r\n\u000b\u000c\u0085\u2028\u2029]+")
private fun String.singleLine() = replace(lineBreak, " ").trim()

private fun JsonObject.progressText(key: String): String {
    val number = (this[key] as? JsonPrimitive)?.takeUnless { it.isString }?.content ?: return "未知"
    if (!jsonNumberPattern.matches(number)) return "未知"
    if (number.length <= 64) return number
    val rounded = runCatching { number.toBigDecimal().round(MathContext.DECIMAL64).toString() }.getOrNull()
    return if (rounded == null) number.take(64) + "…" else "约$rounded"
}
