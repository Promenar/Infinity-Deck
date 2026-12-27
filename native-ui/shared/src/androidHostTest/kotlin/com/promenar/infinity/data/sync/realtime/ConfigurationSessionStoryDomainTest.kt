package com.promenar.infinity.data.sync.realtime

import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.entity.AgentEntity
import com.promenar.infinity.data.local.db.entity.MessageEntity
import com.promenar.infinity.data.local.db.entity.SessionEntity
import com.promenar.infinity.data.local.db.entity.WorkspaceEntity
import com.promenar.infinity.data.local.db.entity.ToolLedgerStatus
import com.promenar.infinity.data.local.db.executeBoundSql
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.repository.ASYNC_PAIR_PREFIX
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import com.promenar.infinity.data.sync.realtime.domain.ToolIntentKind
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerIntent
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerIntentClaimer
import com.promenar.infinity.data.sync.realtime.domain.ToolLedgerKey
import com.promenar.infinity.data.sync.realtime.domain.ledgerState
import com.promenar.infinity.data.sync.realtime.domain.syncJson
import com.promenar.infinity.data.sync.realtime.store.RoomSyncOpLogStore
import com.promenar.infinity.data.sync.realtime.store.SessionLocalWorkspaceBindingEntity
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ConfigurationSessionStoryDomainTest {
    @Test
    fun `远端空值保留本机外部绑定而受管项目可以切换`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val db = f.database
            val external = WorkspaceEntity("local", "shared", "本机目录", "/local/workspace", 1)
            val project = WorkspaceEntity("project", "project", "受管项目", "demo", 1)
            db.workspaceDao().insert(external)
            db.workspaceDao().insert(project)
            db.agentDao().insert(AgentEntity("a", "助手", createdAt = 1, defaultWorkspaceId = external.id))
            db.sessionDao().insert(SessionEntity("s", "a", workspaceId = external.id, createdAt = 1, updatedAt = 1))
            db.realtimeSyncDao().putWorkspaceBinding(SessionLocalWorkspaceBindingEntity("s", external.id, external.location, 1))
            suspend fun receive(workspace: JsonElement, clock: Long) {
                f.receive(f.mutation(SyncDomain.SESSION, "s", "workspace_id", workspace.toString().encodeToByteArray(), clock))
                f.receive(f.mutation(SyncDomain.CONFIGURATION, "agent:a", "default_workspace_id", workspace.toString().encodeToByteArray(), clock))
            }

            receive(JsonNull, 10)
            assertThat(db.sessionDao().getById("s")?.workspaceId).isEqualTo(external.id)
            assertThat(db.realtimeSyncDao().workspaceBinding("s")?.workspaceId).isEqualTo(external.id)
            assertThat(db.agentDao().getById("a")?.defaultWorkspaceId).isEqualTo(external.id)

            receive(JsonPrimitive("legacy-external"), 11)
            assertThat(db.sessionDao().getById("s")?.workspaceId).isEqualTo(external.id)
            assertThat(db.agentDao().getById("a")?.defaultWorkspaceId).isEqualTo(external.id)

            receive(JsonPrimitive(project.id), 12)
            assertThat(db.sessionDao().getById("s")?.workspaceId).isEqualTo(project.id)
            assertThat(db.realtimeSyncDao().workspaceBinding("s")?.workspaceId).isNull()
            assertThat(db.agentDao().getById("a")?.defaultWorkspaceId).isEqualTo(project.id)
        }
    }

    @Test
    fun `配置字段独立收敛并保护凭据和本机主机信任`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            fun config(entity: String, key: String, json: String, clock: Long = 5) =
                f.mutation(SyncDomain.CONFIGURATION, entity, key, json.encodeToByteArray(), clock)
            f.receive(config("agent:a", "system_prompt", "\"并发提示\"", 7))
            f.receive(config("agent:a", "name", "\"并发名称\"", 6))
            assertThat(f.database.agentDao().getById("a")?.systemPrompt).isEqualTo("并发提示")
            assertThat(f.database.agentDao().getById("a")?.name).isEqualTo("并发名称")
            expectSyncFailure<IllegalArgumentException> {
                f.receive(config("agent:a", "avatar_path", "\"../头像.png\"", 8))
            }

            val mcp = config("mcp:server", "config",
                """{"name":"服务","url":"https://example.com/mcp","type":"http","enabled":true,"callIntervalMs":5,"isDefault":false,"createdAt":1}""")
            f.receive(mcp)
            assertThat(f.scalar("SELECT callIntervalMs FROM mcp_servers WHERE id = 'server'")).isEqualTo(5)
            expectSyncFailure<IllegalArgumentException> {
                f.receive(mcp.copy(version = mcp.version.copy(lamport = 9), payload = mcp.payload!!
                    .decodeToString().replace("\"name\"", "\"bearerToken\":\"模拟值\",\"name\"").encodeToByteArray()))
            }

            val ssh = config("ssh:host", "config", """{"alias":"主机","hostname":"example.com","port":22,"username":"user",
                "authType":"KEY","jumpAlias":null,"keepTerminal":false,"localForwardPort":null,"forwardHost":"127.0.0.1",
                "forwardPort":null,"keyEntryId":null}""", 10)
            f.receive(ssh)
            f.database.runInDatabaseTransaction {
                f.database.executeBoundSql("UPDATE ssh_hosts SET trusted_key_type = ?, trusted_fingerprint = ? WHERE id = ?",
                    arrayOf("ssh-ed25519", "模拟指纹", "host"))
            }
            f.receive(ssh.copy(version = ssh.version.copy(lamport = 11),
                payload = ssh.payload!!.decodeToString().replace("22", "23").encodeToByteArray()))
            f.receive(ssh.copy(entityId = "ssh:a", version = ssh.version.copy(lamport = 12)))
            assertThat(f.scalar("SELECT COUNT(*) FROM ssh_hosts WHERE id = 'host' AND port = 23 AND trusted_key_type = 'ssh-ed25519' AND trusted_fingerprint = '模拟指纹'"))
                .isEqualTo(1)
            assertThat(f.scalar("SELECT COUNT(DISTINCT alias) FROM ssh_hosts")).isEqualTo(2)

            val skill = config("skill:s", "body", """{"parametersSchema":"{}","code":"示例","type":"script"}""", 14)
            val scheme = config("scheme:p", "body", """{"modelKey":"模型","name":"参数","params":"{}","createdAt":1,"updatedAt":2}""", 14)
            val publicKeychain = config("keychain:k", "meta", """{"category":"SSH_KEY","name":"公开条目","url":null,"username":null,
                "note":null,"createdAt":1,"updatedAt":1,"origin":"MANUAL","addedBySessionId":null,"keyType":"ed25519",
                "fingerprintSha256":"模拟指纹","publicKey":"模拟公钥","hasPassphrase":false,"agentEnabled":true}""", 14)
            for ((record, table) in listOf(skill to "custom_skills", scheme to "parameter_schemes", publicKeychain to "keychain_entries")) {
                f.receive(record)
                assertThat(f.scalar("SELECT COUNT(*) FROM $table")).isEqualTo(1)
                f.receive(f.deleted(record, 15, "__entity__"))
                f.receive(record.copy(version = record.version.copy(lamport = 13)))
                assertThat(f.scalar("SELECT COUNT(*) FROM $table")).isEqualTo(0)
            }
        }
    }

    @Test
    fun `旧端两种私有根字段只校验并确认游标`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val dao = f.database.sessionDao()
            val localRoot = "9409db81-05c3-4d4c-a7e9-a0b1df929d3f"
            val foreignRoot = "34e4f763-2b61-42e5-8fde-a3e36f888d3f"
            dao.insert(SessionEntity(
                "existing", "agent", workspaceRootUuid = localRoot, workspacePath = "/local/workspace",
                createdAt = 1, updatedAt = 1,
            ))
            for (id in listOf("existing", "new")) {
                val field = f.mutation(SyncDomain.SESSION, id, "workspace_root_uuid",
                    JsonPrimitive(foreignRoot).toString().encodeToByteArray(), 2,
                    dependency = RoomSyncOpLogStore.dependencyKey(SyncDomain.SESSION, id, "__meta__"))
                f.receive(field)
                f.receive(f.meta(id).copy(payload =
                    """{"agentId":"agent","createdAt":1,"workspaceRootUuid":"$foreignRoot"}""".encodeToByteArray()))
                f.receive(field.copy(version = field.version.copy(lamport = 3), payload = "null".encodeToByteArray()))
            }
            assertThat(dao.getById("existing")?.workspaceRootUuid).isEqualTo(localRoot)
            assertThat(dao.getById("existing")?.workspacePath).isEqualTo("/local/workspace")
            assertThat(dao.getById("new")).isNotNull()
            assertThat(dao.getById("new")?.workspaceRootUuid).isNull()
            assertThat(dao.getById("new")?.workspacePath).isNull()
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
            assertThat(f.store.state(f.fence, SyncLane.DATA).appliedSeq).isEqualTo(6L)
            expectSyncFailure<IllegalArgumentException> {
                f.receive(f.mutation(SyncDomain.SESSION, "new", "workspace_root_uuid",
                    JsonPrimitive("/local/private").toString().encodeToByteArray(), 5))
            }
            expectSyncFailure<IllegalArgumentException> {
                f.receive(f.meta("bad").copy(payload =
                    """{"agentId":"agent","createdAt":1,"workspaceRootUuid":123}""".encodeToByteArray()))
            }
            assertThat(dao.getById("bad")).isNull()
        }
    }

    @Test
    fun `两级缺依赖记录唤醒并保留并发兄弟消息`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            val child = f.message("session", "左分支", "父消息", clock = 15)
            f.receive(child)
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(1)
            f.receive(f.meta("session"))
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(1)
            f.receive(f.message("session", "父消息"))
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
            f.receive(f.message("session", "右分支", "父消息", clock = 15))
            assertThat(f.scalar("SELECT COUNT(*) FROM messages WHERE parent_message_id = '父消息'")).isEqualTo(2)
            expectSyncFailure<IllegalArgumentException> { f.receive(f.message("session", "流式分片", status = "streaming")) }

            val runMode = f.mutation(SyncDomain.SESSION, "session", "run_mode", "\"LINUX\"".encodeToByteArray(), 8)
            f.receive(runMode)
            f.receive(runMode.copy(recordKey = "loop_status", payload = "\"running\"".encodeToByteArray()))
            expectSyncFailure<IllegalArgumentException> {
                f.receive(runMode.copy(recordKey = "workspace_path", payload = "\"/local/private\"".encodeToByteArray()))
            }
            val row = f.database.sessionDao().getById("session")
            assertThat(row?.runMode).isEqualTo("LINUX")
            assertThat(row?.loopStatus).isEqualTo("idle")
            assertThat(row?.workspacePath).isNull()
        }
    }

    @Test
    fun `答复与审批分别单次认领且终态不能恢复运行`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            f.receive(f.meta("s"))
            f.receive(f.message("s", "a"))
            val owner = f.device()
            val observer = DeviceId("b".repeat(64))
            val db = f.database
            f.receive(f.mutation(SyncDomain.SESSION, "s", "loop_status", "\"waiting_for_input\"".encodeToByteArray()))
            for ((call, start, kind, expected) in listOf(
                listOf("ask:1", "WAITING_INPUT", "ANSWER", "INPUT_ANSWERED"),
                listOf("approve:1", "PENDING_APPROVAL", "REJECT", "REJECTED"),
                listOf("approve:2", "PENDING_APPROVAL", "APPROVE", "APPROVED"),
            )) {
                val id = ToolLedgerKey.encode("s", "a", call)
                val state = f.mutation(SyncDomain.TOOL_LEDGER, id, "state", """
                    {"ownerDeviceId":"${owner.value}","requestRevision":0,"sessionId":"s","assistantMessageId":"a",
                    "toolCallId":"$call","toolName":"ask_user","runtimeToolId":"工具","argumentsDigest":"参数",
                    "definitionDigest":"定义","requiresApproval":${start == "PENDING_APPROVAL"},"status":"$start",
                    "resultMessageId":null,"error":null,"createdAt":1,"updatedAt":2}
                """.trimIndent().encodeToByteArray(), 20, writer = owner)
                f.receive(state)
                assertThat(db.toolExecutionLedgerDao().get("s", "a", call)?.status?.name).isEqualTo(start)
                for ((label, revision, clock) in listOf(Triple("后到", 0L, 42L), Triple("先认领", 0L, 41L), Triple("未来", 9L, 40L))) {
                    val intent = ToolLedgerIntent(label, revision, observer.value, ToolIntentKind.valueOf(kind),
                        if (kind == "ANSWER") "{\"选项\":\"甲\"}" else null, clock)
                    f.receive(f.mutation(SyncDomain.TOOL_LEDGER, id, "intent:$label",
                        syncJson.encodeToString(intent).encodeToByteArray(), clock, writer = observer))
                }
                val claimedReceipt = db.runInDatabaseTransaction {
                    assertThat(ToolLedgerIntentClaimer.claimNextIntentInTx(db, observer, "s", "a", call)).isNull()
                    val claimed = checkNotNull(ToolLedgerIntentClaimer.claimNextIntentInTx(db, owner, "s", "a", call))
                    assertThat(claimed.intent.intentId).isEqualTo("先认领")
                    assertThat(ToolLedgerIntentClaimer.claimNextIntentInTx(db, owner, "s", "a", call)).isNull()
                    f.store.commitLocal(LocalMutationBatch(SyncLane.DATA, SyncDomain.TOOL_LEDGER, listOf(claimed.stateMutation)))
                }
                assertThat(db.toolExecutionLedgerDao().get("s", "a", call)?.status?.name).isEqualTo(expected)
                val terminalStatus = if (expected == "REJECTED") ToolLedgerStatus.REJECTED else ToolLedgerStatus.SUCCEEDED
                val terminalLamport = maxOf(80L, claimedReceipt.version.lamport + 1)
                val terminal = state.copy(payload = state.payload!!.decodeToString()
                    .replace("\"$start\"", "\"${terminalStatus.name}\"").replace("\"requestRevision\":0", "\"requestRevision\":1").encodeToByteArray(),
                    version = state.version.copy(lamport = terminalLamport, writerSeq = terminalLamport))
                f.receive(terminal)
                f.receive(state.copy(payload = checkNotNull(state.payload).decodeToString().replace("\"$start\"", "\"RUNNING\"")
                    .replace("\"requestRevision\":0", "\"requestRevision\":2").encodeToByteArray(),
                    version = state.version.copy(lamport = terminalLamport + 1, writerSeq = terminalLamport + 1)))
                assertThat(db.toolExecutionLedgerDao().get("s", "a", call)?.status).isEqualTo(terminalStatus)
            }
            assertThat(db.sessionDao().getById("s")?.loopStatus).isEqualTo("paused")
        }
    }

    @Test
    fun `其他设备只接管交互挂起的账本且终态胜过旧修订`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            f.receive(f.meta("s"))
            f.receive(f.message("s", "a"))
            val owner = DeviceId("b".repeat(64))
            val other = DeviceId("c".repeat(64))
            val ledger = f.database.toolExecutionLedgerDao()
            f.receive(ledgerState(f, "问答", "WAITING_INPUT", owner, clock = 10, revision = 3))
            f.receive(ledgerState(f, "问答", "INPUT_ANSWERED", other, clock = 11, revision = 3))
            assertThat(ledger.get("s", "a", "问答")?.status).isEqualTo(ToolLedgerStatus.WAITING_INPUT)
            f.receive(ledgerState(f, "问答", "INPUT_ANSWERED", other, clock = 12, revision = 4))
            assertThat(ledger.get("s", "a", "问答")?.status).isEqualTo(ToolLedgerStatus.INPUT_ANSWERED)
            f.receive(ledgerState(f, "问答", "SUCCEEDED", owner, clock = 13, revision = 3))
            f.receive(ledgerState(f, "问答", "RUNNING", other, clock = 14, revision = 5))
            assertThat(ledger.get("s", "a", "问答")?.status).isEqualTo(ToolLedgerStatus.SUCCEEDED)

            f.receive(ledgerState(f, "直接结束", "WAITING_INPUT", owner, clock = 15, revision = 3))
            f.receive(ledgerState(f, "直接结束", "SUCCEEDED", other, clock = 16, revision = 4))
            assertThat(ledger.get("s", "a", "直接结束")?.status).isEqualTo(ToolLedgerStatus.SUCCEEDED)

            f.receive(ledgerState(f, "执行中", "RUNNING", owner, clock = 17, revision = 1))
            f.receive(ledgerState(f, "执行中", "SUCCEEDED", other, clock = 18, revision = 2))
            assertThat(ledger.get("s", "a", "执行中")?.status).isEqualTo(ToolLedgerStatus.RUNNING)
        }
    }

    @Test
    fun `同步工具结果收敛账本且捕获以本机身份提交新修订`(): Unit = runBlocking {
        DomainFixture().use { f ->
            val remote = DeviceId("b".repeat(64))
            f.ready(remote)
            f.receive(f.meta("s"))
            f.receive(f.message("s", "a"))
            f.receive(ledgerState(f, "问答", "WAITING_INPUT", remote, clock = 10, revision = 3))
            f.receive(f.mutation(SyncDomain.SESSION, "s", "loop_status", JsonPrimitive("waiting_for_input").toString().encodeToByteArray(), 11))
            val ledger = f.database.toolExecutionLedgerDao()
            fun result(id: String, clock: Long, archived: Boolean = false): Mutation {
                val message = MessageEntity(id, "s", "tool", "工具回执", toolCallId = "问答",
                    parentMessageId = "a", isArchived = if (archived) 1 else 0, createdAt = clock)
                return f.mutation(SyncDomain.MESSAGE, "s", id, syncJson.encodeToString(message).encodeToByteArray(), clock)
            }
            f.receive(result("${ASYNC_PAIR_PREFIX}测试", 12))
            f.receive(result("归档结果", 13, archived = true))
            assertThat(ledger.get("s", "a", "问答")?.status).isEqualTo(ToolLedgerStatus.WAITING_INPUT)
            f.receive(result("真实结果", 14))
            val settled = checkNotNull(ledger.get("s", "a", "问答"))
            assertThat(settled.status).isEqualTo(ToolLedgerStatus.SUCCEEDED)
            assertThat(settled.resultMessageId).isEqualTo("真实结果")
            assertThat(settled.updatedAt).isEqualTo(14L)
            assertThat(f.database.sessionDao().getById("s")?.loopStatus).isEqualTo("paused")

            f.registry.localBridge(f.store, f.device()).captureLocalChangesOnce()
            val state = checkNotNull(f.database.ledgerState(ToolLedgerKey.encode("s", "a", "问答")))
            assertThat(state["ownerDeviceId"]).isEqualTo(JsonPrimitive(f.device().value))
            assertThat(state["status"]).isEqualTo(JsonPrimitive("SUCCEEDED"))
            assertThat(state["requestRevision"]).isEqualTo(JsonPrimitive(4))
        }
    }

    private fun ledgerState(
        fixture: DomainFixture,
        call: String,
        status: String,
        owner: DeviceId,
        clock: Long,
        revision: Long,
    ): Mutation = fixture.mutation(SyncDomain.TOOL_LEDGER, ToolLedgerKey.encode("s", "a", call), "state", """
        {"ownerDeviceId":"${owner.value}","requestRevision":$revision,"sessionId":"s","assistantMessageId":"a",
        "toolCallId":"$call","toolName":"ask_user","runtimeToolId":"工具","argumentsDigest":"参数",
        "definitionDigest":"定义","requiresApproval":false,"status":"$status","resultMessageId":null,
        "error":null,"createdAt":1,"updatedAt":$clock}
    """.trimIndent().encodeToByteArray(), clock, writer = owner)

    @Test
    fun `历史暂存结果的父消息已在本地时随增量自动补放`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            f.receive(f.meta("s"))
            f.receive(f.message("s", "orphan", parent = "parent", clock = 2))
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(1)
            // 本地恢复或其他入口写入父消息，未产生相应的远端唤醒键。
            f.database.messageDao().insert(com.promenar.infinity.data.local.db.entity.MessageEntity(
                "parent", "s", "assistant", "父消息", createdAt = 1,
            ))
            f.receive(f.message("s", "unrelated", clock = 3))
            assertThat(f.database.messageDao().getById("orphan")?.parentMessageId).isEqualTo("parent")
            assertThat(f.scalar("SELECT COUNT(*) FROM sync_pending_mutations")).isEqualTo(0)
        }
    }

    @Test
    fun `剧场并发回合保留两支产物且较新房间头胜出`(): Unit = runBlocking {
        DomainFixture().use { f ->
            f.ready()
            f.receive(f.meta("room", "__theater__"))
            f.receive(f.mutation(SyncDomain.SESSION, "room", "session_mode", "\"theater\"".encodeToByteArray()))
            val room = f.mutation(SyncDomain.STORY_CATALOG, "room:room", "body", """
                {"sessionId":"room","playerSnapshotJson":"{}","perspectiveMode":"PLAYER","schedulingMode":"MANUAL","createdAt":1,"updatedAt":1}
            """.trimIndent().encodeToByteArray())
            f.receive(room)
            fun turn(id: String, parent: String?, clock: Long): Mutation {
                val payload = buildJsonObject {
                    put("commitId", id)
                    put("roomId", "room")
                    put("logicalTurnId", if (parent == null) "开场" else "并发回合")
                    put("parentCommitId", parent)
                    put("message", buildJsonObject {
                        put("id", id)
                        put("sessionId", "room")
                        put("role", "user")
                        put("storyAuthorKind", "PLAYER")
                        put("content", id)
                        put("createdAt", clock)
                        put("parentMessageId", parent)
                    })
                    put("turnCommit", buildJsonObject {
                        put("messageId", id)
                        put("sessionId", "room")
                        put("runId", "仅源设备存在的运行")
                        put("stepIndex", 1)
                        put("createdAt", clock)
                    })
                    put("stateBoardVersion", if (parent == null) JsonNull else buildJsonObject {
                        put("id", "状态-$id")
                        put("sessionId", "room")
                        put("anchorMessageId", id)
                        put("source", "TURN")
                        put("snapshotJson", "{}")
                        put("createdAt", clock)
                    })
                    put("diceRolls", JsonArray(emptyList()))
                    put("artifacts", JsonArray(if (parent == null) emptyList() else listOf(buildJsonObject {
                        put("id", "产物-$id")
                        put("sessionId", "room")
                        put("anchorMessageId", id)
                        put("kind", "SYNC_FIXTURE")
                        put("scopeKey", "公共")
                        put("itemKey", "物品")
                        put("payloadJson", "{}")
                        put("embeddingModelKey", "派生模型")
                        put("createdAt", clock)
                    })))
                }.toString().encodeToByteArray()
                return f.mutation(SyncDomain.STORY_TURN, "room", "commit:$id", payload, clock,
                    RoomSyncOpLogStore.dependencyKey(SyncDomain.STORY_CATALOG, "room:room", "body"))
            }
            f.receive(turn("父回合", null, 5))
            f.receive(turn("左回合", "父回合", 6))
            val rooms = f.database.storyRoomDao()
            assertThat(rooms.getRoom("room")?.activeHeadMessageId).isEqualTo("左回合")
            val advancedRevision = checkNotNull(rooms.getRoom("room")?.headRevision)
            assertThat(advancedRevision).isEqualTo(2L)
            f.receive(turn("右回合", "父回合", 6).let { it.copy(version = it.version.copy(writerId = DeviceId("d".repeat(64)))) })
            f.receive(room.copy(payload = room.payload!!.decodeToString().replace("\"updatedAt\":1",
                "\"updatedAt\":2,\"activeHeadMessageId\":\"右回合\",\"headRevision\":8").encodeToByteArray(),
                version = room.version.copy(lamport = 9)))

            assertThat(f.database.realtimeSyncDao().storyCommits("room", "并发回合").map { it.commitId })
                .containsExactly("左回合", "右回合")
            assertThat(rooms.getRoom("room")?.activeHeadMessageId).isEqualTo("右回合")
            assertThat(rooms.getRoom("room")?.headRevision).isEqualTo(8L)
            // 即使旧房间快照以更晚的日志版本到达，也不得倒退活动头修订。
            f.receive(room.copy(payload = room.payload!!.decodeToString().replace("\"updatedAt\":1",
                "\"updatedAt\":1,\"activeHeadMessageId\":\"左回合\",\"headRevision\":2").encodeToByteArray(),
                version = room.version.copy(lamport = 10)))
            assertThat(rooms.getRoom("room")?.activeHeadMessageId).isEqualTo("右回合")
            assertThat(rooms.getRoom("room")?.headRevision).isEqualTo(8L)
            assertThat(f.scalar("SELECT COUNT(*) FROM story_state_board_versions")).isEqualTo(2)
            assertThat(f.scalar("SELECT COUNT(*) FROM story_artifacts WHERE embedding IS NULL AND embedding_model_key IS NULL")).isEqualTo(2)
            assertThat(f.scalar("SELECT COUNT(*) FROM story_turn_commits WHERE run_id IS NULL")).isEqualTo(3)
            val snapshot = withTimeout(10_000) {
                StoryRoomSnapshotService(f.database).observeRoomSnapshot("room", StoryReader.Player).filterNotNull().first()
            }
            val right = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().single { it.messageId == "右回合" }
            assertThat(right.orderedBranchMessageIds).containsExactly("左回合", "右回合")

            val lateOld = turn("旧续回合", "右回合", 1)
            f.receive(lateOld.copy(version = lateOld.version.copy(lamport = 11, writerSeq = 11)))
            assertThat(rooms.getRoom("room")?.activeHeadMessageId).isEqualTo("右回合")
            f.receive(turn("新续回合", "右回合", 12))
            assertThat(rooms.getRoom("room")?.activeHeadMessageId).isEqualTo("新续回合")
            assertThat(rooms.getRoom("room")?.headRevision).isEqualTo(9L)
        }
    }

    @Test
    fun `消息路径投影保留外层工具步骤并对称还原Linux虚拟根`() {
        val row = kotlinx.serialization.json.buildJsonObject {
            put(
                "executionSteps",
                kotlinx.serialization.json.JsonPrimitive(
                    """[{"id":"step-1","toolName":"read_file","args":{"path":"/Users/alice/secret.txt"},"meta":{"path":"/workspace/docs/a.png","fromPath":"/mnt/skills/b.png"}}]""",
                ),
            )
        }
        val projected = com.promenar.infinity.data.sync.realtime.domain.projectMessagePaths(row)
        val stepsJson = projected["executionSteps"]!!.let { (it as kotlinx.serialization.json.JsonPrimitive).content }
        val steps = kotlinx.serialization.json.Json.parseToJsonElement(stepsJson) as kotlinx.serialization.json.JsonArray
        assertThat(steps).hasSize(1)
        val step = steps[0] as kotlinx.serialization.json.JsonObject
        assertThat((step["id"] as kotlinx.serialization.json.JsonPrimitive).content).isEqualTo("step-1")
        assertThat(step.containsKey("args")).isFalse()
        val meta = step["meta"] as kotlinx.serialization.json.JsonObject
        assertThat((meta["path"] as kotlinx.serialization.json.JsonPrimitive).content).isEqualTo("workspace/docs/a.png")
        assertThat((meta["fromPath"] as kotlinx.serialization.json.JsonPrimitive).content).isEqualTo("mnt/skills/b.png")
        com.promenar.infinity.data.sync.realtime.domain.checkEmbeddedPaths(steps)

        assertThat(com.promenar.infinity.data.workspace.LinuxSessionPaths.restoreMediaPath("home/session/docs/a.png"))
            .isEqualTo("/home/session/docs/a.png")
        assertThat(com.promenar.infinity.data.workspace.LinuxSessionPaths.restoreMediaPath("workspace/docs/a.png"))
            .isEqualTo("/workspace/docs/a.png")
        assertThat(com.promenar.infinity.data.workspace.LinuxSessionPaths.restoreMediaPath("mnt/skills/b.png"))
            .isEqualTo("/mnt/skills/b.png")
        assertThat(com.promenar.infinity.data.workspace.LinuxSessionPaths.restoreMediaPath("media/shot.png"))
            .isEqualTo("media/shot.png")
    }
}
