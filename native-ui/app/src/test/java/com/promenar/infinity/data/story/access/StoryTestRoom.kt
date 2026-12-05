package com.promenar.infinity.data.story.access

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.promenar.infinity.data.local.db.InfinityDatabase
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.storage.StoryVisibilityCodec
import org.junit.After
import org.junit.Before
import java.nio.file.Files
import java.util.UUID

abstract class StoryTestRoom {
    protected lateinit var db: InfinityDatabase
    protected lateinit var catalog: StoryCatalogRepository
    protected lateinit var manager: StoryRoomManager
    protected val assets = org.junit.rules.TemporaryFolder()
    @get:org.junit.Rule val assetDirectory get() = assets

    @Before fun openDb() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), InfinityDatabase::class.java,
        ).build()
        catalog = StoryCatalogRepository(db, Files.createDirectory(assets.root.toPath().resolve("avatars")).toFile())
        manager = StoryRoomManager(db, catalog)
    }

    @After fun closeDb() = db.close()

    protected suspend fun room(title: String = "剧场", cast: List<StoryParticipantDraft> = listOf(actor("甲"))) =
        manager.createRoom(StoryRoomDraft(title, cast, opening = "公开开场"))

    protected fun actor(name: String, gm: Boolean = false) =
        StoryParticipantDraft(name, if (gm) StoryActorKind.GM else StoryActorKind.CHARACTER)

    protected suspend fun message(
        sessionId: String, text: String, parent: String?, author: String = "PLAYER",
        seat: String? = null, audience: List<String>? = null, makeHead: Boolean = true,
    ): MessageEntity {
        val rooms = db.storyRoomDao()
        val ids = rooms.getParticipants(sessionId).map { it.id }.toSet()
        val row = MessageEntity(
            UUID.randomUUID().toString(), sessionId, "user", text,
            createdAt = 1, parentMessageId = parent, storyAuthorKind = author,
            storyParticipantId = seat, visibleToJson = StoryVisibilityCodec.encode(audience, ids),
        )
        rooms.insertMessage(row)
        if (makeHead) {
            val current = requireNotNull(rooms.getRoom(sessionId))
            rooms.updateRoom(current.copy(activeHeadMessageId = row.id, headRevision = current.headRevision + 1))
        }
        return row
    }
}
