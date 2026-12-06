package com.promenar.infinity.data.story.catalog

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.promenar.infinity.data.story.access.StoryTestRoom
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryRoomManagerInlineTest : StoryTestRoom() {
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
}
