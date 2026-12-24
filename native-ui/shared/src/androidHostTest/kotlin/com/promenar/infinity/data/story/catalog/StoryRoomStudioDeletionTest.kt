package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.RoomSessionWorkspaceMutationJournal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRoomStudioDeletionTest : StoryTestRoom() {
    @Test fun `默认删除仅移除房间并保留独占画室与消息`() = runBlocking<Unit> {
        val room = room()
        bind(room.sessionId)
        assertTrue(manager.canDeleteBoundStudioSession(room.sessionId))
        assertEquals(1, manager.deleteRoom(room.sessionId))
        assertNull(db.storyRoomDao().getRoom(room.sessionId))
        assertNotNull(db.sessionDao().getById("studio"))
        assertNotNull(db.messageDao().getById("studio-message"))
    }

    @Test fun `主动联动删除独占普通画室与消息并可重试`() = runBlocking<Unit> {
        val room = room()
        bind(room.sessionId)
        assertEquals(1, manager.deleteRoom(room.sessionId, deleteStudioSession = true))
        assertNull(db.sessionDao().getById("studio"))
        assertNull(db.messageDao().getById("studio-message"))
        assertFalse(manager.canDeleteBoundStudioSession(room.sessionId))
        assertEquals(0, manager.deleteRoom(room.sessionId, deleteStudioSession = true))
    }

    @Test fun `共享画室在第一间房间删除后保留并对剩余房间可删`() = runBlocking<Unit> {
        val left = room()
        val right = room()
        bind(left.sessionId)
        catalog.bindStudioSession(right.sessionId, "studio")
        assertFalse(manager.canDeleteBoundStudioSession(left.sessionId))
        assertEquals(1, manager.deleteRoom(left.sessionId, deleteStudioSession = true))
        assertEquals("studio", db.storyRoomDao().getRoom(right.sessionId)?.studioSessionId)
        assertNotNull(db.messageDao().getById("studio-message"))
        assertTrue(manager.canDeleteBoundStudioSession(right.sessionId))
    }

    @Test fun `锁内复查共享关系以免确认后绑定新房间时误删`() = runBlocking<Unit> {
        val left = room()
        val right = room()
        bind(left.sessionId)
        val deleting = StoryRoomManager(db, catalog, onRoomDeleted = { catalog.bindStudioSession(right.sessionId, "studio") })
        assertTrue(deleting.canDeleteBoundStudioSession(left.sessionId))
        assertEquals(1, deleting.deleteRoom(left.sessionId, deleteStudioSession = true))
        assertNotNull(db.sessionDao().getById("studio"))
    }

    @Test fun `按系统身份工坊固定标识和公共标题保护会话`() = runBlocking<Unit> {
        val protected = listOf(
            Triple("system", "__system__", "画室"),
            Triple("theater_asset_workshop", "agent", "改名工坊"),
            Triple("public-title", "agent", "全局资产工坊"),
        )
        for ((id, agent, title) in protected) {
            val room = room()
            bind(room.sessionId, id, agent, title)
            assertFalse(manager.canDeleteBoundStudioSession(room.sessionId))
            assertEquals(1, manager.deleteRoom(room.sessionId, deleteStudioSession = true))
            assertNotNull(db.sessionDao().getById(id))
        }
    }

    @Test fun `联动使用工作区暂存与会话事务清理独占私有目录`() = runBlocking<Unit> {
        val room = room()
        val parent = assets.newFolder("private-workspaces").canonicalFile
        val directory = parent.resolve("studio").apply { mkdir() }
        directory.resolve("image.png").writeText("测试画室文件")
        val root = "studio-root"
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", workspacePath = directory.path,
            workspaceRootUuid = root, createdAt = 1, updatedAt = 1))
        db.fileEntryDao().insertAbort(FileEntry(
            uuid = root, workspaceRootUuid = root, parentUuid = null, name = "studio",
            hash = "test-workspace-identity", isDirectory = true, physicalRootPath = directory.path,
            materializedPath = "/", createdAt = 1, updatedAt = 1,
        ))
        catalog.bindStudioSession(room.sessionId, "studio")
        assertFalse(manager.canDeleteBoundStudioSession(room.sessionId))
        val resolver = RoomSessionDeletionTargetResolver(db, parent.toPath()) { path, identity ->
            check(path.toFile().isDirectory && identity == "test-workspace-identity")
        }
        val journal = RoomSessionWorkspaceMutationJournal(db, parent.toPath(), verifyIdentity = { path, identity ->
            check(path.toFile().isDirectory && identity == "test-workspace-identity")
        })
        val configured = StoryRoomManager(db, catalog, studioWorkspaceDeletion =
            StoryStudioWorkspaceDeletion(db, resolver, journal) { _, block -> block() })
        assertTrue(configured.canDeleteBoundStudioSession(room.sessionId))
        assertEquals(1, configured.deleteRoom(room.sessionId, deleteStudioSession = true))
        assertFalse(directory.exists())
        assertNull(db.sessionDao().getById("studio"))
        assertTrue(db.fileEntryDao().getAllStatesByWorkspaceRootForCleanup(root).isEmpty())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
    }

    private suspend fun bind(room: String, id: String = "studio", agent: String = "agent", title: String = "画室") {
        db.sessionDao().insert(SessionEntity(id, agent, title, createdAt = 1, updatedAt = 1))
        db.messageDao().insert(MessageEntity("$id-message", id, "user", "作画", createdAt = 1))
        catalog.bindStudioSession(room, id)
    }
}
