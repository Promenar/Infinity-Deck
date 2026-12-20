package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.orchestration.STORY_CAST_ARCHIVE_SCOPE
import com.promenar.infinity.data.story.orchestration.StoryCastArchiveHistory
import com.promenar.infinity.data.story.orchestration.castArchiveItemKey
import com.promenar.infinity.data.story.retrieval.StoryArtifactKind
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryCastArchiveManagerTest : StoryTestRoom() {
    @Test fun `旧房间配置和角色快照兼容新增字段`() = runBlocking<Unit> {
        assertThat(StoryRoomConfig().hostCastProposalsEnabled).isTrue()
        val legacy = storySnapshotJson.decodeFromString<StoryPlayerSnapshot>(
            """{"roomConfig":{"ragEnabled":false}}""",
        )
        assertThat(legacy.roomConfig.hostCastProposalsEnabled).isTrue()
        val disabled = legacy.copy(roomConfig = legacy.roomConfig.copy(hostCastProposalsEnabled = false))
        assertThat(storySnapshotJson.decodeFromString<StoryPlayerSnapshot>(
            storySnapshotJson.encodeToString(disabled),
        )).isEqualTo(disabled)
        val old = storySnapshotJson.decodeFromString<StoryActorSnapshot>("""{"description":"旧人设"}""")
        assertThat(old).isEqualTo(StoryActorSnapshot(description = "旧人设"))
        assertThat(old.archived).isFalse()
        assertThat(old.notYetJoinedOnBranch).isFalse()
        assertThat(old.archiveBaseline).isNull()
        val id = room().sessionId
        val configured = manager.updateRoomConfig(id, hostCastProposalsEnabled = false)
        assertThat(configured.playerSnapshot().roomConfig.hostCastProposalsEnabled).isFalse()
        assertThat(db.storyRoomDao().getRoom(id)?.playerSnapshot()?.roomConfig?.hostCastProposalsEnabled).isFalse()

        val proposal = StoryCastProposalPayload("建议", StoryCastProposalKind.UPDATE_ACTOR_PROFILE,
            profileChanges = listOf(StoryCastProfileFieldChange("description", content = "新设定")))
        assertThat(StoryCastProposalCodec.decode(StoryCastProposalCodec.encode(proposal))).isEqualTo(proposal)
        assertThat(StoryCastProposalCodec.decode(
            """{"id":"建议","kind":"archive_actor","futureField":true}""",
        )?.status).isEqualTo(StoryCastProposalStatus.PENDING)
        assertThat(StoryCastProposalCodec.decode("{}")).isNull()
    }

    @Test fun `退场释放活跃卡司名额且满员时不能恢复`() = runBlocking<Unit> {
        val id = room(cast = (1..12).map { actor("角色$it") }).sessionId
        val first = manager.getCast(id).first()
        val archived = manager.archiveParticipant(id, first.id, "  暂时离开  ")
        assertThat(archived.isArchivedOnBranch()).isTrue()
        assertThat(archived.profile().archivedReason).isEqualTo("暂时离开")
        assertThat(archived.profile().archivedUpdatedBy).isEqualTo("USER")
        assertThat(archived.presence).isEqualTo("ABSENT")
        val added = manager.addParticipant(id, actor("第十三名"))
        assertThat(added.isActiveOnBranch()).isTrue()
        assertThat(manager.getCast(id)).hasSize(13)
        assertThat(manager.getCast(id).filter { it.isActiveOnBranch() }).hasSize(12)

        val before = db.storyRoomDao().getRoom(id)
        val failure = runCatching { manager.unarchiveParticipant(id, first.id) }.exceptionOrNull()
        assertThat(failure).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(failure?.message).isEqualTo("活跃卡司已达 12 人上限，请先将其他角色退场归档")
        assertThat(manager.getCast(id).first()).isEqualTo(archived)
        assertThat(db.storyRoomDao().getRoom(id)).isEqualTo(before)

        val edited = manager.editParticipant(id, first.id, actor("改名角色"))
        assertThat(edited.snapshot().archiveBaseline).isEqualTo(archived.snapshot().archiveBaseline)
        assertThat(edited.snapshot().archiveArtifactId).isEqualTo(archived.snapshot().archiveArtifactId)
        assertThat(edited.isArchivedOnBranch()).isTrue()
        val patched = manager.updateParticipantInRoom(id, first.id, StoryParticipantPatch(description = "补充简介"))
        assertThat(patched.snapshot()).isEqualTo(edited.snapshot().copy(description = "补充简介"))
        assertThat(runCatching { manager.setParticipantPresence(id, first.id, true) }.exceptionOrNull())
            .isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test fun `归档和后加入角色沿分支锚点重放`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val a = manager.getCast(id).first()
        val m1 = message(id, "出发", room.activeHeadMessageId)
        val m2 = message(id, "抵达", m1.id)
        val archived = manager.archiveParticipant(id, a.id, "离开", "GM", m2.id)
        val b = manager.addParticipant(id, actor("丙"), anchorJoinToCurrentBranch = true)
        val dao = db.storyArtifactDao()
        val kind = StoryArtifactKind.CAST_ARCHIVE_EVENT.name
        val events = dao.getArtifacts(id, kind)
        assertThat(events).hasSize(2)
        val archiveEvent = events.single { it.itemKey == castArchiveItemKey(a.id) }
        assertThat(archiveEvent.scopeKey).isEqualTo(STORY_CAST_ARCHIVE_SCOPE)
        assertThat(archiveEvent.visibleToJson).isNull()
        assertThat(archiveEvent.anchorMessageId).isEqualTo(m2.id)
        assertThat(dao.getArtifactSources(id, archiveEvent.id).single().messageId).isEqualTo(m2.id)
        assertThat(StoryCastArchiveEventCodec.decode(archiveEvent.payloadJson)).isEqualTo(
            StoryCastArchiveEvent(a.id, a.displayName, true, "离开", "GM"),
        )
        val history = StoryCastArchiveHistory(listOf(m1, m2), events)
        assertThat(history.projectSeat(archived, m2.id)).isEqualTo(archived)
        assertThat(history.isActiveAt(archived, m2.id)).isFalse()
        val earlierA = history.projectSeat(archived, m1.id)
        assertThat(earlierA.isActiveOnBranch()).isTrue()
        assertThat(earlierA.presence).isEqualTo("PRESENT")
        assertThat(earlierA.snapshot().archivedReason).isEmpty()
        assertThat(earlierA.snapshot().archivedUpdatedBy).isNull()
        val presenceProjected = archived.copy(characterSnapshotJson = storySnapshotJson.encodeToString(
            archived.snapshot().copy(presenceBaseline = StoryPresenceBaseline(false, "暂离", "GM")),
        ))
        assertThat(history.projectSeat(presenceProjected, m1.id).presence).isEqualTo("ABSENT")
        val earlierB = history.projectSeat(b, m1.id)
        assertThat(earlierB.profile().notYetJoinedOnBranch).isTrue()
        assertThat(earlierB.isArchivedOnBranch()).isFalse()
        assertThat(earlierB.isActiveOnBranch()).isFalse()
        assertThat(earlierB.presence).isEqualTo("ABSENT")
        assertThat(manager.getCast(id).map { history.projectSeat(it, m1.id) }.count { it.isActiveOnBranch() })
            .isEqualTo(2)
        val returnedB = history.projectSeat(earlierB, m2.id)
        assertThat(returnedB.isActiveOnBranch()).isTrue()
        assertThat(returnedB.presence).isEqualTo("PRESENT")

        val m3 = message(id, "重逢", m2.id)
        val restored = manager.unarchiveParticipant(id, a.id, anchorMessageId = m3.id)
        assertThat(restored.isActiveOnBranch()).isTrue()
        assertThat(restored.presence).isEqualTo("PRESENT")
        val allEvents = dao.getArtifacts(id, kind)
        val laterHistory = StoryCastArchiveHistory(listOf(m1, m2, m3), allEvents)
        assertThat(laterHistory.isActiveAt(restored, m3.id)).isTrue()
        val siblingHistory = StoryCastArchiveHistory(listOf(m1, m2), allEvents)
        val siblingA = siblingHistory.projectSeat(restored, m2.id)
        assertThat(siblingA.isArchivedOnBranch()).isTrue()
        assertThat(siblingA.presence).isEqualTo("ABSENT")
        assertThat(siblingA.snapshot().archiveArtifactId).isEqualTo(archiveEvent.id)
    }

    @Test fun `同锚点事件更新及历史索引过滤`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("甲"), actor("乙")))
        val id = room.sessionId
        val seat = manager.getCast(id).first()
        val m1 = message(id, "出发", room.activeHeadMessageId)
        val m2 = message(id, "抵达", m1.id)
        val archived = manager.archiveParticipant(id, seat.id, "字".repeat(161))
        assertThat(archived.snapshot().archivedReason).hasLength(160)
        val restored = manager.unarchiveParticipant(id, seat.id)
        val dao = db.storyArtifactDao()
        val event = dao.getArtifacts(id, StoryArtifactKind.CAST_ARCHIVE_EVENT.name).single()
        assertThat(event.id).isEqualTo(archived.snapshot().archiveArtifactId)
        assertThat(event.id).isEqualTo(restored.snapshot().archiveArtifactId)
        assertThat(dao.getArtifactSources(id, event.id)).hasSize(1)
        val exit = StoryCastArchiveEvent(seat.id, seat.displayName, true)
        val valid = event.copy(id = "a", payloadJson = StoryCastArchiveEventCodec.encode(exit), createdAt = 10)
        val latest = event.copy(id = "b", createdAt = 10)
        val ignored = listOf(
            valid.copy(id = "wrong-kind", kind = "STATE"),
            valid.copy(id = "wrong-scope", scopeKey = "PUBLIC"),
            valid.copy(id = "private", visibleToJson = "[]"),
            valid.copy(id = "wrong-key", itemKey = "other"),
            valid.copy(id = "other-branch", anchorMessageId = "other"),
            valid.copy(id = "wrong-revision", payloadJson = StoryCastArchiveEventCodec.encode(exit.copy(archiveRevision = 1))),
            valid.copy(id = "malformed", payloadJson = "{"),
        ).map { it.copy(createdAt = 100) }
        val history = StoryCastArchiveHistory(listOf(m1, m2), listOf(valid, latest) + ignored)
        assertThat(history.isActiveAt(restored, m2.id)).isTrue()
        assertThat(history.projectSeat(restored, m2.id).snapshot().archiveArtifactId).isEqualTo("b")
        val newer = valid.copy(id = "0", createdAt = 11)
        assertThat(StoryCastArchiveHistory(listOf(m1, m2), listOf(valid, latest, newer))
            .projectSeat(restored, m2.id).isArchivedOnBranch()).isTrue()
    }

    @Test fun `房间角色入库回绑且重复调用幂等`() = runBlocking<Unit> {
        val draft = actor("旅人").copy(description = "简介", personality = "谨慎", scenario = "车站",
            messageExamples = "对白", prompt = "系统设定", postHistoryInstructions = "历史指令",
            secretNotes = "秘密", modelId = "model", samplingJson = "{}", speechModelId = "speech", voiceId = "voice")
        val id = room(cast = listOf(draft)).sessionId
        val seat = manager.getCast(id).single()
        assertThat(seat.isRoomOnlyActor()).isTrue()
        val saved = manager.saveRoomActorToLibrary(id, seat.id)
        assertThat(saved.name).isEqualTo(draft.name)
        assertThat(saved.description).isEqualTo(draft.description)
        assertThat(saved.personality).isEqualTo(draft.personality)
        assertThat(saved.scenario).isEqualTo(draft.scenario)
        assertThat(saved.messageExamples).isEqualTo(draft.messageExamples)
        assertThat(saved.systemPrompt).isEqualTo(draft.prompt)
        assertThat(saved.postHistoryInstructions).isEqualTo(draft.postHistoryInstructions)
        assertThat(saved.secretNotes).isEqualTo(draft.secretNotes)
        assertThat(saved.modelId).isEqualTo(draft.modelId)
        assertThat(saved.samplingJson).isEqualTo(draft.samplingJson)
        assertThat(saved.speechModelId).isEqualTo(draft.speechModelId)
        assertThat(saved.voiceId).isEqualTo(draft.voiceId)
        assertThat(saved.portraitManifest()).isEqualTo(seat.effectivePortraitManifest())
        assertThat(catalog.getCharacter(saved.id)).isEqualTo(saved)
        val bound = manager.getCast(id).single()
        assertThat(bound.characterCardId).isEqualTo(saved.id)
        assertThat(bound.isRoomOnlyActor()).isFalse()
        val before = db.storyRoomDao().getRoom(id)
        assertThat(manager.saveRoomActorToLibrary(id, seat.id)).isEqualTo(saved)
        assertThat(db.characterCardDao().getAll()).containsExactly(saved)
        assertThat(db.storyRoomDao().getRoom(id)).isEqualTo(before)
    }

    @Test fun `人设提案预览和执行一致且只写入房间快照`() = runBlocking<Unit> {
        val id = room(cast = listOf(actor("甲").copy(saveToLibrary = true,
            description = "原简介", personality = "谨慎"))).sessionId
        val seat = manager.getCast(id).single()
        val card = requireNotNull(catalog.getCharacter(seat.characterCardId!!))
        val changes = listOf(
            StoryCastProfileFieldChange("description", content = " 新简介 "),
            StoryCastProfileFieldChange("description", content = "新简介"),
            StoryCastProfileFieldChange("personality", StoryProfilePatchMode.REPLACE, "  开朗  "),
            StoryCastProfileFieldChange("scenario", content = "  车站  "),
            StoryCastProfileFieldChange("messageExamples", content = " "),
            StoryCastProfileFieldChange("systemPrompt", StoryProfilePatchMode.REPLACE, "无效字段"),
        )
        val diffs = previewStoryCastProfileChanges(seat, changes)
        assertThat(diffs).containsExactly(
            StoryCastProfileDiffItem("description", StoryProfilePatchMode.APPEND, "原简介", "原简介\n新简介", "新简介"),
            StoryCastProfileDiffItem("personality", StoryProfilePatchMode.REPLACE, "谨慎", "开朗", "开朗"),
            StoryCastProfileDiffItem("scenario", StoryProfilePatchMode.APPEND, "", "车站", "车站"),
        ).inOrder()
        val updated = manager.applyRoomProfileProposal(id, seat.id, changes)
        assertThat(updated.profile().description).isEqualTo("原简介\n新简介")
        assertThat(updated.profile().personality).isEqualTo("开朗")
        assertThat(updated.profile().scenario).isEqualTo("车站")
        assertThat(updated.profile().systemPrompt).isEqualTo(seat.profile().systemPrompt)
        assertThat(manager.getCast(id).single()).isEqualTo(updated)
        assertThat(catalog.getCharacter(card.id)).isEqualTo(card)
        val noChange = runCatching { manager.applyRoomProfileProposal(id, seat.id, changes) }.exceptionOrNull()
        assertThat(noChange).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(manager.getCast(id).single()).isEqualTo(updated)
    }

    @Test fun `主持人最后一名在场角色及跨房间锚点均禁止归档`() = runBlocking<Unit> {
        val id = room(cast = listOf(StoryParticipantDraft.host(), actor("甲"))).sessionId
        val seats = manager.getCast(id)
        val host = seats.first()
        val character = seats.last()
        val hostFailure = runCatching { manager.archiveParticipant(id, host.id) }.exceptionOrNull()
        assertThat(hostFailure?.message).contains("主持人")
        val lastFailure = runCatching { manager.archiveParticipant(id, character.id) }.exceptionOrNull()
        assertThat(lastFailure?.message).contains("至少")
        val added = manager.addParticipant(id, actor("乙"))
        val other = room()
        val before = db.storyRoomDao().getRoom(id)
        val foreign = runCatching { manager.archiveParticipant(id, added.id, anchorMessageId = other.activeHeadMessageId) }
        assertThat(foreign.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        val badOperator = runCatching { manager.archiveParticipant(id, added.id, updatedBy = "INVALID") }
        assertThat(badOperator.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        assertThat(db.storyArtifactDao().getArtifacts(id, StoryArtifactKind.CAST_ARCHIVE_EVENT.name)).isEmpty()
        assertThat(db.storyRoomDao().getRoom(id)).isEqualTo(before)
        assertThat(manager.getCast(id)).containsExactly(host, character, added)
    }
}
