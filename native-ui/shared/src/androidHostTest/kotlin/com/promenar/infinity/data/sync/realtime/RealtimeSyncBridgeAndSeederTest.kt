package com.promenar.infinity.data.sync.realtime

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.ToolExecutionLedgerEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.local.db.withReadSql
import com.promenar.infinity.data.security.SecretCatalog
import com.promenar.infinity.data.security.SecretId
import com.promenar.infinity.data.security.SecretStore
import com.promenar.infinity.data.story.storage.StoryRoomEntity
import com.promenar.infinity.data.story.storage.StoryTurnCommitEntity
import com.promenar.infinity.data.sync.realtime.domain.BusinessSnapshot
import com.promenar.infinity.data.sync.realtime.domain.LARGE_PAYLOAD_PAGE_SIZE
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerKey
import com.promenar.infinity.data.sync.realtime.domain.LocalWorkspaceBindingStore
import com.promenar.infinity.data.sync.realtime.domain.LocalCaptureRequests
import com.promenar.infinity.data.sync.realtime.domain.RealtimeSyncDomainRegistry
import com.promenar.infinity.data.sync.realtime.domain.messageTable
import com.promenar.infinity.data.sync.realtime.store.RoomPeerTrustStore
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SecretPayloadAead
import com.promenar.infinity.data.sync.realtime.transport.RealtimeIdentityManager
import com.promenar.infinity.platform.AndroidKeyValueStoreFactory
import com.promenar.infinity.platform.KeyValueStoreFactory
import java.io.ByteArrayInputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RealtimeSyncBridgeAndSeederTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `防抖合并连续失效的领域并保留全量兜底`() = runTest {
        val requests = LocalCaptureRequests(250)
        val capture = async { requests.next() }
        requests.request(setOf(SyncDomain.MESSAGE))
        advanceTimeBy(100)
        requests.request(setOf(SyncDomain.SESSION))
        advanceTimeBy(100)
        requests.request(setOf(SyncDomain.MESSAGE))
        advanceTimeBy(249)
        runCurrent()
        assertThat(capture.isCompleted).isFalse()
        advanceTimeBy(1)
        runCurrent()
        assertThat(capture.await()).containsExactly(SyncDomain.MESSAGE, SyncDomain.SESSION)

        val immediate = LocalCaptureRequests(0)
        immediate.request(setOf(SyncDomain.MESSAGE))
        immediate.request(SyncDomain.entries.toSet())
        assertThat(immediate.next()).containsExactlyElementsIn(SyncDomain.entries)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `立即捕获打断防抖且合并已排队领域`() = runTest {
        val requests = LocalCaptureRequests(250)
        val capture = async { requests.next() }
        requests.request(setOf(SyncDomain.MESSAGE))
        advanceTimeBy(100)
        assertThat(capture.isCompleted).isFalse()
        requests.request(setOf(SyncDomain.CREDENTIALS), immediately = true)
        runCurrent()
        assertThat(capture.isCompleted).isTrue()
        assertThat(capture.await()).containsExactly(SyncDomain.MESSAGE, SyncDomain.CREDENTIALS)
    }

    @Test
    fun `普通消息以十六行分批读取且分页锚点不丢行`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.database.sessionDao().insert(SessionEntity("s", "a", createdAt = 1, updatedAt = 1))
            val count = LARGE_PAYLOAD_PAGE_SIZE * 2 + 1
            repeat(count) { index ->
                f.database.messageDao().insert(MessageEntity("消息$index", "s", "user", "正文", createdAt = index.toLong()))
            }
            var anchor = Long.MIN_VALUE
            val pages = List(3) {
                messageTable.page(f.database, anchor, LARGE_PAYLOAD_PAGE_SIZE).also { anchor = it.last().first }
            }
            assertThat(pages.map { it.size }).containsExactly(16, 16, 1).inOrder()
            assertThat(pages.flatten().map { (_, row) -> row["id"] })
                .containsExactlyElementsIn(List(count) { JsonPrimitive("消息$it") }).inOrder()
            assertThat(messageTable.page(f.database, anchor, LARGE_PAYLOAD_PAGE_SIZE)).isEmpty()
            assertThat(messageTable.page(f.database, Long.MIN_VALUE)).hasSize(count)
        }
    }

    @Test
    fun `本机凭据首次捕获和更新的密钥存取均在写事务外`(): Unit = runBlocking {
        var checkTransaction = {}
        val backing = MemoryRealtimeSecrets()
        val secrets = object : SecretStore by backing {
            override fun ids(): Set<SecretId> {
                checkTransaction()
                return backing.ids()
            }
            override fun get(id: SecretId): ByteArray? {
                checkTransaction()
                return backing.get(id)
            }
            override fun put(id: SecretId, value: ByteArray) {
                checkTransaction()
                backing.put(id, value)
            }
        }
        DomainFixture(secrets = secrets).use { fixture ->
            fixture.ready()
            val bridge = fixture.registry.localBridge(fixture.store, fixture.device(), debounceMillis = 0)
            checkTransaction = { assertThat(fixture.database.inTransaction()).isFalse() }
            fixture.database.agentDao().insert(AgentEntity("本机助手", "本机助手", createdAt = 1))
            secrets.put(SecretCatalog.embeddingApiKey, byteArrayOf(1))
            assertThat(bridge.captureLocalChangesOnce().map { it.lane }).containsExactly(SyncLane.DATA, SyncLane.SECRET)
            secrets.put(SecretCatalog.embeddingApiKey, byteArrayOf(2))
            assertThat(bridge.captureLocalChangesOnce()).hasSize(1)
            assertThat(bridge.captureLocalChangesOnce()).isEmpty()
        }
    }

    @Test
    fun `远端应用前捕获本机未扫描的消息编辑`(): Unit = runBlocking {
        DomainFixture().use { fixture ->
            fixture.ready()
            val database = fixture.database
            val bridge = fixture.registry.localBridge(fixture.store, fixture.device(), debounceMillis = 0)
            database.agentDao().insert(AgentEntity("助手", "助手", createdAt = 1))
            database.sessionDao().insert(SessionEntity("会话", "助手", title = "会话", createdAt = 1, updatedAt = 1))
            database.messageDao().insert(MessageEntity("消息", "会话", "user", "本机初稿", createdAt = 2))
            bridge.captureLocalChangesOnce()
            database.executeBoundSql("UPDATE messages SET content = ? WHERE id = ?", arrayOf("本机编辑", "消息"))

            val incoming = fixture.message("会话", "消息", clock = 1)
            val target = fixture.registry.withProjection(fixture.store, bridge)
            val ack = target.applyDelta(fixture.fence, DeltaBatch("对端副本", SyncLane.DATA, listOf(DeltaEntry(1, listOf(incoming)))))
            assertThat(ack.appliedSeq).isEqualTo(1L)
            assertThat(database.messageDao().getById("消息")?.content).isEqualTo("本机编辑")
            assertThat(bridge.captureLocalChangesOnce()).isEmpty()
        }
    }

    @Test
    fun `双向播种和增量保留各端私有根`(): Unit = runBlocking {
        DomainFixture().use { left ->
            DomainFixture().use { right ->
                val roots = listOf(UUID.randomUUID().toString(), UUID.randomUUID().toString())
                val devices = listOf(left, right)
                for ((index, device) in devices.withIndex()) {
                    device.database.sessionDao().insert(SessionEntity(
                        "shared", "agent", title = "初始标题", workspaceRootUuid = roots[index],
                        workspacePath = "/local/$index", createdAt = 1, updatedAt = 1,
                    ))
                    device.ready(devices[1 - index].device())
                    device.store.openBaseline(device.fence, SyncLane.DATA).use { source ->
                        assertThat(source.inputStream.readBytes().decodeToString()).doesNotContain("workspace_root_uuid")
                    }
                }
                for ((index, device) in devices.withIndex()) {
                    device.database.executeBoundSql("UPDATE sessions SET title = ? WHERE id = ?",
                        arrayOf("同步标题 $index", "shared"))
                    device.registry.localBridge(device.store, device.device()).captureLocalChangesOnce()
                    val delta = device.store.readDelta(device.fence, SyncLane.DATA, 0, 1_000_000)
                    assertThat(delta.entries.flatMap { it.mutations }.map { it.recordKey }).contains("title")
                    assertThat(delta.entries.flatMap { it.mutations }.map { it.recordKey }).doesNotContain("workspace_root_uuid")
                    device.transferTo(devices[1 - index], SyncLane.DATA)
                    val target = devices[1 - index].database.sessionDao().getById("shared")
                    assertThat(target?.title).isEqualTo("同步标题 $index")
                    assertThat(target?.workspaceRootUuid).isEqualTo(roots[1 - index])
                }
            }
        }
    }

    @Test
    fun `远端墓碑与关联清理及游标一起提交而运行时回执可重放`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val db = f.database
            db.sessionDao().insert(SessionEntity("parent", "助手", createdAt = 1, updatedAt = 1))
            db.sessionDao().insert(SessionEntity(
                "child", "助手", createdAt = 2, updatedAt = 2, parentSessionId = "parent",
            ))
            db.messageDao().insert(MessageEntity("old", "parent", "user", "旧消息", createdAt = 1))
            val tombstone = f.deleted(f.meta("parent"), 20, "__entity__")
            val delta = DeltaBatch("原子删除", SyncLane.DATA, listOf(DeltaEntry(1, listOf(tombstone))))
            db.executeBoundSql("""
                CREATE TRIGGER reject_remote_delete BEFORE DELETE ON sessions
                WHEN OLD.id = 'parent' BEGIN SELECT RAISE(ABORT, 'test remote rollback'); END
            """.trimIndent())

            assertThat(runCatching { f.store.applyDelta(f.fence, delta) }.isFailure).isTrue()
            assertThat(db.sessionDao().getById("child")?.parentSessionId).isEqualTo("parent")
            assertThat(db.messageDao().getById("old")).isNotNull()
            assertThat(f.store.state(f.fence, SyncLane.DATA).appliedSeq).isEqualTo(0)
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_tombstones WHERE entity_id = 'parent'")).isEqualTo(0)
            assertThat(f.scalar("SELECT COUNT(*) FROM resource_file_ops WHERE op_type = 'remote_session_cleanup'")).isEqualTo(0)
            db.executeBoundSql("DROP TRIGGER reject_remote_delete")

            var cleanups = 0
            val registry = RealtimeSyncDomainRegistry(db, f.preferences, f.secrets, onRemoteSessionDeleted = { id ->
                assertThat(id).isEqualTo("parent")
                assertThat(db.sessionDao().getById("parent")).isNull()
                assertThat(db.sessionDao().getById("child")?.parentSessionDeleted).isTrue()
                assertThat(db.messageDao().getById("old")).isNull()
                assertThat(f.store.state(f.fence, SyncLane.DATA).appliedSeq).isEqualTo(1)
                if (++cleanups == 1) throw IOException("模拟提交后运行时中断")
            })
            val projecting = registry.withProjection(f.store)
            expectSyncFailure<IOException> { projecting.applyDelta(f.fence, delta) }
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_tombstones WHERE entity_id = 'parent'")).isEqualTo(1)
            assertThat(f.scalar("SELECT COUNT(*) FROM resource_file_ops WHERE op_type = 'remote_session_cleanup'")).isEqualTo(1)
            assertThat(projecting.applyDelta(f.fence, delta).appliedSeq).isEqualTo(1)
            projecting.applyDelta(f.fence, delta)
            assertThat(cleanups).isEqualTo(2)
            assertThat(f.scalar("SELECT COUNT(*) FROM resource_file_ops WHERE op_type = 'remote_session_cleanup'")).isEqualTo(0)
        }
    }

    @Test
    fun `远端会话墓碑解绑已有分支且迟到记录不能恢复父会话`(): Unit = runBlocking {
        DomainFixture().use { left ->
            DomainFixture().use { right ->
                left.ready(right.device())
                right.ready(left.device())
                val bridge = left.registry.localBridge(left.store, left.device())
                val db = left.database
                db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
                db.sessionDao().insert(SessionEntity("parent", "agent", createdAt = 1, updatedAt = 1))
                db.sessionDao().insert(SessionEntity(
                    "child", "agent", createdAt = 2, updatedAt = 2, parentSessionId = "parent",
                ))
                db.messageDao().insert(MessageEntity("old", "parent", "user", "旧消息", createdAt = 1))
                bridge.captureLocalChangesOnce()
                left.transferTo(right, SyncLane.DATA)

                // 协调删除先从 Room 提交，再由捕获层生产可复制的实体墓碑。
                com.promenar.infinity.data.session.RoomSessionDeletionTransaction(db).deleteWithoutWorkspace("parent")
                bridge.captureLocalChangesOnce()
                left.transferTo(right, SyncLane.DATA)

                val replica = right.database
                assertThat(replica.sessionDao().getById("parent")).isNull()
                assertThat(replica.messageDao().getById("old")).isNull()
                assertThat(replica.sessionDao().getById("child")?.parentSessionId).isNull()
                assertThat(replica.sessionDao().getById("child")?.parentSessionDeleted).isTrue()

                // 使用更高 Lamport 版本模拟断线期间另一端积压的写入。
                val late = left.mutation(SyncDomain.SESSION, "parent", "__meta__",
                    """{"id":"parent","agentId":"agent","createdAt":1}""".encodeToByteArray(), 999)
                val lateBranch = left.mutation(SyncDomain.SESSION, "late-child", "__meta__",
                    """{"agentId":"agent","createdAt":3,"parentSessionId":"parent"}""".encodeToByteArray(), 1_000)
                val lateLink = left.mutation(SyncDomain.SESSION, "child", "parent_session_id",
                    """"parent"""".encodeToByteArray(), 1_001)
                val lateMessage = left.message("parent", "new", clock = 1_002)
                val cursor = right.store.state(right.fence, SyncLane.DATA)
                right.store.applyDelta(right.fence, DeltaBatch(
                    cursor.remoteEpoch!!, SyncLane.DATA,
                    listOf(
                        DeltaEntry(cursor.appliedSeq + 1, listOf(late, lateBranch, lateLink)),
                        DeltaEntry(cursor.appliedSeq + 2, listOf(lateMessage)),
                    ),
                ))
                assertThat(replica.sessionDao().getById("parent")).isNull()
                assertThat(replica.messageDao().getById("new")).isNull()
                for (id in listOf("child", "late-child")) {
                    assertThat(replica.sessionDao().getById(id)?.parentSessionId).isNull()
                    assertThat(replica.sessionDao().getById(id)?.parentSessionDeleted).isTrue()
                }
            }
        }
    }

    @Test
    fun `历史播种重入并保留本机绑定与可移植的历史记录`(): Unit = runBlocking {
        DomainFixture().use { f ->
            val db = f.database
            db.workspaceDao().insert(WorkspaceEntity("shared-1", WorkspaceEntity.KIND_SHARED, "本机目录", "/local/history", 1))
            db.workspaceDao().insert(WorkspaceEntity("project-1", WorkspaceEntity.KIND_PROJECT, "受管项目", "demo", 1))
            db.agentDao().insert(AgentEntity(id = "助手", name = "历史", defaultWorkspaceId = "shared-1", createdAt = 1))
            db.sessionDao().insert(SessionEntity(
                id = "会话", agentId = "助手", workspaceId = "shared-1", workspacePath = "/local/history",
                createdAt = 1, updatedAt = 1,
            ))
            db.messageDao().insert(MessageEntity("历史消息", "会话", "user", "历史内容", createdAt = 1))
            db.messageDao().insert(MessageEntity("流式消息", "会话", "assistant", "片段", status = "streaming", createdAt = 2))
            db.storyRoomDao().createRoom(
                SessionEntity("房间", "__theater__", createdAt = 1, updatedAt = 1),
                StoryRoomEntity("房间", playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
                    schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1),
            )
            db.storyRoomDao().insertMessage(MessageEntity(
                "回合", "房间", "user", "开场", createdAt = 2, storyAuthorKind = "PLAYER",
            ))
            db.storyArtifactDao().insertTurnCommit(StoryTurnCommitEntity("回合", "房间", createdAt = 2))
            f.preferences.open("infinity_settings").edit(commit = true) { putString("language", "zh-CN") }
            f.secrets.put(SecretCatalog.tavilyApiKey, byteArrayOf(5, 4, 3))
            val local = f.device()
            val started = f.mutation(SyncDomain.SETTINGS, "settings", "language",
                """{"type":"STRING","value":"zh-CN"}""".encodeToByteArray(), 100)
                .let { it.copy(version = it.version.copy(writerId = local)) }
            expectSyncFailure<IOException> {
                f.store.seedExistingRecords { offset -> if (offset == 0L) listOf(started) else throw IOException("模拟播种中断") }
            }
            assertThat(f.store.ensureInitialized().seedState).isEqualTo(RoomSyncOpLogStore.SEED_IN_PROGRESS)
            val seeder = f.registry.seeder(f.store, local)
            seeder.seedExistingRecords()
            seeder.seedExistingRecords()
            assertThat(f.store.ensureInitialized().seedState).isEqualTo(RoomSyncOpLogStore.SEED_READY)
            assertThat(LocalWorkspaceBindingStore(db).read("会话")?.localPath).isEqualTo("/local/history")
            assertThat(db.realtimeSyncDao().storyCommit("回合")?.roomId).isEqualTo("房间")
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_records WHERE record_key = '流式消息'")).isEqualTo(0)
            assertThat(f.scalar("SELECT COUNT(DISTINCT domain) FROM sync_records")).isEqualTo(8)
            assertThat(db.realtimeSyncDao().record(1, SyncDomain.WORKSPACE.code, "shared-1", "meta")).isNull()
            val project = db.realtimeSyncDao().record(1, SyncDomain.WORKSPACE.code, "project-1", "meta")
            assertThat(project?.payload?.decodeToString()).contains("\"portableLocation\":\"demo\"")
            val sessionWs = db.realtimeSyncDao().record(1, SyncDomain.SESSION.code, "会话", "workspace_id")
            assertThat(sessionWs?.payload?.decodeToString()).isEqualTo("null")
            val agentWs = db.realtimeSyncDao().record(1, SyncDomain.CONFIGURATION.code, "agent:助手", "default_workspace_id")
            assertThat(agentWs?.payload?.decodeToString()).isEqualTo("null")
            assertThat(f.registry.localBridge(f.store, local).captureLocalChangesOnce()).isEmpty()
        }
    }

    @Test
    fun `双端增量复制后捕获零回环且本机删除可同步`(): Unit = runBlocking {
        DomainFixture().use { left ->
            DomainFixture().use { right ->
                left.ready(right.device())
                right.ready(left.device())
                val leftBridge = left.registry.localBridge(left.store, left.device())
                val rightBridge = right.registry.localBridge(right.store, right.device())
                val agent = AgentEntity("助手", "本机写入", createdAt = 10)
                left.database.agentDao().insert(agent)
                left.database.sessionDao().insert(SessionEntity(
                    "session", agent.id, title = "同步会话", runMode = "LINUX", loopStatus = "running",
                    workspacePath = "/local/private", createdAt = 11, updatedAt = 11,
                ))
                left.database.messageDao().insert(MessageEntity("消息", "session", "user", "完成", createdAt = 12))
                left.preferences.open("infinity_provider").edit(commit = true) { putBoolean("use_built_in_proxy", true) }
                left.secrets.put(SecretCatalog.embeddingApiKey, byteArrayOf(7))
                assertThat(leftBridge.captureLocalChangesOnce()).isNotEmpty()
                assertThat(left.database.sessionDao().getById("session")?.loopStatus).isEqualTo("running")
                left.transferTo(right, SyncLane.DATA)
                left.transferTo(right, SyncLane.SECRET)
                assertThat(right.database.agentDao().getById(agent.id)?.name).isEqualTo("本机写入")
                assertThat(right.database.sessionDao().getById("session")?.loopStatus).isEqualTo("idle")
                assertThat(right.database.sessionDao().getById("session")?.runMode).isEqualTo("LINUX")
                assertThat(right.database.sessionDao().getById("session")?.workspacePath).isNull()
                assertThat(right.database.messageDao().getById("消息")?.content).isEqualTo("完成")
                assertThat(right.preferences.open("infinity_provider").getBoolean("use_built_in_proxy")).isTrue()
                assertThat(right.secrets.get(SecretCatalog.embeddingApiKey)?.toList()).containsExactly(7.toByte())
                val dataSeq = right.store.state(right.fence, SyncLane.DATA).lastLocalSeq
                val secretSeq = right.store.state(right.fence, SyncLane.SECRET).lastLocalSeq
                assertThat(rightBridge.captureLocalChangesOnce()).isEmpty()
                assertThat(right.store.state(right.fence, SyncLane.DATA).lastLocalSeq).isEqualTo(dataSeq)
                assertThat(right.store.state(right.fence, SyncLane.SECRET).lastLocalSeq).isEqualTo(secretSeq)
                right.transferTo(left, SyncLane.DATA)
                right.transferTo(left, SyncLane.SECRET)
                assertThat(leftBridge.captureLocalChangesOnce()).isEmpty()

                right.secrets.remove(SecretCatalog.embeddingApiKey)
                right.preferences.open("infinity_provider").edit(commit = true) { remove("use_built_in_proxy") }
                assertThat(rightBridge.captureLocalChangesOnce()).hasSize(2)
                right.transferTo(left, SyncLane.DATA)
                right.transferTo(left, SyncLane.SECRET)
                assertThat(left.secrets.contains(SecretCatalog.embeddingApiKey)).isFalse()
                assertThat(left.preferences.open("infinity_provider").contains("use_built_in_proxy")).isFalse()
                assertThat(leftBridge.captureLocalChangesOnce()).isEmpty()
            }
        }
    }

    @Test
    fun `双端剧场回溯R4后续演至R10同步精确头修订`(): Unit = runBlocking {
        DomainFixture().use { a ->
            DomainFixture().use { b ->
                a.ready(b.device())
                b.ready(a.device())
                val bridge = a.registry.localBridge(a.store, a.device())
                val rooms = a.database.storyRoomDao()
                rooms.createRoom(
                    SessionEntity("room", "__theater__", createdAt = 1, updatedAt = 1),
                    StoryRoomEntity("room", playerSnapshotJson = "{}", perspectiveMode = "PLAYER",
                        schedulingMode = "MANUAL", createdAt = 1, updatedAt = 1),
                )
                suspend fun advance(number: Int, parent: String?) {
                    val id = "R$number"
                    val current = requireNotNull(rooms.getRoom("room"))
                    val now = current.updatedAt + 1
                    rooms.insertMessage(MessageEntity(id, "room", "user", id, parentMessageId = parent,
                        storyAuthorKind = "PLAYER", createdAt = now))
                    a.database.storyArtifactDao().insertTurnCommit(StoryTurnCommitEntity(id, "room", createdAt = now))
                    rooms.updateRoom(current.copy(activeHeadMessageId = id, headRevision = current.headRevision + 1, updatedAt = now))
                }
                for (number in 1..6) advance(number, if (number == 1) null else "R${number - 1}")
                bridge.captureLocalChangesOnce()
                a.transferTo(b, SyncLane.DATA)
                assertThat(b.database.storyRoomDao().getRoom("room")?.activeHeadMessageId).isEqualTo("R6")
                assertThat(b.database.storyRoomDao().getRoom("room")?.headRevision).isEqualTo(6L)

                val old = requireNotNull(rooms.getRoom("room"))
                rooms.updateRoom(old.copy(activeHeadMessageId = "R4", headRevision = 7, updatedAt = old.updatedAt + 1))
                bridge.captureLocalChangesOnce()
                a.transferTo(b, SyncLane.DATA)
                assertThat(b.database.storyRoomDao().getRoom("room")?.activeHeadMessageId).isEqualTo("R4")
                assertThat(b.database.storyRoomDao().getRoom("room")?.headRevision).isEqualTo(7L)

                // 房间快照先于新分支消息抵达，目标消息到达后才切换。
                for (number in 7..10) advance(number, if (number == 7) "R4" else "R${number - 1}")
                bridge.captureLocalChangesOnce()
                a.transferTo(b, SyncLane.DATA)
                assertThat(b.database.storyRoomDao().getRoom("room")?.activeHeadMessageId).isEqualTo("R10")
                assertThat(b.database.storyRoomDao().getRoom("room")?.headRevision).isEqualTo(11L)
                assertThat(b.scalar("SELECT COUNT(*) FROM story_turn_commits")).isEqualTo(10)
                assertThat(b.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
                assertThat(b.registry.localBridge(b.store, b.device()).captureLocalChangesOnce()).isEmpty()
            }
        }
    }

    @Test
    fun `流式父消息跨页完结时暂缓子结果和账本并消化历史孤儿`(): Unit = runBlocking {
        DomainFixture().use { a ->
            DomainFixture().use { b ->
                a.ready(b.device())
                b.ready(a.device())
                val bridge = a.registry.localBridge(a.store, a.device())
                val db = a.database
                db.agentDao().insert(AgentEntity("agent", "助手", createdAt = 1))
                db.sessionDao().insert(SessionEntity("s", "agent", runMode = "LINUX", createdAt = 1, updatedAt = 1))
                bridge.captureLocalChangesOnce()
                a.transferTo(b, SyncLane.DATA)
                val steps = """[{"id":"generated","type":"tool_result","toolName":"generate_image","timestamp":2,
                    "media":[{"path":"/home/session/media/fixture.png","mimeType":"image/png","kind":"IMAGE","sizeBytes":1},
                    {"path":"/media/builtin.png","mimeType":"image/png","kind":"IMAGE","sizeBytes":1},
                    {"path":"/local/fixture.png","mimeType":"image/png","kind":"IMAGE","sizeBytes":1}]}]"""
                db.messageDao().insert(MessageEntity("ai_parent", "s", "assistant", "流式正文", status = "streaming",
                    executionSteps = steps, createdAt = 2))
                repeat(LARGE_PAYLOAD_PAGE_SIZE - 1) { index ->
                    db.messageDao().insert(MessageEntity("filler_$index", "s", "user", "分页", createdAt = 3L + index))
                }
                val child = MessageEntity("tool_result_child", "s", "tool", "工具完成", parentMessageId = "ai_parent",
                    toolCallId = "call", name = "calculator", createdAt = 100)
                db.messageDao().insert(child)
                db.toolExecutionLedgerDao().insert(ToolExecutionLedgerEntity(
                    "s", "ai_parent", "call", "calculator", "calculator", "args", "definition", false,
                    ToolLedgerStatus.SUCCEEDED, resultMessageId = child.id, createdAt = 2, updatedAt = 100,
                ))
                val snapshot = BusinessSnapshot(db, a.device(), a.preferences, a.secrets, a.registry.appliers)
                val reader = snapshot.readPages(false, setOf(SyncDomain.MESSAGE, SyncDomain.TOOL_LEDGER))
                assertThat(reader.next()!!.records.single { it.key.key == "ai_parent" }.mutation).isNull()
                db.messageDao().updateStatus("ai_parent", "success")
                val childPage = reader.next()!!
                assertThat(childPage.records.single { it.key.key == child.id }.mutation).isNull()
                val ledgerPage = reader.next()!!
                assertThat(ledgerPage.records.single { it.key.entity == ToolLedgerKey.encode("s", "ai_parent", "call") }.mutation).isNull()
                assertThat(snapshot.parentFinishedDuringScan).isTrue()

                // 模拟旧版本已经孤立同步的结果：父消息补发后必须唤醒暂存项。
                val oldChild = a.mutation(SyncDomain.MESSAGE, "s", child.id,
                    requireNotNull(messageTable.read(db, child.id)).toString().encodeToByteArray(),
                    dependency = RoomSyncOpLogStore.dependencyKey(SyncDomain.MESSAGE, "s", "ai_parent"))
                a.store.commitLocal(LocalMutationBatch(SyncLane.DATA, SyncDomain.MESSAGE, listOf(oldChild)))
                a.transferTo(b, SyncLane.DATA)
                assertThat(b.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(1)
                bridge.captureLocalChangesOnce()
                a.transferTo(b, SyncLane.DATA)
                val parent = requireNotNull(b.database.messageDao().getById("ai_parent"))
                assertThat(parent.content).isEqualTo("流式正文")
                assertThat(parent.executionSteps).contains("home/session/media/fixture.png")
                assertThat(parent.executionSteps).contains("media/builtin.png")
                assertThat(parent.executionSteps).doesNotContain("/local/fixture.png")
                assertThat(db.messageDao().getById("ai_parent")?.executionSteps).isEqualTo(steps)
                assertThat(b.database.messageDao().getById(child.id)?.parentMessageId).isEqualTo("ai_parent")
                assertThat(b.database.toolExecutionLedgerDao().get("s", "ai_parent", "call")?.status).isEqualTo(ToolLedgerStatus.SUCCEEDED)
                assertThat(b.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
            }
        }
    }

    @Test
    fun `全量基准能回放不携带依赖键的普通记录`(): Unit = runBlocking {
        DomainFixture().use { left ->
            DomainFixture().use { right ->
                left.connect(right.device())
                right.ready(left.device())
                left.store.seedExistingRecords { offset ->
                    if (offset == 0L) listOf(
                        left.message("父会话", "子消息", parent = "父消息", clock = 3),
                        left.message("父会话", "父消息", clock = 2),
                        left.meta("父会话"),
                    ) else emptyList()
                }
                left.store.openBaseline(left.fence, SyncLane.DATA).use { baseline ->
                    val data = baseline.inputStream.readBytes()
                    right.projectingStore.applyBaseline(right.fence, VerifiedBaseline(
                        baseline.replicaEpoch, baseline.lane, baseline.baseSeq,
                        MessageDigest.getInstance("SHA-256").digest(data), ByteArrayInputStream(data),
                    ))
                }
                assertThat(right.database.messageDao().getById("子消息")?.parentMessageId).isEqualTo("父消息")
                assertThat(right.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
                assertThat(right.registry.localBridge(right.store, right.device()).captureLocalChangesOnce()).isEmpty()
            }
        }
    }
}

internal class DomainFixture(
    maxObjectBytes: Long = 8L * 1024 * 1024,
    val secrets: SecretStore = MemoryRealtimeSecrets(),
) : AutoCloseable {
    val database = realtimeTestDatabase()
    private val android = AndroidKeyValueStoreFactory(ApplicationProvider.getApplicationContext())
    private val prefix = UUID.randomUUID().toString()
    val preferences = object : KeyValueStoreFactory {
        override fun open(name: String) = android.open("$prefix-$name")
    }
    val aead = SecretPayloadAead(secrets)
    val registry = RealtimeSyncDomainRegistry(database, preferences, secrets, aead, maxObjectBytes)
    private val current: (PeerFence) -> Boolean = { it.connectionGeneration == 1L }
    private val trust = RoomPeerTrustStore(database, RealtimeIdentityManager(secrets), { 100L }, current)
    val store = registry.createOpLogStore(trust, current) { 100L }
    val projectingStore = registry.withProjection(store)
    lateinit var fence: PeerFence
        private set

    private val simulatedSeq = mutableMapOf<SyncLane, Long>()

    suspend fun device() = trust.identity().deviceId

    suspend fun connect(peer: DeviceId) {
        val active = trust.activateTestPeer(peer)
        fence = PeerFence(active.deviceId, active.trustGeneration, 1)
    }

    suspend fun ready(peer: DeviceId = DeviceId("a".repeat(64))) {
        connect(peer)
        registry.seeder(store, device()).seedExistingRecords()
    }

    fun mutation(
        domain: SyncDomain, id: String, key: String, payload: ByteArray?, lamport: Long = 1,
        dependency: String? = null, writer: DeviceId = DeviceId("e".repeat(64)),
    ) = Mutation(
        if (domain == SyncDomain.CREDENTIALS) SyncLane.SECRET else SyncLane.DATA,
        domain, id, key, LamportVersion(lamport, writer, lamport), payload, dependencyKey = dependency,
    )

    fun deleted(old: Mutation, version: Long, key: String = old.recordKey) =
        old.copy(recordKey = key, version = old.version.copy(lamport = version, writerSeq = version), payload = null, deletedAtMs = version)

    suspend fun receive(mutation: Mutation, project: Boolean = true) {
        val next = (simulatedSeq[mutation.lane] ?: 0) + 1
        val target: SyncOpLogStore = if (project) projectingStore else store
        target.applyDelta(fence, DeltaBatch("模拟对端", mutation.lane, listOf(DeltaEntry(next, listOf(mutation)))))
        simulatedSeq[mutation.lane] = next
    }

    suspend fun transferTo(other: DomainFixture, lane: SyncLane) {
        var applied = other.store.state(other.fence, lane).appliedSeq
        while (true) {
            val delta = store.readDelta(fence, lane, applied, 1024 * 1024)
            if (delta.entries.isEmpty()) return
            try {
                applied = other.projectingStore.applyDelta(other.fence, delta).appliedSeq
            } finally {
                if (lane == SyncLane.SECRET) delta.entries.forEach { entry -> entry.mutations.forEach { it.payload?.fill(0) } }
            }
        }
    }

    fun meta(id: String, agent: String = "助手", clock: Long = 1): Mutation =
        mutation(SyncDomain.SESSION, id, "__meta__", """{"agentId":"$agent","createdAt":1}""".encodeToByteArray(), clock)

    fun message(session: String, id: String, parent: String? = null, status: String? = null, clock: Long = 1): Mutation {
        val payload = com.promenar.infinity.data.sync.realtime.domain.syncJson.encodeToString(
            MessageEntity(id, session, "user", id, parentMessageId = parent, status = status, createdAt = clock),
        ).encodeToByteArray()
        val dep = if (parent == null) RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, session, "__meta__")
            else RoomSyncOpLogStore.dependencyKey(SyncDomain.MESSAGE, session, parent)
        return mutation(SyncDomain.MESSAGE, session, id, payload, clock, dep)
    }

    suspend fun scalar(sql: String): Int = database.runInDatabaseTransaction {
        database.withReadSql(sql) { row ->
            check(row.step()) { "测试查询缺少结果" }
            row.getInt(0)
        }
    }

    override fun close() = database.close()
}
