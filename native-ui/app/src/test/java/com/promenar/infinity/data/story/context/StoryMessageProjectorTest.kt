package com.promenar.infinity.data.story.context

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.promenar.infinity.data.story.access.StoryAccessPolicy
import com.promenar.infinity.data.story.access.StoryReader
import com.promenar.infinity.data.story.access.StoryTestRoom
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [33])
class StoryMessageProjectorTest : StoryTestRoom() {
    @Test fun `自身私聊只投影正文且其他发言保留公开与私聊归属`() = runBlocking<Unit> {
        val room = room(cast = listOf(actor("苏晚"), actor("陈默")))
        val id = room.sessionId
        val (su, chen) = db.storyRoomDao().getParticipants(id)
        val public = message(id, "门还开着。", room.activeHeadMessageId, "CHARACTER", chen.id)
        val audience = listOf("PLAYER", su.id, chen.id)
        val private = message(id, "钥匙在我手里。", public.id, "CHARACTER", chen.id, audience)
        val oldText = " 【私聊：陈默、苏晚】 [私聊:苏晚、陈默] [苏晚]: 我去拿钥匙。"
        val own = message(id, oldText, private.id, "CHARACTER", su.id, audience)
        val reader = StoryReader.Character(su.id)
        val access = StoryAccessPolicy(db)
        val projector = StoryMessageProjector(db)
        val projected = projector.project(access.openScope(id, StoryReader.Player, reader, audience))
        val (publicPrompt, privatePrompt, ownPrompt) = projected.takeLast(3)
        assertEquals("user", publicPrompt.role)
        assertTrue(listOf("陈默", "公开", public.content).all { it in publicPrompt.content })
        assertEquals("user", privatePrompt.role)
        assertTrue(listOf("陈默", "苏晚", "私聊", private.content).all { it in privatePrompt.content })
        assertFalse("[私聊" in privatePrompt.content || "[陈默]:" in privatePrompt.content)
        assertEquals(StoryPromptMessage("assistant", "我去拿钥匙。"), ownPrompt)
        assertEquals(oldText, db.storyRoomDao().getMessage(id, own.id)?.content)
        val publicOnly = projector.project(access.openScope(id, StoryReader.Player, reader))
        assertEquals(publicPrompt, publicOnly.last())
        assertFalse(publicOnly.any { private.content in it.content || ownPrompt.content in it.content })
    }
}
