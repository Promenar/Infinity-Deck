package com.promenar.infinity.data.story.access

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.catalog.StoryCatalogRepository
import com.promenar.infinity.data.story.catalog.StoryParticipantDraft
import com.promenar.infinity.data.story.catalog.StoryRoomDraft
import com.promenar.infinity.data.story.catalog.StoryRoomManager
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryAccessPolicyBatchChainTest {
    @get:Rule val assets = TemporaryFolder()
    private lateinit var db: InfinityDatabase
    private lateinit var manager: StoryRoomManager
    private val executedSql = CopyOnWriteArrayList<String>()

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            InfinityDatabase::class.java,
        ).setQueryCallback(
            object : RoomDatabase.QueryCallback {
                override fun onQuery(sqlQuery: String, bindArgs: List<Any?>) {
                    executedSql += sqlQuery
                }
            },
            Executor { it.run() },
        ).build()
        val catalog = StoryCatalogRepository(db, Files.createDirectory(assets.root.toPath().resolve("avatars")).toFile())
        manager = StoryRoomManager(db, catalog)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `单次父链查询加分批水合支持超900条历史且零逐条回表`() = runBlocking {
        val room = manager.createRoom(StoryRoomDraft("长剧场", listOf(StoryParticipantDraft.host(), StoryParticipantDraft("角色甲"))))
        val actor = db.storyRoomDao().getParticipants(room.sessionId).single { it.kind == "CHARACTER" }
        val count = 950
        val rows = (1..count).map { index ->
            MessageEntity(
                id = "m-$index",
                sessionId = room.sessionId,
                role = "assistant",
                content = "第 $index 句",
                createdAt = index.toLong(),
                parentMessageId = if (index == 1) null else "m-${index - 1}",
                storyAuthorKind = "CHARACTER",
                storyParticipantId = actor.id,
            )
        }
        db.withTransaction {
            db.messageDao().insertAll(rows)
            val current = checkNotNull(db.storyRoomDao().getRoom(room.sessionId))
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = "m-$count", headRevision = 1))
        }

        executedSql.clear()
        val scope = StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)

        assertThat(scope.activeChain).hasSize(count)
        assertThat(scope.activeChain.first().id).isEqualTo("m-1")
        assertThat(scope.activeChain.last().id).isEqualTo("m-$count")

        val parentLinkQueries = executedSql.filter {
            it.contains("SELECT id, parent_message_id FROM messages WHERE session_id = ?")
        }
        val batchQueries = executedSql.filter {
            it.contains("SELECT * FROM messages WHERE session_id = ?") && it.contains("AND id IN (")
        }
        val singleRowQueries = executedSql.filter {
            it.contains("SELECT * FROM messages WHERE session_id = ?") && it.contains("AND id = ?")
        }
        assertThat(parentLinkQueries).hasSize(1)
        assertThat(batchQueries).hasSize(2)
        assertThat(singleRowQueries).isEmpty()
    }

    @Test
    fun `消息父链存在环路时拒绝构建作用域`() = runBlocking {
        val room = manager.createRoom(StoryRoomDraft("环路房间", listOf(StoryParticipantDraft.host(), StoryParticipantDraft("角色甲"))))
        val actor = db.storyRoomDao().getParticipants(room.sessionId).single { it.kind == "CHARACTER" }
        db.withTransaction {
            db.messageDao().insertAll(
                listOf(
                    MessageEntity("loop-a", room.sessionId, "assistant", "A", createdAt = 1, parentMessageId = null, storyAuthorKind = "CHARACTER", storyParticipantId = actor.id),
                    MessageEntity("loop-b", room.sessionId, "assistant", "B", createdAt = 2, parentMessageId = "loop-a", storyAuthorKind = "CHARACTER", storyParticipantId = actor.id),
                ),
            )
            val current = checkNotNull(db.storyRoomDao().getRoom(room.sessionId))
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = "loop-b", headRevision = 1))
        }
        // 模拟受损库中出现的父子成环脏数据（绕过外键后直接篡改 parent_message_id）。
        val rawDb = db.openHelper.writableDatabase
        rawDb.execSQL("PRAGMA foreign_keys = OFF")
        try {
            rawDb.execSQL("UPDATE messages SET parent_message_id = 'loop-b' WHERE id = 'loop-a'")
        } finally {
            rawDb.execSQL("PRAGMA foreign_keys = ON")
        }

        val error = runCatching {
            StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        }.exceptionOrNull()
        assertThat(error).isInstanceOf(IllegalStateException::class.java)
        assertThat(error?.message).contains("剧场消息链存在循环")
    }

    @Test
    fun `消息父链缺失祖先或作者无效时拒绝构建作用域`() = runBlocking {
        val room = manager.createRoom(StoryRoomDraft("断裂房间", listOf(StoryParticipantDraft.host(), StoryParticipantDraft("角色甲"))))
        val actor = db.storyRoomDao().getParticipants(room.sessionId).single { it.kind == "CHARACTER" }
        db.withTransaction {
            db.messageDao().insert(
                MessageEntity("orphan", room.sessionId, "assistant", "断链", createdAt = 1, parentMessageId = null, storyAuthorKind = "CHARACTER", storyParticipantId = actor.id),
            )
            val current = checkNotNull(db.storyRoomDao().getRoom(room.sessionId))
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = "orphan", headRevision = 1))
        }
        val rawDb = db.openHelper.writableDatabase
        rawDb.execSQL("PRAGMA foreign_keys = OFF")
        try {
            rawDb.execSQL("UPDATE messages SET parent_message_id = 'missing-ancestor' WHERE id = 'orphan'")
        } finally {
            rawDb.execSQL("PRAGMA foreign_keys = ON")
        }
        val missingError = runCatching {
            StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        }.exceptionOrNull()
        assertThat(missingError).isInstanceOf(IllegalStateException::class.java)
        assertThat(missingError?.message).contains("剧场消息链缺失祖先")

        // 作者席位伪造仍由 validateStoryAuthor 拦截。
        db.withTransaction {
            db.messageDao().insert(
                MessageEntity("bad-author", room.sessionId, "assistant", "伪造", createdAt = 2, parentMessageId = null, storyAuthorKind = "CHARACTER", storyParticipantId = actor.id),
            )
            val current = checkNotNull(db.storyRoomDao().getRoom(room.sessionId))
            db.storyRoomDao().updateRoom(current.copy(activeHeadMessageId = "bad-author", headRevision = 2))
        }
        rawDb.execSQL("PRAGMA foreign_keys = OFF")
        try {
            rawDb.execSQL("UPDATE messages SET story_participant_id = 'non-existent-seat' WHERE id = 'bad-author'")
        } finally {
            rawDb.execSQL("PRAGMA foreign_keys = ON")
        }
        val authorError = runCatching {
            StoryAccessPolicy(db).openScope(room.sessionId, StoryReader.Player, StoryReader.Player)
        }.exceptionOrNull()
        assertThat(authorError).isNotNull()
    }
}
