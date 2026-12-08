package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.state.StateField
import com.promenar.infinity.data.story.access.StoryTestRoom
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRoomManagerInlineTest : StoryTestRoom() {
    @Test fun `旧配置兼容 裁剪新参数并事务重命名`() = runBlocking<Unit> {
        val legacy = storySnapshotJson.decodeFromString<StoryPlayerSnapshot>(
            """{"roomConfig":{"contextBudgetPreset":"DEEP","ragEnabled":false}}""",
        ).roomConfig
        assertThat(legacy).isEqualTo(StoryRoomConfig(contextBudgetPreset = StoryContextBudgetPreset.DEEP, ragEnabled = false))
        val room = manager.createRoom(StoryRoomDraft("原名", listOf(actor("向导")), roomConfig = legacy))
        val id = room.sessionId
        val config = manager.updateRoomConfig(id, ragTopK = 81, autoCompactionThreshold = Double.NaN,
            keepRecentMessages = 1, characterWordTarget = -3, narratorWordTarget = 9000,
            narratorModelId = "  narration  ").playerSnapshot().roomConfig
        assertThat(config.ragTopK).isEqualTo(20)
        assertThat(config.autoCompactionThreshold).isEqualTo(0.80)
        assertThat(config.keepRecentMessages).isEqualTo(6)
        assertThat(config.characterWordTarget).isEqualTo(0)
        assertThat(config.narratorWordTarget).isEqualTo(3000)
        assertThat(config.narratorModelId).isEqualTo("narration")
        assertThat(manager.updateRoomConfig(id, narratorModelId = "  ").playerSnapshot().roomConfig.narratorModelId).isNull()
        manager.renameRoom(id, "  新房间  ")
        val renamed = db.storyRoomDao().getSession(id)!!
        assertThat(renamed.title).isEqualTo("新房间")
        for (invalid in listOf("  ", "长".repeat(121))) {
            assertThat(runCatching { manager.renameRoom(id, invalid) }.isFailure).isTrue()
            assertThat(db.storyRoomDao().getSession(id)).isEqualTo(renamed)
        }
    }

    @Test fun `房间独立人设和入库人设可同时保有各自快照`() = runBlocking<Unit> {
        val draft = StoryRoomDraft("房间", listOf(actor("演员")),
            inlinePlayerPersona = StoryInlinePlayerDraft("旅人", "公开简介", "秘密"))
        val local = manager.createRoom(draft)
        assertThat(local.sourcePlayerPersonaId).isNull()
        assertThat(local.playerSnapshot().secretNotes).isEqualTo("秘密")
        val saved = manager.createRoom(draft.copy(
            inlinePlayerPersona = draft.inlinePlayerPersona!!.copy(saveToLibrary = true),
            participants = listOf(actor("演员").copy(saveToLibrary = true, voiceId = "voice")),
        ))
        assertThat(catalog.getPersona(saved.sourcePlayerPersonaId!!)?.name).isEqualTo("旅人")
        val seat = manager.getCast(saved.sessionId).single()
        assertThat(catalog.getCharacter(seat.characterCardId!!)?.voiceId).isEqualTo("voice")
        val second = manager.addParticipant(saved.sessionId, actor("向导").copy(saveToLibrary = true))
        assertThat(catalog.getCharacter(second.characterCardId!!)?.name).isEqualTo("向导")
    }

    @Test fun `无效房间事务回滚新角色和人设`() = runBlocking<Unit> {
        val result = runCatching {
            manager.createRoom(StoryRoomDraft("无效房间", listOf(actor("角色").copy(saveToLibrary = true)),
                inlinePlayerPersona = StoryInlinePlayerDraft("人设", saveToLibrary = true),
                maxAutoReplies = 0))
        }
        assertThat(result.isFailure).isTrue()
        assertThat(db.characterCardDao().getAll()).isEmpty()
        assertThat(db.playerPersonaDao().getAll()).isEmpty()
    }
    @Test fun `初始状态拒绝歧义席位和重复字段并回滚新建房间`() = runBlocking<Unit> {
        val field = StateField("flag", "标记", "text", JsonPrimitive("就绪"))
        val cases = listOf(
            StoryInitialStateDraft(sharedFields = listOf(field, field)),
            StoryInitialStateDraft(cards = listOf(StoryInitialStateCardDraft(actorName = "同名", fields = listOf(field)))),
            StoryInitialStateDraft(cards = listOf(StoryInitialStateCardDraft(participantIndex = 2, fields = listOf(field)))),
            StoryInitialStateDraft(cards = listOf(
                StoryInitialStateCardDraft(participantIndex = 0, fields = listOf(field)),
                StoryInitialStateCardDraft(participantIndex = 0, fields = listOf(field)),
            )),
            StoryInitialStateDraft(cards = listOf(StoryInitialStateCardDraft(fields = listOf(field)))),
            StoryInitialStateDraft(cards = listOf(
                StoryInitialStateCardDraft(actorName = "同名", participantIndex = 0, fields = listOf(field)),
            )),
        )
        for (initial in cases) {
            val result = runCatching { manager.createRoom(StoryRoomDraft(
                "无效初始状态", listOf(actor("同名"), actor("同名")), initialState = initial,
            )) }
            assertThat(result.exceptionOrNull()).isInstanceOf(IllegalArgumentException::class.java)
        }
        assertThat(db.storyRoomDao().listTheaterSessions()).isEmpty()
    }

    @Test fun `管理器直接拒绝锁定和已开演房间的草稿在场修改`() = runBlocking<Unit> {
        val draft = room(cast = listOf(actor("向导"), actor("旅人")))
        val id = draft.sessionId
        val seat = manager.getCast(id).last()
        val absent = manager.setDraftParticipantPresence(id, seat.id, false, "去码头")
        assertThat(absent.snapshot().absenceNote).isEqualTo("去码头")
        val tooLong = runCatching { manager.setDraftParticipantPresence(id, seat.id, false, "字".repeat(161)) }
        assertThat((tooLong.exceptionOrNull() as? StoryRoomValidationException)?.path).isEqualTo("/note")

        suspend fun checkPhase() {
            val update = runCatching { manager.setDraftParticipantPresence(id, seat.id, true, "") }
            assertThat((update.exceptionOrNull() as? StoryRoomValidationException)?.phaseConflict).isTrue()
            assertThat(manager.getCast(id).last()).isEqualTo(absent)
        }
        manager.setSpoilerLock(id, true)
        checkPhase()
        manager.unlockSpoilers(id)
        manager.setSpoilerLock(id, false)
        message(id, "出发", draft.activeHeadMessageId)
        checkPhase()
    }

}
