package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.remote.protocol.ProtocolMessage
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.catalog.snapshot
import com.promenar.infinity.data.story.catalog.storyDisplayName
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryVisibilityCodec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

internal const val NARRATOR_STEP = "NARRATOR"

data class StorySpeakerStep(val participantId: String, val audience: List<String>? = null)

class StorySpeakerScheduler(private val routerTimeoutMillis: Long = 3_000) {
    fun manual(cast: List<SessionParticipantEntity>, text: String, explicitId: String? = null): SessionParticipantEntity? {
        val present = ordered(cast)
        return if (explicitId != null) present.find { it.id == explicitId } else mentioned(present, text, explicit = true)
    }

    fun roundRobin(
        cast: List<SessionParticipantEntity>,
        previousId: String?,
        completed: Int,
        budget: Int,
        explicitId: String? = null,
    ): SessionParticipantEntity? {
        if (completed >= budget) return null
        val roster = cast.sortedWith(order)
        val present = roster.filter { it.isAvailable() }
        if (completed == 0) present.find { it.id == explicitId }?.let { return it }
        val previous = roster.find { it.id == previousId }
        return present.firstOrNull { previous == null || order.compare(it, previous) > 0 } ?: present.firstOrNull()
    }

    suspend fun natural(
        cast: List<SessionParticipantEntity>,
        text: String,
        explicitId: String?,
        previousId: String?,
        publicContext: List<ProtocolMessage>,
        gateway: StoryLlmGateway,
        modelId: String? = null,
        currentCast: suspend () -> List<SessionParticipantEntity>,
    ): SessionParticipantEntity? {
        val present = ordered(cast)
        manual(cast, text, explicitId)?.let { return it }
        mentioned(present, text, explicit = false)?.let { return it }
        if (present.size <= 1) return present.singleOrNull()
        val routed = try {
            withTimeoutOrNull(routerTimeoutMillis) {
                gateway.selectNextSpeaker(StoryRouterRequest(publicContext, present.map {
                    StoryRouterCandidate(it.id, it.storyDisplayName)
                }, modelId))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        val latest = currentCast()
        return ordered(latest).find { it.id == routed && present.any { candidate -> candidate.id == routed } }
            ?: roundRobin(latest, previousId, 0, 1)
    }

    fun validateGmPlan(
        steps: List<StorySpeakerStep>,
        cast: List<SessionParticipantEntity>,
        allowBackstageActions: Boolean,
        remaining: Int,
    ): List<StorySpeakerStep> {
        val characters = ordered(cast).filter { it.kind == "CHARACTER" }.associateBy { it.id }
        val valid = characters.keys + "PLAYER" + listOfNotNull(presentGm(cast)?.let { "GM" })
        val validated = steps.map { step ->
            if (step.participantId == NARRATOR_STEP) {
                require(step.audience == null) { "旁白只能公开发言" }
                return@map step
            }
            val actor = requireNotNull(characters[step.participantId]) { "接力席位须为在场角色" }
            val audience = step.audience?.let {
                require(allowBackstageActions) { "房间未开启自动私聊" }
                require(NARRATOR_STEP !in it && it.all(valid::contains) && actor.id in it) { "私聊受众须包含发言席位及有效在场主体" }
                StoryVisibilityCodec.encode(it, characters.keys)
                it.distinct().sorted()
            }
            step.copy(audience = audience)
        }
        val seenInSegment = hashSetOf<StorySpeakerStep>()
        return validated.asSequence().filter { step ->
            if (step.participantId == NARRATOR_STEP) {
                seenInSegment.clear()
                true
            } else seenInSegment.add(step)
        }.take(remaining.coerceAtLeast(0)).toList()
    }

    private fun ordered(cast: List<SessionParticipantEntity>) =
        cast.filter { it.isAvailable() }.sortedWith(order)

    private fun mentioned(present: List<SessionParticipantEntity>, text: String, explicit: Boolean): SessionParticipantEntity? {
        val names = present.groupBy { it.storyDisplayName }.filterKeys(String::isNotBlank)
        if (names.isEmpty()) return null
        // 优先匹配当前位置最长的名字，避免「@小明」同时命中「小」。
        val alternatives = names.keys.sortedByDescending(String::length).joinToString("|") { Regex.escape(it) }
        val prefix = if (explicit) "[@＠]" else "(?<![@＠a-zA-Z0-9_])"
        val matches = Regex("$prefix($alternatives)(?![a-zA-Z0-9_])").findAll(text)
            .map { it.groupValues[1] }.distinct().toList()
        return matches.singleOrNull()?.let { names.getValue(it).let { seats -> seats.singleOrNull { seat -> seat.kind == "GM" } ?: seats.singleOrNull() } }
    }

    private val order = compareBy<SessionParticipantEntity>({ it.sortIndex }, { it.id })
}

internal fun SessionParticipantEntity.isAvailable(): Boolean = presence == "PRESENT" && !snapshot().retired
internal fun SessionParticipantEntity.reader(): StoryReader =
    if (kind == "GM") StoryReader.Gm else StoryReader.Character(id)
internal fun presentGm(cast: Collection<SessionParticipantEntity>) =
    cast.singleOrNull { it.kind == "GM" && it.isAvailable() }
