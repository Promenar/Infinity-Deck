package com.promenar.infinity.data.story.agent

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.local.db.runInDatabaseTransaction
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.catalog.*
import com.promenar.infinity.data.story.orchestration.STORY_CAST_ARCHIVE_SCOPE
import com.promenar.infinity.data.story.orchestration.STORY_SCENE_CHANGE_SCOPE
import com.promenar.infinity.data.story.orchestration.STORY_SCENE_CHANGE_ITEM
import com.promenar.infinity.data.story.orchestration.StoryRunStore
import com.promenar.infinity.data.story.orchestration.castArchiveItemKey
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import com.promenar.infinity.data.story.storage.StoryArtifactEntity
import com.promenar.infinity.data.story.storage.StoryArtifactSourceEntity
import com.promenar.infinity.data.sync.realtime.DeviceId
import com.promenar.infinity.data.sync.realtime.LamportVersion
import com.promenar.infinity.data.sync.realtime.Mutation
import com.promenar.infinity.data.sync.realtime.SyncDomain
import com.promenar.infinity.data.sync.realtime.SyncLane
import com.promenar.infinity.data.sync.realtime.domain.StoryTurnDomainApplier
import com.promenar.infinity.startup.diagnostics.AdbTraceDeadline
import com.promenar.infinity.startup.diagnostics.DiagnosticRedactor
import com.promenar.infinity.startup.diagnostics.RichTraceStore
import com.promenar.infinity.ui.avatar.NormalizedCropRect
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryCastProposalSyncAndDiagnosticsTest : StoryTestRoom() {
    private fun theaterService(): TheaterAgentService {
        val access = StoryAccessPolicy(db)
        return TheaterAgentService(db, catalog, manager, access, StoryRunStore(db, access) { 20L },
            StoryAvatarStore(File(assets.root, "avatars")), object : StoryWorkspaceMedia {
                override suspend fun <T> stage(sessionId: String, rawPath: String,
                    use: suspend (File, ByteArray, StoryWorkspaceMediaProbe) -> T): T = error("查询不得读取工作区")
                override fun cropImage(bytes: ByteArray, crop: NormalizedCropRect, maxEdge: Int): ByteArray = error("查询不得裁图")
            })
    }

    @Test fun `诊断脱敏只保留角色变动提案和归档的安全摘要字段`() {
        val proposalPayload = buildJsonObject {
            put("id", "prop-1")
            put("kind", "update_actor_profile")
            put("status", "pending")
            put("actorName", "苏晚 Bearer secret-token-123")
            put("targetParticipantId", "seat-1")
            put("reason", "隐藏秘密与私密背景不应原样泄露")
            put("description", "绝密长文描述")
            put("profileChanges", JsonArray(listOf(
                buildJsonObject {
                    put("field", "description")
                    put("mode", "append")
                    put("content", "高敏正文内容")
                },
                buildJsonObject {
                    put("field", "unknownField")
                    put("mode", "replace")
                    put("content", "忽略")
                },
            )))
        }
        val projectedProposal = DiagnosticRedactor.storyArtifactFields("CAST_PROPOSAL", proposalPayload)
        assertThat(projectedProposal["id"]).isEqualTo(JsonPrimitive(DiagnosticRedactor.correlationId("prop-1")))
        assertThat(projectedProposal["kind"]).isEqualTo(JsonPrimitive("update_actor_profile"))
        assertThat(projectedProposal["status"]).isEqualTo(JsonPrimitive("pending"))
        assertThat(projectedProposal["targetParticipantId"]).isEqualTo(JsonPrimitive(DiagnosticRedactor.correlationId("seat-1")))
        assertThat(projectedProposal["profileChangeFields"]).isEqualTo(JsonArray(listOf(JsonPrimitive("description"))))
        assertThat(projectedProposal.toString()).doesNotContain("secret-token-123")
        assertThat(projectedProposal.toString()).doesNotContain("绝密长文描述")
        assertThat(projectedProposal.toString()).doesNotContain("高敏正文内容")
        assertThat(projectedProposal.toString()).doesNotContain("隐藏秘密")

        val archivePayload = buildJsonObject {
            put("participantId", "seat-2")
            put("actorName", "老赵")
            put("archived", true)
            put("reason", "押运车队离开北城")
            put("updatedBy", "GM")
        }
        val projectedArchive = DiagnosticRedactor.storyArtifactFields("CAST_ARCHIVE_EVENT", archivePayload)
        assertThat(projectedArchive["participantId"]).isEqualTo(JsonPrimitive(DiagnosticRedactor.correlationId("seat-2")))
        assertThat(projectedArchive["archived"]).isEqualTo(JsonPrimitive(true))
        assertThat(projectedArchive["updatedBy"]).isEqualTo(JsonPrimitive("GM"))
        assertThat(projectedArchive["hasReason"]).isEqualTo(JsonPrimitive(true))
        assertThat(projectedArchive.toString()).doesNotContain("押运车队离开北城")
    }

    @Test fun `RichTraceStore 在允许文本时输出角色提案与归档轨迹且受发行策略约束`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("苏晚"), actor("老赵")))
        val seats = manager.getCast(room.sessionId)
        val anchor = message(room.sessionId, "东区来人", room.activeHeadMessageId)
        manager.archiveParticipant(room.sessionId, seats.last().id, "离开北城", "GM", anchor.id)
        val proposal = StoryCastProposalPayload(
            id = "prop-trace-1",
            kind = StoryCastProposalKind.CREATE_ROOM_ACTOR,
            status = StoryCastProposalStatus.PENDING,
            reason = "正式加入调查",
            actorName = "监察官霍林",
            description = "绝密人设详情",
            createdAt = 100L,
            updatedAt = 100L,
        )
        db.storyArtifactDao().insertArtifact(
            StoryArtifactEntity(
                id = "art-prop-1",
                sessionId = room.sessionId,
                anchorMessageId = anchor.id,
                kind = StoryArtifactKind.CAST_PROPOSAL.name,
                scopeKey = "CAST_PROPOSAL",
                itemKey = proposal.id,
                payloadJson = StoryCastProposalCodec.encode(proposal),
                createdAt = 100L,
            ),
            listOf(StoryArtifactSourceEntity("art-prop-1", room.sessionId, anchor.id, 0)),
        )

        val snapshots = db.runInDatabaseTransaction {
            RichTraceStore(db, AdbTraceDeadline(System.nanoTime() + 30_000_000_000L), room.sessionId, true)
                .storySnapshotRecords(room.sessionId)
        }
        val roomRow = snapshots.single { it["event"] == JsonPrimitive("trace.story_room") }
        assertThat(roomRow["hostCastProposalsEnabled"]).isEqualTo(JsonPrimitive(true))
        val proposalRow = snapshots.single { it["event"] == JsonPrimitive("trace.cast_proposal") }
        assertThat(proposalRow["kind"]).isEqualTo(JsonPrimitive("create_room_actor"))
        assertThat(proposalRow["status"]).isEqualTo(JsonPrimitive("pending"))
        assertThat(proposalRow.toString()).doesNotContain("绝密人设详情")
        val archiveRow = snapshots.single { it["event"] == JsonPrimitive("trace.cast_archive_event") }
        assertThat(archiveRow["archived"]).isEqualTo(JsonPrimitive(true))
        assertThat(archiveRow["updatedBy"]).isEqualTo(JsonPrimitive("GM"))

        val restricted = db.runInDatabaseTransaction {
            RichTraceStore(db, AdbTraceDeadline(System.nanoTime() + 30_000_000_000L), room.sessionId, false)
                .storySnapshotRecords(room.sessionId)
        }
        assertThat(restricted).isEmpty()
    }

    @Test fun `剧场查询能力矩阵和房间详情准确上报角色提案与归档元数据`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("苏晚").copy(saveToLibrary = true), actor("霍林"), actor("老赵")))
        val seats = manager.getCast(room.sessionId)
        val anchor = message(room.sessionId, "第一幕结束", room.activeHeadMessageId)
        manager.archiveParticipant(room.sessionId, seats[2].id, "已押运车队离开", "USER", anchor.id)
        manager.updateRoomConfig(room.sessionId, hostCastProposalsEnabled = false)

        val service = theaterService()
        val caps = service.execute("theater_query", buildJsonObject { put("action", "capabilities") }, "work")
        val tools = caps.getValue("tools").jsonObject
        val settlementTools = tools.getValue("native_stages").jsonObject.getValue("settlement").jsonArray
            .map { it.jsonPrimitive.content }
        assertThat(settlementTools).contains("propose_cast_change")
        assertThat(tools.getValue("conditional_native_tools").jsonObject).containsKey("propose_cast_change")

        val detail = service.execute("theater_query", buildJsonObject {
            put("action", "get_room")
            put("room_id", room.sessionId)
            put("include_history", false)
        }, "work")
        assertThat(detail["host_cast_proposals_enabled"]).isEqualTo(JsonPrimitive(false))
        val participants = detail.getValue("participants").jsonArray.associate {
            it.jsonObject.getValue("name").jsonPrimitive.content to it.jsonObject
        }
        assertThat(participants.getValue("苏晚")["room_only"]).isEqualTo(JsonPrimitive(false))
        assertThat(participants.getValue("苏晚")["archived"]).isEqualTo(JsonPrimitive(false))
        assertThat(participants.getValue("霍林")["room_only"]).isEqualTo(JsonPrimitive(true))
        assertThat(participants.getValue("老赵")["archived"]).isEqualTo(JsonPrimitive(true))
        assertThat(participants.getValue("老赵")["archived_reason"]).isEqualTo(JsonPrimitive("已押运车队离开"))
    }

    @Test fun `主持角色提案开关在建房草稿和开演后更新中持久化并保留未指定配置`() = runBlocking<Unit> {
        val service = theaterService()
        suspend fun call(tool: String, input: String): JsonObject =
            service.execute("theater_$tool", Json.parseToJsonElement(input).jsonObject, "work")
        suspend fun assertEnabled(id: String, expected: Boolean) {
            val saved = db.storyRoomDao().getRoom(id)!!.playerSnapshot().roomConfig
            assertThat(saved.hostCastProposalsEnabled).isEqualTo(expected)
            val detail = call("query", """{"action":"get_room","room_id":"$id","include_history":false}""")
            assertThat(detail["host_cast_proposals_enabled"]).isEqualTo(JsonPrimitive(expected))
            val snapshots = db.runInDatabaseTransaction {
                RichTraceStore(db, AdbTraceDeadline(System.nanoTime() + 30_000_000_000L), id, true).storySnapshotRecords(id)
            }
            val roomRow = snapshots.single { it["event"] == JsonPrimitive("trace.story_room") }
            assertThat(roomRow["hostCastProposalsEnabled"]).isEqualTo(JsonPrimitive(expected))
        }
        val defaultId = call("room", """{"action":"create","title":"默认提案","participants":[{"name":"甲"}]}""")
            .getValue("id").jsonPrimitive.content
        assertEnabled(defaultId, StoryRoomConfig().hostCastProposalsEnabled)
        val id = call("room", """{"action":"create","title":"提案开关","participants":[{"name":"甲"}],
            "host_cast_proposals_enabled":false}""").getValue("id").jsonPrimitive.content
        assertEnabled(id, false)
        call("room", """{"action":"update_draft","room_id":"$id","title":"仍关闭"}""")
        assertEnabled(id, false)
        call("room", """{"action":"update_draft","room_id":"$id","host_cast_proposals_enabled":true}""")
        assertEnabled(id, true)
        call("room", """{"action":"update_draft","room_id":"$id","host_cast_proposals_enabled":false}""")
        assertEnabled(id, false)
        message(id, "开演", db.storyRoomDao().getRoom(id)!!.activeHeadMessageId)
        call("admin", """{"action":"update_started_room","room_id":"$id","title":"已经开演"}""")
        assertEnabled(id, false)
        call("admin", """{"action":"update_started_room","room_id":"$id","host_cast_proposals_enabled":true}""")
        assertEnabled(id, true)
        call("admin", """{"action":"update_started_room","room_id":"$id","host_cast_proposals_enabled":false}""")
        assertEnabled(id, false)
    }

    @Test fun `跨设备同步校验角色提案归档与切景产物载荷`() {
        val applier = StoryTurnDomainApplier()
        fun turnMutation(artifactKind: String, itemKey: String, payloadJson: String, visibility: String? = null): Mutation {
            val payload = buildJsonObject {
                put("commitId", "msg-1")
                put("roomId", "room-1")
                put("logicalTurnId", "turn-1")
                put("parentCommitId", JsonNull)
                put("message", buildJsonObject {
                    put("id", "msg-1")
                    put("sessionId", "room-1")
                    put("parentMessageId", JsonNull)
                    put("role", "assistant")
                    put("content", "旁白")
                    put("status", "DONE")
                    put("storyAuthorKind", "NARRATOR")
                    put("createdAt", 100L)
                })
                put("turnCommit", JsonNull)
                put("stateBoardVersion", JsonNull)
                put("diceRolls", JsonArray(emptyList()))
                put("artifacts", JsonArray(listOf(buildJsonObject {
                    put("id", "art-1")
                    put("sessionId", "room-1")
                    put("anchorMessageId", "msg-1")
                    put("kind", artifactKind)
                    put("scopeKey", when (artifactKind) {
                        "CAST_ARCHIVE_EVENT" -> STORY_CAST_ARCHIVE_SCOPE
                        "SCENE_CHANGE_EVENT" -> STORY_SCENE_CHANGE_SCOPE
                        else -> "CAST_PROPOSAL"
                    })
                    visibility?.let { put("visibleToJson", it) }
                    put("itemKey", itemKey)
                    put("payloadJson", payloadJson)
                    put("createdAt", 100L)
                })))
            }
            return Mutation(
                lane = SyncLane.DATA,
                domain = SyncDomain.STORY_TURN,
                entityId = "room-1",
                recordKey = "commit:msg-1",
                version = LamportVersion(1L, DeviceId("a".repeat(64)), 1L),
                payload = payload.toString().toByteArray(Charsets.UTF_8),
            )
        }

        val validProposal = StoryCastProposalCodec.encode(
            StoryCastProposalPayload("prop-sync", StoryCastProposalKind.ARCHIVE_ACTOR, targetParticipantId = "p-1"),
        )
        applier.validate(turnMutation("CAST_PROPOSAL", "prop-sync", validProposal))
        assertThat(runCatching {
            applier.validate(turnMutation("CAST_PROPOSAL", "wrong-key", validProposal))
        }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)

        val validArchive = StoryCastArchiveEventCodec.encode(
            StoryCastArchiveEvent("p-1", "老赵", archived = true, reason = "离开", updatedBy = "GM"),
        )
        applier.validate(turnMutation("CAST_ARCHIVE_EVENT", castArchiveItemKey("p-1"), validArchive))
        assertThat(runCatching {
            applier.validate(turnMutation("CAST_ARCHIVE_EVENT", "archive:other", validArchive))
        }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)

        val validScene = """{"sceneBindingId":"station","viewId":"entrance","updatedBy":"GM"}"""
        applier.validate(turnMutation("SCENE_CHANGE_EVENT", STORY_SCENE_CHANGE_ITEM, validScene))
        assertThat(runCatching {
            applier.validate(turnMutation("SCENE_CHANGE_EVENT", STORY_SCENE_CHANGE_ITEM, validScene, """["GM"]"""))
        }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(runCatching {
            applier.validate(turnMutation("SCENE_CHANGE_EVENT", STORY_SCENE_CHANGE_ITEM,
                """{"sceneBindingId":null,"viewId":"entrance"}"""))
        }.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
    }
}
