package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import com.promenar.infinity.data.story.context.StoryTurnContextBuilder
import com.promenar.infinity.data.story.orchestration.StoryRoomSnapshotService
import com.promenar.infinity.data.story.orchestration.StorySpeakerScheduler
import com.promenar.infinity.data.story.orchestration.StoryTimelineItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryHostBoundaryTest : StoryTestRoom() {
    @Test fun hostWriteBoundaryRejectsPersonaAndMediaBeforeTheirResolution() = runBlocking<Unit> {
        val host = StoryParticipantDraft.host()
        val drafts = listOf(
            "/name" to host.copy(name = "系统"),
            "/character_id" to host.copy(characterCardId = "不存在"),
            "/source_agent_id" to host.copy(sourceAgentId = "不存在"),
            "/save_to_library" to host.copy(saveToLibrary = true),
            "/avatar_path" to host.copy(avatarPath = "/不可导入.jpg"),
            "/portrait_manifest" to host.copy(portraitManifest = StoryPortraitManifest()),
            "/avatar_icon" to host.copy(avatarIcon = "star"),
            "/avatar_color" to host.copy(avatarColor = "#ffffff"),
            "/description" to host.copy(description = "描述"),
            "/personality" to host.copy(personality = "性格"),
            "/scenario" to host.copy(scenario = "背景"),
            "/message_examples" to host.copy(messageExamples = "示例"),
            "/post_history_instructions" to host.copy(postHistoryInstructions = "后历史"),
            "/system_prompt" to host.copy(prompt = "提示"),
            "/secret_notes" to host.copy(secretNotes = "秘密"),
            "/present" to host.copy(present = false),
        )
        val room = room(cast = listOf(host.copy(name = "   ")))
        val id = room.sessionId
        val seat = db.storyRoomDao().getParticipants(id).single()
        assertEquals(STORY_HOST_DISPLAY_NAME, seat.displayName)
        for ((path, draft) in drafts) {
            val create = runCatching { manager.createRoom(StoryRoomDraft("无效", listOf(draft))) }.exceptionOrNull()
            val edit = runCatching { manager.editParticipant(id, seat.id, draft) }.exceptionOrNull()
            assertEquals("/participants/0$path", (create as StoryRoomValidationException).path)
            assertEquals("/participant$path", (edit as StoryRoomValidationException).path)
        }
        val patches = listOf(
            "/name" to StoryParticipantPatch(displayName = "GM"),
            "/room_portrait_override" to StoryParticipantPatch(updateRoomPortraitOverride = true),
            "/room_portrait_override" to StoryParticipantPatch(roomPortraitOverride = StoryPortraitAsset("/不可导入.jpg")),
            "/room_portrait_override_label" to StoryParticipantPatch(roomPortraitOverrideLabel = "场景"),
            "/system_prompt" to StoryParticipantPatch(systemPrompt = "提示"),
            "/secret_notes" to StoryParticipantPatch(secretNotes = "秘密"),
        )
        for ((path, patch) in patches) {
            val error = runCatching { manager.updateParticipantInRoom(id, seat.id, patch) }.exceptionOrNull()
            assertEquals(path, (error as StoryRoomValidationException).path)
        }
        val writeBack = runCatching {
            manager.updateParticipantInRoom(id, seat.id, StoryParticipantPatch(), writeBackToLibrary = true)
        }.exceptionOrNull() as StoryRoomValidationException
        assertEquals("/write_back_to_library", writeBack.path)
        assertEquals(seat, db.storyRoomDao().getParticipants(id).single())
    }

    @Test fun legacyHostIsProjectedInAllViewsAndNeverSuppliesAPersona() = runBlocking<Unit> {
        val room = manager.createRoom(StoryRoomDraft("旧房", listOf(
            StoryParticipantDraft.host(), actor("系统"), actor("GM"),
        ), perspective = StoryPerspective.DIRECTOR, opening = "剧情开场"))
        val id = room.sessionId
        val dao = db.storyRoomDao()
        val (host, system, gmNpc) = dao.getParticipants(id)
        val legacy = host.copy(
            displayName = "系统", avatarPath = "/旧头像.png", promptOverride = "旧主持私密提示", secretNotes = "旧主持秘密",
            characterSnapshotJson = storySnapshotJson.encodeToString(StoryActorSnapshot(
                description = "旧主持人设", personality = "旧主持性格", scenario = "旧主持背景",
                messageExamples = "旧主持例句", systemPrompt = "旧主持指令", postHistoryInstructions = "旧主持追加",
                avatarIcon = "旧图标", avatarColor = "旧颜色", portraitManifest = StoryPortraitManifest(),
            )),
        )
        dao.saveParticipant(legacy)
        val updated = manager.updateParticipantInRoom(id, host.id, StoryParticipantPatch(
            displayName = STORY_HOST_DISPLAY_NAME, modelId = "model", updateModelId = true,
            samplingJson = """{"temperature":0.4}""", updateSamplingJson = true,
            speechModelId = "speech", updateSpeechModelId = true, voiceId = "voice", updateVoiceId = true,
        ))
        assertEquals(legacy.displayName, updated.displayName)
        assertEquals(legacy.avatarPath, updated.avatarPath)
        assertEquals(legacy.characterSnapshotJson, updated.characterSnapshotJson)
        message(id, "私聊主持发言", room.activeHeadMessageId, "GM", host.id, listOf("GM", "PLAYER"))

        val snapshots = StoryRoomSnapshotService(db)
        for (reader in listOf(StoryReader.Director, StoryReader.Player, StoryReader.Gm)) {
            val snapshot = snapshots.observeRoomSnapshot(id, reader).first()!!
            val seat = snapshot.participants.single { it.id == host.id }
            assertEquals(STORY_HOST_DISPLAY_NAME, seat.displayName)
            assertEquals(StoryActorSnapshot(), seat.snapshot())
            assertNull(seat.avatarPath)
            assertNull(seat.promptOverride)
            assertTrue(seat.secretNotes.isEmpty())
            assertEquals(listOf("model", """{"temperature":0.4}""", "speech", "voice"),
                listOf(seat.modelId, seat.samplingJson, seat.speechModelId, seat.voiceId))
            val line = snapshot.timeline.filterIsInstance<StoryTimelineItem.Visible>().last()
            assertEquals(STORY_HOST_DISPLAY_NAME, line.authorName)
            assertTrue(STORY_HOST_DISPLAY_NAME in line.privateAudienceNames.orEmpty())
            assertNull(line.avatarPath)
        }
        val preview = snapshots.observeRoomsOverview().first().single().participants.single { it.id == host.id }
        assertEquals(STORY_HOST_DISPLAY_NAME, preview.name)
        assertNull(preview.avatarPath)
        assertNull(preview.avatarColor)
        val access = StoryAccessPolicy(db)
        for (audience in listOf(null, listOf("GM"))) {
            val scope = access.openScope(id, StoryReader.Gm, StoryReader.Gm, audience)
            val prompt = StoryTurnContextBuilder(db).build(scope).messages.joinToString { it.content }
            assertTrue("戏外客观主持人" in prompt)
            assertFalse("旧主持" in prompt)
        }
        val scheduler = StorySpeakerScheduler()
        val cast = dao.getParticipants(id)
        assertEquals(host.id, scheduler.manual(cast, "@主持人")?.id)
        assertEquals(system.id, scheduler.manual(cast, "@系统")?.id)
        assertEquals(gmNpc.id, scheduler.manual(cast, "@GM")?.id)
    }
}
