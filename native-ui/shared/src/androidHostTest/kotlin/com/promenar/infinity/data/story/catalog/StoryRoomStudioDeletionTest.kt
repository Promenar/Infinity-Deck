package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.agent.PresetAgents
import com.promenar.infinity.data.agent.ensureTheaterAssistantAgent
import com.promenar.infinity.data.agent.filterVisibleAgentsForDirectory
import com.promenar.infinity.data.local.db.entity.FileEntry
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceMutationType
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.repository.IdentityTestDirectory
import com.promenar.infinity.data.repository.PrivateWorkspaceFileOps
import com.promenar.infinity.data.repository.RoomWorkspaceFileMutationJournal
import com.promenar.infinity.data.repository.TestWorkspaceFileOps
import com.promenar.infinity.data.repository.WorkspaceFileMutationRecoveryCoordinator
import com.promenar.infinity.data.repository.WorkspaceInternalStorage
import com.promenar.infinity.data.repository.WorkspaceMutationRecoveryCoordinator
import com.promenar.infinity.data.session.RemoteSessionDeletionCleanup
import com.promenar.infinity.data.session.RoomSessionDeletionTargetResolver
import com.promenar.infinity.data.session.RoomSessionWorkspaceMutationJournal
import com.promenar.infinity.data.session.SessionDeletionBarrier
import com.promenar.infinity.data.session.SessionExecutionGate
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.storage.SessionSceneAssetEntity
import com.promenar.infinity.domain.model.SessionRunMode
import com.promenar.infinity.infra.util.Sha256Utils
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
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

    @Test fun `联动暂存真实外置身份目录并清理房间场景与画室文件`() = runBlocking<Unit> {
        val fixture = privateStudio()
        val configured = fixture.manager
        assertTrue(configured.canDeleteBoundStudioSession(fixture.roomId))
        assertEquals(1, configured.deleteRoom(fixture.roomId, deleteStudioSession = true))
        assertFalse(fixture.directory.exists())
        assertNull(db.storyRoomDao().getRoom(fixture.roomId))
        assertTrue(db.storySceneAssetDao().listRoomScenes(fixture.roomId).isEmpty())
        assertFalse(fixture.sceneImage.exists())
        assertNull(db.sessionDao().getById("studio"))
        assertNull(db.messageDao().getById("studio-message"))
        assertTrue(db.fileEntryDao().getAllStatesByWorkspaceRootForCleanup("studio-root").isEmpty())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertEquals(listOf("recover", "ready", "commit"), fixture.events)
        assertNull(fixture.storage.readIdentity(fixture.identity))
        assertNull(fixture.storage.existingArea(fixture.identity))
        assertFalse(filterVisibleAgentsForDirectory(db.agentDao().getAll(), db.sessionDao().getAll())
            .any { PresetAgents.isTheaterAssistant(it.id) })
        assertTrue(withContext(Dispatchers.IO) {
            db.withReadSql("""SELECT 1 FROM resource_file_ops
                WHERE session_id = 'studio' AND op_type = 'remote_session_cleanup' AND phase = 'committed'""") { it.step() }
        })
        val cleaned = mutableListOf<String>()
        RemoteSessionDeletionCleanup(db).resume { cleaned += it }
        assertEquals(listOf("studio"), cleaned)
        RemoteSessionDeletionCleanup(db).resume { fail("收尾回执不应重复执行") }
    }

    @Test fun `取消联动时真实私有工作区与画室原样保留`() = runBlocking<Unit> {
        val fixture = privateStudio()
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, false))
        assertTrue(fixture.directory.resolve("image.png").exists())
        assertNotNull(db.sessionDao().getById("studio"))
        assertNotNull(fixture.storage.readIdentity(fixture.identity))
        assertTrue(fixture.events.isEmpty())
    }

    @Test fun `共享分支根仅删除画室会话并保留工作区与分支`() = runBlocking<Unit> {
        val fixture = privateStudio()
        val shared = WorkspaceEntity("shared", "branch_shared", "共享目录", "studio-root", 1)
        db.workspaceDao().insert(shared)
        db.sessionDao().insert(SessionEntity("branch", "agent", "分支", workspaceId = shared.id,
            parentSessionId = "studio", createdAt = 1, updatedAt = 1))
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertNull(db.sessionDao().getById("studio"))
        assertTrue(fixture.directory.resolve("image.png").exists())
        assertNotNull(db.fileEntryDao().getAnyStateByUuidForLifecycle("studio-root", "studio-root"))
        assertTrue(db.sessionDao().getById("branch")!!.parentSessionDeleted)
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertEquals(listOf("database-ready", "database-commit"), fixture.events)
    }

    @Test fun `遗留文件移动 journal 先恢复再暂存画室根`() = runBlocking<Unit> {
        val fixture = privateStudio()
        RoomWorkspaceFileMutationJournal(db).prepare("studio-root", WorkspaceMutationType.MOVE,
            "image.png", "pending.png", "image", fixture.identity)
        Files.move(fixture.directory.resolve("image.png").toPath(), fixture.directory.resolve("pending.png").toPath())
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertFalse(fixture.directory.exists())
    }

    @Test fun `已暂存但未提交的会话根恢复后再删除`() = runBlocking<Unit> {
        val fixture = privateStudio()
        fixture.journal.stage(checkNotNull(fixture.resolver.resolve("studio")))
        assertFalse(fixture.directory.exists())
        assertEquals(1, db.workspaceMutationDao().getUnfinished().size)
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertFalse(fixture.directory.exists())
        assertEquals(listOf("recover", "ready", "commit"), fixture.events)
    }

    @Test fun `父目录别名认领仍可核验并原子删除`() = runBlocking<Unit> {
        val fixture = privateStudio()
        val alias = assets.root.toPath().resolve("workspace-alias")
        Files.createSymbolicLink(alias, fixture.directory.parentFile.toPath())
        val aliasedPath = alias.resolve(fixture.directory.name).toString()
        val studio = checkNotNull(db.sessionDao().getById("studio"))
        db.sessionDao().update(studio.copy(workspacePath = aliasedPath))
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertFalse(fixture.directory.exists())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
    }

    @Test fun `另一个根UUID通过父目录别名认领同一物理目录时拒绝删除`() = runBlocking<Unit> {
        val fixture = privateStudio()
        val alias = assets.root.toPath().resolve("other-workspace-alias")
        Files.createSymbolicLink(alias, fixture.directory.parentFile.toPath())
        val aliasedPath = alias.resolve(fixture.directory.name).toString()
        db.sessionDao().insert(SessionEntity("other-studio", "agent", "其他会话", workspacePath = aliasedPath,
            workspaceRootUuid = "other-root", createdAt = 1, updatedAt = 1))
        db.fileEntryDao().insertAbort(FileEntry(
            uuid = "other-root", workspaceRootUuid = "other-root", parentUuid = null, name = "studio",
            hash = fixture.identity, isDirectory = true, physicalRootPath = aliasedPath,
            materializedPath = "/", createdAt = 1, updatedAt = 1,
        ))
        assertTrue(runCatching { fixture.manager.deleteRoom(fixture.roomId, true) }.isFailure)
        assertNotNull(db.storyRoomDao().getRoom(fixture.roomId))
        assertNotNull(db.sessionDao().getById("studio"))
        assertNotNull(db.sessionDao().getById("other-studio"))
        assertTrue(fixture.directory.resolve("image.png").exists())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertTrue(fixture.events.isEmpty())
    }

    @Test fun `无根记录的旧画室可从原有房间入口执行仅数据库删除`() = runBlocking<Unit> {
        val id = room().sessionId
        val directory = assets.newFolder("unclaimed-studio")
        db.sessionDao().insert(SessionEntity("studio", "agent", "画室", workspacePath = directory.path,
            workspaceRootUuid = "missing-root", createdAt = 1, updatedAt = 1))
        catalog.bindStudioSession(id, "studio")
        assertTrue(manager.canDeleteBoundStudioSession(id))
        assertEquals(1, manager.deleteRoom(id, true))
        assertNull(db.storyRoomDao().getRoom(id))
        assertNull(db.sessionDao().getById("studio"))
        assertTrue(directory.exists())
    }

    @Test fun `缺失物理目录与缺失根记录均按仅数据库删除`() = runBlocking<Unit> {
        for (missingRoot in listOf(true, false)) {
            val room = room()
            val studioId = "studio-$missingRoot"
            val parent = assets.newFolder("missing-$missingRoot").canonicalFile
            val directory = parent.resolve("studio")
            if (missingRoot) directory.mkdirs()
            db.sessionDao().insert(SessionEntity(studioId, "agent", "画室", workspacePath = directory.path,
                workspaceRootUuid = "missing-$missingRoot", createdAt = 1, updatedAt = 1))
            if (!missingRoot) db.fileEntryDao().insertAbort(FileEntry(
                uuid = "missing-false", workspaceRootUuid = "missing-false", parentUuid = null, name = "studio",
                hash = "unused", isDirectory = true, physicalRootPath = directory.path,
                materializedPath = "/", createdAt = 1, updatedAt = 1,
            ))
            catalog.bindStudioSession(room.sessionId, studioId)
            val resolver = RoomSessionDeletionTargetResolver(db, parent.toPath())
            val journal = RoomSessionWorkspaceMutationJournal(db, parent.toPath())
            val configured = StoryRoomManager(db, catalog, studioWorkspaceDeletion =
                StoryStudioWorkspaceDeletion(db, resolver, journal, SessionExecutionGate()))
            assertEquals(1, configured.deleteRoom(room.sessionId, deleteStudioSession = true))
            assertNull(db.sessionDao().getById(studioId))
            assertNull(db.storyRoomDao().getRoom(room.sessionId))
            assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
            assertEquals(missingRoot, directory.exists())
        }
    }

    @Test fun `删除等待已进入的工作区写租约并阻止新写入`() = runBlocking<Unit> {
        val fixture = privateStudio()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val writer = async {
            fixture.gate.withSessionWorkspaceAdmission("studio", "studio-root") {
                entered.complete(Unit)
                release.await()
            }
        }
        try {
            entered.await()
            val deletion = async { fixture.manager.deleteRoom(fixture.roomId, true) }
            withTimeout(5_000) { fixture.stopping.await() }
            assertTrue(fixture.directory.exists())
            assertNotNull(db.storyRoomDao().getRoom(fixture.roomId))
            assertTrue(runCatching { fixture.gate.requireWorkspaceWritable("studio-root") }.isFailure)
            release.complete(Unit)
            assertEquals(1, withTimeout(5_000) { deletion.await() })
        } finally {
            release.complete(Unit)
            writer.await()
        }
    }

    @Test fun `画室数据库删除异常回滚房间文件与屏障 后续可重试`() = runBlocking<Unit> {
        val fixture = privateStudio()
        db.executeBoundSql("""CREATE TRIGGER reject_studio_delete BEFORE DELETE ON sessions
            WHEN OLD.id = 'studio' BEGIN SELECT RAISE(ABORT, 'test studio delete rollback'); END""")
        assertTrue(runCatching { fixture.manager.deleteRoom(fixture.roomId, true) }.isFailure)
        assertNotNull(db.storyRoomDao().getRoom(fixture.roomId))
        assertEquals("studio", db.storyRoomDao().getRoom(fixture.roomId)?.studioSessionId)
        assertNotNull(db.sessionDao().getById("studio"))
        assertEquals(fixture.imageBytes, fixture.directory.resolve("image.png").length())
        assertEquals(1, db.storySceneAssetDao().listRoomScenes(fixture.roomId).size)
        assertTrue(fixture.sceneImage.exists())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertEquals(listOf("recover", "ready", "abort"), fixture.events)
        fixture.gate.requireWorkspaceWritable("studio-root")
        db.executeBoundSql("DROP TRIGGER reject_studio_delete")
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertFalse(fixture.directory.exists())
    }

    @Test fun `墓碑收尾回执写入失败时房间画室与暂存文件全部回滚`() = runBlocking<Unit> {
        val fixture = privateStudio()
        db.executeBoundSql("""CREATE TRIGGER reject_studio_receipt BEFORE INSERT ON resource_file_ops
            WHEN NEW.op_type = 'remote_session_cleanup' BEGIN SELECT RAISE(ABORT, 'test receipt rollback'); END""")
        assertTrue(runCatching { fixture.manager.deleteRoom(fixture.roomId, true) }.isFailure)
        assertEquals("studio", db.storyRoomDao().getRoom(fixture.roomId)?.studioSessionId)
        assertNotNull(db.sessionDao().getById("studio"))
        assertNotNull(db.messageDao().getById("studio-message"))
        assertTrue(fixture.directory.resolve("image.png").exists())
        assertTrue(db.workspaceMutationDao().getUnfinished().isEmpty())
        assertEquals(listOf("recover", "ready", "abort"), fixture.events)
        db.executeBoundSql("DROP TRIGGER reject_studio_receipt")
        assertEquals(1, fixture.manager.deleteRoom(fixture.roomId, true))
        assertFalse(fixture.directory.exists())
    }

    private data class PrivateStudio(
        val roomId: String,
        val directory: java.io.File,
        val imageBytes: Long,
        val sceneImage: java.io.File,
        val identity: String,
        val storage: WorkspaceInternalStorage,
        val resolver: RoomSessionDeletionTargetResolver,
        val journal: RoomSessionWorkspaceMutationJournal,
        val manager: StoryRoomManager,
        val gate: SessionExecutionGate,
        val stopping: CompletableDeferred<Unit>,
        val events: List<String>,
    )

    private suspend fun privateStudio(): PrivateStudio {
        val room = room()
        val parent = assets.newFolder("private-workspaces").canonicalFile
        val directory = parent.resolve("studio").apply { mkdir() }
        val image = directory.resolve("image.png")
        val pixels = BufferedImage(528, 528, BufferedImage.TYPE_INT_RGB)
        val random = java.util.Random(1)
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            pixels.setRGB(x, y, random.nextInt(1 shl 24))
        }
        check(ImageIO.write(pixels, "png", image))
        val storage = WorkspaceInternalStorage(assets.newFolder("private-metadata").canonicalFile.toPath(),
            directoryOpener = { IdentityTestDirectory(it) },
            metadataPublisher = { path, source, target, _ -> Files.move(path.resolve(source), path.resolve(target)); Unit })
        val ops = PrivateWorkspaceFileOps(storage, TestWorkspaceFileOps(identityStorage = storage))
        val identity = ops.ensureRoot(directory.toPath(), initializeIdentity = true)
        val privateArea = storage.area(identity)
        val areaIdentity = ops.ensureRoot(privateArea, initializeIdentity = true)
        storage.bindPrivateArea(privateArea, areaIdentity)
        Files.write(privateArea.resolve("private-proof"), byteArrayOf(1, 2, 3))
        val root = "studio-root"
        val assistant = ensureTheaterAssistantAgent(db)
        db.sessionDao().insert(SessionEntity("studio", assistant.id, "画室", workspacePath = directory.path,
            workspaceRootUuid = root, runMode = SessionRunMode.LINUX.name, createdAt = 1, updatedAt = 1))
        db.messageDao().insert(MessageEntity("studio-message", "studio", "assistant", "图片已生成", createdAt = 1))
        assertTrue(filterVisibleAgentsForDirectory(db.agentDao().getAll(), db.sessionDao().getAll())
            .any { PresetAgents.isTheaterAssistant(it.id) })
        db.fileEntryDao().insertAbort(FileEntry(
            uuid = root, workspaceRootUuid = root, parentUuid = null, name = "studio",
            hash = identity, isDirectory = true, physicalRootPath = directory.path,
            materializedPath = "/", createdAt = 1, updatedAt = 1,
        ))
        db.fileEntryDao().insertAbort(FileEntry(
            uuid = "image", workspaceRootUuid = root, parentUuid = root, name = image.name,
            hash = Sha256Utils.hash(image.readBytes()), isDirectory = false, physicalRootPath = directory.path,
            sizeBytes = image.length(), mimeType = "image/png", materializedPath = "/image.png",
            createdAt = 1, updatedAt = 1,
        ))
        catalog.bindStudioSession(room.sessionId, "studio")
        val imported = catalog.importPortraitAssetFromFile(image, "image/png")
        db.storySceneAssetDao().insertRoomScene(SessionSceneAssetEntity(
            id = "scene", sessionId = room.sessionId, name = "场景",
            manifestJson = encodeStorySceneManifest(StorySceneManifest(default = imported,
                views = listOf(StorySceneViewSlot("legacy", "原图", StoryPortraitAsset(image.path))))),
            createdAt = 1, updatedAt = 1,
        ))
        assertFalse(manager.canDeleteBoundStudioSession(room.sessionId))
        val verify: (java.nio.file.Path, String) -> Unit = { path, expected ->
            check(Files.isDirectory(path))
            ops.ensureRoot(path, initializeIdentity = false, expectedIdentity = expected)
            Unit
        }
        val resolver = RoomSessionDeletionTargetResolver(db, parent.toPath(), verifyIdentity = verify)
        val journal = RoomSessionWorkspaceMutationJournal(db, parent.toPath(), verifyIdentity = verify,
            afterRootDeleted = ops::removePrivateData, identityIsExternal = true)
        val recovery = WorkspaceMutationRecoveryCoordinator(
            workspaceParent = parent.toPath(),
            loadUnfinished = { db.workspaceMutationDao().getUnfinished() },
            sessionExists = db.sessionDao()::existsById,
            deletePrepared = { check(db.workspaceMutationDao().deletePrepared(it) == 1) },
            deleteCommitted = { check(db.workspaceMutationDao().deleteCommitted(it) == 1) },
            verifyRootIdentity = verify, identityIsExternal = true, afterRootDeleted = ops::removePrivateData,
        )
        val fileRecovery = WorkspaceFileMutationRecoveryCoordinator(db, ops)
        val gate = SessionExecutionGate()
        val stopping = CompletableDeferred<Unit>()
        val events = mutableListOf<String>()
        val configured = StoryRoomManager(db, catalog, studioWorkspaceDeletion = StoryStudioWorkspaceDeletion(
            db, resolver, journal, gate,
            recoverSessionDeletion = recovery::recoverSessionOrThrow,
            cancelAndJoinGeneration = { stopping.complete(Unit) },
            recoverFileMutations = {
                fileRecovery.recoverRootOrThrow(it.workspaceRootUuid)
                check(db.workspaceMutationDao().getUnfinished().isEmpty())
                check(image.exists())
                events += "recover"
            },
            acquireVectorBarrier = {
                object : SessionDeletionBarrier {
                    override suspend fun awaitReady() { events += "ready" }
                    override suspend fun commit() { events += "commit" }
                    override suspend fun abort() { events += "abort" }
                }
            },
            acquireDatabaseOnlyVectorBarrier = {
                object : SessionDeletionBarrier {
                    override suspend fun awaitReady() { events += "database-ready" }
                    override suspend fun commit() { events += "database-commit" }
                    override suspend fun abort() { events += "database-abort" }
                }
            },
        ))
        return PrivateStudio(room.sessionId, directory, image.length(), java.io.File(imported.path), identity,
            storage, resolver, journal, configured, gate, stopping, events)
    }

    private suspend fun bind(room: String, id: String = "studio", agent: String = "agent", title: String = "画室") {
        db.sessionDao().insert(SessionEntity(id, agent, title, createdAt = 1, updatedAt = 1))
        db.messageDao().insert(MessageEntity("$id-message", id, "user", "作画", createdAt = 1))
        catalog.bindStudioSession(room, id)
    }
}
