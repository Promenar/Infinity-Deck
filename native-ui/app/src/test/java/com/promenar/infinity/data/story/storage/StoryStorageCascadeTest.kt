package com.promenar.infinity.data.story.storage

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.THEATER_SENTINEL_AGENT_ID
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

@org.junit.runner.RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryStorageCascadeTest {
    private val seat = "50addfca-9eb4-47da-a6c7-771902b4ff16"
    private val otherSeat = "65db3915-20fd-43dc-b1a2-8cdd10007435"
    private lateinit var db: InfinityDatabase

    @Before fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, InfinityDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun `管理事务拒绝异房间席位 ACL 和来源 并保留离席作者`() = runBlocking<Unit> {
        val rooms = db.storyRoomDao()
        val artifacts = db.storyArtifactDao()
        createRoom("a", seat)
        createRoom("b", otherSeat)
        val invalidAuthors = listOf(
            message("m", "a").copy(storyParticipantId = otherSeat),
            message("m", "a").copy(storyAuthorKind = "GM"),
            message("m", "a").copy(storyAuthorKind = null),
            message("m", "a").copy(storyAuthorKind = "PLAYER"),
            message("m", "a").copy(visibleToJson = """["$otherSeat"]"""),
        )
        for (invalid in invalidAuthors) {
            assertThat(runCatching { rooms.insertMessage(invalid) }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
        assertThat(rooms.getMessages("a")).isEmpty()
        rooms.insertMessage(message("m", "a"))
        rooms.insertMessage(message("other", "b").copy(storyParticipantId = otherSeat))
        val artifact = StoryArtifactEntity("memory", "a", "m", "MEMORY", "room", "first", payloadJson = "{}", createdAt = 1)
        val wrongSource = StoryArtifactSourceEntity("memory", "b", "other", 0)
        assertThat(runCatching { artifacts.insertArtifact(artifact, listOf(wrongSource)) }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
        assertThat(runCatching { artifacts.insertArtifact(artifact, listOf(wrongSource.copy(sessionId = "a"))) }.exceptionOrNull())
            .isInstanceOf(SQLiteConstraintException::class.java)
        assertThat(artifacts.getArtifacts("a", "MEMORY")).isEmpty()
        val original = rooms.getParticipants("a").single()
        assertThat(runCatching { rooms.saveParticipant(original.copy(sessionId = "b")) }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
        rooms.saveParticipant(original.copy(presence = "ABSENT"))
        assertThat(rooms.getPresentParticipants("a")).isEmpty()
        assertThat(rooms.getMessage("a", "m")?.storyParticipantId).isEqualTo(seat)
        assertThat(rooms.getSession("a")?.agentId).isEqualTo(THEATER_SENTINEL_AGENT_ID)
        assertThat(db.agentDao().getById(THEATER_SENTINEL_AGENT_ID)).isNull()
    }

    @Test fun `删除消息子树或房间级联清理五类派生表并保持外键完整`() = runBlocking<Unit> {
        val rooms = db.storyRoomDao()
        val artifacts = db.storyArtifactDao()
        createRoom("a", seat)
        rooms.insertMessage(message("parent", "a"))
        rooms.insertMessage(message("anchor", "a").copy(parentMessageId = "parent"))
        rooms.updateRoom(rooms.getRoom("a")!!.copy(activeHeadMessageId = "anchor"))
        insertDerivedRows("anchor", "parent")
        assertRowCounts(1)

        assertThat(rooms.deleteMessage("a", "parent")).isEqualTo(1)
        assertThat(rooms.getMessages("a")).isEmpty()
        assertThat(rooms.getRoom("a")?.activeHeadMessageId).isNull()
        assertThat(rooms.getRoom("a")?.headRevision).isEqualTo(1)
        assertRowCounts(0)

        rooms.insertMessage(message("source", "a"))
        rooms.insertMessage(message("anchor", "a"))
        insertDerivedRows("anchor", "source")
        assertThat(rooms.deleteMessage("a", "source")).isEqualTo(1)
        assertThat(artifacts.getArtifacts("a", "MEMORY")).hasSize(1)
        assertThat(artifacts.getArtifactSources("a", "memory")).isEmpty()
        artifacts.deleteArtifact("a", "memory")
        artifacts.insertArtifact(
            StoryArtifactEntity("memory", "a", "anchor", "MEMORY", "room", "first", payloadJson = "{}", createdAt = 1),
            listOf(StoryArtifactSourceEntity("memory", "a", "anchor", 0)),
        )
        assertRowCounts(1)
        assertThat(rooms.deleteRoom("a")).isEqualTo(1)
        assertThat(rooms.getParticipants("a")).isEmpty()
        assertThat(rooms.getRunByRequestKey("a", "request")).isNull()
        assertRowCounts(0)
    }

    private suspend fun createRoom(id: String, participantId: String) {
        val rooms = db.storyRoomDao()
        rooms.createRoom(
            SessionEntity(id, "ignored", createdAt = 1, updatedAt = 1),
            StoryRoomEntity(id, playerSnapshotJson = "{}", perspectiveMode = "PLAYER", schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1),
        )
        rooms.saveParticipant(SessionParticipantEntity(
            participantId, id, "CHARACTER", displayName = "席位", characterSnapshotJson = "{}", sortIndex = 0, createdAt = 1, updatedAt = 1,
        ))
    }

    private fun message(id: String, sessionId: String) = MessageEntity(
        id, sessionId, "assistant", "内容", createdAt = 1, storyAuthorKind = "CHARACTER", storyParticipantId = seat,
    )

    private suspend fun insertDerivedRows(anchor: String, source: String) {
        val rooms = db.storyRoomDao()
        val artifacts = db.storyArtifactDao()
        if (rooms.getRunByRequestKey("a", "request") == null) rooms.insertRun(StoryRunEntity(
            "run", "a", "request", "{}", "TURN", "DONE", expectedHeadRevision = 0,
            expectedPolicyRevision = 0, checkpointJson = "{}", createdAt = 1, updatedAt = 1,
        ))
        artifacts.insertTurnCommit(StoryTurnCommitEntity(anchor, "a", "run", 0, createdAt = 1))
        artifacts.insertStateVersion(StoryStateBoardVersionEntity("state", "a", anchor, "TURN", "{}", 1))
        artifacts.insertDiceRoll(StoryDiceRollEntity("dice", "a", anchor, "call", "CHARACTER", seat, "{}", "{}", """["GM"]""", 1))
        artifacts.insertArtifact(
            StoryArtifactEntity("memory", "a", anchor, "MEMORY", "room", "first", payloadJson = "{}", createdAt = 1),
            listOf(StoryArtifactSourceEntity("memory", "a", source, 0)),
        )
    }

    private fun assertRowCounts(expected: Int) {
        val sqlite = db.openHelper.writableDatabase
        for (table in listOf("story_turn_commits", "story_state_board_versions", "story_dice_rolls", "story_artifacts", "story_artifact_sources")) {
            assertThat(sqlite.query("SELECT * FROM $table").use { it.count }).isEqualTo(expected)
        }
        assertThat(sqlite.query("PRAGMA foreign_key_check").use { it.count }).isEqualTo(0)
    }
}
