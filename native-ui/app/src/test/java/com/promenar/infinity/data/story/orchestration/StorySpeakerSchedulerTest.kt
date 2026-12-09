package com.promenar.infinity.data.story.orchestration

import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

internal fun seat(name: String, sort: Int = 0, kind: String = "CHARACTER") =
    SessionParticipantEntity(UUID.randomUUID().toString(), "room", kind, displayName = name,
        characterSnapshotJson = "{}", sortIndex = sort, createdAt = 1, updatedAt = 1)

class StorySpeakerSchedulerTest {
    private val a = seat("甲", 1)
    private val b = seat("乙", 2)
    private val c = seat("丙", 3)
    private val cast = listOf(c, a, b)
    private val scheduler = StorySpeakerScheduler()

    @Test fun manualResolvesOnlyUnambiguousExplicitMentions() {
        assertEquals(a, scheduler.manual(cast, "请 @甲 发言"))
        assertEquals(b, scheduler.manual(cast, "", b.id))
        assertNull(scheduler.manual(cast, "甲"))
        assertNull(scheduler.manual(cast, "@甲 @乙"))
        assertNull(scheduler.manual(cast + seat("甲"), "@甲"))
    }

    @Test fun roundRobinUsesStableOrderSkipsAbsentAndStopsAtBudget() {
        for (budget in listOf(1, 3, 8)) {
            var previous = b.id
            repeat(budget + 1) { index ->
                val current = if (index == 0) cast else cast.map {
                    if (it == a) it.copy(presence = "ABSENT") else it
                }
                val next = scheduler.roundRobin(current, previous, index, budget)
                assertEquals(if (index == budget) null else if (index % 2 == 0) c else b, next)
                next?.let { previous = it.id }
            }
        }
    }

    @Test fun naturalPrefersMentionsAndFallsBackOnInvalidTimeoutOrDeparture() = runTest {
        suspend fun route(text: String, answer: suspend () -> String?, latest: List<SessionParticipantEntity> = cast) =
            scheduler.natural(cast, text, null, null, emptyList(), object : StoryLlmGateway {
                override suspend fun stream(request: StoryLlmRequest) = emptyFlow<StoryLlmEvent>()
                override suspend fun selectNextSpeaker(request: StoryRouterRequest): String? = answer()
            }) { latest }
        assertEquals(a, route("乙说请 @甲 发言", { error("不应路由") }))
        assertEquals(b, route("乙应该发言", { error("不应路由") }))
        assertEquals(c, route("请继续", { c.id }))
        assertEquals(a, route("请继续", { "无效" }))
        assertEquals(a, route("请继续", { awaitCancellation() }))
        assertEquals(a, route("请继续", { c.id }, cast - c))
    }

    @Test fun gmPlanRejectsOverBudgetAndValidatesEntireQueueBeforeDeduplicating() {
        val gm = seat("主持", kind = "GM")
        val public = StorySpeakerStep(a.id)
        val private = StorySpeakerStep(b.id, listOf(b.id, "GM").sorted())
        assertEquals(StoryToolCode.STEP_LIMIT_EXCEEDED, assertThrows(StoryToolValidation::class.java) {
            scheduler.validateGmPlan(listOf(public, public, private), cast + gm, true, 1)
        }.code)
        assertEquals(listOf(public, private), scheduler.validateGmPlan(listOf(public, public, private), cast + gm, true, 3))
        assertEquals(listOf(public, private), scheduler.validateGmPlan(listOf(public, private), cast + gm, true, 3))
        for (invalid in listOf(StorySpeakerStep(gm.id), StorySpeakerStep("外部"), private)) {
            assertThrows(IllegalArgumentException::class.java) {
                scheduler.validateGmPlan(listOf(public, invalid), cast + gm, false, 2)
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            scheduler.validateGmPlan(listOf(private), cast - b + gm, true, 3)
        }
    }
}
