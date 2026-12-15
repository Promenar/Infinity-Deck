package com.promenar.infinity.audit

import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.catalog.StoryActorSnapshot
import com.promenar.infinity.data.story.catalog.StoryPresenceBaseline
import com.promenar.infinity.data.story.catalog.storySnapshotJson
import com.promenar.infinity.data.story.orchestration.StoryPresenceEvent
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.encodeForBranch
import com.promenar.infinity.data.story.storage.SessionParticipantEntity
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.sync.realtime.DomainFixture
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * AUD-06。jvmSharedMain 下的 data/sync/realtime/domain/SessionDomainApplier.kt 和
 * data/story/orchestration/StoryRunStore.kt。同步删除当前分支时，应沿回退后的链恢复角色在场状态。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StoryBranchPresenceAuditTest {
    @Test
    fun remoteDeletionOfActiveExitRestoresCastAtSurvivingHead() = runBlocking {
        DomainFixture().use { fixture ->
            val db = fixture.database
            val rooms = db.storyRoomDao()
            rooms.createRoom(
                SessionEntity(id = ROOM, agentId = "agent", createdAt = 1, updatedAt = 1),
                StoryRoomEntity(
                    sessionId = ROOM, playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
                    schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1,
                ),
            )
            rooms.saveParticipant(seat(HOST, "GM", 0, StoryActorSnapshot()))
            rooms.saveParticipant(seat(ACTOR, "CHARACTER", 1, StoryActorSnapshot(
                presenceBaseline = StoryPresenceBaseline(present = true, note = "", updatedBy = null),
            )))
            rooms.insertMessage(MessageEntity(
                id = ROOT, sessionId = ROOM, role = "assistant", content = "角色来到剧场",
                storyAuthorKind = "NARRATOR", createdAt = 2,
            ))
            rooms.insertMessage(MessageEntity(
                id = EXIT, sessionId = ROOM, role = "assistant", content = "主持人安排角色退场",
                parentMessageId = ROOT, storyAuthorKind = "GM", storyParticipantId = HOST, createdAt = 3,
            ))
            db.storyArtifactDao().insertArtifact(StoryArtifactEntity(
                id = "exit-event", sessionId = ROOM, anchorMessageId = EXIT,
                kind = "PRESENCE_EVENT", scopeKey = "PUBLIC", itemKey = "presence:" + ACTOR,
                payloadJson = StoryPresenceEvent(ACTOR, "角色", false, "退场", "主持人").encodeForBranch(0),
                createdAt = 3,
            ))
            StoryRunStore(db, StoryAccessPolicy(db)) { 4 }.switchHead(ROOM, EXIT)
            assertEquals("ABSENT", rooms.getParticipants(ROOM).single { it.id == ACTOR }.presence)
            fixture.ready()

            fixture.receive(fixture.deleted(fixture.message(ROOM, EXIT, ROOT), version = 1_000))

            assertNull(rooms.getMessage(ROOM, EXIT))
            assertEquals(ROOT, rooms.getRoom(ROOM)?.activeHeadMessageId)
            assertEquals("PRESENT", rooms.getParticipants(ROOM).single { it.id == ACTOR }.presence)
        }
    }

    private fun seat(id: String, kind: String, order: Int, snapshot: StoryActorSnapshot) =
        SessionParticipantEntity(
            id = id, sessionId = ROOM, kind = kind, displayName = if (kind == "GM") "主持人" else "角色",
            characterSnapshotJson = storySnapshotJson.encodeToString(snapshot), sortIndex = order,
            createdAt = 1, updatedAt = 1,
        )

    private companion object {
        const val ROOM = "audit-theater"
        const val ROOT = "story-root"
        const val EXIT = "story-exit"
        const val HOST = "00000000-0000-4000-8000-000000000001"
        const val ACTOR = "00000000-0000-4000-8000-000000000002"
    }
}
